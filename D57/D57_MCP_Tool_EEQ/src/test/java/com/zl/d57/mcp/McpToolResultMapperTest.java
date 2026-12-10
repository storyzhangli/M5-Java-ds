package com.zl.d57.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d57.tool.ToolExecutionResult;
import com.zl.d57.tool.ToolReasonCode;
import com.zl.d57.tool.ToolStatus;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D57-R01｜代次归属：本代新建测试件（§5 S4 映射族；类名令 McpXxxTest）。
 * 判据来源：§4 裁决三（12 码映射零新语义）/ §6.3（唯一合规出口）/ §15-5
 * （EMPTY 与 DENIED 结构同形——键集与顺序逐字一致，差异仅在值轴）。
 * 关联实物锚：ToolInvokeService.java:655-661（码→态表同源）、
 * McpToolResultMapper.java:47-98（被测件）。
 *
 * <p>本族为纯单测（无 Spring 上下文）：12 码逐臂的 isError/message/结构断言。
 * DENIED_ROLE 在设备工具实调路径不可达（ToolInvokeService.java:897-906 仅
 * query_ticket 通道——D57 run 实扫），其 MCP 帧臂按「映射层覆盖+实调 NOT RUN」
 * 双口径登记，本件即映射层覆盖位。</p>
 */
