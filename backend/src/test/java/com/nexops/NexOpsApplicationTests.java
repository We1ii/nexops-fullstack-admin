package com.nexops;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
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
}
