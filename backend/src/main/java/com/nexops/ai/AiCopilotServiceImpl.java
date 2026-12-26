package com.nexops.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexops.entity.OpsTicket;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executor;

/**
 * AIOps Copilot Service:
 * 1. Routes user intent to live Agent Tools (probes, tickets, assets, JVM monitor) + KB RAG retrieval.
 * 2. Streams responses via Spring SseEmitter on the isolated nexopsQueryExecutor thread pool.
 * 3. Supports any OpenAI-compatible LLM (DeepSeek / Qwen / OpenAI) when NEXOPS_AI_API_KEY is set,
 *    and gracefully runs a built-in Local RAG + Tool Synthesis engine when no external key is configured.
 */
@Slf4j
@Service
public class AiCopilotServiceImpl implements AiCopilotService {

    private final AiToolRegistry toolRegistry;
    private final ObjectMapper objectMapper;
    private final Executor queryExecutor;

    @Value("${nexops.ai.api-key:}")
    private String apiKey;

    @Value("${nexops.ai.base-url:https://api.deepseek.com/v1}")
    private String baseUrl;

    @Value("${nexops.ai.model:deepseek-chat}")
    private String model;

    public AiCopilotServiceImpl(AiToolRegistry toolRegistry,
                                ObjectMapper objectMapper,
                                @Qualifier("nexopsQueryExecutor") Executor queryExecutor) {
        this.toolRegistry = toolRegistry;
        this.objectMapper = objectMapper;
        this.queryExecutor = queryExecutor;
    }

    @Override
    public Map<String, Object> getStatus() {
        boolean llmEnabled = StringUtils.hasText(apiKey);
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("mode", llmEnabled ? "EXTERNAL_LLM_RAG" : "LOCAL_RAG_ENGINE");
        status.put("model", llmEnabled ? model : "NexOps-RAG-Copilot-v1");
        status.put("tools", toolRegistry.listToolNames());
        return status;
    }

