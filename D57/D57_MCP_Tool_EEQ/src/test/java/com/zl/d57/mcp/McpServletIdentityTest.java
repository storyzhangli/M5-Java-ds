package com.zl.d57.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d57.access.AuthPrincipal;
import com.zl.d57.access.AuthTokenHasher;
import com.zl.d57.access.PrincipalRepository;
import com.zl.d57.tool.port.DataUnavailableException;
import com.zl.d57.tool.port.EquipmentQueryPort;
import com.zl.d57.tool.port.model.EquipmentQueryArgs;
import com.zl.d57.tool.port.model.EquipmentStatusView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D57-R01｜代次归属：本代新建测试件（§5 S6 身份面族；类名令 McpXxxTest）。
 * 判据来源：裁决二（身份只走 filter→extract→restore 通道）/ R2-6 fail-closed /
 * 死路 20（身份禁从 arguments 取——本族所有臂 arguments 中零用户/角色字段仍成立）。
 * 关联实物锚：AuthContextFilter.java:56-93（门序 REQUIRED→FORMAT→STORE→INVALID→
 * DISABLED→EXPIRED，六臂全经 mock repo 可达——过期闸 L83 在 filter 自判，
 * <b>不依赖真库 SQL</b>，故 expired 臂 fixture 可证，前判「expired 臂 NOT RUN」撤销）；
 * ToolInvokeService.java:567-579（G3 设备轴：deviceModel 恒 true/SENTINEL="ALL" 恒
 * false（AccessPolicyService.java:28）/ADMIN bypass/USER scope 精确命中）。
 *
 * <p>deny 出口口径：filter 臂=HTTP200+Result 4001 信封（非 JSON-RPC，零协议面放行）；
 * G3 臂=协议内 isError=true + TOOL_DENIED_SCOPE（EMPTY 同形）。两线分开断言。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.datasource.hikari.initialization-fail-timeout=-1"})
@ActiveProfiles("tool")
@DisplayName("D57-S6 MCP 身份面族（filter 六臂 + G3 设备轴四臂）")
class McpServletIdentityTest {

    static final String TK_USER = "d57-id-user";        // USER scopes=[DEV-A100]
    static final String TK_ADMIN = "d57-id-admin";      // ADMIN
    static final String TK_OTHER = "d57-id-other";      // USER scopes=[DEV-ZZZ]
    static final String TK_DISABLED = "d57-id-disabled";
    static final String TK_EXPIRED = "d57-id-expired";
    static final String TK_STORE_ERR = "d57-id-store-err";
    static final String DEVICE = "DEV-A100";

    @Autowired
    ObjectMapper json;

    @org.springframework.boot.test.web.server.LocalServerPort
    int port;

    @TestConfiguration
    static class IdentityFixture {

        @Bean
        @Primary
        com.zl.d57.knowledge.retrieval.service.SimilarityRetrievalService stubSimilarity() {
            return org.mockito.Mockito.mock(
                    com.zl.d57.knowledge.retrieval.service.SimilarityRetrievalService.class);
        }

        @Bean
        @Primary
        com.zl.d57.knowledge.vectorindex.service.VectorReconciliationService stubRecon() {
            return org.mockito.Mockito.mock(
                    com.zl.d57.knowledge.vectorindex.service.VectorReconciliationService.class);
        }

        @Bean
        @Primary
        com.zl.d57.knowledge.vectorindex.service.DocumentVectorIndexService stubDocIndex() {
            return org.mockito.Mockito.mock(
                    com.zl.d57.knowledge.vectorindex.service.DocumentVectorIndexService.class);
        }

        @Bean
        @Primary
        EquipmentQueryPort idPort() {
            return new EquipmentQueryPort() {
                @Override
                public List<EquipmentStatusView> lookupEquipmentStatus(EquipmentQueryArgs args) {
                    return List.of(new EquipmentStatusView(DEVICE, "X-200", "CNC",
                            "E-441", "FAULT", "2026-12-01T08:00:00Z", "recurring",
                            true, List.of("vibration", "overheat")));
                }
            };
        }

