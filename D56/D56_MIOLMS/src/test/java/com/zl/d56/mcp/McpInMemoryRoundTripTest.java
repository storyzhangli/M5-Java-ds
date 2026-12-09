package com.zl.d56.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.MethodOrderer;

import java.io.InputStream;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D56-R01｜代次归属：文件头注记（I8）。
 * 判据来源：§9 A9（甲-1 臂）、§5 S3/S4/S5/S6、R1-a 帧级报文（D-10 甲）。
 * 关联 F 编号：F10/F11/F17；实测闭环：U2（未知工具=协议层 error -32602，探针先行实证）。
 *
 * <p>甲-1 内存管道臂：同 JVM 私有 PipedStream 对，禁碰 System.in/out（裁决七甲-1 行）。
 * catalog 泄漏比对名单从<b>本模块 classpath 实物</b>解析（D52 教训：断言禁抄记忆）。</p>
 */
@TestMethodOrder(MethodOrderer.DisplayName.class)
class McpInMemoryRoundTripTest {

    private static final McpJsonMapper MAPPER = McpHarness.mapper();
    private static final ObjectMapper OM = new ObjectMapper();

    /** 共享装配（帧序跨测试累积，@AfterAll 落报文证据）。 */
    private static McpHarness.InMemoryPair pair;
    private static McpSchema.InitializeResult initResult;
    private static McpHarness.FrameLog lastLog;

    private static McpHarness.InMemoryPair pair() throws Exception {
        if (pair == null) {
            pair = McpHarness.inMemoryPair(MAPPER, Duration.ofSeconds(5));
            lastLog = pair.log();
            initResult = pair.client().initialize();
        }
        return pair;
    }

    /** 内环 7 名从 catalog 实物动态解析（禁硬编码名单）。 */
    private static Set<String> catalogToolNames() throws Exception {
        try (InputStream in = McpInMemoryRoundTripTest.class.getClassLoader()
                .getResourceAsStream("tool-catalog/tool-catalog.json")) {
            assertNotNull(in, "tool-catalog/tool-catalog.json 应在模块 classpath");
            JsonNode root = OM.readTree(in);
            Set<String> names = new HashSet<>();
            root.get("tools").forEach(t -> names.add(t.get("toolName").asText()));
            assertEquals(7, names.size(), "catalog 工具数应为 7（F19 实测锚）");
            return names;
        }
    }

    @Test
    @DisplayName("R1-a①：initialize 帧实报——serverInfo 为 d56 且协议版本∈实测四枚")
    void r1a_initialize_frame() throws Exception {
        McpHarness.InMemoryPair p = pair();
        assertEquals(LocalStatusTool.SERVER_NAME, initResult.serverInfo().name());
        assertEquals(LocalStatusTool.SERVER_VERSION, initResult.serverInfo().version());
        assertNotNull(initResult.protocolVersion());
        assertTrue(McpProtocolVersions.KNOWN.contains(initResult.protocolVersion()),
                "协商协议版本须在 ProtocolVersions 实测集内（I7）");
        String frame = McpHarness.firstFrameWith(p.log(), "in", "\"method\"" );
        // client→server 的 initialize 请求帧必在 out 方向
        assertNotNull(McpHarness.firstFrameWith(p.log(), "out", "initialize"));
        assertNotNull(McpHarness.firstFrameWith(p.log(), "in", "\"result\"", "serverInfo"));
    }

    @Test
    @DisplayName("R1-b：tools/list 恰 1 枚且 annotations 三布尔逐字")
    void r1b_listTools_exactly_one() throws Exception {
        McpHarness.InMemoryPair p = pair();
        var lt = p.client().listTools();
        assertEquals(1, lt.tools().size(), "R1-b 硬判据：tools/list 恰 1 枚");
        McpSchema.Tool tool = lt.tools().get(0);
        assertEquals(LocalStatusTool.TOOL_NAME, tool.name());
        assertNotNull(tool.inputSchema());
        McpSchema.ToolAnnotations ann = tool.annotations();
        assertNotNull(ann, "ToolAnnotations 须在册（F17 组件名实测）");
        assertEquals(Boolean.TRUE, ann.readOnlyHint());
        assertEquals(Boolean.FALSE, ann.destructiveHint());
        assertEquals(Boolean.TRUE, ann.idempotentHint());
    }

