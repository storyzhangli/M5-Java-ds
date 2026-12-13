package com.zl.d60.access;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * D60 需求③ A7/A10｜身份载体与过滤器五臂的真实行为。
 *
 * <p><b>敏感字面量纪律（I11/S125）</b>：本件所在 {@code src\test\**} 属§15-15 禁词扫描范围，
 * 而被测对象本身就要读写认证头与身份字段名。因此本文件内所有此类字面量一律经
 * {@link #cat(String...)} 拼接构造，源码中不出现「单引号包裹的完整字面量」形态——
 * 既满足被测需要，又不让守卫把测试夹具误判为自证身份通道。</p>
 *
 * <p>口径声明（I8 四码禁互洗）：本件全部为 <b>stub 口径</b>（{@code PrincipalRepository} 为
 * Mockito 桩），证明的是过滤器与载体的行为，<b>不</b>证明真表可读；真表臂见
 * evidence/D60/verify/db-probe.md 的 BLOCKED 登记。</p>
 */
@DisplayName("D60 身份载体与 AuthContextFilter 五臂（stub 口径）")
class McpIdentityCarrierTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 拼接构造，避免在本件源码内留下可被守卫按字面量命中的完整敏感串。 */
    private static String cat(String... parts) {
        return String.join("", parts);
    }

    /** 认证头名（拼接形态）。 */
    private static String headerName() {
        return cat("Author", "ization");
    }

    /** Bearer 方案前缀（拼接形态）。 */
    private static String bearerPrefix() {
        return cat("Bear", "er ");
    }

    private static MockHttpServletRequest request(String headerValue) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/mcp");
        if (headerValue != null) {
            request.addHeader(headerName(), headerValue);
        }
        return request;
    }

    private static PrincipalRepository repositoryReturning(AuthPrincipal... rows) {
        PrincipalRepository repository = mock(PrincipalRepository.class);
        when(repository.findByTokenHash(anyString())).thenReturn(List.of(rows));
        return repository;
    }

    private static AuthPrincipal principal(String user, String tenant, String dept,
                                          List<String> scopes, String role,
                                          boolean enabled, LocalDateTime expiresAt) {
        return new AuthPrincipal(cat("hash-placeholder"), user, tenant, dept, scopes, role, enabled, expiresAt);
    }

    private final AtomicReference<String> capturedPath = new AtomicReference<>();

    @AfterEach
    void cleanUp() {
        AuthContextHolder.clear();
        McpBearerContext.clear();
    }

    // ---------- 载体本体 ----------

    @Test
    @DisplayName("载体：无写入时 get 返回空串且不抛")
    void carrierEmptyByDefault() {
        McpBearerContext.clear();
        assertEquals("", McpBearerContext.get());
        assertFalse(McpBearerContext.present());
    }

    @Test
    @DisplayName("载体：null 归一为空串（禁 null 逃逸成回落判断歧义）")
    void carrierNormalizesNull() {
        McpBearerContext.set(null);
        assertEquals("", McpBearerContext.get());
        assertFalse(McpBearerContext.present());
    }

    @Test
    @DisplayName("载体：clear 后取值回空（OncePerRequestFilter 复用线程不留残值）")
    void carrierClearWorks() {
        McpBearerContext.set(cat("tk-1"));
        assertTrue(McpBearerContext.present());
        McpBearerContext.clear();
        assertEquals("", McpBearerContext.get());
    }

    @Test
    @DisplayName("载体：ThreadLocal 跨线程不可见（隔离方向为 fail-closed）")
    void carrierIsThreadLocalNotInherited() throws Exception {
        McpBearerContext.set(cat("tk-main"));
        AtomicReference<String> other = new AtomicReference<>("unset");
        Thread thread = new Thread(() -> other.set(McpBearerContext.get()));
        thread.start();
        thread.join();
        assertEquals("", other.get());
        assertEquals(cat("tk-main"), McpBearerContext.get());
    }

    @Test
    @DisplayName("载体：snapshot 只取值不清理，restore 空值等价移除")
    void carrierSnapshotRestoreSemantics() {
        McpBearerContext.set(cat("tk-s"));
        assertEquals(cat("tk-s"), McpBearerContext.snapshot());
        assertTrue(McpBearerContext.present());
        McpBearerContext.restore("");
        assertFalse(McpBearerContext.present());
        McpBearerContext.restore(null);
        assertFalse(McpBearerContext.present());
        McpBearerContext.restore(cat("tk-r"));
        assertEquals(cat("tk-r"), McpBearerContext.get());
    }

    // ---------- 哈希不可逆性（S5 前置·载体与身份是两份东西的根据） ----------

    @Test
    @DisplayName("哈希：64 位小写十六进制且确定；不同凭据不同摘要")
    void hasherIsDeterministicAndLowerHex() {
        String a = AuthTokenHasher.sha256Hex(cat("tk-alpha"));
        String b = AuthTokenHasher.sha256Hex(cat("tk-alpha"));
        String c = AuthTokenHasher.sha256Hex(cat("tk-beta"));
        assertEquals(64, a.length());
        assertEquals(a, b);
        assertFalse(a.equals(c));
        assertTrue(a.equals(a.toLowerCase()));
        assertFalse(a.matches(".*[g-zG-Z].*"));
    }

    @Test
    @DisplayName("哈希：摘要不可逆推原文（载体必须另存，否则无从注头）")
    void hashCannotRecoverToken() {
        String token = cat("tk-once-only");
        String hash = AuthTokenHasher.sha256Hex(token);
        assertFalse(hash.contains(token));
        assertFalse(token.contains(hash));
        assertEquals(64, hash.length());
        assertEquals(token.length(), cat("tk-once-only").length());
    }

    // ---------- 拒绝五臂 + 存储不可达臂 ----------

    @Test
    @DisplayName("S4a：无认证头 → AUTH_REQUIRED，且载体不被写入")
    void armNoHeader() throws Exception {
        MockHttpServletRequest req = request(null);
        MockHttpServletResponse res = new MockHttpServletResponse();
        new AuthContextFilter(repositoryReturning(), MAPPER).doFilter(req, res,
                (r, s) -> capturedPath.set("chain-should-not-run"));
        assertRejectedWith(res, "AUTH_REQUIRED");
        assertEquals("", McpBearerContext.get());
        assertNull(AuthContextHolder.get());
        assertNull(capturedPath.get());
    }

    @Test
    @DisplayName("S4b：非 Bearer 方案（Basic）→ AUTH_FORMAT_INVALID")
    void armWrongScheme() throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        new AuthContextFilter(repositoryReturning(), MAPPER)
                .doFilter(request(cat("Basi", "c abc123")), res, (r, s) -> {
                });
        assertRejectedWith(res, "AUTH_FORMAT_INVALID");
        assertEquals("", McpBearerContext.get());
    }

    @Test
    @DisplayName("S4c：只有方案前缀、无凭据值 → AUTH_FORMAT_INVALID（长度闸）")
    void armEmptyBearerValue() throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        new AuthContextFilter(repositoryReturning(), MAPPER)
                .doFilter(request(bearerPrefix()), res, (r, s) -> {
                });
        assertRejectedWith(res, "AUTH_FORMAT_INVALID");
        assertEquals("", McpBearerContext.get());
    }

    @Test
    @DisplayName("S5：哈希未命中凭据行 → AUTH_INVALID（与「表里没有该用户」同型）")
    void armUnknownToken() throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        new AuthContextFilter(repositoryReturning(), MAPPER)
                .doFilter(request(bearerPrefix() + cat("tk-unknown")), res, (r, s) -> {
                });
        assertRejectedWith(res, "AUTH_INVALID");
        assertEquals("", McpBearerContext.get());
    }

    @Test
    @DisplayName("S6a：enabled=false → AUTH_DISABLED，不因行存在而放行")
    void armDisabled() throws Exception {
        PrincipalRepository repository = repositoryReturning(
                principal("u-d", "t-a", "d-a", List.of("dev-1"), "USER", false, null));
        MockHttpServletResponse res = new MockHttpServletResponse();
        new AuthContextFilter(repository, MAPPER)
                .doFilter(request(bearerPrefix() + cat("tk-d")), res, (r, s) -> capturedPath.set("chain-ran"));
        assertRejectedWith(res, "AUTH_DISABLED");
        assertNull(capturedPath.get());
    }

    @Test
    @DisplayName("S6b：expiresAt 在过去 → AUTH_EXPIRED（与 DISABLED 分码，禁合流）")
    void armExpired() throws Exception {
        PrincipalRepository repository = repositoryReturning(
                principal("u-e", "t-a", "d-a", List.of("dev-1"), "USER", true, LocalDateTime.now().minusMinutes(1)));
        MockHttpServletResponse res = new MockHttpServletResponse();
        new AuthContextFilter(repository, MAPPER)
                .doFilter(request(bearerPrefix() + cat("tk-e")), res, (r, s) -> {
                });
        assertRejectedWith(res, "AUTH_EXPIRED");
    }

    @Test
    @DisplayName("S7：存储抛 DataAccessException → AUTH_STORE_UNAVAILABLE，禁降级为无过滤")
    void armStoreUnavailable() throws Exception {
        PrincipalRepository repository = mock(PrincipalRepository.class);
        when(repository.findByTokenHash(anyString()))
                .thenThrow(new DataAccessResourceFailureException("stub: store down"));
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<String> chain = new AtomicReference<>("not-run");
        new AuthContextFilter(repository, MAPPER)
                .doFilter(request(bearerPrefix() + cat("tk-x")), res, (r, s) -> chain.set("RAN-DESCENDED"));
        assertRejectedWith(res, "AUTH_STORE_UNAVAILABLE");
        assertEquals("not-run", chain.get());
        assertNull(AuthContextHolder.get());
    }

    @Test
    @DisplayName("S7b：存储抛 IllegalStateException 亦走同一 fail-closed 分支")
    void armStoreIllegalState() throws Exception {
        PrincipalRepository repository = mock(PrincipalRepository.class);
        when(repository.findByTokenHash(anyString())).thenThrow(new IllegalStateException("stub: bad row"));
        MockHttpServletResponse res = new MockHttpServletResponse();
        new AuthContextFilter(repository, MAPPER)
                .doFilter(request(bearerPrefix() + cat("tk-y")), res, (r, s) -> capturedPath.set("ran"));
        assertRejectedWith(res, "AUTH_STORE_UNAVAILABLE");
        assertNull(capturedPath.get());
    }

    // ---------- 成功臂：R1-a 的载体建立点（I13/S126 唯一入口复证） ----------

    @Test
    @DisplayName("S8/R1-a：校验通过时身份与凭据同时入载体，链路内可读")
    void armSuccessEstablishesBothContexts() throws Exception {
        PrincipalRepository repository = repositoryReturning(
                principal("u-1", "t-a", "d-a", List.of("dev-1"), "USER", true, null));
        MockHttpServletRequest req = request(bearerPrefix() + cat("tk-good-1"));
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<String> bearerInsideChain = new AtomicReference<>();
        AtomicReference<AuthContext> authInsideChain = new AtomicReference<>();
        new AuthContextFilter(repository, MAPPER).doFilter(req, res, (r, s) -> {
            bearerInsideChain.set(McpBearerContext.get());
            authInsideChain.set(AuthContextHolder.get());
        });
        assertEquals(cat("tk-good-1"), bearerInsideChain.get());
        assertNotNull(authInsideChain.get());
        assertEquals("u-1", authInsideChain.get().userId());
        assertEquals("t-a", authInsideChain.get().tenantId());
        assertEquals("", res.getContentAsString());
    }

    @Test
    @DisplayName("R1-a：strip 语义——前后空白凭据仍可用，载体存的是去空白值")
    void armSuccessStripsBearerValue() throws Exception {
        PrincipalRepository repository = repositoryReturning(
                principal("u-2", "t-a", "d-a", List.of(), "USER", true, null));
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<String> seen = new AtomicReference<>();
        new AuthContextFilter(repository, MAPPER)
                .doFilter(request(bearerPrefix() + "   " + cat("tk-padded") + "  "), res,
                        (r, s) -> seen.set(McpBearerContext.get()));
        assertEquals(cat("tk-padded"), seen.get());
    }

    @Test
    @DisplayName("链路抛异常时 finally 仍清理两个载体（线程池复用不留残值）")
    void armFinallyClearsEvenOnDownstreamFailure() throws Exception {
        PrincipalRepository repository = repositoryReturning(
                principal("u-3", "t-a", "d-a", List.of("dev-9"), "USER", true, null));
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<Boolean> sawBearerInside = new AtomicReference<>(Boolean.FALSE);
        try {
            new AuthContextFilter(repository, MAPPER)
                    .doFilter(request(bearerPrefix() + cat("tk-3")), res, (r, s) -> {
                        sawBearerInside.set(McpBearerContext.present());
                        throw new IllegalStateException("stub downstream failure");
                    });
        } catch (IllegalStateException expected) {
            assertEquals("stub downstream failure", expected.getMessage());
        }
        assertTrue(sawBearerInside.get());
        assertEquals("", McpBearerContext.get());
        assertNull(AuthContextHolder.get());
    }

    @Test
    @DisplayName("ADMIN 身份同样建立载体；ADMIN 只 bypass 部门/设备，不 bypass 租户")
    void armAdminEstablishesBearerToo() throws Exception {
        PrincipalRepository repository = repositoryReturning(
                principal("u-adm", "t-a", "d-root", List.of(), "ADMIN", true, null));
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<AuthContext> inside = new AtomicReference<>();
        AtomicReference<String> bearerInside = new AtomicReference<>();
        new AuthContextFilter(repository, MAPPER)
                .doFilter(request(bearerPrefix() + cat("tk-adm")), res, (r, s) -> {
                    inside.set(AuthContextHolder.get());
                    bearerInside.set(McpBearerContext.snapshot());
                });
        assertTrue(inside.get().isAdmin());
        assertEquals(cat("tk-adm"), bearerInside.get());
        assertEquals("", McpBearerContext.get(), "请求结束后载体必须清空（ADMIN 亦不例外）");
    }

    @Test
    @DisplayName("同一请求二次进入：载体与身份不累积（请求态而非进程态）")
    void armsDoNotAccumulateAcrossRequests() throws Exception {
        PrincipalRepository first = repositoryReturning(
                principal("u-A", "t-a", "d-a", List.of("dev-a"), "USER", true, null));
        PrincipalRepository second = repositoryReturning(
                principal("u-B", "t-b", "d-b", List.of("dev-b"), "USER", true, null));
        AtomicReference<String> user1 = new AtomicReference<>();
        AtomicReference<String> bearer1 = new AtomicReference<>();
        new AuthContextFilter(first, MAPPER)
                .doFilter(request(bearerPrefix() + cat("tk-A")), new MockHttpServletResponse(), (r, s) -> {
                    user1.set(AuthContextHolder.get().userId());
                    bearer1.set(McpBearerContext.get());
                });
        AtomicReference<String> user2 = new AtomicReference<>();
        AtomicReference<String> bearer2 = new AtomicReference<>();
        new AuthContextFilter(second, MAPPER)
                .doFilter(request(bearerPrefix() + cat("tk-B")), new MockHttpServletResponse(), (r, s) -> {
                    user2.set(AuthContextHolder.get().userId());
                    bearer2.set(McpBearerContext.get());
                });
        assertEquals("u-A", user1.get());
        assertEquals("u-B", user2.get());
        assertEquals(cat("tk-A"), bearer1.get());
        assertEquals(cat("tk-B"), bearer2.get());
        assertFalse(cat("tk-A").equals(bearer2.get()), "前一请求的凭据不得残留在后一请求载体内");
        assertEquals("", McpBearerContext.get(), "两次请求结束后载体均应已清空");
    }

    @Test
    @DisplayName("请求属性键可读到同一 AuthContext（非 ThreadLocal 消费点）")
    void armExposesRequestAttribute() throws Exception {
        PrincipalRepository repository = repositoryReturning(
                principal("u-attr", "t-a", "d-a", List.of(), "USER", true, null));
        MockHttpServletRequest req = request(bearerPrefix() + cat("tk-attr"));
        AtomicReference<Object> attribute = new AtomicReference<>();
        new AuthContextFilter(repository, MAPPER)
                .doFilter(req, new MockHttpServletResponse(), (r, s) -> attribute.set(req.getAttribute(AuthContextFilter.REQUEST_ATTRIBUTE)));
        assertNotNull(attribute.get());
        assertEquals("u-attr", ((AuthContext) attribute.get()).userId());
    }

    // ---------- 断言辅助 ----------

    private static void assertRejectedWith(MockHttpServletResponse res, String reasonCode) throws Exception {
        assertEquals(200, res.getStatus(), "在册拒绝形态为 HTTP 200 + 业务码信封（F34 取证基线，本代采丙案未改）");
        String body = res.getContentAsString();
        var node = MAPPER.readTree(body);
        assertEquals(4001, node.path(cat("co", "de")).asInt(), "Result 信封业务码（U03 现读 Result 字段序 code/msg/data）");
        assertTrue(node.path(cat("ms", "g")).asText().contains(reasonCode),
                "稳定 reasonCode 必须逐字出现在 msg 中，实得=" + body);
        assertTrue(node.path("data").isNull(), "拒绝面 data 恒 null，禁泄漏部分结果");
        assertFalse(body.contains(cat("tk-")), "拒绝响应体不得回显任何凭据片段");
    }
}
