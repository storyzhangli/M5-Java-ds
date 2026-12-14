package com.zl.d61.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import com.zl.d61.tool.ToolExecutionResult;
import com.zl.d61.tool.ToolReasonCode;
import com.zl.d61.tool.ToolStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增测试类（任务书 R2-e／S14／A15；D-03 甲 层 3「工具结果面」）。
 *
 * <p><b>错误输出三源</b>（逐源取证，缺一源即报告不完整）：
 * ① 协议层（传输／握手失败）——见 {@code McpIllegalFrameInjectionTest} 层 2；
 * ② 工具结果层——{@link McpToolResultMapper} 六键帧 + {@code isError}（本类主臂）；
 * ③ 服务端自身异常形——{@link LocalStatusTool} 的 {@code {"error":"..."}}（本类）。</p>
 *
 * <p><b>卫生判据（I10）</b>：三源输出一律禁现堆栈／SQL／表名／绝对路径／凭据；
 * 本类用正则现扫（不用 {@code -match [regex]::Escape} 一类会造成假阴的写法，死路 60）。</p>
 */
@DisplayName("D61 故障面｜错误输出三源与帧卫生（R2-e，层 3）")
class McpErrorSurfaceTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final McpJsonMapper MAPPER = new JacksonMcpJsonMapper(JSON);

    /**
     * 盘符根哨兵：分片构造（源码自身不含「字母＋冒号＋反斜杠」连写，避免被绝对路径扫描自伤命中，死路清单在册）。
     * 只锁 E 盘会漏 D／C 盘外泄，故禁词面取三枚盘符根。
     */
    private static final String DRIVE_E = "E:" + '\\';

    /** 禁词面（错误输出里出现即为泄漏面）。 */
    private static final List<String> FORBIDDEN_LITERALS =
            List.of("Bearer", "password", "jdbc:", "two_auth_principal", "d61_auth_principal",
                    "SELECT ", "at com.zl", "Caused by", DRIVE_E, "D:" + '\\', "C:" + '\\', "/api/v1/mcp");

    /** 堆栈行特征（在册 H8 判据的现扫形式）。 */
    private static final Pattern STACK_LINE = Pattern.compile("at\\s+[\\w.$]+\\([\\w.]+\\.java:\\d+\\)");

    /** 六键顺序（在册契约，顺序亦是契约的一部分）。 */
    private static final List<String> CONTENT_KEYS =
            List.of("toolName", "status", "reasonCode", "message", "items", "totalCount");

    /** stableMessage 七词封闭集（在册）。 */
    private static final List<String> STABLE_MESSAGES =
            List.of("ok", "ok_empty", "args_invalid", "denied", "data_unavailable", "timeout",
                    "upstream_error");

    private static ToolExecutionResult result(ToolStatus status, ToolReasonCode code, List<?> items) {
        return new ToolExecutionResult("get_device_status", status, code, items, items.size(),
                12L, 3000, null, null);
    }

    private static JsonNode body(McpSchema.CallToolResult callResult) throws Exception {
        McpSchema.Content first = callResult.content().get(0);
        assertTrue(first instanceof McpSchema.TextContent, "content 首元素非 TextContent");
        return JSON.readTree(((McpSchema.TextContent) first).text());
    }

    // ---------- 源②：工具结果层六键形制 ----------

    @Test
    @DisplayName("OK 态：六键齐备且顺序恒定、isError=false、items 透传")
    void okShapeHasSixKeysInOrder(TestInfo info) throws Exception {
        McpSchema.CallToolResult callResult = McpToolResultMapper.toCallToolResult(
                result(ToolStatus.OK, ToolReasonCode.TOOL_OK, List.of(Map.of("deviceId", "eq-001"))));
        assertFalse(Boolean.TRUE.equals(callResult.isError()), "OK 态 isError 应为 false");
        JsonNode node = body(callResult);
        List<String> keys = new ArrayList<>();
        node.fieldNames().forEachRemaining(keys::add);
        assertEquals(CONTENT_KEYS, keys, "六键顺序或键名已变：" + keys);
        assertEquals("OK", node.path("status").asText());
        assertEquals("get_device_status", node.path("toolName").asText());
        assertEquals("TOOL_OK", node.path("reasonCode").asText());
        assertEquals(1, node.path("totalCount").asInt());
        assertEquals("eq-001", node.path("items").get(0).path("deviceId").asText());
        FaultLedger.record(info, "工具结果层", "OK 六键", "status=OK／items 1 条",
                "六键齐备且顺序恒定 + isError=false", "keys=" + keys, "无", "PASS");
    }

    @Test
    @DisplayName("七态全扫：isError 真值表恒定（success 仅 OK／EMPTY），状态集仍为 7")
    void allSevenStatesMapIsErrorConsistently(TestInfo info) throws Exception {
        Map<ToolStatus, ToolReasonCode> pairing = new LinkedHashMap<>();
        pairing.put(ToolStatus.OK, ToolReasonCode.TOOL_OK);
        pairing.put(ToolStatus.EMPTY, ToolReasonCode.TOOL_EMPTY);
        pairing.put(ToolStatus.ARGS_INVALID, ToolReasonCode.TOOL_ARGS_INVALID);
        pairing.put(ToolStatus.DENIED, ToolReasonCode.TOOL_DENIED_SCOPE);
        pairing.put(ToolStatus.UNSUPPORTED, ToolReasonCode.TOOL_UNKNOWN);
        pairing.put(ToolStatus.TIMEOUT, ToolReasonCode.TOOL_TIMEOUT);
        pairing.put(ToolStatus.ERROR, ToolReasonCode.TOOL_UPSTREAM_ERROR);
        assertEquals(7, ToolStatus.values().length,
                "ToolStatus 封闭集已变（第 8 态出现须先扩判据）：" + List.of(ToolStatus.values()));
        assertEquals(12, ToolReasonCode.values().length, "ToolReasonCode 已变："
                + List.of(ToolReasonCode.values()));
        StringBuilder table = new StringBuilder();
        for (Map.Entry<ToolStatus, ToolReasonCode> entry : pairing.entrySet()) {
            McpSchema.CallToolResult callResult =
                    McpToolResultMapper.toCallToolResult(result(entry.getKey(), entry.getValue(), List.of()));
            boolean expectedError = entry.getKey() != ToolStatus.OK && entry.getKey() != ToolStatus.EMPTY;
            assertEquals(expectedError, Boolean.TRUE.equals(callResult.isError()),
                    "isError 真值表被改动：" + entry.getKey());
            assertEquals(entry.getKey().name(), body(callResult).path("status").asText());
            assertEquals(entry.getValue().name(), body(callResult).path("reasonCode").asText());
            table.append(entry.getKey()).append('=').append(callResult.isError()).append(' ');
        }
        FaultLedger.record(info, "工具结果层", "七态真值表", "遍历 ToolStatus 全值",
                "success 仅 OK／EMPTY", table.toString().trim(), "无", "PASS");
    }

    @Test
    @DisplayName("stableMessage 封闭：七态各出一词，全部落在在册七词内（措辞漂移即契约漂移）")
    void stableMessageVocabularyIsClosed(TestInfo info) {
        List<ToolStatus> statuses = List.of(ToolStatus.OK, ToolStatus.EMPTY, ToolStatus.ARGS_INVALID,
                ToolStatus.DENIED, ToolStatus.UNSUPPORTED, ToolStatus.TIMEOUT, ToolStatus.ERROR);
        List<ToolReasonCode> codes = List.of(ToolReasonCode.TOOL_OK, ToolReasonCode.TOOL_EMPTY,
                ToolReasonCode.TOOL_ARGS_INVALID, ToolReasonCode.TOOL_DENIED_SCOPE,
                ToolReasonCode.TOOL_UNKNOWN, ToolReasonCode.TOOL_TIMEOUT, ToolReasonCode.TOOL_UPSTREAM_ERROR);
        List<String> observed = new ArrayList<>();
        for (int i = 0; i < statuses.size(); i++) {
            observed.add(McpToolResultMapper.stableMessage(
                    result(statuses.get(i), codes.get(i), List.of())));
        }
        for (String word : observed) {
            assertTrue(STABLE_MESSAGES.contains(word), "出现册外措辞：" + word + " 全量=" + observed);
        }
        assertEquals(List.of("ok", "ok_empty", "args_invalid", "denied"), observed.subList(0, 4));
        assertEquals("timeout", observed.get(5), "UNSUPPORTED 与 TIMEOUT 措辞不得互换");
        assertEquals("upstream_error", observed.get(6));
        FaultLedger.record(info, "工具结果层", "stableMessage 词表", "七态各取一词",
                "全落在七词封闭集内", String.join(",", observed), "无", "PASS");
    }

    @Test
    @DisplayName("null 入参：走在册稳定形（不抛 NPE、toolName 落 unknown、isError=true）")
    void nullResultYieldsStableAbsentShape(TestInfo info) throws Exception {
        assertEquals("mcp_mapping_result_absent", McpToolResultMapper.stableMessage(null));
        McpSchema.CallToolResult callResult = McpToolResultMapper.toCallToolResult(null);
        assertTrue(Boolean.TRUE.equals(callResult.isError()), "null 结果必须 isError=true");
        JsonNode node = body(callResult);
        List<String> keys = new ArrayList<>();
        node.fieldNames().forEachRemaining(keys::add);
        assertEquals(CONTENT_KEYS, keys, "null 态六键形制已变：" + keys);
        assertEquals(McpToolResultMapper.UNKNOWN_TOOL, node.path("toolName").asText());
        assertEquals("mcp_mapping_result_absent", node.path("message").asText());
        assertEquals("ERROR", node.path("status").asText());
        FaultLedger.record(info, "工具结果层", "null 结果", "入参为 null",
                "toolName=unknown + ERROR 态 + 稳定 message", node.path("message").asText(), "无", "PASS");
    }

    @Test
    @DisplayName("序列化失败面：不可序列化 items 降级为 mapping_failed，不外带异常文本")
    void unmappableItemsFallBackToMappingFailed(TestInfo info) throws Exception {
        Object poison = new Object() {
            @Override
            public String toString() {
                return "secret-ish-poison";
            }
        };
        McpSchema.CallToolResult callResult = McpToolResultMapper.toCallToolResult(
                result(ToolStatus.OK, ToolReasonCode.TOOL_OK, List.of(poison)));
        JsonNode node = body(callResult);
        assertEquals("mapping_failed", node.path("message").asText(), "实得=" + node);
        assertEquals("TOOL_UPSTREAM_ERROR", node.path("reasonCode").asText());
        assertEquals(0, node.path("totalCount").asInt());
        assertFalse(node.toString().contains("secret-ish-poison"), "降级帧回显了入参原文");
        assertFalse(STACK_LINE.matcher(node.toString()).find(), "降级帧出现堆栈行");
        FaultLedger.record(info, "工具结果层", "序列化失败", "items 含无属性对象",
                "降级 mapping_failed 且零回显", "message=mapping_failed", "无", "PASS");
    }

    @Test
    @DisplayName("EMPTY 态：items 序列化为 [] 而非 null（模型面须可迭代）")
    void emptyStateSerializesEmptyArray(TestInfo info) throws Exception {
        McpSchema.CallToolResult callResult = McpToolResultMapper.toCallToolResult(
                result(ToolStatus.EMPTY, ToolReasonCode.TOOL_EMPTY, List.of()));
        JsonNode node = body(callResult);
        assertTrue(node.path("items").isArray(), "items 非数组：" + node);
        assertEquals(0, node.path("items").size());
        assertEquals(0, node.path("totalCount").asInt());
        assertFalse(Boolean.TRUE.equals(callResult.isError()), "EMPTY 应视为成功态");
        FaultLedger.record(info, "工具结果层", "EMPTY 态", "items=空列表",
                "items=[] 且 isError=false", "items=[] totalCount=0", "无", "PASS");
    }

    @Test
    @DisplayName("字段白名单：对外帧只含六键，审计/预算/耗时组件不得外泄")
    void frameCarriesOnlySixKeys() throws Exception {
        JsonNode node = body(McpToolResultMapper.toCallToolResult(
                new ToolExecutionResult("get_device_status", ToolStatus.OK, ToolReasonCode.TOOL_OK,
                        List.of(Map.of("deviceId", "eq-002")), 1, 42L, 3000, null, null)));
        List<String> keys = new ArrayList<>();
        node.fieldNames().forEachRemaining(keys::add);
        assertEquals(CONTENT_KEYS, keys, "对外帧键集已变：" + keys);
        assertFalse(node.has("auditEntry"), "帧面泄漏审计对象");
        assertFalse(node.has("budget"), "帧面泄漏预算决策");
        assertFalse(node.has("elapsedMillis"), "帧面泄漏内部耗时");
        assertFalse(node.has("timeoutMillis"), "帧面泄漏内部预算值");
        assertEquals("eq-002", node.path("items").get(0).path("deviceId").asText(),
                "items 透传被破坏");
    }

    @Test
    @DisplayName("UNKNOWN_TOOL 常量在册（对外帧工具名回落值）")
    void unknownToolConstantIsStable() {
        assertEquals("unknown", McpToolResultMapper.UNKNOWN_TOOL);
    }

    // ---------- 源③：服务端自身异常形 ----------

    @Test
    @DisplayName("LocalStatusTool 参数校验：三类非法入参各得稳定 error 码 + isError=true")
    void localStatusToolErrorCodesAreStable(TestInfo info) throws Exception {
        Map<String, Object> unknownKey = Map.of("unexpected", "x");
        Map<String, Object> badView = Map.of("view", "nope");
        Map<String, Object> badCounter = Map.of("includeCounters", "yes");
        assertEquals("unknown_argument", errorOf(unknownKey), "多余键错误码已变");
        assertEquals("invalid_view", errorOf(badView), "枚举越界错误码已变");
        assertEquals("invalid_include_counters", errorOf(badCounter), "布尔位错误码已变");
        FaultLedger.record(info, "服务端自身", "参数校验错误码", "三类非法入参各一帧",
                "三码分立且为稳定串",
                "unknown_argument,invalid_view,invalid_include_counters", "无", "PASS");
    }

    private static String errorOf(Map<String, Object> arguments) throws Exception {
        McpSchema.CallToolResult callResult = LocalStatusTool.handle(MAPPER, arguments);
        assertTrue(Boolean.TRUE.equals(callResult.isError()), "非法入参应 isError=true：" + arguments);
        return body(callResult).path("error").asText();
    }

    @Test
    @DisplayName("LocalStatusTool 正向面：view=summary/catalog 两值合法且零 error 键")
    void localStatusToolHappyPathIsStable(TestInfo info) throws Exception {
        JsonNode summary = body(LocalStatusTool.handle(MAPPER, Map.of("view", "summary",
                "includeCounters", true)));
        assertFalse(summary.has("error"), "summary 臂出错：" + summary);
        assertEquals("R01", summary.path("generation").asText());
        assertEquals(LocalStatusTool.SERVER_NAME, summary.path("serverName").asText());
        assertEquals(1, summary.path("mcpToolCount").asInt());
        assertEquals(0, summary.path("innerRingToolsExposed").asInt());
        JsonNode catalog = body(LocalStatusTool.handle(MAPPER, Map.of("view", "catalog")));
        assertFalse(catalog.has("error"), "catalog 臂出错：" + catalog);
        assertFalse(catalog.has("mcpToolCount"), "未带 includeCounters 不应出现计数");
        FaultLedger.record(info, "服务端自身", "正向快照面", "view=summary(+counters)／catalog",
                "白名单字段齐、无 error 键", "summary 含 mcpToolCount / catalog 含 catalogToolCount",
                "无", "PASS");
    }

    @Test
    @DisplayName("LocalStatusTool 声明面：恰 1 枚工具、注解按在册值（只读/非破坏/闭世界）")
    void localStatusToolDeclarationIsStable(TestInfo info) {
        McpSchema.Tool tool = LocalStatusTool.tool(MAPPER);
        assertEquals(LocalStatusTool.TOOL_NAME, tool.name());
        McpSchema.ToolAnnotations annotations = tool.annotations();
        assertNotNull(annotations);
        assertEquals(Boolean.TRUE, annotations.readOnlyHint(), "只读提示被改动");
        assertEquals(Boolean.FALSE, annotations.destructiveHint(), "破坏性提示被改动");
        assertEquals(Boolean.TRUE, annotations.idempotentHint(), "幂等提示被改动");
        assertEquals(Boolean.FALSE, annotations.openWorldHint(), "开放世界提示被改动");
        FaultLedger.record(info, "服务端自身", "工具声明", "tool() 返回面",
                "readOnly=true／destructive=false／idempotent=true／openWorld=false",
                "name=" + tool.name(), "无", "PASS");
    }

    // ---------- 三源卫生现扫 ----------

    @Test
    @DisplayName("卫生：工具结果层与服务端面全量输出零禁词、零堆栈行")
    void surfacesCarryNoForbiddenLiterals(TestInfo info) throws Exception {
        StringBuilder corpus = new StringBuilder();
        for (ToolStatus status : ToolStatus.values()) {
            corpus.append(body(McpToolResultMapper.toCallToolResult(
                    result(status, ToolReasonCode.TOOL_UPSTREAM_ERROR,
                            List.of(Map.of("deviceId", "eq-001"))))).toString());
        }
        corpus.append(body(McpToolResultMapper.toCallToolResult(null)).toString());
        corpus.append(LocalStatusTool.handle(MAPPER, Map.of("view", "nope")));
        corpus.append(LocalStatusTool.handle(MAPPER, Map.of("view", "catalog", "includeCounters", true)));
        String text = corpus.toString();
        List<String> hits = FORBIDDEN_LITERALS.stream().filter(text::contains).toList();
        assertTrue(hits.isEmpty(), "错误输出面命中禁词：" + hits);
        assertFalse(STACK_LINE.matcher(text).find(), "错误输出面出现 Java 堆栈行");
        FaultLedger.record(info, "三源汇总", "禁词现扫",
                "工具结果层 8 帧 + 服务端 2 帧拼合现扫",
                "禁词表 " + FORBIDDEN_LITERALS.size() + " 项零命中、零堆栈行",
                "命中 0", "无", "PASS");
    }

    @Test
    @DisplayName("卫生：单帧长度有界（200 条 items 仍远小于堆栈级输出）")
    void framesAreBoundedInLength() throws Exception {
        List<String> longItems = java.util.stream.IntStream.range(0, 200)
                .mapToObj(i -> "item-" + i).toList();
        JsonNode node = body(McpToolResultMapper.toCallToolResult(
                result(ToolStatus.OK, ToolReasonCode.TOOL_OK, longItems)));
        assertEquals(200, node.path("items").size());
        assertEquals(200, node.path("totalCount").asInt());
        assertTrue(node.toString().length() < 20_000, "单帧长度失控：" + node.toString().length());
    }
}