    @Test
    @DisplayName("S2：tools/list 与 catalog 7 名交集为空（I1 泄漏探针·动态名单）")
    void s2_no_leak_intersection_empty() throws Exception {
        McpHarness.InMemoryPair p = pair();
        Set<String> exposed = new HashSet<>();
        p.client().listTools().tools().forEach(t -> exposed.add(t.name()));
        Set<String> inner = catalogToolNames();
        Set<String> inter = new HashSet<>(exposed);
        inter.retainAll(inner);
        assertTrue(inter.isEmpty(), "内环工具名零出现（I1），交集=" + inter);
    }

    @Test
    @DisplayName("S2/S4·U2：callTool(\"create_ticket_draft\") 取协议层 error 形态（-32602，非 isError）")
    void s4_unknown_tool_u2_real_form() throws Exception {
        McpHarness.InMemoryPair p = pair();
        Throwable ex = assertThrows(Throwable.class, () ->
                p.client().callTool(new McpSchema.CallToolRequest("create_ticket_draft", Map.of())));
        // U2 实测结论：McpError（协议 error），message 无堆栈无绝对路径（脱敏面 S4 断言）
        assertTrue(ex.getClass().getName().endsWith("McpError"), "失败形态=协议层 error，实得=" + ex.getClass());
        String msg = String.valueOf(ex.getMessage());
        assertFalse(msg.contains("at com."), "禁回显堆栈：" + msg);
        assertFalse(msg.matches(".*[A-Za-z]:\\\\.*"), "禁回显 Windows 绝对路径：" + msg);
    }

