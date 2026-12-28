package com.nexops;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexops.lock.DistributedLockService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NexOpsApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DistributedLockService distributedLockService;

    @Test
    void fullFlowLoginDashboardAndTicketTransition() throws Exception {
        // 1. Login as admin
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn();

        JsonNode root = objectMapper.readTree(loginRes.getResponse().getContentAsString());
        String token = root.path("data").path("token").asText();
        assertThat(token).isNotBlank();

        // 2. Dashboard overview
        mockMvc.perform(get("/api/dashboard/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.kpi.totalAssets").isNumber());

        // 3. Create ticket & transition OPEN -> IN_PROGRESS
        MvcResult createRes = mockMvc.perform(post("/api/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"测试工单\",\"description\":\"自动化测试创建\",\"category\":\"INCIDENT\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andReturn();

        long ticketId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/tickets/" + ticketId + "/transition")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"IN_PROGRESS\",\"comment\":\"开始排查\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));
    }

    @Test
    void rbacBlocksEmployeeFromUserManagement() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(get("/api/system/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void deptTreeDictAndProfileEndpointsWork() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(get("/api/system/depts/tree")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].deptName").isNotEmpty());

        mockMvc.perform(get("/api/system/dicts/data/asset_category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].dictValue").value("SERVER"));

        mockMvc.perform(put("/api/auth/profile")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"陈明远\",\"email\":\"admin@nexops.io\",\"phone\":\"13800138000\",\"department\":\"平台架构部\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("陈明远"));
    }

    @Test
    void v12AssetLifecycleAndTicketAssetCrossTransactionSync() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        // 1. Create an IDLE asset
        MvcResult assetRes = mockMvc.perform(post("/api/assets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assetCode\":\"LAP-TEST-901\",\"assetName\":\"测试领用笔记本\",\"category\":\"LAPTOP\",\"status\":\"IDLE\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long assetId = objectMapper.readTree(assetRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 2. Create ASSET_REQUEST ticket linked to that IDLE asset
        MvcResult ticketRes = mockMvc.perform(post("/api/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"申领测试笔记本\",\"description\":\"测试跨表自动出库\",\"category\":\"ASSET_REQUEST\",\"priority\":\"MEDIUM\",\"assetId\":" + assetId + "}"))
                .andExpect(status().isOk())
                .andReturn();
        long ticketId = objectMapper.readTree(ticketRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 3. Transition ticket OPEN -> IN_PROGRESS -> RESOLVED (should auto-checkout asset to IN_USE!)
        mockMvc.perform(post("/api/tickets/" + ticketId + "/transition")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tickets/" + ticketId + "/transition")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"RESOLVED\",\"resolution\":\"批准领用\"}"))
                .andExpect(status().isOk());

        // 4. Verify asset logs now contain TICKET_ASSIGN
        mockMvc.perform(get("/api/assets/" + assetId + "/logs")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].actionType").value("TICKET_ASSIGN"));
    }

    @Test
    void v13LogoutBlacklistOnlineSessionsAndNoticesWork() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        // Online users list works
        mockMvc.perform(get("/api/system/online")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sessions").isArray());

        // Notices endpoint works
        mockMvc.perform(get("/api/notices")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").isNumber());

        // Active logout invalidates JWT immediately
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void v14ExcelTemplateAndKnowledgeBaseWork() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        // 1. Download EasyExcel template (.xlsx)
        MvcResult tplRes = mockMvc.perform(get("/api/assets/import-template")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(tplRes.getResponse().getContentAsByteArray().length).isGreaterThan(100);

        // 2. Query KB list
        mockMvc.perform(get("/api/kb")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").isNumber());
    }

    @Test
    void v15DataScopeRequesterAcceptAndOffboardingAssetCheck() throws Exception {
        // 1. Login as alice (EMPLOYEE -> SELF data scope)
        MvcResult aliceLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.dataScope").value("SELF"))
                .andReturn();
        String aliceToken = objectMapper.readTree(aliceLogin.getResponse().getContentAsString())
                .path("data").path("token").asText();

        // Alice only sees her own assets (not all 8+ assets)
        MvcResult aliceAssets = mockMvc.perform(get("/api/assets")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andReturn();
        long aliceAssetCount = objectMapper.readTree(aliceAssets.getResponse().getContentAsString())
                .path("data").path("total").asLong();
        assertThat(aliceAssetCount).isGreaterThan(0).isLessThan(5);

        // 2. Login as admin -> trying to delete alice must be blocked because she holds IN_USE assets!
        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(delete("/api/system/users/3")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));

        // 3. Alice creates ticket -> admin resolves -> alice accepts with 5-star rating!
        MvcResult tRes = mockMvc.perform(post("/api/tickets")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"v1.5 验收闭环测试\",\"description\":\"测试申请人亲自验收评分\",\"category\":\"ACCESS\",\"priority\":\"LOW\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long tid = objectMapper.readTree(tRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/tickets/" + tid + "/transition")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/tickets/" + tid + "/transition")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"RESOLVED\",\"resolution\":\"已开通\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tickets/" + tid + "/accept")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"rating\":5,\"feedback\":\"响应很快，非常满意\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"))
                .andExpect(jsonPath("$.data.rating").value(5));
    }

    @Test
    void v16DistributedLockAndEventDrivenProbeAlertWork() throws Exception {
        // 1. Verify DistributedLockService mutual exclusion & safe token-checked unlock
        String key = "unit-test-lock";
        assertThat(distributedLockService.tryLock(key, "token-A", 10)).isTrue();
        assertThat(distributedLockService.tryLock(key, "token-B", 10)).isFalse();
        // Wrong token must NOT release token-A's lock
        distributedLockService.unlock(key, "token-B");
        assertThat(distributedLockService.tryLock(key, "token-B", 10)).isFalse();
        // Correct token releases the lock
        distributedLockService.unlock(key, "token-A");
        assertThat(distributedLockService.tryLock(key, "token-B", 10)).isTrue();
        distributedLockService.unlock(key, "token-B");

        // 2. Verify /api/probes/check-all runs concurrently under @DistributedLock and publishes ProbeDownEvent
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(post("/api/probes/check-all")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(3));
    }

    @Test
    void v20SystemMonitorMetricsEndpointWorks() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(get("/api/system/monitor/metrics")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.jvm.cpuCores").isNumber())
                .andExpect(jsonPath("$.data.threadPools.length()").value(2))
                .andExpect(jsonPath("$.data.datasource.poolName").isNotEmpty())
                .andExpect(jsonPath("$.data.infra.cacheMode").isNotEmpty());
    }

    @Test
    void v21AiCopilotStatusAndSseStreamWork() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(get("/api/ai/status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.mode").isNotEmpty())
                .andExpect(jsonPath("$.data.tools").isArray());

        MvcResult asyncRes = mockMvc.perform(post("/api/ai/chat/stream")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"生成当前系统运维巡检摘要\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        MvcResult sseRes = mockMvc.perform(asyncDispatch(asyncRes))
                .andExpect(status().isOk())
                .andReturn();
        String body = sseRes.getResponse().getContentAsString();
        assertThat(body).contains("event:meta").contains("event:chunk").contains("event:done");
    }

    @Test
    void v22KbFileImportMdTxtPdfAndRagRetrievalWork() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        // 1. Import .md file
        MockMultipartFile mdFile = new MockMultipartFile(
                "file", "k8s-oom-guide.md", "text/markdown",
                "# K8s OOMKilled Guide\n\nCheck pod memory limits and JVM -Xmx settings. SecretCode: NEXOPS-MD-7788"
                        .getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/kb/import")
                        .file(mdFile)
                        .param("category", "INCIDENT")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.title").value("k8s-oom-guide"));

        // 2. Import .txt file
        MockMultipartFile txtFile = new MockMultipartFile(
                "file", "vpn-reset.txt", "text/plain",
                "VPN password reset steps: contact ops oncall group with code NEXOPS-TXT-9900"
                        .getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/kb/import")
                        .file(txtFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 3. Import real .pdf file generated with PDFBox
        ByteArrayOutputStream pdfOut = new ByteArrayOutputStream();
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA, 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("NexOps PDF Runbook: Restart Redis Sentinel via NEXOPS-PDF-5566");
                cs.endText();
            }
            doc.save(pdfOut);
        }
        MockMultipartFile pdfFile = new MockMultipartFile(
                "file", "redis-sentinel.pdf", "application/pdf", pdfOut.toByteArray());
        mockMvc.perform(multipart("/api/kb/import")
                        .file(pdfFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.tags").value("PDF,文档导入"));

        // 4. Verify RAG retrieves the newly uploaded PDF document via SSE chat
        MvcResult ragAsync = mockMvc.perform(post("/api/ai/chat/stream")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"How to restart Redis Sentinel NEXOPS-PDF-5566\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        MvcResult ragSse = mockMvc.perform(asyncDispatch(ragAsync))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(ragSse.getResponse().getContentAsString()).contains("NEXOPS-PDF-5566");

        // 5. Verify batch import (multiple files parsed by count, max 5)
        MockMultipartFile batch1 = new MockMultipartFile(
                "files", "batch-doc-1.md", "text/markdown",
                "# Batch 1\nContent A".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile batch2 = new MockMultipartFile(
                "files", "batch-doc-2.txt", "text/plain",
                "Batch 2 Content B".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/kb/import-batch")
                        .file(batch1)
                        .file(batch2)
                        .param("category", "CHANGE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.successCount").value(2))
                .andExpect(jsonPath("$.data.failCount").value(0));
    }
}