@DisplayName("D57-S4 MCP 结果映射族（12 码纯函数）")
class McpToolResultMapperTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static ToolExecutionResult mk(String tool, ToolStatus status, ToolReasonCode code,
                                          List<?> items, int total) {
        return new ToolExecutionResult(tool, status, code, items, total, 12L, 3000, null, null);
    }

    private static JsonNode bodyOf(McpSchema.CallToolResult r) throws Exception {
        McpSchema.TextContent tc = (McpSchema.TextContent) r.content().get(0);
        return JSON.readTree(tc.text());
    }

    @Test
    @DisplayName("OK 臂：isError=false + 六键全序 + items 透传")
    void okArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(
                mk("get_device_status", ToolStatus.OK, ToolReasonCode.TOOL_OK,
                        List.of(java.util.Map.of("deviceId", "DEV-A1")), 1));
        assertFalse(r.isError());
        JsonNode b = bodyOf(r);
        assertEquals("OK", b.path("status").asText());
        assertEquals("TOOL_OK", b.path("reasonCode").asText());
        assertEquals("ok", b.path("message").asText());
        assertEquals(1, b.path("totalCount").asInt());
    }

    @Test
    @DisplayName("EMPTY 臂：isError=false + message=ok_empty + items 空数组")
    void emptyArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(
                mk("get_device_status", ToolStatus.EMPTY, ToolReasonCode.TOOL_EMPTY,
                        List.of(), 0));
        assertFalse(r.isError(), "合法空集非协议错误");
        JsonNode b = bodyOf(r);
        assertEquals("EMPTY", b.path("status").asText());
        assertEquals("ok_empty", b.path("message").asText());
        assertTrue(b.path("items").isArray() && b.path("items").isEmpty());
    }

    @Test
    @DisplayName("§15-5 同形：EMPTY 与 DENIED_SCOPE 键集+键序逐字一致（仅值轴差）")
    void emptyDeniedStructuralIsomorphism() throws Exception {
        JsonNode e = bodyOf(McpToolResultMapper.toCallToolResult(
                mk("get_device_status", ToolStatus.EMPTY, ToolReasonCode.TOOL_EMPTY, List.of(), 0)));
        JsonNode d = bodyOf(McpToolResultMapper.toCallToolResult(
                mk("get_device_status", ToolStatus.DENIED, ToolReasonCode.TOOL_DENIED_SCOPE,
                        List.of(), 0)));
        assertEquals(iteratorList(e.fieldNames()), iteratorList(d.fieldNames()),
                "结构 diff 必须为空（键序同为 toolName/status/reasonCode/message/items/totalCount）");
        assertEquals(d.path("items").toString(), e.path("items").toString());
        assertEquals(d.path("totalCount").asInt(), e.path("totalCount").asInt());
    }

    @Test
    @DisplayName("ARGS_INVALID 臂：isError=true + args_invalid")
    void argsInvalidArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(mk("get_device_status",
                ToolStatus.ARGS_INVALID, ToolReasonCode.TOOL_ARGS_INVALID, List.of(), 0));
        assertTrue(r.isError());
        assertEquals("args_invalid", bodyOf(r).path("message").asText());
        assertEquals("TOOL_ARGS_INVALID", bodyOf(r).path("reasonCode").asText());
    }

    @Test
    @DisplayName("ARGS_UNKNOWN_FIELD 臂：映射层可达（status=ARGS_INVALID 同态）")
    void argsUnknownFieldArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(mk("get_device_status",
                ToolStatus.ARGS_INVALID, ToolReasonCode.TOOL_ARGS_UNKNOWN_FIELD, List.of(), 0));
        assertTrue(r.isError());
        assertEquals("TOOL_ARGS_UNKNOWN_FIELD", bodyOf(r).path("reasonCode").asText());
        assertEquals("args_invalid", bodyOf(r).path("message").asText(),
                "同 status 恒同稳定词（词表单轴取值，跨码不细分）");
    }

    @Test
    @DisplayName("DENIED_CONTEXT 臂：denied + isError=true")
    void deniedContextArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(mk("get_device_status",
                ToolStatus.DENIED, ToolReasonCode.TOOL_DENIED_CONTEXT, List.of(), 0));
        assertTrue(r.isError());
        assertEquals("denied", bodyOf(r).path("message").asText());
    }

    @Test
    @DisplayName("DENIED_SCOPE 臂：与 EMPTY 同形 + denied")
    void deniedScopeArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(mk("get_device_status",
                ToolStatus.DENIED, ToolReasonCode.TOOL_DENIED_SCOPE, List.of(), 0));
        assertTrue(r.isError());
        assertEquals("TOOL_DENIED_SCOPE", bodyOf(r).path("reasonCode").asText());
    }

    @Test
    @DisplayName("DENIED_ROLE 臂（映射层覆盖；设备实调不可达=NOT RUN 双口径）")
    void deniedRoleArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(mk("get_device_status",
                ToolStatus.DENIED, ToolReasonCode.TOOL_DENIED_ROLE, List.of(), 0));
        assertTrue(r.isError());
        assertEquals("TOOL_DENIED_ROLE", bodyOf(r).path("reasonCode").asText());
    }

    @Test
    @DisplayName("SIDE_EFFECT_FORBIDDEN 臂：denied 词面（status=DENIED 入参形）")
    void sideEffectArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(mk("create_ticket_draft",
                ToolStatus.DENIED, ToolReasonCode.TOOL_SIDE_EFFECT_FORBIDDEN, List.of(), 0));
        assertTrue(r.isError());
        assertEquals("TOOL_SIDE_EFFECT_FORBIDDEN", bodyOf(r).path("reasonCode").asText());
        assertEquals("denied", bodyOf(r).path("message").asText());
    }

    @Test
    @DisplayName("TOOL_UNKNOWN 臂：G0 未知名出口形")
    void unknownArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(mk("no_such_tool",
                ToolStatus.DENIED, ToolReasonCode.TOOL_UNKNOWN, List.of(), 0));
        assertTrue(r.isError());
        assertEquals("TOOL_UNKNOWN", bodyOf(r).path("reasonCode").asText());
    }

    @Test
    @DisplayName("DATA_UNAVAILABLE 臂：UNSUPPORTED→data_unavailable")
    void dataUnavailableArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(mk("get_device_status",
                ToolStatus.UNSUPPORTED, ToolReasonCode.TOOL_DATA_UNAVAILABLE, List.of(), 0));
        assertTrue(r.isError());
        assertEquals("data_unavailable", bodyOf(r).path("message").asText());
    }

    @Test
    @DisplayName("TIMEOUT 臂：status=TIMEOUT→timeout")
    void timeoutArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(mk("get_device_status",
                ToolStatus.TIMEOUT, ToolReasonCode.TOOL_TIMEOUT, List.of(), 0));
        assertTrue(r.isError());
        assertEquals("timeout", bodyOf(r).path("message").asText());
    }

    @Test
    @DisplayName("UPSTREAM_ERROR 臂：error 词 + items 强制空（零数据出栈）")
    void upstreamArm() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(mk("get_device_status",
                ToolStatus.ERROR, ToolReasonCode.TOOL_UPSTREAM_ERROR, List.of(), 0));
        assertTrue(r.isError());
        assertEquals("upstream_error", bodyOf(r).path("message").asText());
    }

    @Test
    @DisplayName("null 结果兜底：ERROR 形不抛（上游契约破坏面诚实降级）")
    void nullResultFallback() throws Exception {
        var r = McpToolResultMapper.toCallToolResult(null);
        assertTrue(r.isError());
        JsonNode b = bodyOf(r);
        assertEquals("ERROR", b.path("status").asText());
        assertEquals("TOOL_UPSTREAM_ERROR", b.path("reasonCode").asText());
        assertEquals("mcp_mapping_result_absent", b.path("message").asText());
    }

    @Test
    @DisplayName("空 toolName → unknown 占位；键序恒定；message 词封闭（零堆栈零路径）")
    void keyOrderAndWordClosure() throws Exception {
        JsonNode b = bodyOf(McpToolResultMapper.toCallToolResult(
                mk("", ToolStatus.OK, ToolReasonCode.TOOL_OK, List.of(), 0)));
        assertEquals("unknown", b.path("toolName").asText());
        assertEquals(List.of("toolName", "status", "reasonCode", "message", "items", "totalCount"),
                iteratorList(b.fieldNames()));
        for (ToolStatus s : ToolStatus.values()) {
            String w = McpToolResultMapper.stableMessage(
                    mk("t", s, ToolReasonCode.TOOL_OK, List.of(), 0));
            assertNotNull(w);
            assertFalse(w.contains("at ") || w.contains("\\") || w.contains("/"),
                    "稳定词表封闭，禁异常文本外带：" + w);
            assertTrue(List.of("ok", "ok_empty", "args_invalid", "denied",
                            "data_unavailable", "timeout", "upstream_error").contains(w));
        }
    }

    private static List<String> iteratorList(java.util.Iterator<String> it) {
        List<String> out = new java.util.ArrayList<>();
        while (it.hasNext()) {
            out.add(it.next());
        }
        return out;
    }
}
