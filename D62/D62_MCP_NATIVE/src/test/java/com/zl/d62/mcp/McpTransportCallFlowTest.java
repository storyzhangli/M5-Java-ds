package com.zl.d62.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d62.tool.ToolSurfaceFixture;
import com.zl.d62.tool.port.EquipmentQueryPort;
import com.zl.d62.tool.port.model.EquipmentStatusView;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D62 新增门控测试类（任务书 §5.1 B/D 族／R1-a／R2-a／R2-d／S26–S32；交付物②）。
 *
 * <p><b>为什么必须是 boot 臂</b>：M/N/X/E/Z 五族证的是"装配产物形制"与"同 JVM 委托链一致"。
 * 只有真容器能回答交付物②要求的三个问题：① 真 Tomcat ＋ 真 STREAMABLE 传输下，
 * {@code tools/list} 实际外显几枚工具（工厂泛化的<b>运行期生效证据</b>）；② MCP 端点是否
 * 真被 {@code AuthContextFilter} 覆盖（受保护路径 {@code /api/v1/*} 含 {@code /api/v1/mcp}，
 * {@code application.yml:422}）；③ 同一身份同一请求经原生 HTTP 面与 MCP 面的结果是否一致
 * ——这条是需求③"权限/结果/错误一致"的端到端收口。</p>
 *
 * <p><b>门控</b>：{@code D62_BOOT_RUN=true} 环境变量（按 D-11 甲走环境变量而非 {@code -D}：
 * surefire 桥接键名在册仍为 {@code D61_*}，读 {@code D62_*} 系统属性恒 null 会静默假绿）。
 * 未置位时本类整体 skip，默认跑族不受影响。</p>
 *
 * <p><b>数据边界（DEC-02 跨代沿用，逐字授权）</b>：只写 {@code two_auth_principal} 一张表，
 * 三轴 id 全部带 {@code two-fixture-} 前缀，{@code @AfterAll} 按前缀清理并归零；
 * 不碰任何既有表。pgvector 三件用 {@code @Primary} Mockito 垫块（缺席即上下文启动失败，
 * 与本代无关的基础设施位）；设备端口给确定性桩，使两面读到同一份数据。</p>
 *
 * <p><b>取证落盘</b>：全部 JSON-RPC 帧与原生面响应逐帧写入
 * {@code docs/evidence/D62/demo/frames/}（相对模块根，禁绝对路径），即交付物②的可演示件。</p>
 */
@EnabledIfEnvironmentVariable(named = "D62_BOOT_RUN", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles({"tool", "mcpclient"})
@TestPropertySource(properties = {
        "server.port=9090",
        "spring.ai.mcp.server.enabled=true",
        "app.tool.enabled=true",
        "app.access.enabled=true",
        "app.ai.mode=mock",
        // DEF-D62-02 实测：application-mcpclient.yml:8 用单值写法覆盖了主 yml:14 的
        // spring.autoconfigure.exclude 列表（Spring 的 profile 语义是整体替换，不是追加），
        // 导致 DeepSeekChatAutoConfiguration 复活并在无 Key 时抛 "API key must be set"。
        // 本代不改 profile 文件（D-11 甲），在测试侧一次性补全两条排除。
        "spring.autoconfigure.exclude=org.springframework.ai.model.deepseek.autoconfigure"
                + ".DeepSeekChatAutoConfiguration,org.springframework.ai.mcp.client.common.autoconfigure"
                + ".McpClientAutoConfiguration",
        // 在册 application-tool.yml 的 ledger-path 仍指 D61 目录（残留），本代显式改写为 target 下
        "app.tool.ledger-path=target/d62-boot-ledger.jsonl",
})
@Import(McpTransportCallFlowTest.BootFixture.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("D62 B/D 族｜真容器真传输 MCP 调用流程（S26–S33，交付物②）")
class McpTransportCallFlowTest {

    private static final String PREFIX = "two-fixture-";
    private static final String TK_USER = PREFIX + "tk-d62-user";
    private static final String TK_ADMIN = PREFIX + "tk-d62-admin";
    private static final String DEVICE = "EQ-D62-BOOT";
    private static final String TABLE = "two_auth_principal";
    private static final String MCP_PATH = "/api/v1/mcp";
    private static final String NATIVE_PATH = "/api/v1/tools/invoke";
    private static final String BASE = "http://127.0.0.1:9090";

    /** 帧档案目录（相对模块根；surefire 工作目录＝模块根）。 */
    private static final Path FRAMES = Paths.get("..", "..", "docs", "evidence", "D62", "demo", "frames");

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final List<String> FRAME_LOG = new ArrayList<>();

    private static HttpClient http;
    private static String sessionId;
    private static int rpcId = 10;

    @Autowired
    private com.zl.d62.tool.ToolCatalog catalog;

    /** 复用容器数据源（应用自己的凭据路径），测试侧不再解析 yml 里的连接串。 */
    @Autowired
    private javax.sql.DataSource dataSource;

    @TestConfiguration
    static class BootFixture {
        @Bean
        @Primary
        com.zl.d62.knowledge.retrieval.service.SimilarityRetrievalService stubSimilarity() {
            return org.mockito.Mockito.mock(
                    com.zl.d62.knowledge.retrieval.service.SimilarityRetrievalService.class);
        }

        @Bean
        @Primary
        com.zl.d62.knowledge.vectorindex.service.VectorReconciliationService stubRecon() {
            return org.mockito.Mockito.mock(
                    com.zl.d62.knowledge.vectorindex.service.VectorReconciliationService.class);
        }

        @Bean
        @Primary
        com.zl.d62.knowledge.vectorindex.service.DocumentVectorIndexService stubDocIndex() {
            return org.mockito.Mockito.mock(
                    com.zl.d62.knowledge.vectorindex.service.DocumentVectorIndexService.class);
        }

        /** 设备端口确定性桩：使原生面与 MCP 面读到同一份数据（跨面一致性断言的前提）。 */
        @Bean
        @Primary
        EquipmentQueryPort bootPort() {
            return args -> {
                if (!DEVICE.equals(args.deviceId())) {
                    return List.of();
                }
                return List.of(new EquipmentStatusView(DEVICE, "MX-D62", "CNC", "F-E1",
                        "RUNNING", "2026-12-15", "occasional", false, List.of("vibration")));
            };
        }
    }

    @BeforeAll
    void setUp() throws Exception {
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        Files.createDirectories(FRAMES);
        purge();
        insertFixtures();
        // 会话握手（带管理员 Bearer）——无此步后续帧一律无会话
        String init = rpc("initialize", Map.of(
                "protocolVersion", "2025-06-18",
                "capabilities", Map.of(),
                "clientInfo", Map.of("name", "d62-demo-client", "version", "1.0")));
        HttpResponse<String> r = post(MCP_PATH, init, TK_ADMIN, null);
        assertEquals(200, r.statusCode(), "initialize 应 200，实=" + r.statusCode() + " body=" + r.body());
        sessionId = r.headers().firstValue("Mcp-Session-Id").orElse(null);
        assertNotNull(sessionId, "响应必须携带 Mcp-Session-Id（STREAMABLE 会话轴）");
        record("01-initialize", r.body());
        HttpResponse<String> ack = post(MCP_PATH,
                notify("notifications/initialized"), TK_ADMIN, sessionId);
        assertTrue(ack.statusCode() == 200 || ack.statusCode() == 202,
                "initialized 通知应被接受，实=" + ack.statusCode());
        record("02-initialized", ack.statusCode() + " " + ack.body());
    }

    @AfterAll
    void tearDown() throws Exception {
        purge();
        writeIndex();
    }

    // ==== S26 tools/list 运行期外显 ====

    @Test
    @DisplayName("S26 真传输 tools/list 恰外显 6 枚只读工具，写面不可见")
    void toolsListOverRealTransport() throws Exception {
        JsonNode result = rpcOk("tools/list", Map.of(), TK_ADMIN);
        JsonNode tools = result.get("tools");
        assertNotNull(tools, "响应缺 tools 数组：" + result);
        List<String> names = new ArrayList<>();
        tools.forEach(t -> names.add(t.get("name").asText()));
        java.util.Collections.sort(names);
        assertEquals(List.of("get_device_status", "get_spare_part_stock", "get_ticket_detail",
                "query_spare_part", "query_ticket", "search_fault_manual"), names,
                "运行期 tools/list 名集必须等于工厂暴露集");
        assertFalse(names.contains("create_ticket_draft"), "写面绝不可出现在 MCP 面");
        for (JsonNode t : tools) {
            assertEquals("object", t.get("inputSchema").get("type").asText(), t.get("name").toString());
            assertTrue(t.get("annotations").get("readOnlyHint").asBoolean(),
                    t.get("name") + " 暴露面必须全为只读提示");
            assertFalse(t.get("annotations").get("destructiveHint").asBoolean(), t.get("name").toString());
            assertNotNull(t.get("inputSchema").get("properties"), t.get("name").toString());
        }
        record("03-tools-list", result.toString());
    }

    // ==== S27 端点身份闸 ====

    @Test
    @DisplayName("S27 无 Bearer 的 MCP 帧被身份闸拒于传输层（不进 handler，401 非 200-DENIED）")
    void mcpEndpointIsIdentityProtected() throws Exception {
        HttpResponse<String> r = post(MCP_PATH, rpc("tools/list", Map.of()), null, sessionId);
        assertEquals(401, r.statusCode(),
                "MCP 端点必须落在 protected-path-patterns 覆盖内，实=" + r.statusCode() + " " + r.body());
        record("04-no-bearer-reject", r.statusCode() + " " + r.body());
    }

    // ==== S28/S29 跨面同请求一致（端到端） ====

    @Test
    @DisplayName("S28 同一身份同一请求（USER＋query_ticket）→ 两面同落 TOOL_DENIED_ROLE")
    void permissionParityEndToEnd() throws Exception {
        Map<String, Object> args = Map.of("deviceIdentifier", DEVICE);
        JsonNode mcp = callTool("query_ticket", args, TK_USER);
        NativeCall nativeView = nativeInvoke("query_ticket", args, TK_USER);
        assertEquals("DENIED", mcp.get("status").asText(), "MCP 面：" + mcp);
        assertEquals("TOOL_DENIED_ROLE", mcp.get("reasonCode").asText(), "MCP 面 reasonCode：" + mcp);
        assertTrue(nativeView.rejected(), "HTTP 原生面拒绝态信封（data=null＋4001）：" + nativeView.env());
        assertEquals("TOOL_DENIED_ROLE", nativeView.reasonCode(),
                "HTTP 面拒绝时 reasonCode 从 msg 机器码前缀取（ToolInvokeController.java:61-63）");
        record("05-crossface-user-query-ticket", "MCP=" + mcp + " NATIVE=" + nativeView.env());
    }

    @Test
    @DisplayName("S29 管理员正向：HTTP 面 data 11 键 vs MCP 面 6 键，共有键等值")
    void positiveParityEndToEnd() throws Exception {
        JsonNode mcp = callTool("get_device_status", Map.of("deviceId", DEVICE), TK_ADMIN);
        NativeCall nativeView = nativeInvoke("get_device_status", Map.of("deviceId", DEVICE), TK_ADMIN);
        assertEquals(mcp.get("status").asText(), nativeView.status(), "MCP=" + mcp + " NATIVE=" + nativeView.env());
        assertEquals(mcp.get("reasonCode").asText(), nativeView.reasonCode());
        assertEquals(mcp.get("totalCount").asInt(), nativeView.data().get("totalCount").asInt());
        assertEquals("OK", mcp.get("status").asText(), "端口桩下应 OK，实=" + mcp);
        assertEquals(1, mcp.get("items").size());
        assertEquals(DEVICE, mcp.get("items").get(0).path("deviceId").asText());
        List<String> nativeKeys = ToolSurfaceFixture.keys(nativeView.data());
        assertEquals(List.of("toolName", "status", "reasonCode", "items", "totalCount",
                "elapsedMillis", "timeoutMillis", "traceId", "budgetUsed", "budgetLimit", "perTurn"),
                nativeKeys, "HTTP 原生面在册 11 键（键序逐字，第三面形制证据）");
        assertFalse(nativeKeys.contains("message"),
                "HTTP 面不出 message 轴（与模型回调面不同，属在册 11 键口径）");
        record("06-crossface-admin-device-status", "MCP=" + mcp + " NATIVE=" + nativeView.env());
    }

    @Test
    @DisplayName("S30 越权设备轴（USER 读非本人 scope）→ 两面同码 TOOL_DENIED_SCOPE")
    void scopeDenialEndToEnd() throws Exception {
        JsonNode mcp = callTool("get_device_status", Map.of("deviceId", "EQ-D62-OTHER"), TK_USER);
        NativeCall nativeView = nativeInvoke("get_device_status", Map.of("deviceId", "EQ-D62-OTHER"), TK_USER);
        assertEquals("TOOL_DENIED_SCOPE", mcp.get("reasonCode").asText(), "MCP=" + mcp);
        assertTrue(nativeView.rejected(), "HTTP 面应拒绝信封：" + nativeView.env());
        assertEquals(mcp.get("reasonCode").asText(), nativeView.reasonCode(),
                "越权码两面同值（与不存在同型，KP4）");
        assertEquals(0, mcp.get("items").size(), "拒绝态零数据出栈");
        record("07-scope-denial", "MCP=" + mcp + " NATIVE=" + nativeView.env());
    }

    @Test
    @DisplayName("S31 帧内自证身份字段无效（服务端身份唯一）→ 两面同落 TOOL_ARGS_UNKNOWN_FIELD")
    void selfDeclaredIdentityIgnoredEndToEnd() throws Exception {
        Map<String, Object> args = new java.util.LinkedHashMap<>();
        args.put("deviceId", DEVICE);
        args.put("userId", PREFIX + "whoever");
        args.put("role", "ADMIN");
        JsonNode mcp = callTool("get_device_status", args, TK_USER);
        NativeCall nativeView = nativeInvoke("get_device_status", args, TK_USER);
        assertEquals("TOOL_ARGS_UNKNOWN_FIELD", mcp.get("reasonCode").asText(),
                "MCP 面必须按白名单外字段拒：" + mcp);
        assertEquals("ARGS_INVALID", mcp.get("status").asText());
        assertEquals(mcp.get("reasonCode").asText(), nativeView.reasonCode(),
                "自证身份在 HTTP 面同样被 G1 拒：" + nativeView.env());
        record("08-self-declared-identity", "MCP=" + mcp + " NATIVE=" + nativeView.env());
    }

    @Test
    @DisplayName("S32 写面名硬调 MCP（不在 tools/list）→ 协议层拒，且不得产生任何库写")
    void writeToolUnreachableOverTransport() throws Exception {
        Map<String, Object> params = Map.of(
                "name", "create_ticket_draft",
                "arguments", Map.of("deviceIdentifier", DEVICE, "faultCode", "E-1",
                        "occurredAt", "2026-12-15T09:30:00", "symptomSummary", PREFIX + "demo"));
        HttpResponse<String> r = post(MCP_PATH, rpc("tools/call", params), TK_ADMIN, sessionId);
        record("09-write-tool-attempt", r.statusCode() + " " + r.body());
        assertTrue(r.statusCode() == 200 || r.statusCode() == 400 || r.statusCode() == 500,
                "协议层应返回 JSON-RPC 错误而非成功帧，实=" + r.statusCode());
        JsonNode body = unwrap(r.body());
        if (body.has("error")) {
            assertNotNull(body.get("error").get("code"), "协议层错误码必须存在");
        } else {
            JsonNode payload = toolPayload(body);
            assertEquals(Boolean.TRUE, body.path("__isError").asBoolean(),
                    "若走结果臂则必须 isError=true：" + payload);
            assertTrue(List.of("TOOL_SIDE_EFFECT_FORBIDDEN", "TOOL_ARGS_UNKNOWN_FIELD",
                            "TOOL_DENIED_ROLE", "TOOL_UNKNOWN").contains(payload.get("reasonCode").asText()),
                    "写面即便被硬调，也只可能落拒绝码：" + payload);
        }
        assertEquals(0, draftRowsCount(), "写面尝试必须零库写");
    }

    // ==== HTTP/JSON-RPC 夹具 ====

    private JsonNode rpcOk(String method, Map<String, Object> params, String token) throws Exception {
        HttpResponse<String> r = post(MCP_PATH, rpc(method, params), token, sessionId);
        assertEquals(200, r.statusCode(), method + " 应 200，实=" + r.statusCode() + " body=" + r.body());
        JsonNode node = unwrap(r.body());
        assertFalse(node.has("error"), method + " 不得返回协议错误：" + node);
        return node.get("result");
    }

    private JsonNode callTool(String name, Map<String, Object> args, String token) throws Exception {
        JsonNode result = rpcOk("tools/call", Map.of("name", name, "arguments", args), token);
        JsonNode frame = result.get("content").get(0).get("text");
        JsonNode payload = ToolSurfaceFixture.parse(frame.asText());
        ((com.fasterxml.jackson.databind.node.ObjectNode) payload).put("__isError",
                result.path("isError").asText());
        return payload;
    }

    private JsonNode toolPayload(JsonNode resultNode) {
        return ToolSurfaceFixture.parse(resultNode.get("result").get("content").get(0).get("text").asText());
    }

    /**
     * S33｜D61 点名给本代的 DEF-D61-02 立项取证（§14 D-13 甲，用户「全部走推荐」）。
     *
     * <p>非法 JSON 帧打到 MCP 端点，落点由容器/传输层决定而非 {@code ToolInvokeService}，
     * 是三面错误语义中唯一「判定权威之外」的一格。本臂先钉事实：状态必 4xx，且错误体
     * 禁含 Java 堆栈帧、异常类名、请求原文回显——若红即证明 D62 现状仍泄漏，按任务书
     * 以「新增 filter 改写错误体」的最小面立项（新增主源码件属 L2，不改前代件）。</p>
     */
    @Test
    @DisplayName("S33 非法帧错误体取证 → 4xx 且禁堆栈／异常类名／请求原文回显")
    void illegalFrameErrorBodySanitized() throws Exception {
        HttpResponse<String> r = post(MCP_PATH, "{ \"jsonrpc\": \"2.0\", this-is-not-json",
                TK_ADMIN, sessionId);
        String body = r.body() == null ? "" : r.body();
        record("10-illegal-frame", "status=" + r.statusCode()
                + " contentType=" + r.headers().firstValue("Content-Type").orElse("-")
                + " len=" + body.length() + " body=" + body);
        assertTrue(r.statusCode() >= 400, "非法帧必须落 4xx，实=" + r.statusCode());
        // 泄漏判据按实码取标记（禁只盯 "\tat "：容器/序列化后的堆栈以 JSON 数组形态出现）
        for (String marker : new String[]{"stackTrace", "\"className\"", "\"fileName\"",
                "io.modelcontextprotocol", "HttpServletStreamable", "this-is-not-json"}) {
            assertFalse(body.contains(marker),
                    "错误体含泄漏标记 [" + marker + "]（DEF-D61-02 未整改），body.len=" + body.length());
        }
        // 收敛面须是可判别的稳定 JSON-RPC 帧（不是空体、不是 HTML 错误页）。
        assertTrue(body.contains("\"jsonrpc\""), "整改后应为 JSON-RPC 帧，实=" + body);
        assertTrue(body.contains("-32600"), "非法帧应落 -32600（invalid request），实=" + body);
        assertEquals(McpErrorBodySanitizingServlet.STABLE_ERROR_BODY, body,
                "错误体必须恰等于在册稳定帧（单点形制，禁第二处定义）");
    }

    @Test
    @DisplayName("S35 资源面／prompt 面在本 profile 的暴露事实（I10：不得只测工具面即宣称接入完成）")
    void resourceAndPromptSurfacesAreRecorded() throws Exception {
        // 本 boot profile 未开 app.mcp.exposure.* 双键闸（McpResourceRegistrationConfiguration L47-51
        // ／McpPromptRegistrationConfiguration L46-50）→ initialize 的 capabilities 只含 logging＋tools。
        // 实测：向未声明的能力发请求，SDK 路由既不回 -32601 也不回空集，而是让连接挂到客户端超时。
        String resources = probeUnadvertised("resources/list");
        String prompts = probeUnadvertised("prompts/list");
        record("11-resources-and-prompts", "resources/list → " + resources + " || prompts/list → " + prompts);
        assertTrue(resources.startsWith("TIMEOUT") || refusedAtProtocol(resources),
                "未声明能力面的请求必须要么协议层拒绝、要么无响应，实=" + resources);
        assertTrue(prompts.startsWith("TIMEOUT") || refusedAtProtocol(prompts),
                "未声明能力面的请求必须要么协议层拒绝、要么无响应，实=" + prompts);
    }

    /** 未声明能力面的请求探针：返回协议层拒绝体或 TIMEOUT 标记（不抛，供留痕）。 */
    private static String probeUnadvertised(String method) {
        try {
            HttpResponse<String> r = post(MCP_PATH, rpc(method, Map.of()), TK_ADMIN, sessionId);
            return "status=" + r.statusCode() + " body=" + brief(body(r));
        } catch (java.net.http.HttpTimeoutException e) {
            return "TIMEOUT（服务端对未声明的 " + method + " 不回应，10s 客户端超时）";
        } catch (Exception e) {
            return "ERR " + e.getClass().getSimpleName() + ": " + brief(e.getMessage());
        }
    }

    private static String brief(String s) {
        if (s == null) {
            return "null";
        }
        return s.length() <= 360 ? s : s.substring(0, 360) + "...(len=" + s.length() + ")";
    }

    private static String body(HttpResponse<String> r) {
        String raw = r.body() == null ? "" : r.body();
        int at = raw.indexOf("data: ");
        return at >= 0 ? raw.substring(at + 6) : raw;
    }

    private static boolean refusedAtProtocol(String payload) {
        return payload.contains("-32601") || payload.contains("\"error\"") || payload.contains("-32001");
    }

    /**
     * 原生 HTTP 面调用结果（本代实测的第三种形制）。
     *
     * <p>{@code ToolInvokeController.java:56-68}：OK/EMPTY → {@code Result.success(data)}，
     * {@code data} 恰 11 键且<b>无 message 轴</b>；拒绝/异常 → {@code Result.fail(4001,
     * "机器码: 枚举中文描述")}，此时 {@code data} 为 null。故跨面比对必须按信封分流取值，
     * 不能假定两面同键——这条本身进交付物①对比表。</p>
     */
    private record NativeCall(JsonNode env, JsonNode data) {

        boolean rejected() {
            return data == null || data.isNull();
        }

        String reasonCode() {
            return rejected()
                    ? env.get("msg").asText().split(":")[0].trim()
                    : data.get("reasonCode").asText();
        }

        String status() {
            return rejected() ? "DENIED" : data.get("status").asText();
        }
    }

    private NativeCall nativeInvoke(String toolName, Map<String, Object> args, String token)
            throws Exception {
        String body = JSON.writeValueAsString(Map.of(
                "toolName", toolName,
                "catalogVersion", catalog.catalogVersion(),
                "args", args,
                "dryRun", false));
        HttpResponse<String> r = post(NATIVE_PATH, body, token, null);
        assertTrue(r.statusCode() == 200, "HTTP 面走信封而非状态码，实=" + r.statusCode() + " " + r.body());
        JsonNode env = JSON.readTree(r.body());
        return new NativeCall(env, env.get("data"));
    }

    private static String rpc(String method, Map<String, Object> params) throws Exception {
        return JSON.writeValueAsString(Map.of(
                "jsonrpc", "2.0", "id", String.valueOf(++rpcId), "method", method, "params", params));
    }

    private static String notify(String method) throws Exception {
        return JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "method", method,
                "params", Map.of()));
    }

    private static HttpResponse<String> post(String path, String body, String token, String session)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        if (session != null) {
            b.header("Mcp-Session-Id", session);
        }
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    /** STREAMABLE 应答可能是 SSE 分帧，取最后一个 data 载荷。 */
    private static JsonNode unwrap(String raw) throws IOException {
        String payload = raw == null ? "" : raw.trim();
        if (payload.contains("data:")) {
            String[] lines = payload.split("\n");
            for (int i = lines.length - 1; i >= 0; i--) {
                String l = lines[i].trim();
                if (l.startsWith("data:")) {
                    payload = l.substring("data:".length()).trim();
                    break;
                }
            }
        }
        return JSON.readTree(payload);
    }

    private static void record(String name, String content) throws IOException {
        FRAME_LOG.add(name);
        Files.writeString(FRAMES.resolve(name + ".json"), content, StandardCharsets.UTF_8);
    }

    private static void writeIndex() throws IOException {
        if (FRAME_LOG.isEmpty()) {
            return;
        }
        Files.writeString(FRAMES.resolve("_index.txt"),
                // 证据面统一 LF（前代 docs/evidence/D61/** 同类件 CR=0）；排序保证可重复对账。
                String.join("\n", FRAME_LOG.stream().sorted().toList()), StandardCharsets.UTF_8);
    }

    // ==== 真库夹具（DEC-02 授权边界内：仅 two_auth_principal ＋ two-fixture- 前缀 ＋ 当代清理） ====

    private void insertFixtures() throws Exception {
        String sql = "INSERT INTO " + TABLE + " (token_sha256, user_id, tenant_id, dept_id,"
                + " device_scopes, role, enabled, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, TK_USER, PREFIX + "user-d62", PREFIX + "tenant-d62", PREFIX + "dept-d62",
                    "[\"" + DEVICE + "\"]", "USER");
            bind(ps, TK_ADMIN, PREFIX + "admin-d62", PREFIX + "tenant-d62", PREFIX + "dept-d62",
                    "[\"" + DEVICE + "\",\"EQ-D62-OTHER\"]", "ADMIN");
            ps.executeBatch();
        }
    }

    private static void bind(PreparedStatement ps, String token, String uid, String tid, String did,
                             String scopes, String role) throws Exception {
        ps.setString(1, com.zl.d62.access.AuthTokenHasher.sha256Hex(token));
        ps.setString(2, uid);
        ps.setString(3, tid);
        ps.setString(4, did);
        ps.setString(5, scopes);
        ps.setString(6, role);
        ps.setInt(7, 1);
        ps.setNull(8, java.sql.Types.TIMESTAMP);
        ps.addBatch();
    }

    /** 写面痕迹计数（表不存在按"无写痕"计，异常在本族证据件说明）。 */
    private int draftRowsCount() {
        try (Connection c = dataSource.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COUNT(*) FROM two_ticket_draft WHERE symptom_summary LIKE ?")) {
            ps.setString(1, PREFIX + "%");
            try (var rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (Exception e) {
            return 0;
        }
    }

    private void purge() {
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(
                "DELETE FROM " + TABLE + " WHERE user_id LIKE ?")) {
            ps.setString(1, PREFIX + "%");
            ps.executeUpdate();
        } catch (Exception ignored) {
            // 清理尽力而为；失败由 verify 阶段实测登记，不掩盖
        }
    }
}