    @Override
    public SseEmitter streamChat(String question, Long ticketId) {
        SseEmitter emitter = new SseEmitter(60_000L);
        String safeQuestion = StringUtils.hasText(question) ? question.trim() : "请给我一份当前系统运维巡检摘要";

        queryExecutor.execute(() -> {
            try {
                // Step 1: Agent Intent Routing -> Execute Live Tools & RAG Retrieval
                List<String> invokedTools = new ArrayList<>();
                StringBuilder toolContext = new StringBuilder();
                String q = safeQuestion.toLowerCase(Locale.ROOT);

                OpsTicket targetTicket = null;
                if (ticketId != null) {
                    targetTicket = toolRegistry.getTicketById(ticketId);
                    if (targetTicket != null) {
                        invokedTools.add("getTicketById(" + ticketId + ")");
                        toolContext.append("【当前诊断工单】\n")
                                .append("单号: ").append(targetTicket.getTicketNo())
                                .append(" | 标题: ").append(targetTicket.getTitle())
                                .append(" | 分类: ").append(targetTicket.getCategory())
                                .append(" | 优先级: ").append(targetTicket.getPriority())
                                .append(" | 状态: ").append(targetTicket.getStatus()).append("\n")
                                .append("描述: ").append(targetTicket.getDescription()).append("\n\n");
                    }
                }

                boolean askAll = containsAny(q, "巡检", "摘要", "总览", "概览", "状态", "健康", "报告", "汇报");
                if (askAll || containsAny(q, "拨测", "服务", "异常", "宕机", "down", "告警", "接口", "探活")) {
                    invokedTools.add("queryAbnormalProbes");
                    toolContext.append("【服务健康拨测实时数据】\n").append(toolRegistry.queryAbnormalProbes()).append("\n");
                }
                if (askAll || containsAny(q, "工单", "超时", "sla", "故障", "待处理", "紧急", "ticket")) {
                    invokedTools.add("queryActiveTickets");
                    toolContext.append("【工单中心实时数据】\n").append(toolRegistry.queryActiveTickets()).append("\n");
                }
                if (askAll || containsAny(q, "资产", "设备", "服务器", "笔记本", "维修", "闲置", "asset")) {
                    invokedTools.add("queryAssetSummary");
                    toolContext.append("【IT 资产台账数据】\n").append(toolRegistry.queryAssetSummary()).append("\n\n");
                }
                if (askAll || containsAny(q, "jvm", "内存", "线程", "redis", "连接池", "hikari", "监控", "负载")) {
                    invokedTools.add("queryRuntimeHealth");
                    toolContext.append("【系统运行监控指标】\n").append(toolRegistry.queryRuntimeHealth()).append("\n\n");
                }

                // Always run lightweight RAG search against ops_kb_article
                String ragQuery = targetTicket != null
                        ? (targetTicket.getTitle() + " " + targetTicket.getDescription() + " " + safeQuestion)
                        : safeQuestion;
                List<Map<String, Object>> kbDocs = toolRegistry.searchKnowledgeBase(ragQuery, 3);
                invokedTools.add("searchKnowledgeBase");
                if (!kbDocs.isEmpty()) {
                    toolContext.append("【知识库 RAG 命中参考】\n");
                    for (Map<String, Object> doc : kbDocs) {
                        toolContext.append("- 《").append(doc.get("title")).append("》: ")
                                .append(doc.get("snippet")).append("\n");
                    }
                }

                // Emit metadata event first so frontend shows invoked tools & RAG citations immediately
                boolean llmEnabled = StringUtils.hasText(apiKey);
                Map<String, Object> meta = new LinkedHashMap<>();
                meta.put("mode", llmEnabled ? "EXTERNAL_LLM_RAG" : "LOCAL_RAG_ENGINE");
                meta.put("model", llmEnabled ? model : "NexOps-RAG-Copilot-v1");
                meta.put("tools", invokedTools);
                meta.put("citations", kbDocs);
                sendEvent(emitter, "meta", meta);

                // Step 2: Stream answer via external OpenAI-compatible LLM or local grounded synthesis
                if (llmEnabled) {
                    boolean streamed = streamFromExternalLlm(emitter, safeQuestion, toolContext.toString());
                    if (!streamed) {
                        streamLocalGroundedReply(emitter, safeQuestion, targetTicket, toolContext.toString(), kbDocs);
                    }
                } else {
                    streamLocalGroundedReply(emitter, safeQuestion, targetTicket, toolContext.toString(), kbDocs);
                }

                sendEvent(emitter, "done", Collections.singletonMap("finished", true));
                emitter.complete();
            } catch (Exception e) {
                log.warn("AI Copilot stream error: {}", e.getMessage());
                try {
                    sendEvent(emitter, "error", Collections.singletonMap("message", "AI 响应中断: " + e.getMessage()));
                    emitter.complete();
                } catch (Exception ignored) {
                    emitter.completeWithError(e);
                }
            }
        });

        return emitter;
    }