    @Test
    @DisplayName("S3：合法入参返回 isError=false 且文本可解析含白名单字段")
    void s3_call_ok() throws Exception {
        McpHarness.InMemoryPair p = pair();
        var r = p.client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of("view", "catalog")));
        assertFalse(Boolean.TRUE.equals(r.isError()));
        String text = ((McpSchema.TextContent) r.content().get(0)).text();
        JsonNode j = OM.readTree(text);
        assertEquals("D56-R01", j.get("generation").asText());
        assertNotNull(j.get("catalogVersion"));
        assertNotNull(j.get("bootIso"));
    }

    @Test
    @DisplayName("S3 边界：空入参仍成功且确定（两次等值）")
    void s3_empty_args_deterministic() throws Exception {
        McpHarness.InMemoryPair p = pair();
        var r1 = p.client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of()));
        var r2 = p.client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of()));
        assertFalse(Boolean.TRUE.equals(r1.isError()));
        String t1 = ((McpSchema.TextContent) r1.content().get(0)).text();
        String t2 = ((McpSchema.TextContent) r2.content().get(0)).text();
        assertEquals(t1, t2, "同输入两次等值（S5 稳定性口径同源）");
    }

    @Test
    @DisplayName("S5a：多余键 → isError=true unknown_argument（handler 自校验，SDK 不拦实测）")
    void s5_extra_key_rejected() throws Exception {
        McpHarness.InMemoryPair p = pair();
        var r = p.client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of("unknownKey", 1)));
        assertTrue(Boolean.TRUE.equals(r.isError()));
        assertTrue(((McpSchema.TextContent) r.content().get(0)).text().contains("unknown_argument"));
    }

    @Test
    @DisplayName("S5b：类型错（view=42） → isError=true invalid_view")
    void s5_type_error_rejected() throws Exception {
        McpHarness.InMemoryPair p = pair();
        var r = p.client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of("view", 42)));
        assertTrue(Boolean.TRUE.equals(r.isError()));
        assertTrue(((McpSchema.TextContent) r.content().get(0)).text().contains("invalid_view"));
    }

    @Test
    @DisplayName("S5c：显式 null → handler 拒绝或成功须确定（同输入两次等值）")
    void s5_null_value_stable() throws Exception {
        McpHarness.InMemoryPair p = pair();
        var r1 = p.client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, McpHarness.mapWithNullValue()));
        var r2 = p.client().callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, McpHarness.mapWithNullValue()));
        assertEquals(r1.isError(), r2.isError(), "null 值形态须确定");
    }

    @Test
    @DisplayName("S6：closeGracefully=true → isInitialized=false → 再调确定失败 → 读线程无悬挂")
    void s6_close_semantics() throws Exception {
        McpHarness.InMemoryPair p = pair();
        assertTrue(p.client().closeGracefully(), "closeGracefully 返回值（语义①）");
        assertFalse(p.client().isInitialized(), "close 后 isInitialized=false（语义②）");
        assertThrows(RuntimeException.class, () -> p.client().listTools(), "关闭后再调确定失败（语义③）");
        assertFalse(p.transport().readerAlive(), "读线程须终结（无悬挂）");
        p.server().close();
        pair = null; // 已关，@AfterAll 不重复
    }

    @AfterAll
    static void dumpFrames() throws Exception {
        McpHarness.FrameLog log = lastLog;
        if (log == null) {
            return;
        }
        // R1-a/D-10 甲：四步帧级报文（原始 JSON，禁摘要顶替）+ 全序转录
        List<String> all = new java.util.ArrayList<>(log.frames());
        McpHarness.evidence("demo\\roundtrip-jia1-all.jsonl", all);
        String initReq = McpHarness.firstFrameWith(log, "out", "initialize");
        String initRes = McpHarness.firstFrameWith(log, "in", "serverInfo");
        McpHarness.evidence("demo\\initialize.jsonl", List.of(
                "# initialize 请求/响应原始帧（甲-1 实测，D56-R01）", String.valueOf(initReq), String.valueOf(initRes)));
        String listReq = McpHarness.firstFrameWith(log, "out", "tools/list");
        String listRes = McpHarness.firstFrameWith(log, "in", "d56_local_status");
        McpHarness.evidence("demo\\tools-list.jsonl", List.of(
                "# tools/list 请求/响应原始帧（恰 1 枚判据源）", String.valueOf(listReq), String.valueOf(listRes)));
        // 配对修正（run9 帧件自检缺陷 E-D56-6）：firstFrameWith("out","tools/call") 会命中
        // 先执行的 U2 负例请求（create_ticket_draft）——S3 正向件必须按**响应 id 反查同源请求帧**。
        String callRes = McpHarness.firstFrameWith(log, "in", "generation");
        String callId = callRes.replaceAll("(?s).*\"id\":\"([^\"]+)\".*", "$1");
        String callReq = log.byDir("out").stream()
                .filter(f -> f.contains("\"" + callId + "\"") && f.contains("tools/call"))
                .findFirst().orElse("<req-missing:" + callId + ">");
        McpHarness.evidence("demo\\call-tool.jsonl", List.of(
                "# tools/call 请求/响应原始帧（S3 正向，按 id 配对）", String.valueOf(callReq), String.valueOf(callRes)));
        String unkReq = McpHarness.firstFrameWith(log, "out", "create_ticket_draft");
        String unkRes = McpHarness.firstFrameWith(log, "in", "-32602");
        McpHarness.evidence("demo\\unknown-tool.jsonl", List.of(
                "# U2 实测：未知工具=协议层 error(-32602)，非 isError 内容层（S2/S4）",
                String.valueOf(unkReq), String.valueOf(unkRes)));
        List<String> illegal = new java.util.ArrayList<>();
        illegal.add("# S5 三臂入站帧（extra/enum/null）——handler 自校验 isError=true");
        log.byDir("in").stream().filter(f -> f.contains("unknown_argument") || f.contains("invalid_view")).forEach(illegal::add);
        McpHarness.evidence("demo\\illegal-args.jsonl", illegal);
        List<String> close = new java.util.ArrayList<>();
        close.add("# 关闭臂观测（甲-1）：closeGracefully=true → isInitialized=false → 再调 RuntimeException → readerAlive=false");
        close.add("frames_total=" + log.frames().size());
        McpHarness.evidence("demo\\shutdown-jia1.jsonl", close);
    }

    /** 协议版本实测集独立件（A16/I7 复用，避免测试间复制常量）。 */
    static final class McpProtocolVersions {
        static final Set<String> KNOWN = Set.of("2024-11-05", "2025-03-26", "2025-06-18", "2025-11-25");
    }
}
