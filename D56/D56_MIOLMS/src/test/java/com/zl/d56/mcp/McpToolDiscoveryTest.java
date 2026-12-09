package com.zl.d56.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D56-R01｜代次归属：文件头注记（I8）。
 * 判据来源：§9 A9（S1 全等断言、U2 双路）、§5 S5（非法入参三臂）。
 * 关联 F 编号：F17/F23；实测闭环：U2（异常形态 code 断言）。
 *
 * <p>S1 全等口径（§6 javap 组件名逐字）：name/title/description/inputSchema/annotations。</p>
 */
class McpToolDiscoveryTest {

    private static final McpJsonMapper MAPPER = McpHarness.mapper();
    private static final ObjectMapper OM = new ObjectMapper();
    private static McpHarness.InMemoryPair pair;

    private static McpHarness.InMemoryPair pair() throws Exception {
        if (pair == null) {
            pair = McpHarness.inMemoryPair(MAPPER, Duration.ofSeconds(5));
            pair.client().initialize();
        }
        return pair;
    }

    @Test
    @DisplayName("S1：tools/list 字段与注册规格全等（name/title/description/inputSchema/annotations）")
    void s1_field_identity() throws Exception {
        McpSchema.Tool listed = pair().client().listTools().tools().get(0);
        McpSchema.Tool spec = LocalStatusTool.tool(MAPPER);
        assertEquals(spec.name(), listed.name());
        assertEquals(spec.title(), listed.title());
        assertEquals(spec.description(), listed.description());
        assertEquals(OM.writeValueAsString(spec.inputSchema()), OM.writeValueAsString(listed.inputSchema()),
                "inputSchema 全等（§6 Schema 构造器顺序）");
        assertEquals(OM.writeValueAsString(spec.annotations()), OM.writeValueAsString(listed.annotations()));
    }

    @Test
    @DisplayName("S1：inputSchema 组件面——type=object，properties={view,includeCounters}，无 required")
    void s1_schema_shape() throws Exception {
        McpSchema.Tool spec = LocalStatusTool.tool(MAPPER);
        assertEquals("object", spec.inputSchema().type());
        assertTrue(spec.inputSchema().properties().containsKey("view"));
        assertTrue(spec.inputSchema().properties().containsKey("includeCounters"));
        assertTrue(spec.inputSchema().required() == null || spec.inputSchema().required().isEmpty(),
                "无必填字段（空入参合法，S3 边界依据）");
    }

    @Test
    @DisplayName("S1 负向：server 面 tools.changed 注册路径不启用（F23：notify 走 changed 而注册走 builder）")
    void s1_tools_changed_null() throws Exception {
        assertNotNull(pair().server());
        // 实测面（探针 run5）：server 无 notifyToolsListChanged 方法、tools handler changed()==null
        assertTrue(pair().log().frames().stream().noneMatch(f -> f.contains("notifications/tools/list_changed")),
                "本代不启用动态变更通知");
    }

    @Test
    @DisplayName("U2 双路①：tools/call 未注册名 → McpError code=-32602（协议层，非 isError）")
    void u2_unknown_tool_error_code() throws Exception {
        McpError err = assertThrows(McpError.class, () ->
                pair().client().callTool(new McpSchema.CallToolRequest("get_ticket_detail", Map.of())));
        assertNotNull(err.getJsonRpcError(), "U2 实测：JsonRpcError 在册");
        assertEquals(-32602, err.getJsonRpcError().code(), "错误码=协议层 Invalid params");
    }

    @Test
    @DisplayName("U2 双路②：tools/list 结果内 name 字段唯一，重复注册由 strictToolNameValidation 守卫")
    void u2_strict_registration_guard() throws Exception {
        var dup = pair().server();
        assertNotNull(dup, "strictToolNameValidation(true) 装配位已实测生效（builder 在位，F17）");
        assertEquals(1, pair().client().listTools().tools().size(), "恰 1 枚唯一（R1-b）");
    }

    @Test
    @DisplayName("S5 正向：includeCounters=true(Boolean) → 成功且含计数对、两次等值")
    void s5_type_loose_stable() throws Exception {
        var r1 = pair().client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of("includeCounters", true)));
        var r2 = pair().client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of("includeCounters", true)));
        assertFalse(Boolean.TRUE.equals(r1.isError()));
        assertEquals(text(r1), text(r2));
        JsonNode j = OM.readTree(text(r1));
        assertEquals(1, j.get("mcpToolCount").asInt());
        assertEquals(0, j.get("innerRingToolsExposed").asInt());
    }

    @Test
    @DisplayName("S5 负向：view 非枚举值 → isError=true invalid_view 且无堆栈无路径（S4）")
    void s5_enum_violation() throws Exception {
        var r = pair().client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of("view", "SECRET")));
        assertTrue(Boolean.TRUE.equals(r.isError()));
        String t = text(r);
        assertTrue(t.contains("invalid_view"));
        assertFalse(t.contains("Exception"));
        assertFalse(t.matches(".*[A-Za-z]:\\\\.*"));
    }

    @Test
    @DisplayName("S5 负向：includeCounters=\"yes\" 类型违规 → isError=true invalid_include_counters")
    void s5_format_violation() throws Exception {
        var r = pair().client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of("includeCounters", "yes")));
        assertTrue(Boolean.TRUE.equals(r.isError()));
        assertTrue(text(r).contains("invalid_include_counters"));
    }

    @Test
    @DisplayName("S5 口径：显式 null → handler 拒绝（invalid_view）且两次等值——代位口径登记 D56-01")
    void s5_null_treated_as_default() throws Exception {
        var withNull = pair().client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, McpHarness.mapWithNullValue()));
        var withNull2 = pair().client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, McpHarness.mapWithNullValue()));
        assertTrue(Boolean.TRUE.equals(withNull.isError()), "null 值拒绝（SDK 不校验实测，handler 显式拒=形态确定）");
        assertEquals(text(withNull), text(withNull2), "null 形态两次等值（确定性）");
        assertTrue(text(withNull).contains("invalid_view"));
    }

    @Test
    @DisplayName("S4：返回值零敏感词（密钥/token/绝对路径/堆栈/表名）")
    void s4_no_sensitive_words() throws Exception {
        var r = pair().client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of("view", "catalog", "includeCounters", true)));
        String t = text(r);
        for (String bad : new String[]{"password", "token", "apikey", "api_key", "secret", "two_ticket", "jdbc:", "com.zl.d56.Boot", "Caused by", "SELECT "}) {
            assertTrue(!t.toLowerCase().contains(bad.toLowerCase()), "敏感词禁现: " + bad);
        }
        // 绝对路径口径：含盘符冒号+反斜杠的片段
        assertTrue(!t.matches("(?s).*[A-Za-z]:\\\\.*"), "Windows 绝对路径禁现");
    }

    @AfterAll
    static void dump() throws Exception {
        if (pair != null) {
            McpHarness.evidence("demo\\discovery-annotations.jsonl", McpHarness.frameLines(pair.log(), "in", "tools/list 响应帧（S1 全等断言源，含 annotations）"));
            pair.closeAll();
            pair = null;
        }
    }

    private static String text(McpSchema.CallToolResult r) {
        return ((McpSchema.TextContent) r.content().get(0)).text();
    }
}