    private boolean streamFromExternalLlm(SseEmitter emitter, String question, String toolContext) {
        HttpURLConnection conn = null;
        try {
            String endpoint = baseUrl.endsWith("/") ? baseUrl + "chat/completions" : baseUrl + "/chat/completions";
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(45_000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", model);
            payload.put("stream", true);
            payload.put("temperature", 0.3);

            List<Map<String, String>> messages = new ArrayList<>();
            Map<String, String> sysMsg = new LinkedHashMap<>();
            sysMsg.put("role", "system");
            sysMsg.put("content", "你是 NexOps 企业级 AIOps 智能运维助手。请严格基于以下实时工具采集数据与知识库 RAG 检索结果，"
                    + "用清晰简洁的中文 Markdown 给出根因分析、当前状态汇总与可执行排查步骤，切勿编造不存在的数据。\n\n" + toolContext);
            messages.add(sysMsg);

            Map<String, String> userMsg = new LinkedHashMap<>();
            userMsg.put("role", "user");
            userMsg.put("content", question);
            messages.add(userMsg);
            payload.put("messages", messages);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(objectMapper.writeValueAsBytes(payload));
            }

            if (conn.getResponseCode() != 200) {
                log.warn("External LLM returned HTTP {}, falling back to local RAG engine.", conn.getResponseCode());
                return false;
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.startsWith("data:")) continue;
                    String data = line.substring(5).trim();
                    if ("[DONE]".equals(data)) break;
                    JsonNode root = objectMapper.readTree(data);
                    JsonNode delta = root.path("choices").path(0).path("delta").path("content");
                    if (!delta.isMissingNode() && !delta.isNull()) {
                        String text = delta.asText();
                        if (!text.isEmpty()) {
                            sendEvent(emitter, "chunk", Collections.singletonMap("text", text));
                        }
                    }
                }
            }
            return true;
        } catch (Exception e) {
            log.warn("External LLM streaming failed ({}), falling back to local RAG engine.", e.getMessage());
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void streamLocalGroundedReply(SseEmitter emitter,
                                          String question,
                                          OpsTicket targetTicket,
                                          String toolContext,
                                          List<Map<String, Object>> kbDocs) throws Exception {
        StringBuilder reply = new StringBuilder();
        if (targetTicket != null) {
            reply.append("### 🤖 AI 工单智能诊断：`").append(targetTicket.getTicketNo()).append("`\n\n");
            reply.append("- **工单标题**：").append(targetTicket.getTitle()).append("\n");
            reply.append("- **优先级 / 状态**：`").append(targetTicket.getPriority())
                    .append("` / `").append(targetTicket.getStatus()).append("`\n\n");
            reply.append("#### 1. 建议排查步骤\n");
            if ("INCIDENT".equals(targetTicket.getCategory())) {
                reply.append("1. 检查对应服务在「运维中心 → 服务拨测」的最新 HTTP 状态码与耗时；\n");
                reply.append("2. 查看「系统管理 → 运行监控」确认 JVM 堆内存、HikariCP 连接池与线程池队列是否出现堆积；\n");
                reply.append("3. 若为近期发版引入，前往「运维中心 → 发布审批」核对变更单并评估一键回滚。\n\n");
            } else {
                reply.append("1. 核对申请人部门与审批权限，确认关联资产当前处于 `IDLE` 可领用状态；\n");
                reply.append("2. 在工单流转中推进至 `RESOLVED`，系统将在同一事务内自动完成资产出库与日志记录。\n\n");
            }
        } else {
            reply.append("### 🤖 NexOps AIOps 实时分析结果\n\n");
            reply.append("针对您的问题 **“").append(question).append("”**，我已调用实时运维工具并检索内部知识库：\n\n");
        }

        if (StringUtils.hasText(toolContext)) {
            reply.append(toolContext).append("\n");
        }

        if (!kbDocs.isEmpty()) {
            reply.append("#### 📚 推荐参考知识库\n");
            for (Map<String, Object> doc : kbDocs) {
                reply.append("- **").append(doc.get("title")).append("**（分类：`")
                        .append(doc.get("category")).append("`）\n");
            }
            reply.append("\n");
        }

        reply.append("> 💡 *当前运行在内置本地 RAG + 实时工具模式；如需接入 DeepSeek / 通义千问 / OpenAI 深度推理，配置环境变量 `NEXOPS_AI_API_KEY` 即可无缝切换真大模型流式输出。*");

        // Stream in smooth chunks to demonstrate real SSE chunked delivery
        String fullText = reply.toString();
        int chunkSize = 18;
        for (int i = 0; i < fullText.length(); i += chunkSize) {
            int end = Math.min(i + chunkSize, fullText.length());
            sendEvent(emitter, "chunk", Collections.singletonMap("text", fullText.substring(i, end)));
            Thread.sleep(15);
        }
    }

    private void sendEvent(SseEmitter emitter, String name, Object data) throws Exception {
        emitter.send(SseEmitter.event()
                .name(name)
                .data(objectMapper.writeValueAsString(data)));
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }
}