        @Bean
        @Primary
        PrincipalRepository idRepo() {
            PrincipalRepository mock = org.mockito.Mockito.mock(PrincipalRepository.class);
            org.mockito.Mockito.when(mock.findByTokenHash(AuthTokenHasher.sha256Hex(TK_USER)))
                    .thenReturn(List.of(new AuthPrincipal(
                            AuthTokenHasher.sha256Hex(TK_USER), "u-id-1", "t-i", "d-1",
                            List.of(DEVICE), "USER", true, null)));
            org.mockito.Mockito.when(mock.findByTokenHash(AuthTokenHasher.sha256Hex(TK_ADMIN)))
                    .thenReturn(List.of(new AuthPrincipal(
                            AuthTokenHasher.sha256Hex(TK_ADMIN), "u-id-2", "t-i", "d-1",
                            List.of(), "ADMIN", true, null)));
            org.mockito.Mockito.when(mock.findByTokenHash(AuthTokenHasher.sha256Hex(TK_OTHER)))
                    .thenReturn(List.of(new AuthPrincipal(
                            AuthTokenHasher.sha256Hex(TK_OTHER), "u-id-3", "t-i", "d-2",
                            List.of("DEV-ZZZ"), "USER", true, null)));
            org.mockito.Mockito.when(mock.findByTokenHash(AuthTokenHasher.sha256Hex(TK_DISABLED)))
                    .thenReturn(List.of(new AuthPrincipal(
                            AuthTokenHasher.sha256Hex(TK_DISABLED), "u-id-4", "t-i", "d-1",
                            List.of(DEVICE), "USER", false, null)));
            org.mockito.Mockito.when(mock.findByTokenHash(AuthTokenHasher.sha256Hex(TK_EXPIRED)))
                    .thenReturn(List.of(new AuthPrincipal(
                            AuthTokenHasher.sha256Hex(TK_EXPIRED), "u-id-5", "t-i", "d-1",
                            List.of(DEVICE), "USER", true, LocalDateTime.now().minusHours(1))));
            org.mockito.Mockito.when(mock.findByTokenHash(AuthTokenHasher.sha256Hex(TK_STORE_ERR)))
                    .thenThrow(new org.springframework.dao
                            .DataAccessResourceFailureException("synthetic store down"));
            return mock;
        }
    }

