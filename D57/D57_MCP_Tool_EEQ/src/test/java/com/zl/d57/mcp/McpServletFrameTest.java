package com.zl.d57.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d57.access.AuthPrincipal;
import com.zl.d57.access.AuthTokenHasher;
import com.zl.d57.access.PrincipalRepository;
import com.zl.d57.tool.ToolCatalog;
import com.zl.d57.tool.ToolDefinitionSpec;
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
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D57-R01｜代次归属：本代新建测试件（§5 S3/S5 协议帧族；类名令 McpXxxTest）。
 * 判据来源：§6.1 tools/list 声明形态 / §6.3 tools/call 帧形 / 裁决三 /
 * D-09 甲（写面 -32602 协议层拒）/ D-05 乙（fixture 数据面，机制面全真实）。
 * 关联实物锚：LocalStatusTool.java:68（SDK 0.18 不做 inputSchema 自动校验——
 * ARGS_* 全走服务端 G1）、ToolInvokeService.java:199-215（G1 权威）。
 *
 * <p>数据面 fixture 五模式（ok/empty/upstream/unavailable/timeout）经
 * {@link #MODE} 切换；timeout 臂 sleep 3400ms > per-tool 3000ms
 * （tool-catalog per-tool timeout，D57 在册）。每例自复位 MODE（finally），
 * 防跨例泄漏。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.datasource.hikari.initialization-fail-timeout=-1"})
@ActiveProfiles("tool")
@DisplayName("D57-S3/S5 MCP servlet 面协议帧族")
class McpServletFrameTest {

    static final String TOKEN = "d57-mcp-frame-token";
    static final String DEVICE = "DEV-A100";
    static final AtomicReference<String> MODE = new AtomicReference<>("ok");

    @Autowired
    ObjectMapper json;

    @Autowired
    ToolCatalog catalog;

    @org.springframework.boot.test.web.server.LocalServerPort
    int port;

    @TestConfiguration
    static class FrameFixture {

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
        EquipmentQueryPort framePort() {
            return new EquipmentQueryPort() {
                @Override
                public List<EquipmentStatusView> lookupEquipmentStatus(EquipmentQueryArgs args) {
                    switch (MODE.get()) {
                        case "empty":
                            return List.of();
                        case "upstream":
                            throw new IllegalStateException("synthetic frame fault");
                        case "unavailable":
                            throw new DataUnavailableException("synthetic frame gap");
                        case "timeout":
                            try {
                                Thread.sleep(3400);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                            return List.of();
                        default:
                            return List.of(new EquipmentStatusView(DEVICE, "X-200", "CNC",
                                    "E-441", "FAULT", "2026-12-01T08:00:00Z", "recurring",
                                    true, List.of("vibration", "overheat")));
                    }
                }
            };
        }

        @Bean
        @Primary
        PrincipalRepository frameRepo() {
            PrincipalRepository mock = org.mockito.Mockito.mock(PrincipalRepository.class);
            String hash = AuthTokenHasher.sha256Hex(TOKEN);
            org.mockito.Mockito.when(mock.findByTokenHash(hash)).thenReturn(List.of(
                    new AuthPrincipal(hash, "u-frame-1", "t-f", "d-1",
                            List.of(DEVICE), "USER", true, null)));
            return mock;
        }
    }

    private JsonNode call(String method, JsonNode params) throws Exception {
        String session = McpTestHttp.handshake(port, json, TOKEN);
        HttpResponse<String> r = McpTestHttp.post(port,
                McpTestHttp.rpc(json, 7, method, params), session, TOKEN);
        assertEquals(200, r.statusCode(), method + " 帧应 200");
        return json.readTree(McpTestHttp.extractJson(r.body()));
    }

    private JsonNode callTool(JsonNode args) throws Exception {
        String session = McpTestHttp.handshake(port, json, TOKEN);
        return McpTestHttp.callResult(port, json, session, TOKEN, 8,
                EquipmentStatusMcpTool.TOOL_NAME, args);
    }

    @Test
    @DisplayName("F1 initialize 帧：protocolVersion/serverInfo/capabilities.tools 齐")
    void initializeFrame() throws Exception {
        HttpResponse<String> r = McpTestHttp.post(port,
                McpTestHttp.initializeFrame(json, 1), null, TOKEN);
        JsonNode res = json.readTree(McpTestHttp.extractJson(r.body())).path("result");
        assertNotNull(res.path("protocolVersion").asText(null));
        assertEquals("d57-equipment-status-server", res.path("serverInfo").path("name").asText());
        assertEquals("1.0.0", res.path("serverInfo").path("version").asText());
        assertTrue(res.path("capabilities").has("tools"),
                "工具在册臂 capabilities.tools 必须真值（autoconfig 装配实证）：" + res.path("capabilities"));
    }

    @Test
    @DisplayName("F2 tools/list 声明件：title/description 与 catalog 同源")
    void listDeclarationFromCatalog() throws Exception {
        JsonNode tools = call("tools/list", json.createObjectNode()).path("result").path("tools");
        ToolDefinitionSpec spec = catalog.get(EquipmentStatusMcpTool.TOOL_NAME);
        assertNotNull(spec);
        JsonNode t = tools.get(0);
        assertEquals(spec.description(), t.path("description").asText(),
                "description 单一权威=catalog（§6.1 禁自造）");
        assertEquals(spec.title(), t.path("title").asText());
    }

    @Test
    @DisplayName("F3 annotations 6 组件实值（readOnly=T/destructive=F/idempotent=T/openWorld=F/returnDirect=F）")
    void annotationsSixComponents() throws Exception {
        JsonNode t = call("tools/list", json.createObjectNode())
                .path("result").path("tools").get(0);
        JsonNode a = t.path("annotations");
        assertEquals("设备状态查询", a.path("title").asText());
        assertTrue(a.path("readOnlyHint").asBoolean());
        assertFalse(a.path("destructiveHint").asBoolean());
        assertTrue(a.path("idempotentHint").asBoolean());
        assertFalse(a.path("openWorldHint").asBoolean());
        assertFalse(a.path("returnDirect").asBoolean());
    }

    @Test
    @DisplayName("F4 OK 帧内容逐字（items 9 组件+observedSymptoms 与 fixture 一致）")
    void callOkVerbatim() throws Exception {
        MODE.set("ok");
        try {
            JsonNode res = callTool(json.createObjectNode().put("deviceId", DEVICE));
            assertFalse(res.path("isError").asBoolean());
            JsonNode b = json.readTree(res.path("content").get(0).path("text").asText());
            assertEquals("OK", b.path("status").asText());
            assertEquals(1, b.path("totalCount").asInt());
            JsonNode item = b.path("items").get(0);
            assertEquals(DEVICE, item.path("deviceId").asText());
            assertEquals("X-200", item.path("deviceModel").asText());
            assertEquals("E-441", item.path("faultCode").asText());
            assertEquals(List.of("vibration", "overheat"),
                    json.convertValue(item.path("observedSymptoms"), java.util.ArrayList.class));
        } finally {
            MODE.set("ok");
        }
    }

    @Test
    @DisplayName("F5 EMPTY 帧：isError=false + ok_empty（合法空集非错误）")
    void callEmptyFrame() throws Exception {
        MODE.set("empty");
        try {
            JsonNode res = callTool(json.createObjectNode().put("deviceId", DEVICE));
            assertFalse(res.path("isError").asBoolean());
            JsonNode b = json.readTree(res.path("content").get(0).path("text").asText());
            assertEquals("EMPTY", b.path("status").asText());
            assertEquals("ok_empty", b.path("message").asText());
        } finally {
            MODE.set("ok");
        }
    }

    @Test
    @DisplayName("F6 ARGS_INVALID 帧：pattern 违例 deviceId 经 G1（非 SDK 校验）")
    void callArgsInvalid() throws Exception {
        JsonNode res = callTool(json.createObjectNode().put("deviceId", "bad id!"));
        assertTrue(res.path("isError").asBoolean());
        JsonNode b = json.readTree(res.path("content").get(0).path("text").asText());
        assertEquals("TOOL_ARGS_INVALID", b.path("reasonCode").asText());
        assertEquals("args_invalid", b.path("message").asText());
    }

    @Test
    @DisplayName("F7 未知字段帧：additionalProperties=false 由 G1 强制（SDK 不校验，双证）")
    void callUnknownField() throws Exception {
        var args = json.createObjectNode();
        args.put("deviceId", DEVICE);
        args.put("evil", "x");
        JsonNode res = callTool(args);
        assertTrue(res.path("isError").asBoolean());
        JsonNode b = json.readTree(res.path("content").get(0).path("text").asText());
        assertEquals("TOOL_ARGS_UNKNOWN_FIELD", b.path("reasonCode").asText());
    }

    @Test
    @DisplayName("F8 oneOf 缺臂帧：deviceId/deviceModel 皆无 → ARGS_INVALID（G1 权威）")
    void callMissingBothAxes() throws Exception {
        JsonNode res = callTool(json.createObjectNode());
        assertTrue(res.path("isError").asBoolean());
        JsonNode b = json.readTree(res.path("content").get(0).path("text").asText());
        assertEquals("TOOL_ARGS_INVALID", b.path("reasonCode").asText(),
                "声明面 oneOf 被 SDK 剥离（E-D57-2），强制面 G1 原文校验仍在位");
    }

    @Test
    @DisplayName("F9 upstream 帧：ERROR 形 + 零异常文本外带")
    void callUpstream() throws Exception {
        MODE.set("upstream");
        try {
            JsonNode res = callTool(json.createObjectNode().put("deviceId", DEVICE));
            assertTrue(res.path("isError").asBoolean());
            String text = res.path("content").get(0).path("text").asText();
            JsonNode b = json.readTree(text);
            assertEquals("TOOL_UPSTREAM_ERROR", b.path("reasonCode").asText());
            assertFalse(text.contains("synthetic frame fault"), "fixture 异常文案禁外带");
            assertFalse(text.contains("Exception"), "异常类名禁外带");
        } finally {
            MODE.set("ok");
        }
    }

    @Test
    @DisplayName("F10 unavailable 帧：UNSUPPORTED→data_unavailable")
    void callUnavailable() throws Exception {
        MODE.set("unavailable");
        try {
            JsonNode res = callTool(json.createObjectNode().put("deviceId", DEVICE));
            assertTrue(res.path("isError").asBoolean());
            JsonNode b = json.readTree(res.path("content").get(0).path("text").asText());
            assertEquals("TOOL_DATA_UNAVAILABLE", b.path("reasonCode").asText());
            assertEquals("data_unavailable", b.path("message").asText());
        } finally {
            MODE.set("ok");
        }
    }

    @Test
    @DisplayName("F11 timeout 帧：3400ms>per-tool 3000ms → TOOL_TIMEOUT")
    void callTimeout() throws Exception {
        MODE.set("timeout");
        try {
            long t0 = System.currentTimeMillis();
            JsonNode res = callTool(json.createObjectNode().put("deviceId", DEVICE));
            long elapsed = System.currentTimeMillis() - t0;
            assertTrue(res.path("isError").asBoolean());
            JsonNode b = json.readTree(res.path("content").get(0).path("text").asText());
            assertEquals("TOOL_TIMEOUT", b.path("reasonCode").asText());
            assertTrue(elapsed >= 2900, "预算闸实触发（elapsed=" + elapsed + "ms）");
        } finally {
            MODE.set("ok");
        }
    }

    @Test
    @DisplayName("F12 写面名 tools/call：协议层 -32602（非 isError 语义，D-09 甲）")
    void writeNameProtocolReject() throws Exception {
        JsonNode root = call("tools/call", McpTestHttp.callBody(json, "create_ticket_draft",
                json.createObjectNode().put("title", "x")));
        assertTrue(root.path("error").path("code").asInt() == -32602
                        || root.path("error").path("message").asText().contains("not found"),
                "名集外工具必须 JSON-RPC error 形态：" + root);
        assertFalse(root.has("result"), "禁以 result+isError 形态放行未注册名");
    }
}
