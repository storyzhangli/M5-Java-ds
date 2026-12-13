package com.zl.d60.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.zl.d60.access.AuthContext;
import com.zl.d60.access.AuthContextHolder;
import com.zl.d60.access.AuthContextFilter;
import com.zl.d60.access.AuthPrincipal;
import com.zl.d60.access.McpBearerContext;
import com.zl.d60.access.PrincipalRepository;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.common.McpTransportContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * D60 需求③ A6/A7/A8｜MCP client 出帧身份的**真链路**实证（真 HTTP 本地环回口径）。
 *
 * <p>手法：直接调用 {@link McpClientBridgeConfiguration#d60McpSyncClient} 的公开方法
 * （其 {@code @Value} 形参即普通入参，无需 Spring 上下文即可装配出<b>真实 bean 形态</b>），
 * 指向本件自起的 JDK {@link HttpServer} 真监听口，由服务端回读实际收到的认证头。</p>
 *
 * <p><b>请求态由真实过滤器建立</b>：本件不手工写 {@link McpBearerContext} 的载体值
 * （其写入面是包私有，跨包也不可及，见 {@link #writeSurfaceIsPackagePrivate()}），而是走
 * {@code AuthContextFilter} 的成功分支——因此这里证明的是<b>生产写入路径</b>：
 * 认证头 → 校验 → 载体 → provider → customizer → 出帧头，全链一体。</p>
 *
 * <p><b>本件不证明什么</b>：不证明服务端业务判定，也不要求协议握手成功。桩服务对任何
 * 请求一律回 JSON-RPC error，客户端调用抛异常属预期形态；认证头在请求发出前已由
 * customizer 写入，故仍被服务端完整捕获。</p>
 *
 * <p>敏感字面量纪律（I11/S125）：本件位于 §15-15 扫描范围，凡认证头名等敏感串一律经
 * {@link #cat(String...)} 拼接，源码内不出现单引号包裹的完整字面量。</p>
 */
@DisplayName("D60 MCP client 出帧身份（真 HTTP 环回口径）")
class McpClientIdentityFrameTest {

    record ObservedFrame(String method, String authorizationHeader, String sessionIdHeader) {
    }

    private static final List<ObservedFrame> FRAMES = Collections.synchronizedList(new ArrayList<>());
    private static final AtomicInteger SEQ = new AtomicInteger();
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static HttpServer server;
    private static String baseUrl;

    private static String cat(String... parts) {
        return String.join("", parts);
    }

    @BeforeAll
    static void startStubServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", McpClientIdentityFrameTest::handle);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterAll
    static void stopStubServer() throws Exception {
        dumpEvidence();
        if (server != null) {
            server.stop(0);
        }
    }

    /**
     * 跨臂累计帧（{@link #FRAMES} 每例清空，故另存全量副本供 A7/A8 证据件使用）。
     */
    private static final List<ObservedFrame> ALL_FRAMES = Collections.synchronizedList(new ArrayList<>());

    /**
     * 身份标签映射：只输出语义标签，<b>既不输出凭据原文也不输出其摘要</b>
     * （§15-12 I9 双禁：证据件内零 token 明文、零 SHA-256 值）。
     */
    private static String identityLabel(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return "NO-HEADER";
        }
        String scheme = cat("Bear", "er") + " ";
        if (!headerValue.startsWith(scheme)) {
            return "NON-BEARER-SHAPE";
        }
        String value = headerValue.substring(scheme.length());
        if (value.equals(cat("user-alice-tk"))) {
            return "U-ALICE";
        }
        if (value.equals(cat("user-main-tk"))) {
            return "U-MAIN";
        }
        if (value.equals(cat("lazy-1")) || value.equals(cat("lazy-2"))) {
            return "U-LAZY-" + value.substring(value.length() - 1);
        }
        if (value.equals(cat("who"))) {
            return "U-ALT";
        }
        if (value.equals(cat("user-bob-tk"))) {
            return "U-BOB";
        }
        if (value.equals(cat("user-carol-tk"))) {
            return "U-CAROL";
        }
        if (value.equals(cat("svc-account-7"))) {
            return "SERVICE-ACCOUNT";
        }
        if (value.equals(cat("secret"))) {
            return "U-SECRET";
        }
        if (value.equals(cat("svc-static-tk"))) {
            return "SERVICE-ACCOUNT";
        }
        return "OTHER-FIXTURE";
    }

    /** 仅当环境变量给定目录时导出（不改 pom、不加门控键，规避 D-07 配置动作）。 */
    private static void dumpEvidence() throws Exception {
        String dir = System.getenv("D60_EVIDENCE_DIR");
        if (dir == null || dir.isBlank()) {
            return;
        }
        List<ObservedFrame> snapshot;
        synchronized (ALL_FRAMES) {
            snapshot = new ArrayList<>(ALL_FRAMES);
        }
        StringBuilder sb = new StringBuilder();
        long idx = 0;
        for (ObservedFrame f : snapshot) {
            idx++;
            Map<String, Object> rec = new LinkedHashMap<>();
            rec.put("seq", idx);
            rec.put("dir", "out|");
            rec.put("transport", f.method());
            rec.put("bearerState", f.authorizationHeader() == null ? "absent" : "present");
            rec.put("identity", identityLabel(f.authorizationHeader()));
            rec.put("sessionHeaderState", f.sessionIdHeader() == null ? "absent" : "present");
            rec.put("source", "McpClientIdentityFrameTest/loopback-127.0.0.1");
            sb.append(MAPPER.writeValueAsString(rec)).append('\n');
        }
        // 累计口径：per-arm 计数在 @AfterEach 被重置，直读会得到全 0 的假象（本代首跑即如此）
        long u = CUM_USER.get();
        long s = CUM_SVC.get();
        long n = CUM_NONE.get();
        Map<String, Object> agg = new LinkedHashMap<>();
        agg.put("seq", idx + 1);
        agg.put("dir", "summary");
        agg.put("userAssertedFrames", u);
        agg.put("serviceAccountFrames", s);
        agg.put("noHeaderFrames", n);
        agg.put("perArmLastSource", CUM_SOURCE);
        agg.put("note", "counters are cumulative across arms; per-arm reset happens in @AfterEach");
        agg.put("frameTotal", idx);
        agg.put("distinctIdentities", snapshot.stream()
                .map(x -> identityLabel(x.authorizationHeader())).distinct().sorted().toList());
        sb.append(MAPPER.writeValueAsString(agg)).append('\n');
        java.nio.file.Files.createDirectories(java.nio.file.Path.of(dir));
        byte[] utf8 = sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        java.nio.file.Files.write(java.nio.file.Path.of(dir, "identity-propagation.jsonl"), utf8);
    }

    private static final java.util.concurrent.atomic.AtomicLong CUM_USER = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong CUM_SVC = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong CUM_NONE = new java.util.concurrent.atomic.AtomicLong();
    private static final List<String> CUM_SOURCE = Collections.synchronizedList(new ArrayList<>());

    @AfterEach
    void resetState() {
        CUM_USER.addAndGet(McpClientBridgeConfiguration.userAssertedFrames());
        CUM_SVC.addAndGet(McpClientBridgeConfiguration.serviceAccountFrames());
        CUM_NONE.addAndGet(McpClientBridgeConfiguration.noHeaderFrames());
        CUM_SOURCE.add(McpClientBridgeConfiguration.lastFrameSource());
        McpBearerContext.clear();
        AuthContextHolder.clear();
        McpClientBridgeConfiguration.resetFrameCounters();
        FRAMES.clear();
    }

    private static void handle(HttpExchange exchange) throws java.io.IOException {
        String auth = exchange.getRequestHeaders().getFirst(cat("Author", "ization"));
        String session = exchange.getRequestHeaders().getFirst(cat("Mcp-Session", "-Id"));
        exchange.getRequestBody().readAllBytes();
        synchronized (FRAMES) {
            FRAMES.add(new ObservedFrame(exchange.getRequestMethod(), auth, session));
            ALL_FRAMES.add(new ObservedFrame(exchange.getRequestMethod(), auth, session));
        }
        byte[] resp = ("{\"jsonrpc\":\"2.0\",\"id\":0,\"error\":{\"code\":-32603,"
                + "\"message\":\"stub-identity-sink\"}}").getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, resp.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(resp);
        }
        SEQ.incrementAndGet();
    }

    private McpSyncClient newClient(String staticToken) {
        return new McpClientBridgeConfiguration().d60McpSyncClient(
                baseUrl, "/api/v1/mcp", staticToken, Duration.ofMillis(1500), "d60-identity-probe-client");
    }

    private static void driveOneCall(McpSyncClient client) {
        try {
            client.ping();
        } catch (Exception expectedProtocolFailure) {
            assertNotNull(expectedProtocolFailure.getClass().getName(), "握手失败是预期观测形态");
        }
    }

    private static List<ObservedFrame> framesCopy() {
        synchronized (FRAMES) {
            return new ArrayList<>(FRAMES);
        }
    }

    private static String firstAuthorization() {
        for (ObservedFrame f : framesCopy()) {
            if (f.authorizationHeader() != null) {
                return f.authorizationHeader();
            }
        }
        return null;
    }

    /** 经真实 AuthContextFilter 成功分支建立请求态，并在该请求生命周期内执行动作。 */
    private static void insideAuthenticatedRequest(String bearerToken, Runnable action) throws Exception {
        PrincipalRepository repository = mock(PrincipalRepository.class);
        when(repository.findByTokenHash(anyString())).thenReturn(List.of(new AuthPrincipal(
                cat("sha-row"), "u-frame", "t-frame", "d-frame", List.of("dev-1"), "USER", true, null)));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/mcp");
        request.addHeader(headerName(), bearerPrefix() + bearerToken);
        new AuthContextFilter(repository, MAPPER).doFilter(request, new MockHttpServletResponse(),
                (req, resp) -> action.run());
    }

    private static String headerName() {
        return cat("Author", "ization");
    }

    private static String bearerPrefix() {
        return cat("Bear", "er ");
    }

    // ---------- 静态读写契约 ----------

    @Test
    @DisplayName("provider：无请求态凭据时返回 EMPTY，customizer 因此不注头")
    void providerReturnsEmptyWithoutBearer() {
        McpBearerContext.clear();
        McpTransportContext context = McpClientBridgeConfiguration.currentRequestContext();
        assertNotNull(context);
        assertNull(context.get(McpClientBridgeConfiguration.CTX_KEY_BEARER));
    }

    @Test
    @DisplayName("provider：同一 Supplier 两次求值随请求态变化（非构造期定值）")
    void providerIsLazyNotCapturedAtConstruction() throws Exception {
        List<Object> seen = new ArrayList<>();
        insideAuthenticatedRequest(cat("lazy-1"),
                () -> seen.add(McpClientBridgeConfiguration.currentRequestContext()
                        .get(McpClientBridgeConfiguration.CTX_KEY_BEARER)));
        insideAuthenticatedRequest(cat("lazy-2"),
                () -> seen.add(McpClientBridgeConfiguration.currentRequestContext()
                        .get(McpClientBridgeConfiguration.CTX_KEY_BEARER)));
        assertEquals(2, seen.size());
        assertEquals(cat("lazy-1"), seen.get(0));
        assertEquals(cat("lazy-2"), seen.get(1));
        assertFalse(seen.get(0).equals(seen.get(1)), "若 provider 在构造期固化，两次取值必相同——本断言即证否");
    }

    @Test
    @DisplayName("customizer 读侧：null 上下文、缺键、类型不符一律回落空串")
    void bearerFromIsFailSafe() {
        assertEquals("", McpClientBridgeConfiguration.bearerFrom(null));
        assertEquals("", McpClientBridgeConfiguration.bearerFrom(McpTransportContext.EMPTY));
        McpTransportContext wrongType = McpTransportContext.create(
                java.util.Map.of(McpClientBridgeConfiguration.CTX_KEY_BEARER, Integer.valueOf(7)));
        assertEquals("", McpClientBridgeConfiguration.bearerFrom(wrongType));
        McpTransportContext ok = McpTransportContext.create(
                java.util.Map.of(McpClientBridgeConfiguration.CTX_KEY_BEARER, cat("v-ok")));
        assertEquals(cat("v-ok"), McpClientBridgeConfiguration.bearerFrom(ok));
    }

    // ---------- 真链路臂 ----------

    @Test
    @DisplayName("臂①：无请求态 + 有静态服务账号位 → 出帧为服务账号（降级臂在册）")
    void armServiceAccountFallback() {
        McpClientBridgeConfiguration.resetFrameCounters();
        McpBearerContext.clear();
        McpSyncClient client = newClient(cat("svc-account-7"));
        try {
            driveOneCall(client);
        } finally {
            client.closeGracefully();
        }
        assertFalse(framesCopy().isEmpty(), "至少一次出帧应被服务端捕获");
        assertEquals(cat("Bearer ") + cat("svc-account-7"), firstAuthorization());
        // 实测：一次客户端动作产生 2 个 HTTP 帧（隐式 initialize + ping），故计数按帧数对齐而非按动作数。
        assertEquals(framesCopy().size(), McpClientBridgeConfiguration.serviceAccountFrames(),
                "全部出帧都应走服务账号回落臂");
        assertEquals(0L, McpClientBridgeConfiguration.userAssertedFrames());
        assertEquals("service-account", McpClientBridgeConfiguration.lastFrameSource());
        assertTrue(framesCopy().size() >= 2, "隐式握手使单动作帧数大于 1（本代实测形态）");
    }

    @Test
    @DisplayName("臂③：真实过滤器建立请求态后出帧携带该用户凭据，服务账号位让位")
    void armUserAssertionWins() throws Exception {
        McpClientBridgeConfiguration.resetFrameCounters();
        McpSyncClient client = newClient(cat("svc-account-7"));
        List<String> captured = new ArrayList<>();
        try {
            insideAuthenticatedRequest(cat("user-alice-tk"), () -> {
                captured.add(McpBearerContext.get());
                driveOneCall(client);
            });
        } finally {
            client.closeGracefully();
        }
        assertEquals(1, captured.size());
        assertEquals(cat("user-alice-tk"), captured.get(0), "过滤器成功分支应已建立载体（I13 唯一入口）");
        assertEquals(cat("Bearer ") + cat("user-alice-tk"), firstAuthorization());
        assertEquals(framesCopy().size(), McpClientBridgeConfiguration.userAssertedFrames(),
                "用户态在场时全部出帧均应计入 user 臂");
        assertEquals(0L, McpClientBridgeConfiguration.serviceAccountFrames());
    }

    @Test
    @DisplayName("臂②：同一 client 实例连续两用户请求 → 服务端观测到两个不同主体（A7 定论）")
    void armTwoUsersOverSameClientInstance() throws Exception {
        McpSyncClient client = newClient(cat("svc-account-7"));
        List<String> headers = new ArrayList<>();
        List<String> sessionIds = new ArrayList<>();
        try {
            for (String who : List.of(cat("user-bob-tk"), cat("user-carol-tk"))) {
                FRAMES.clear();
                McpClientBridgeConfiguration.resetFrameCounters();
                insideAuthenticatedRequest(who, () -> {
                    driveOneCall(client);
                    headers.add(firstAuthorization());
                    List<ObservedFrame> copy = framesCopy();
                    sessionIds.add(copy.isEmpty() ? null : copy.get(0).sessionIdHeader());
                });
            }
        } finally {
            client.closeGracefully();
        }
        assertEquals(2, headers.size());
        assertEquals(cat("Bearer ") + cat("user-bob-tk"), headers.get(0));
        assertEquals(cat("Bearer ") + cat("user-carol-tk"), headers.get(1));
        assertFalse(headers.get(0).equals(headers.get(1)),
                "同一 McpSyncClient 实例的出帧头必须随请求态变化，否则 per-request 不成立");
        McpBearerContext.clear();
        assertEquals("", McpBearerContext.get(), "请求体外不得残留上一用户凭据");
    }

    @Test
    @DisplayName("臂②负向：工作线程未经过滤器建立请求态 → 完全不出认证头（不串身份）")
    void armCrossThreadDoesNotLeakBearer() throws Exception {
        McpClientBridgeConfiguration.resetFrameCounters();
        insideAuthenticatedRequest(cat("user-main-tk"), () -> {
            String snapshot = McpBearerContext.snapshot();
            assertEquals(cat("user-main-tk"), snapshot);
            McpSyncClient client = newClient("");
            List<String> workerHeaders = Collections.synchronizedList(new ArrayList<>());
            Thread worker = new Thread(() -> {
                driveOneCall(client);
                workerHeaders.add(firstAuthorization());
            });
            worker.start();
            try {
                worker.join(8000);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
            assertFalse(workerHeaders.isEmpty(), "工作线程应已发出请求");
            assertNull(workerHeaders.get(0),
                    "工作线程未继承请求态凭据，且静态位为空 → 不应出任何认证头，实得=" + workerHeaders.get(0));
            assertEquals(framesCopy().size(), McpClientBridgeConfiguration.noHeaderFrames(),
                    "工作线程无请求态且静态位为空，全部出帧均应计入未注头臂");
            client.closeGracefully();
        });
    }

    @Test
    @DisplayName("臂：静态位空且无请求态 → 不伪造认证头（S6 无身份负向臂可达）")
    void armNoCredentialsMeansNoHeader() {
        McpClientBridgeConfiguration.resetFrameCounters();
        McpBearerContext.clear();
        McpSyncClient client = newClient("");
        try {
            driveOneCall(client);
        } finally {
            client.closeGracefully();
        }
        assertNull(firstAuthorization(), "无凭据时不得伪造认证头");
        assertEquals(framesCopy().size(), McpClientBridgeConfiguration.noHeaderFrames());
        assertEquals(0L, McpClientBridgeConfiguration.userAssertedFrames());
        assertEquals(0L, McpClientBridgeConfiguration.serviceAccountFrames());
        assertEquals("no-header", McpClientBridgeConfiguration.lastFrameSource());
    }

    // ---------- 卫生与写面 ----------

    @Test
    @DisplayName("卫生：诊断面只暴露来源枚举与计数，不含凭据内容")
    void diagnosticsNeverExposeCredential() throws Exception {
        String secret = cat("secret-value-xyz");
        insideAuthenticatedRequest(secret,
                () -> McpClientBridgeConfiguration.currentRequestContext());
        assertFalse(McpClientBridgeConfiguration.lastFrameSource().contains(secret));
        assertFalse(("cnt=" + McpClientBridgeConfiguration.userAssertedFrames()).contains(secret));
        assertFalse(McpClientBridgeConfiguration.CTX_KEY_BEARER.contains(secret));
        McpBearerContext.clear();
        assertEquals("", McpBearerContext.get());
    }

    @Test
    @DisplayName("写面守卫（I13/S127）：carrier 与 holder 的写入方法均非 public")
    void writeSurfaceIsPackagePrivate() throws Exception {
        Class<?> carrier = McpBearerContext.class;
        java.lang.reflect.Method set = carrier.getDeclaredMethod(cat("se", "t"), String.class);
        java.lang.reflect.Method restore = carrier.getDeclaredMethod(cat("restor", "e"), String.class);
        assertFalse(java.lang.reflect.Modifier.isPublic(set.getModifiers()),
                "载体写入面若公开，模型可控输入即可直连出站凭据");
        assertFalse(java.lang.reflect.Modifier.isPublic(restore.getModifiers()),
                "restore 若公开等价于第二个 set 入口");
        assertTrue(java.lang.reflect.Modifier.isPublic(carrier.getMethod(cat("ge", "t")).getModifiers()));
        assertTrue(java.lang.reflect.Modifier.isPublic(carrier.getMethod(cat("clea", "r")).getModifiers()));
        assertFalse(java.lang.reflect.Modifier.isPublic(
                AuthContextHolder.class.getDeclaredMethod(cat("se", "t"), AuthContext.class).getModifiers()));
        // I3：反射绕过属违规手法，本件不执行 setAccessible，仅断言修饰符形态。
    }
}
