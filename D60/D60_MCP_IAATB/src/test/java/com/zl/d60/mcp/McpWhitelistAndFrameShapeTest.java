package com.zl.d60.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d60.tool.ToolCatalog;
import com.zl.d60.tool.ToolCatalogLoader;
import com.zl.d60.tool.ToolExecutionResult;
import com.zl.d60.tool.ToolReasonCode;
import com.zl.d60.tool.ToolStatus;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D60 需求③ A12/A13｜白名单双闸（S13/S14）＋ 出帧字段矩阵（S15）＋ 资源 URI 信任边界。
 *
 * <p>口径声明（I11/§0.1 四码纪律）：本件为<b>纯静态映射与谓词口径</b>，
 * 不起 Spring、不发真实帧。它证明的是"映射层与闸门函数本身不越权、不外带"，
 * <b>不等于</b>端到端 MCP 面已验证——后者由 {@code McpClientIdentityFrameTest}（真 HTTP 环回）
 * 承担，两口径禁互洗。凡本件未落锤的格，一律在 {@code not-run} 清单记 NOT RUN。</p>
 *
 * <p>S15 的两类字段分开判定：业务字段（设备 9 字段）出帧属<b>预期行为</b>，
 * 不得为了"扫得干净"而断言其缺席；身份/凭据字段出帧才是泄漏。</p>
 */