    /** filter 拒绝臂通用断言：Result 信封含指定 reason，且零协议面（无 jsonrpc/result）。 */
    private void assertFilterDenied(String authHeader, String reason) throws Exception {
        var req = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create("http://127.0.0.1:" + port
                        + McpServerTransportConfiguration.MCP_ENDPOINT))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(java.net.http.HttpRequest.BodyPublishers
                        .ofString(McpTestHttp.initializeFrame(json, 1)));
        if (authHeader != null) {
            req.header("Authorization", authHeader);
        }
        HttpResponse<String> resp = McpTestHttp.HTTP.send(req.build(),
                java.net.http.HttpResponse.BodyHandlers.ofString());
        String body = McpTestHttp.extractJson(resp.body());
        assertEquals(200, resp.statusCode(), "filter 拒绝=200 信封混码（继承 REST 面口径）");
        assertTrue(body.contains(reason), reason + " 缺席：" + body);
        assertFalse(body.contains("\"jsonrpc\""), "拒绝臂禁出协议帧");
        assertFalse(body.contains("protocolVersion"), "拒绝臂 initialize 禁成立");
    }

    @Test
    @DisplayName("I1 无 Authorization：AUTH_REQUIRED + initialize 不成立")
    void missingHeaderRequired() throws Exception {
        assertFilterDenied(null, "AUTH_REQUIRED");
    }

    @Test
    @DisplayName("I2 非 Bearer 前缀（Basic）：AUTH_FORMAT_INVALID")
    void wrongSchemeFormat() throws Exception {
        assertFilterDenied("Basic ZHVtbXk=", "AUTH_FORMAT_INVALID");
    }

    @Test
    @DisplayName("I3 空 Bearer（'Bearer '）：AUTH_FORMAT_INVALID（长度闸实证）")
    void emptyBearerFormat() throws Exception {
        assertFilterDenied("Bearer ", "AUTH_FORMAT_INVALID");
    }

    @Test
    @DisplayName("I4 未命中 token：AUTH_INVALID（空行集）")
    void unknownToken() throws Exception {
        assertFilterDenied("Bearer d57-id-bogus-not-seeded", "AUTH_INVALID");
    }

    @Test
    @DisplayName("I5 enabled=false：AUTH_DISABLED（filter L79 实证）")
    void disabledToken() throws Exception {
        assertFilterDenied("Bearer " + TK_DISABLED, "AUTH_DISABLED");
    }

    @Test
    @DisplayName("I6 expiresAt 已过：AUTH_EXPIRED（filter L83 自判，fixture 可证——撤销 NOT RUN 前判）")
    void expiredToken() throws Exception {
        assertFilterDenied("Bearer " + TK_EXPIRED, "AUTH_EXPIRED");
    }

    @Test
    @DisplayName("I7 凭据存储异常：AUTH_STORE_UNAVAILABLE（fail-closed 不降级）")
    void storeError() throws Exception {
        assertFilterDenied("Bearer " + TK_STORE_ERR, "AUTH_STORE_UNAVAILABLE");
    }

    @Test
    @DisplayName("I8 ADMIN 跨 scope 设备臂：deviceVisible bypass → OK")
    void adminBypassOk() throws Exception {
        String session = McpTestHttp.handshake(port, json, TK_ADMIN);
        JsonNode res = McpTestHttp.callResult(port, json, session, TK_ADMIN, 11,
                EquipmentStatusMcpTool.TOOL_NAME,
                json.createObjectNode().put("deviceId", "DEV-OTHER-OUT-OF-MY-SCOPE"));
        assertFalse(res.path("isError").asBoolean(),
                "ADMIN 设备轴恒 true（L575-576）→ 委托臂通：" + res);
    }

    @Test
    @DisplayName("I9 USER 跨 scope deviceId：TOOL_DENIED_SCOPE（isError 臂非 filter 臂）")
    void userCrossScopeDenied() throws Exception {
        String session = McpTestHttp.handshake(port, json, TK_OTHER);
        JsonNode res = McpTestHttp.callResult(port, json, session, TK_OTHER, 12,
                EquipmentStatusMcpTool.TOOL_NAME,
                json.createObjectNode().put("deviceId", DEVICE));
        assertTrue(res.path("isError").asBoolean());
        JsonNode b = json.readTree(res.path("content").get(0).path("text").asText());
        assertEquals("TOOL_DENIED_SCOPE", b.path("reasonCode").asText());
        assertEquals(0, b.path("totalCount").asInt(), "越权与不存在同形（KP4 零差异泄露）");
    }

    @Test
    @DisplayName("I10 deviceId=SENTINEL('ALL')：禁绕过（USER 与 ADMIN 同拒，L572 先于 bypass）")
    void sentinelDeviceIdDenied() throws Exception {
        String session = McpTestHttp.handshake(port, json, TK_ADMIN);
        JsonNode res = McpTestHttp.callResult(port, json, session, TK_ADMIN, 13,
                EquipmentStatusMcpTool.TOOL_NAME,
                json.createObjectNode().put("deviceId", "ALL"));
        assertTrue(res.path("isError").asBoolean());
        JsonNode b = json.readTree(res.path("content").get(0).path("text").asText());
        assertEquals("TOOL_DENIED_SCOPE", b.path("reasonCode").asText(),
                "行侧公共哨兵非设备号（评审 Q3）——MCP 面同语义");
    }

    @Test
    @DisplayName("I11 deviceModel 路径恒可见：跨 scope token 走型号轴 → OK")
    void deviceModelAlwaysVisible() throws Exception {
        String session = McpTestHttp.handshake(port, json, TK_OTHER);
        JsonNode res = McpTestHttp.callResult(port, json, session, TK_OTHER, 14,
                EquipmentStatusMcpTool.TOOL_NAME,
                json.createObjectNode().put("deviceModel", "X-200"));
        assertFalse(res.path("isError").asBoolean(),
                "deviceModel 路径无设备轴可寻址（L569-570）：" + res);
    }

    @Test
    @DisplayName("I12 arguments 塞身份字段无效：伪造 userId/role 出栈帧不变（死路 20 反证）")
    void identityNotFromArguments() throws Exception {
        String session = McpTestHttp.handshake(port, json, TK_OTHER);
        var args = json.createObjectNode();
        args.put("deviceId", DEVICE);
        args.put("userId", "u-id-1");
        args.put("role", "ADMIN");
        JsonNode res = McpTestHttp.callResult(port, json, session, TK_OTHER, 15,
                EquipmentStatusMcpTool.TOOL_NAME, args);
        // 身份通道=ThreadLocal→extract→restore，arguments 字段既非白名单也非权威：
        // 结果必须仍是跨域拒（若身份从 arguments 取，此臂会假绿成 OK）。
        assertTrue(res.path("isError").asBoolean());
        JsonNode b = json.readTree(res.path("content").get(0).path("text").asText());
        assertTrue("TOOL_DENIED_SCOPE".equals(b.path("reasonCode").asText())
                        || "TOOL_ARGS_UNKNOWN_FIELD".equals(b.path("reasonCode").asText()),
                "伪造字段不得改变身份判定，实得：" + b.path("reasonCode").asText());
    }
}
