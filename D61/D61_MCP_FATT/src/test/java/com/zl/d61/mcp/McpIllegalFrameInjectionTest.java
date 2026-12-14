package com.zl.d61.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import jakarta.servlet.http.HttpServlet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增测试类（任务书 R2-d／S9–S13／A11；D-03 甲 层 1＋层 2）。
 *
 * <p><b>两层取证分工</b>（层 3「工具结果面」另见 {@code McpErrorSurfaceTest}）：
 * <ul>
 *   <li><b>层 1 服务端真构件面</b>：装配生产同款
 *       {@link McpServerTransportConfiguration#d61McpServletTransport} 产出的 servlet transport，
 *       用 {@link MockHttpServletRequest} 直投裸字节——不打真端口、不起子进程，却打的是真 SDK 协议实现。</li>
 *   <li><b>层 2 客户端解析面（反证）</b>：可编程桩回非法帧，观察真 client 的失败形态。</li>
 * </ul></p>
 *
 * <p><b>D61 载体前置（探针实测后写死，禁再踩）</b>：servlet 面的请求处理路径走 {@code startAsync()}，
 * 而 {@code MockHttpServletRequest} 的 {@code asyncSupported} 默认 <b>false</b>；不设 {@code true}
 * 时 ping／tools／call 一律得 500「Async not supported」——那是<b>测试载体缺能力</b>，不是协议行为。
 * 本类统一开 async，并把这条差异本身固化为 {@link #carrierLimitIsRecorded} 一臂（防未来误读）。</p>
 */
@DisplayName("D61 故障面｜非法协议消息注入（S9–S13，双层）")
class McpIllegalFrameInjectionTest {

    private static final String ENDPOINT = McpServerTransportConfiguration.MCP_ENDPOINT;
    private static final Pattern ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*(\\d+)");
    private static final Pattern CODE_PATTERN = Pattern.compile("\"code\"\\s*:\\s*(-?\\d+)");

    private McpJsonMapper mapper;
    private HttpServletStreamableServerTransportProvider transport;
    private McpSyncServer server;

    @BeforeEach
    void setUpServerFace() {
        ObjectMapper json = new ObjectMapper();
        this.mapper = new JacksonMcpJsonMapper(json);
        // 生产同款装配（Host/Origin 白名单同源）——本代不复制第二份配置。
        this.transport = new McpServerTransportConfiguration().d61McpServletTransport(json);
        this.server = McpServer.sync(this.transport)
                .serverInfo(LocalStatusTool.SERVER_NAME, LocalStatusTool.SERVER_VERSION)
                .instructions(LocalStatusTool.SERVER_INSTRUCTIONS)
                .tool(LocalStatusTool.tool(this.mapper),
                        (exchange, arguments) -> LocalStatusTool.handle(this.mapper, arguments))
                .strictToolNameValidation(true)
                .build();
    }

    @AfterEach
    void tearDownServerFace() {
        if (server != null) {
            server.close();
        }
    }

    /** 裸投一帧（任意字节序列），返回响应；默认启用 async（对齐真容器能力）。 */
    private MockHttpServletResponse post(String rawBody, String sessionHeader) throws Exception {
        return exchange("POST", rawBody.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                sessionHeader, true);
    }

    private MockHttpServletResponse exchange(String httpMethod, byte[] body, String sessionHeader,
                                            boolean asyncSupported) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(httpMethod, ENDPOINT);
        request.setContentType("application/json");
        request.setCharacterEncoding("UTF-8");
        request.addHeader("Host", "127.0.0.1:9090");
        request.addHeader("Origin", "http://127.0.0.1:9090");
        request.addHeader("Accept", "application/json, text/event-stream");
        request.addHeader("MCP-Protocol-Version", "2025-06-18");
        if (sessionHeader != null) {
            request.addHeader("Mcp-Session-Id", sessionHeader);
        }
        request.setAsyncSupported(asyncSupported);
        request.setContent(body);
        MockHttpServletResponse response = new MockHttpServletResponse();
        ((HttpServlet) transport).service(request, response);
        long deadline = System.currentTimeMillis() + 1500L;
        while (System.currentTimeMillis() < deadline && response.getContentAsString().isEmpty()) {
            Thread.sleep(50L);
        }
        return response;
    }

    private static String initializeFrame(int id) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"initialize\",\"params\":{"
                + "\"protocolVersion\":\"2025-06-18\",\"capabilities\":{},"
                + "\"clientInfo\":{\"name\":\"d61-raw-probe\",\"version\":\"1.0.0\"}}}";
    }

    private static String frame(int id, String method) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"" + method + "\"}";
    }

    /** 握手取会话号。 */
    private String openSession() throws Exception {
        MockHttpServletResponse response = post(initializeFrame(1), null);
        assertEquals(200, response.getStatus(), "合法 initialize 应得 200，实得=" + response.getStatus());
        String session = response.getHeader("Mcp-Session-Id");
        assertNotNull(session, "握手未回会话号，后续会话臂无从谈起");
        return session;
    }

    /** 断言消息一律限长（SDK 错误体含整段堆栈，直塞断言消息会淹没报告）。 */
    private static String brief(String text) {
        if (text == null || text.isEmpty()) {
            return "EMPTY";
        }
        String flat = text.replaceAll("\\s+", " ");
        return flat.length() <= 200 ? flat : flat.substring(0, 200) + "...";
    }

    // ---------- 载体能力本身（在册差异固化） ----------

    @Test
    @DisplayName("载体证据：async 不支持时业务面 500，开 async 后同帧 200（勿把载体当协议结论）")
    void carrierLimitIsRecorded(TestInfo info) throws Exception {
        String session = openSession();
        MockHttpServletResponse noAsync = exchange("POST",
                frame(3, "ping").getBytes(java.nio.charset.StandardCharsets.UTF_8), session, false);
        assertEquals(500, noAsync.getStatus(), "实得=" + noAsync.getStatus());
        assertTrue(noAsync.getContentAsString().contains("Async not supported"),
                "500 原因并非缺 async：" + brief(noAsync.getContentAsString()));
        MockHttpServletResponse withAsync = exchange("POST",
                frame(4, "ping").getBytes(java.nio.charset.StandardCharsets.UTF_8), session, true);
        assertEquals(200, withAsync.getStatus(), "开 async 后同请求应成功，实得=" + withAsync.getStatus());
        FaultLedger.record(info, "streamable-http·server", "容器 async 能力",
                "同一 ping 帧分别在 asyncSupported=false/true 下投",
                "false→500 Async not supported／true→200 SSE",
                "500→200", "容器侧须启用 async", "PASS");
    }

    // ---------- 层 1：服务端真构件面 ----------

    @Test
    @DisplayName("层1 基线：合法 initialize 得 200 + 会话号 + id 回填 + 版本原样协商")
    void validInitializeYieldsSession(TestInfo info) throws Exception {
        MockHttpServletResponse response = post(initializeFrame(1), null);
        assertEquals(200, response.getStatus());
        assertNotNull(response.getHeader("Mcp-Session-Id"));
        assertTrue(response.getContentAsString().contains("2025-06-18"),
                "版本未按请求协商：" + brief(response.getContentAsString()));
        Matcher matcher = ID_PATTERN.matcher(response.getContentAsString());
        assertTrue(matcher.find(), "响应缺 id 字段");
        assertEquals("1", matcher.group(1), "响应 id 与请求 id 不一致（禁自造 id）");
        FaultLedger.record(info, "streamable-http·server", "合法 initialize",
                "生产同款 servlet 面 + async", "200 + 会话号 + id 回填 + 版本 2025-06-18",
                "status=200 id=" + matcher.group(1), "无", "PASS");
    }

    @Test
    @DisplayName("层1 非 JSON 字节：400 且既有会话存活（与 stdio 面「单条坏帧即死流」对照）")
    void nonJsonBodyIsRejectedButSessionSurvives(TestInfo info) throws Exception {
        String session = openSession();
        MockHttpServletResponse rejected = post("garbage-not-json-{{{", session);
        assertEquals(400, rejected.getStatus(), "实得=" + rejected.getStatus());
        MockHttpServletResponse ping = post(frame(2, "ping"), session);
        assertEquals(200, ping.getStatus(),
                "非法帧后同会话应仍可用（HTTP 面不杀会话），实得=" + ping.getStatus());
        assertTrue(ping.getContentAsString().contains("\"result\""),
                "会话存活但无有效应答：" + brief(ping.getContentAsString()));
        FaultLedger.record(info, "streamable-http·server", "非 JSON 裸投",
                "有效会话 + 垃圾字节 → 再 ping", "400 拒绝且会话不被污染",
                "bad=400 / nextPing=200", "无", "PASS");
    }

    @Test
    @DisplayName("层1 错误体卫生（DEF-D61-02 取证）：400 体内含完整堆栈与请求原文回显")
    void errorBodyLeaksStackAndRequestEcho(TestInfo info) throws Exception {
        String session = openSession();
        String body = post("这不是JSON{{{", session).getContentAsString();
        assertTrue(body.contains("\"stackTrace\""),
                "错误体已不含 stackTrace（若已修复须同步更新本断言与报告）：" + brief(body));
        assertTrue(body.contains("这不是"), "错误体未回显请求原文（同上）：" + brief(body));
        assertFalse(body.contains("Bearer"), "错误体外泄认证头");
        for (String forbidden : List.of("jdbc:", "two_auth_principal", "SELECT ", "password")) {
            assertFalse(body.contains(forbidden), "错误体外泄业务敏感字面：" + forbidden);
        }
        FaultLedger.record(info, "streamable-http·server", "错误体内容面",
                "非 JSON 帧触发的 400 响应", "期望仅协议错误、不泄实现细节",
                "实测含 stackTrace + 请求原文回显（DEF-D61-02，本代只登记不改）",
                "须包装 transport 或 filter 改写错误体（待授权）", "FAIL→DEF");
    }

    @Test
    @DisplayName("层1 缺 jsonrpc 字段：本 SDK 面照被执行（协议宽容度实测，禁写成已拒收）")
    void missingJsonRpcFieldIsExecuted(TestInfo info) throws Exception {
        String session = openSession();
        MockHttpServletResponse response = post("{\"id\":3,\"method\":\"ping\"}", session);
        assertEquals(200, response.getStatus(), "实得=" + response.getStatus());
        assertTrue(response.getContentAsString().contains("\"id\":3"),
                "该帧未被执行则不应有 id=3 应答：" + brief(response.getContentAsString()));
        FaultLedger.record(info, "streamable-http·server", "缺 jsonrpc 字段",
                "{id,method} 无版本字段", "被执行（服务端不校验 jsonrpc）",
                "status=200 且回 id=3 应答", "如需严格校验须自建守卫", "PASS");
    }

    @Test
    @DisplayName("层1 未知 method：SSE 帧内 -32601（可判别，非 500、非静默）")
    void unknownMethodMapsToMethodNotFound(TestInfo info) throws Exception {
        String session = openSession();
        MockHttpServletResponse response = post(frame(4, "tools/teleport"), session);
        String body = response.getContentAsString();
        assertEquals(200, response.getStatus(), "实得=" + response.getStatus());
        Matcher code = CODE_PATTERN.matcher(body);
        assertTrue(code.find(), "响应未带错误码：" + brief(body));
        assertEquals("-32601", code.group(1), "未知方法错误码非 -32601，实得=" + brief(body));
        assertTrue(String.valueOf(response.getContentType()).contains("text/event-stream"),
                "响应形制非 SSE，实得 ct=" + response.getContentType());
        FaultLedger.record(info, "streamable-http·server", "未知 method",
                "tools/teleport", "JSON-RPC error -32601（SSE 帧内）",
                "code=" + code.group(1) + " ct=" + response.getContentType(), "无", "PASS");
    }

    @Test
    @DisplayName("层1 伪造会话号：404 拒绝（不静默新建会话）")
    void forgedSessionIdIsRejected(TestInfo info) throws Exception {
        openSession();
        MockHttpServletResponse response = post(frame(5, "ping"), "d61-forged-session-000");
        assertEquals(404, response.getStatus(), "伪造会话号应 404，实得=" + response.getStatus());
        FaultLedger.record(info, "streamable-http·server", "伪造 Mcp-Session-Id",
                "真实会话之外另造假号", "404 且不新建会话", "status=404",
                "重新握手取号", "PASS");
    }

    @Test
    @DisplayName("层1 缺会话头：400（有会话面须显式带号，禁裸请求搭便车）")
    void missingSessionHeaderIsRejected(TestInfo info) throws Exception {
        MockHttpServletResponse response = post(frame(6, "ping"), null);
        assertEquals(400, response.getStatus(), "实得=" + response.getStatus());
        FaultLedger.record(info, "streamable-http·server", "缺会话头",
                "带协议版本但无 Mcp-Session-Id", "400 拒绝", "status=400", "先握手", "PASS");
    }

    @Test
    @DisplayName("层1 通知帧：202 且空体（通知不占请求-应答语义）")
    void notificationYieldsAcceptedWithoutBody(TestInfo info) throws Exception {
        String session = openSession();
        MockHttpServletResponse response =
                post("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/cancelled\"}", session);
        assertEquals(202, response.getStatus(), "实得=" + response.getStatus());
        assertEquals(0, response.getContentAsByteArray().length, "202 不应带回包体");
        FaultLedger.record(info, "streamable-http·server", "通知帧",
                "notifications/cancelled 无 id", "202 + 空体", "status=202 bodyBytes=0", "无", "PASS");
    }

    @Test
    @DisplayName("层1 DELETE 终止会话：200 空体，此后同会话号一律 404")
    void deleteTerminatesSession(TestInfo info) throws Exception {
        String session = openSession();
        MockHttpServletResponse delete = exchange("DELETE", new byte[0], session, true);
        assertEquals(200, delete.getStatus(), "实得=" + delete.getStatus());
        MockHttpServletResponse after = post(frame(7, "ping"), session);
        assertEquals(404, after.getStatus(), "DELETE 后会话应失效，实得=" + after.getStatus());
        FaultLedger.record(info, "streamable-http·server", "会话终止",
                "DELETE 带有效会话号", "200 后同号 404",
                "delete=200 / ping=" + after.getStatus(), "重新握手", "PASS");
    }

    @Test
    @DisplayName("层1 GET 无会话：400（开 SSE 流须既有会话，不得凭空建流）")
    void getWithoutSessionIsRejected(TestInfo info) throws Exception {
        MockHttpServletResponse response = exchange("GET", new byte[0], null, true);
        assertEquals(400, response.getStatus(), "实得=" + response.getStatus());
        FaultLedger.record(info, "streamable-http·server", "GET 无会话",
                "开 SSE 流但未带会话号", "400 拒绝", "status=400", "先握手", "PASS");
    }

    @Test
    @DisplayName("层1 超长体：有界应答且不回显原文（200KB 填充）")
    void oversizedBodyIsBounded(TestInfo info) throws Exception {
        String session = openSession();
        String huge = "{\"jsonrpc\":\"2.0\",\"id\":8,\"method\":\"ping\",\"params\":{\"pad\":\""
                + "x".repeat(200_000) + "\"}}";
        MockHttpServletResponse response = post(huge, session);
        assertEquals(200, response.getStatus(), "实得=" + response.getStatus());
        assertTrue(response.getContentAsByteArray().length < 5_000,
                "响应体长度异常（疑似回显）：" + response.getContentAsByteArray().length);
        assertFalse(response.getContentAsString().contains("xxxx"), "响应体回显请求原文");
        FaultLedger.record(info, "streamable-http·server", "超长请求体",
                "200KB 填充体", "有界响应、零回显",
                "status=200 respBytes=" + response.getContentAsByteArray().length, "无", "PASS");
    }

    @Test
    @DisplayName("层1 非 UTF-8 字节：400 有界拒绝（不得升级 500）")
    void invalidUtf8IsRejected(TestInfo info) throws Exception {
        String session = openSession();
        byte[] broken = "{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"ping\"".getBytes(
                java.nio.charset.StandardCharsets.UTF_8);
        byte[] withBad = new byte[broken.length + 2];
        System.arraycopy(broken, 0, withBad, 0, broken.length);
        withBad[broken.length] = (byte) 0xFF;
        withBad[broken.length + 1] = (byte) 0xFE;
        MockHttpServletResponse response = exchange("POST", withBad, session, true);
        assertEquals(400, response.getStatus(), "非法编码应 400，实得=" + response.getStatus());
        FaultLedger.record(info, "streamable-http·server", "非 UTF-8 字节",
                "0xFF 0xFE 混入截断 JSON", "400 有界拒绝", "status=400", "无", "PASS");
    }

    @Test
    @DisplayName("层1 非白名单 Host／Origin：安全校验先于协议解析（421/403）")
    void disallowedHostIsRejectedBeforeParsing(TestInfo info) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", ENDPOINT);
        request.setContentType("application/json");
        request.addHeader("Host", "evil.example.com");
        request.addHeader("Origin", "http://evil.example.com");
        request.addHeader("MCP-Protocol-Version", "2025-06-18");
        request.setAsyncSupported(true);
        request.setContent(initializeFrame(10).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        MockHttpServletResponse response = new MockHttpServletResponse();
        ((HttpServlet) transport).service(request, response);
        assertTrue(response.getStatus() == 421 || response.getStatus() == 403,
                "非白名单 Host/Origin 须被拒（421/403），实得=" + response.getStatus()
                        + " body=" + brief(response.getContentAsString()));
        FaultLedger.record(info, "streamable-http·server", "非法 Host/Origin",
                "生产白名单外域名", "421/403，先于协议解析", "status=" + response.getStatus(),
                "改白名单配置", "PASS");
    }

    @Test
    @DisplayName("层1 跨传输版本面：servlet 声明 4 版、stdio 仅 1 版（ADR 论据）")
    void transportProtocolVersionSurfacesDiffer(TestInfo info) {
        List<String> servletVersions = transport.protocolVersions();
        assertEquals(List.of("2024-11-05", "2025-03-26", "2025-06-18", "2025-11-25"), servletVersions,
                "servlet 面声明版本已变，实得=" + servletVersions);
        List<String> stdioVersions = new io.modelcontextprotocol.server.transport
                .StdioServerTransportProvider(this.mapper).protocolVersions();
        assertEquals(List.of("2024-11-05"), stdioVersions,
                "stdio 面声明版本已变（若升版须同步改 ADR 与本臂），实得=" + stdioVersions);
        assertFalse(servletVersions.equals(stdioVersions),
                "两套传输的协议版本面若一致则本代结论需重估");
        FaultLedger.record(info, "跨传输对照", "protocolVersions 面",
                "servlet provider vs stdio provider", "版本集分歧",
                "servlet=4 版／stdio=1 版(2024-11-05)", "选面须按版本面差异论证（ADR 论据）", "PASS");
    }

    // ---------- 层 2：客户端解析面（反证） ----------

    @Test
    @DisplayName("层2 桩回截断 JSON：真 client 抛解析异常，不洗成成功结果")
    void clientRejectsMalformedJson(TestInfo info) throws Exception {
        try (McpLoopbackStub stub = McpLoopbackStub.start()) {
            stub.mode(McpLoopbackStub.Mode.MALFORMED_JSON);
            McpSyncClient client = bridgeClient(stub, "d61-frame-client", Duration.ofSeconds(3));
            Exception failure = assertThrows(Exception.class, client::initialize);
            client.closeGracefully();
            FaultLedger.record(info, "streamable-http·client", "截断 JSON 帧",
                    "桩回 application/json 半截体", "解析异常，非假成功",
                    failure.getClass().getSimpleName(), "重建 client", "PASS");
        }
    }

    @Test
    @DisplayName("层2 桩回 JSON-RPC error 对象：真 client 抛协议错误（错误不被吞）")
    void clientSurfacesJsonRpcError(TestInfo info) throws Exception {
        try (McpLoopbackStub stub = McpLoopbackStub.start()) {
            stub.mode(McpLoopbackStub.Mode.JSONRPC_ERROR);
            McpSyncClient client = bridgeClient(stub, "d61-frame-client2", Duration.ofSeconds(3));
            Exception failure = assertThrows(Exception.class, client::initialize);
            client.closeGracefully();
            FaultLedger.record(info, "streamable-http·client", "JSON-RPC error 帧",
                    "桩回 -32601 error 对象", "client 抛错",
                    failure.getClass().getSimpleName(), "重建 client", "PASS");
        }
    }

    @Test
    @DisplayName("层2 id 类型错配：不得被当作有效应答，且失败有界（不演化成 8s 阻塞）")
    void mismatchedIdTypeIsNotAccepted(TestInfo info) throws Exception {
        try (McpLoopbackStub stub = McpLoopbackStub.start()) {
            stub.mode(McpLoopbackStub.Mode.BAD_ID_TYPE);
            McpSyncClient client = bridgeClient(stub, "d61-frame-client3", Duration.ofMillis(1500));
            long begin = System.nanoTime();
            Exception failure = assertThrows(Exception.class, client::initialize);
            long elapsed = (System.nanoTime() - begin) / 1_000_000L;
            assertTrue(elapsed < 4000L, "错 id 应答不得演化成默认 8s 阻塞，实测=" + elapsed + "ms");
            client.closeGracefully();
            FaultLedger.record(info, "streamable-http·client", "id 类型错配",
                    "请求数字 id／应答字符串 id", "失败且有界",
                    failure.getClass().getSimpleName() + " / " + elapsed + "ms", "重建 client", "PASS");
        }
    }

    @Test
    @DisplayName("层2 业务信封（HTTP 200 + code 4001）：传输层判成功、解析层失败（S13 在册形态）")
    void businessEnvelopeIsIndistinguishableAtTransportLayer(TestInfo info) throws Exception {
        try (McpLoopbackStub stub = McpLoopbackStub.start()) {
            stub.mode(McpLoopbackStub.Mode.ENVELOPE_4001);
            McpSyncClient client = bridgeClient(stub, "d61-frame-client5", Duration.ofSeconds(3));
            Exception failure = assertThrows(Exception.class, client::initialize);
            List<McpLoopbackStub.ObservedFrame> frames = stub.frames();
            assertEquals(200, frames.get(0).status(), "桩侧确实是 HTTP 200（这正是不可判别的来源）");
            client.closeGracefully();
            FaultLedger.record(info, "streamable-http·client", "4001 业务信封",
                    "HTTP 200 + 非 JSON-RPC 体", "传输层看 200、解析层失败",
                    failure.getClass().getSimpleName() + " / frames.status=200",
                    "filter 侧 MCP 路径已改 401/403/503（分流臂）", "PASS");
        }
    }

    private static McpSyncClient bridgeClient(McpLoopbackStub stub, String name,
                                              Duration initializationTimeout) {
        return new McpClientBridgeConfiguration().d61McpSyncClient(
                stub.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), name,
                Duration.ofSeconds(2), initializationTimeout, false);
    }
}
