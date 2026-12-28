package com.nexops.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.OpsKbArticle;
import com.nexops.entity.OpsServiceProbe;
import com.nexops.entity.OpsTicket;
import com.nexops.mapper.OpsAssetMapper;
import com.nexops.mapper.OpsKbArticleMapper;
import com.nexops.mapper.OpsServiceProbeMapper;
import com.nexops.mapper.OpsTicketMapper;
import com.nexops.service.SystemMonitorService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * AIOps Agent Tool Registry & Lightweight RAG Retriever.
 * Provides live operational telemetry and knowledge-base grounding to the AI Copilot.
 */
@Component
@RequiredArgsConstructor
public class AiToolRegistry {

    private final OpsTicketMapper ticketMapper;
    private final OpsAssetMapper assetMapper;
    private final OpsServiceProbeMapper probeMapper;
    private final OpsKbArticleMapper kbMapper;
    private final SystemMonitorService monitorService;

    public List<String> listToolNames() {
        return Arrays.asList(
                "queryAbnormalProbes",
                "queryActiveTickets",
                "queryAssetSummary",
                "queryRuntimeHealth",
                "searchKnowledgeBase"
        );
    }

    public String queryAbnormalProbes() {
        List<OpsServiceProbe> all = probeMapper.selectList(
                new LambdaQueryWrapper<OpsServiceProbe>().orderByDesc(OpsServiceProbe::getId));
        if (all.isEmpty()) {
            return "当前未配置任何服务拨测项。";
        }
        long up = all.stream().filter(p -> "UP".equals(p.getLastStatus())).count();
        long down = all.stream().filter(p -> "DOWN".equals(p.getLastStatus())).count();
        long unknown = all.size() - up - down;

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("共监控 %d 个服务（正常 UP: %d，异常 DOWN: %d，未探测: %d）。\n",
                all.size(), up, down, unknown));
        List<OpsServiceProbe> downList = all.stream()
                .filter(p -> "DOWN".equals(p.getLastStatus()))
                .collect(Collectors.toList());
        if (!downList.isEmpty()) {
            sb.append("异常服务明细：\n");
            for (OpsServiceProbe p : downList) {
                sb.append(String.format("- [%s] %s (%s) — 错误: %s，耗时: %sms\n",
                        p.getEnv(), p.getServiceName(), p.getTargetUrl(),
                        p.getLastError() != null ? p.getLastError() : "未知",
                        p.getLastLatencyMs() != null ? p.getLastLatencyMs() : 0));
            }
        }
        return sb.toString();
    }

    public String queryActiveTickets() {
        List<OpsTicket> active = ticketMapper.selectList(
                new LambdaQueryWrapper<OpsTicket>()
                        .in(OpsTicket::getStatus, Arrays.asList("OPEN", "IN_PROGRESS"))
                        .orderByDesc(OpsTicket::getId));
        long overdue = active.stream().filter(t -> t.getOverdue() != null && t.getOverdue() == 1).count();
        long urgent = active.stream().filter(t -> "URGENT".equals(t.getPriority())).count();

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("当前待处理/处理中工单共 %d 条（紧急 URGENT: %d，已超时 SLA: %d）。\n",
                active.size(), urgent, overdue));
        active.stream().limit(5).forEach(t -> sb.append(String.format(
                "- [%s][%s] %s (%s)%s\n",
                t.getPriority(), t.getStatus(), t.getTitle(), t.getTicketNo(),
                t.getOverdue() != null && t.getOverdue() == 1 ? " ⚠️已超时" : "")));
        return sb.toString();
    }

    public String queryAssetSummary() {
        List<OpsAsset> all = assetMapper.selectList(null);
        Map<String, Long> byStatus = all.stream()
                .collect(Collectors.groupingBy(
                        a -> a.getStatus() != null ? a.getStatus() : "UNKNOWN",
                        Collectors.counting()));
        return String.format("IT 资产总数 %d 台 — 在用(IN_USE): %d，闲置(IDLE): %d，维修中(MAINTENANCE): %d，报废(RETIRED): %d。",
                all.size(),
                byStatus.getOrDefault("IN_USE", 0L),
                byStatus.getOrDefault("IDLE", 0L),
                byStatus.getOrDefault("MAINTENANCE", 0L),
                byStatus.getOrDefault("RETIRED", 0L));
    }

    @SuppressWarnings("unchecked")
    public String queryRuntimeHealth() {
        Map<String, Object> m = monitorService.getRuntimeMetrics();
        Map<String, Object> jvm = (Map<String, Object>) m.get("jvm");
        Map<String, Object> ds = (Map<String, Object>) m.get("datasource");
        Map<String, Object> infra = (Map<String, Object>) m.get("infra");
        return String.format("JVM 堆内存 %s/%s MB (%s%%)，活跃线程 %s，HikariCP 活跃连接 %s/%s，缓存引擎 %s，WebSocket 在线连接 %s。",
                jvm.get("heapUsedMb"), jvm.get("heapMaxMb"), jvm.get("heapUsagePercent"),
                jvm.get("liveThreads"),
                ds.get("activeConnections"), ds.get("maximumPoolSize"),
                infra.get("cacheMode"), infra.get("wsOnlineSessions"));
    }

    public List<Map<String, Object>> searchKnowledgeBase(String query, int topK) {
        List<OpsKbArticle> all = kbMapper.selectList(null);
        if (all.isEmpty()) return Collections.emptyList();

        List<String> terms = extractTerms(query);
        List<Map<String, Object>> scored = new ArrayList<>();
        for (OpsKbArticle art : all) {
            int metaScore = 0;
            String title = safeLower(art.getTitle());
            String tags = safeLower(art.getTags());
            for (String term : terms) {
                if (title.contains(term)) metaScore += 5;
                if (tags.contains(term)) metaScore += 3;
            }

            // Chunk-level passage scoring so long MD/TXT/PDF docs retrieve exact relevant paragraphs
            String body = art.getContent() != null ? art.getContent() : "";
            List<String> chunks = splitIntoChunks(body, 420);
            String bestSnippet = body.length() > 500 ? body.substring(0, 500) + "..." : body;
            int bestChunkScore = 0;

            if (!terms.isEmpty() && !chunks.isEmpty()) {
                List<Map.Entry<Integer, String>> rankedChunks = new ArrayList<>();
                for (String chunk : chunks) {
                    String lowerChunk = chunk.toLowerCase(Locale.ROOT);
                    int cScore = 0;
                    for (String term : terms) {
                        if (lowerChunk.contains(term)) cScore += 2;
                    }
                    if (cScore > 0) {
                        rankedChunks.add(new AbstractMap.SimpleEntry<>(cScore, chunk));
                    }
                }
                if (!rankedChunks.isEmpty()) {
                    rankedChunks.sort((a, b) -> Integer.compare(b.getKey(), a.getKey()));
                    bestChunkScore = rankedChunks.get(0).getKey();
                    StringBuilder passage = new StringBuilder();
                    for (int i = 0; i < Math.min(2, rankedChunks.size()); i++) {
                        if (passage.length() > 0) passage.append("\n---\n");
                        passage.append(rankedChunks.get(i).getValue());
                        if (passage.length() >= 700) break;
                    }
                    bestSnippet = passage.length() > 800 ? passage.substring(0, 800) + "..." : passage.toString();
                }
            }

            int totalScore = metaScore + bestChunkScore;
            if (totalScore > 0 || terms.isEmpty()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", art.getId());
                item.put("title", art.getTitle());
                item.put("category", art.getCategory());
                item.put("tags", art.getTags());
                item.put("score", totalScore);
                item.put("snippet", bestSnippet);
                scored.add(item);
            }
        }
        scored.sort((a, b) -> Integer.compare((Integer) b.get("score"), (Integer) a.get("score")));
        return scored.stream().limit(topK).collect(Collectors.toList());
    }

    private List<String> splitIntoChunks(String content, int maxChunkSize) {
        if (!StringUtils.hasText(content)) return Collections.emptyList();
        String[] paragraphs = content.replace("\r\n", "\n").split("\\n\\s*\\n");
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String rawPara : paragraphs) {
            String para = rawPara.trim();
            if (para.isEmpty()) continue;
            if (current.length() > 0 && current.length() + para.length() + 2 > maxChunkSize) {
                chunks.add(current.toString());
                current.setLength(0);
            }
            if (para.length() > maxChunkSize) {
                for (int i = 0; i < para.length(); i += maxChunkSize) {
                    chunks.add(para.substring(i, Math.min(i + maxChunkSize, para.length())));
                }
            } else {
                if (current.length() > 0) current.append("\n\n");
                current.append(para);
            }
        }
        if (current.length() > 0) {
            chunks.add(current.toString());
        }
        return chunks;
    }

    public OpsTicket getTicketById(Long ticketId) {
        return ticketId != null ? ticketMapper.selectById(ticketId) : null;
    }

    private List<String> extractTerms(String query) {
        if (!StringUtils.hasText(query)) return Collections.emptyList();
        String cleaned = query.toLowerCase(Locale.ROOT)
                .replaceAll("[\\p{Punct}，。？！、：；（）【】]", " ");
        Set<String> terms = new LinkedHashSet<>();
        for (String part : cleaned.split("\\s+")) {
            if (part.length() >= 2) {
                terms.add(part);
                // Also extract 2-char Chinese bigrams for lightweight Chinese RAG matching
                if (part.matches(".*[\\u4e00-\\u9fa5].*") && part.length() > 2) {
                    for (int i = 0; i < part.length() - 1; i++) {
                        terms.add(part.substring(i, i + 2));
                    }
                }
            }
        }
        return new ArrayList<>(terms);
    }

    private String safeLower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