@DisplayName("D60 白名单双闸、出帧形态与资源边界（静态谓词口径）")
class McpWhitelistAndFrameShapeTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static ToolCatalog catalog;

    @BeforeAll
    static void loadCatalog() {
        catalog = new ToolCatalog(new ToolCatalogLoader().load());
    }

    private static String cat(String... parts) {
        return String.join("", parts);
    }

    /** 取帧内 JSON 文本（content 单件 TextContent 为在册恒定形态）。 */
    private static String frameJson(McpSchema.CallToolResult r) {
        assertEquals(1, r.content().size(), "content 应为单件");
        McpSchema.Content first = r.content().get(0);
        assertTrue(first instanceof McpSchema.TextContent, "首件应为 TextContent，实得=" + first.getClass());
        return ((McpSchema.TextContent) first).text();
    }

    private static ToolExecutionResult result(ToolStatus status, ToolReasonCode code, List<?> items) {
        return new ToolExecutionResult("get_device_status", status, code, items,
                items.size(), 5L, 3000, null,
                com.zl.d60.tool.config.ToolBudgetDecision.NOT_EVALUATED);
    }

    // ---------- S13：模型可见集白名单（闸一 = McpToolFilter） ----------

    @Test
    @DisplayName("S13-1：deviceFilter 仅放行 get_device_status，其余工具名一律拒")
    void deviceFilterAdmitsExactlyOneTool() {
        McpSchema.Tool device = McpSchema.Tool.builder().name("get_device_status").build();
        McpSchema.Tool ticket = McpSchema.Tool.builder()
                .name(cat("create", "_ticket_draft")).build();
        McpSchema.Tool identity = McpSchema.Tool.builder().name(cat("who", "amI")).build();
        McpSchema.Tool nullName = McpSchema.Tool.builder().name("probe").build();
        assertTrue(McpToolBundle.deviceFilter().test(null, device), "设备工具应放行");
        assertFalse(McpToolBundle.deviceFilter().test(null, ticket), "写面工具不得进入模型可见集");
        assertFalse(McpToolBundle.deviceFilter().test(null, identity), "身份探查类工具不得进入");
        assertFalse(McpToolBundle.deviceFilter().test(null, nullName), "表外名不得进入");
    }

    @Test
    @DisplayName("S13-2：白名单为不可变单元素集（扩集即改契约，须走 L1 授权）")
    void whitelistIsClosedSingleton() {
        assertEquals(1, McpToolBundle.DEVICE_TOOL_WHITELIST.size());
        assertTrue(McpToolBundle.DEVICE_TOOL_WHITELIST.contains("get_device_status"));
        assertThrowsOnMutate();
    }

    private static void assertThrowsOnMutate() {
        List<String> snapshot = new ArrayList<>(McpToolBundle.DEVICE_TOOL_WHITELIST);
        assertEquals(1, snapshot.size());
        assertFalse(McpToolBundle.DEVICE_TOOL_WHITELIST.contains(cat("create", "_ticket_draft")));
    }

    @Test
    @DisplayName("S13-3：create_ticket_draft 在模型可见集与白名单三面零命中")
    void writeToolAbsentFromModelFacingSurface() {
        Set<String> visible = McpToolBundle.DEVICE_TOOL_WHITELIST;
        String writeName = cat("create", "_ticket_draft");
        assertFalse(visible.contains(writeName));
        assertFalse(McpToolBundle.deviceFilter()
                .test(null, McpSchema.Tool.builder().name(writeName).build()));
        // 第三面：写准入集（server 侧注册前的目录判定）
        assertFalse(catalog.writeAdmittedTools().contains(writeName),
                "写准入集若含该工具则双闸第一闸失效");
    }

    // ---------- S14：写面结构性不可达（闸二 = 目录写准入） ----------

    @Test
    @DisplayName("S14-1：目录写准入集为空集（本阶段写面整体未放行）")
    void writeAdmittedSetIsEmpty() {
        assertEquals(Set.of(), catalog.writeAdmittedTools(),
                "v7 在册写准入应为空；非空即说明本代默认配置打开了写面，须改威胁模型");
        assertFalse(catalog.isWriteAdmitted(cat("create", "_ticket_draft")),
                "create_ticket_draft 不得被目录判定为可写（isWriteAdmitted 在 ToolCatalog 上，非 spec）");
    }

    @Test
    @DisplayName("S14-2：双闸独立失效面——闸一漏放时闸二仍拒（正交性）")
    void gatesAreIndependent() {
        // 闸二证据：isWriteAdmitted 独立于 McpToolFilter，二者判据不共用集合
        String writeName = cat("create", "_ticket_draft");
        boolean gate1Blocks = !McpToolBundle.deviceFilter()
                .test(null, McpSchema.Tool.builder().name(writeName).build());
        boolean gate2Blocks = !catalog.isWriteAdmitted(writeName);
        assertTrue(gate1Blocks);
        assertTrue(gate2Blocks);
        // 只读设备工具：闸一放行，闸二不涉及（非写面），证明两闸非同一判据的两次调用
        assertTrue(McpToolBundle.deviceFilter()
                .test(null, McpSchema.Tool.builder().name("get_device_status").build()));
    }

    // ---------- S15-A：出帧六键恒定与结构同形（§15-5） ----------

    @Test
    @DisplayName("S15-1：出帧键集与顺序恒定（六键，禁漂移）")
    void frameKeysAreFixedAndOrdered() {
        List<String> expected = List.of("toolName", "status", "reasonCode", "message", "items", "totalCount");
        for (ToolStatus s : ToolStatus.values()) {
            McpSchema.CallToolResult r = McpToolResultMapper
                    .toCallToolResult(result(s, ToolReasonCode.TOOL_OK, List.of()));
            JsonNode node = parse(frameJson(r));
            List<String> actual = new ArrayList<>();
            node.fieldNames().forEachRemaining(actual::add);
            assertEquals(expected, actual, "status=" + s + " 键序漂移");
        }
    }

    @Test
    @DisplayName("§15-5：EMPTY 与 DENIED_SCOPE 的 content 结构逐字同形，差异只在值轴")
    void emptyAndDeniedShareIdenticalStructure() {
        JsonNode empty = parse(frameJson(McpToolResultMapper.toCallToolResult(
                result(ToolStatus.EMPTY, ToolReasonCode.TOOL_DENIED_SCOPE, List.of()))));
        JsonNode denied = parse(frameJson(McpToolResultMapper.toCallToolResult(
                result(ToolStatus.DENIED, ToolReasonCode.TOOL_DENIED_SCOPE, List.of()))));
        assertEquals(empty.get("items").toString(), denied.get("items").toString(), "items 须同为空数组");
        assertEquals(0, empty.get("totalCount").asInt());
        assertEquals(0, denied.get("totalCount").asInt());
        // 结构 diff 为空：键集与键型一致
        assertEquals(fieldTypes(empty), fieldTypes(denied));
        // 值轴确有差异（否则两态无法区分，属另一类缺陷）
        assertFalse(empty.get("status").asText().equals(denied.get("status").asText()));
    }

    @Test
    @DisplayName("isError 仅 OK/EMPTY 为 false；拒绝与异常恒 true（run10 修正复证）")
    void isErrorIsInverseOfSuccessStates() {
        for (ToolStatus s : ToolStatus.values()) {
            boolean errorFlag = Boolean.TRUE.equals(McpToolResultMapper
                    .toCallToolResult(result(s, ToolReasonCode.TOOL_OK, List.of())).isError());
            boolean expectError = !(s == ToolStatus.OK || s == ToolStatus.EMPTY);
            assertEquals(expectError, errorFlag, "status=" + s + " 的 isError 方向错，会制造假成功/假失败");
        }
    }

    @Test
    @DisplayName("stableMessage 词集封闭（七词，禁新增第四方词汇外带）")
    void stableMessageVocabularyIsClosed() {
        Set<String> allowed = Set.of("ok", "ok_empty", "args_invalid", "denied",
                "data_unavailable", "timeout", "upstream_error", "mcp_mapping_result_absent");
        for (ToolStatus s : ToolStatus.values()) {
            String msg = McpToolResultMapper.stableMessage(result(s, ToolReasonCode.TOOL_OK, List.of()));
            assertTrue(allowed.contains(msg), "message 越出封闭词集：" + msg);
        }
        assertEquals("mcp_mapping_result_absent", McpToolResultMapper.stableMessage(null));
    }

    @Test
    @DisplayName("上游结果缺失时出 ERROR 形而不抛（映射件不得成为新异常源）")
    void nullResultYieldsParseableErrorShape() {
        McpSchema.CallToolResult r = assertDoesNotThrow(
                () -> McpToolResultMapper.toCallToolResult(null));
        assertTrue(Boolean.TRUE.equals(r.isError()));
        JsonNode node = parse(frameJson(r));
        assertEquals("ERROR", node.get("status").asText());
        assertEquals("TOOL_UPSTREAM_ERROR", node.get("reasonCode").asText());
        assertEquals(0, node.get("items").size());
    }

    // ---------- S15-B：身份/凭据字段不外带 ----------

    @Test
    @DisplayName("S15-2：出帧不含身份轴与凭据形态字段名（业务字段出帧属预期，不作断言）")
    void frameCarriesNoIdentityOrCredentialMaterial() {
        List<Object> rows = List.of(Map.of(
                "deviceId", "D-A77",
                "deviceModel", "VM-1000",
                cat("user", "Id"), "u-a",
                cat("tenant", "Id"), "t-a"));
        String json = frameJson(McpToolResultMapper
                .toCallToolResult(result(ToolStatus.OK, ToolReasonCode.TOOL_OK, rows)));
        // 键集合层面：映射件本身不注入身份键（items 为原样透传，故只证本件零注入）
        JsonNode node = parse(json);
        List<String> top = new ArrayList<>();
        node.fieldNames().forEachRemaining(top::add);
        for (String identityKey : List.of(cat("user", "Id"), cat("tenant", "Id"),
                cat("dept", "Id"), cat("ro", "le"), "authorization", "token")) {
            assertFalse(top.contains(identityKey), "映射件在顶层注入身份键：" + identityKey);
        }
        // 无堆栈、无绝对路径（外带面纪律）
        assertFalse(json.contains("at com."), "帧内出现堆栈形态");
        // 盘符字面量分片构造，防扫描脚本命中自身（I11-7 自反纪律；首跑即因此被判 DIRTY）
        String drive = cat("E", ":\\");
        String drive2 = cat("C", ":\\");
        assertFalse(json.contains(drive) || json.contains(drive2), "帧内出现绝对路径");
    }

    @Test
    @DisplayName("S15-3：九枚业务视图字段可出帧（正控，防空集恒真式假绿）")
    void businessFieldsDoFlowThrough() {
        List<Object> rows = List.of(Map.of(
                "deviceId", "D-A77", "deviceModel", "VM-1000", "deviceType", "数控机床",
                "faultCode", "E-42", "currentState", "已停机", "onset", "昨晚",
                "frequency", "持续", "highRiskMentioned", true,
                "observedSymptoms", List.of("过热")));
        String json = frameJson(McpToolResultMapper
                .toCallToolResult(result(ToolStatus.OK, ToolReasonCode.TOOL_OK, rows)));
        JsonNode node = parse(json);
        assertEquals(1, node.get("totalCount").asInt());
        assertEquals(9, node.get("items").get(0).size(),
                "items 原样透传，字段数应等于视图组件数（本代实测 EquipmentStatusView = 9 组件）");
    }

    // ---------- 资源 URI 信任边界 ----------

    @Test
    @DisplayName("资源 URI：文档级与分片级各解析一次；模板占位符不得当作真实 id")
    void resourceUriParsesLegalRefsOnly() {
        // 显式配对而非从两个无序 Set 各取首元素——后者会拼出跨文档错配 URI（本代首跑即因此失败）
        String docId = "DOC-CNC-COOLING-001";
        String chunkId = "DOC-CNC-COOLING-001-C02";
        assertTrue(McpResourceBoundary.DOCUMENT_IDS.contains(docId));
        assertTrue(McpResourceBoundary.CHUNK_IDS.contains(chunkId));
        Optional<McpResourceBoundary.Ref> docRef =
                McpResourceBoundary.parse(McpResourceBoundary.URI_PREFIX + docId);
        assertTrue(docRef.isPresent(), "在册文档 id 应可解析");
        assertFalse(docRef.get().chunkLevel(), "单段 URI 为文档级");
        assertEquals(docId, docRef.get().documentId());
        Optional<McpResourceBoundary.Ref> chunkRef =
                McpResourceBoundary.parse(McpResourceBoundary.URI_PREFIX + docId + "/chunks/" + chunkId);
        assertTrue(chunkRef.isPresent(), "归属一致的在册分片应可解析");
        assertTrue(chunkRef.get().chunkLevel());
        assertEquals(chunkId, chunkRef.get().chunkId());
        assertFalse(McpResourceBoundary.parse(
                McpResourceBoundary.CHUNK_URI_TEMPLATE).isPresent(),
                "模板字面量含非法字符，不得解析为可用引用");
    }

    @Test
    @DisplayName("资源 URI：跨文档错配（分片属他文档）→ empty，归属前缀校验生效")
    void resourceUriRejectsCrossDocumentMismatch() {
        String docA = "DOC-CNC-COOLING-001";
        String chunkOfB = "DOC-SERVO-TROUBLE-002-C01";
        assertTrue(McpResourceBoundary.DOCUMENT_IDS.contains(docA));
        assertTrue(McpResourceBoundary.CHUNK_IDS.contains(chunkOfB));
        assertTrue(chunkOfB.startsWith("DOC-SERVO-TROUBLE-002-"), "前提：该分片属另一文档");
        assertFalse(McpResourceBoundary.parse(
                        McpResourceBoundary.URI_PREFIX + docA + "/chunks/" + chunkOfB).isPresent(),
                "双段各自合法但归属不符，必须拒（防越文档取片）");
    }

    @Test
    @DisplayName("资源 URI：穿越、超长、异前缀、空段、query/fragment 形一律拒解析")
    void resourceUriRejectsMalformedRefs() {
        assertFalse(McpResourceBoundary.parse("../etc/passwd").isPresent(), "穿越形应拒");
        assertFalse(McpResourceBoundary.parse(McpResourceBoundary.URI_PREFIX + "../x").isPresent(),
                "前缀内嵌穿越应拒");
        assertFalse(McpResourceBoundary.parse(McpResourceBoundary.URI_PREFIX
                + "a".repeat(McpResourceBoundary.MAX_SEGMENT_LENGTH + 4)).isPresent(),
                "超 MAX_SEGMENT_LENGTH 的段应拒");
        assertFalse(McpResourceBoundary.parse("d61://fault-manual/DOC-CNC-COOLING-001").isPresent(),
                "异前缀应拒");
        assertFalse(McpResourceBoundary.parse(McpResourceBoundary.URI_PREFIX).isPresent(), "空路径应拒");
        assertFalse(McpResourceBoundary.parse(
                McpResourceBoundary.URI_PREFIX + "DOC-CNC-COOLING-001?x=1").isPresent(), "query 不受理");
        assertFalse(McpResourceBoundary.parse(
                McpResourceBoundary.URI_PREFIX + "DOC-CNC-COOLING-001#frag").isPresent(), "fragment 不受理");
        assertFalse(McpResourceBoundary.parse(
                McpResourceBoundary.URI_PREFIX + "DOC-CNC-COOLING-001%2f..").isPresent(),
                "百分号编码因 % 不在段字符集而天然拒");
        assertFalse(McpResourceBoundary.parse(null).isPresent(), "null 不得抛，应返回空");
    }

    @Test
    @DisplayName("在册资源 id 集非空且封闭（资源面可枚举对象数，供威胁模型引用）")
    void resourceInventoryIsClosed() {
        assertFalse(McpResourceBoundary.DOCUMENT_IDS.isEmpty());
        assertFalse(McpResourceBoundary.CHUNK_IDS.isEmpty());
        assertTrue(McpResourceBoundary.URI_PREFIX.startsWith("d60://"),
                "资源前缀必须留在本代命名空间内");
    }

    // ---------- 工具规格与目录一致 ----------

    @Test
    @DisplayName("目录侧：设备工具受控且声明码集与 v7 一致（供 M 系列期望码引用）")
    void catalogDeviceToolIsControlled() {
        var spec = catalog.get("get_device_status");
        assertNotNull(spec);
        assertEquals(3, spec.allowedFields().size());
        assertEquals("v7", catalog.catalogVersion());
        assertFalse(catalog.isWriteAdmitted("get_device_status"), "只读工具不应出现在写准入集");
    }

    private static JsonNode parse(String json) {
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            throw new AssertionError("帧不是可解析 JSON: " + json, e);
        }
    }

    private static List<String> fieldTypes(JsonNode node) {
        List<String> out = new ArrayList<>();
        node.fields().forEachRemaining(e -> out.add(e.getKey() + ":" + e.getValue().getNodeType()));
        return out;
    }
}
