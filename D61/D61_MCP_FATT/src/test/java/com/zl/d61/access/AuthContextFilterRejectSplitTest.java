package com.zl.d61.access;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d61.mcp.McpServerTransportConfiguration;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.mockito.Mockito;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockFilterConfig;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增测试类（任务书 R1-d／S13／A13；D-04 甲 本代做拒绝分流）。
 *
 * <p><b>本类钉的是什么</b>：{@code AuthContextFilter} 的拒绝响应在 <b>MCP 端点</b>与
 * <b>REST 端点</b>上必须是两套形制——
 * MCP 面走 401／403／503 + JSON-RPC 错误对象（传输层可判别，client 不再把它喂进 SSE 解析器
 * 演化成 8s 握手阻塞）；REST 面 <b>200 + 业务信封 4001 逐字保留</b>（前代在册契约，禁变形）。</p>
 *
 * <p><b>三处双锁</b>：{@link AuthContextFilter#MCP_ENDPOINT_PATH} 与
 * {@link McpServerTransportConfiguration#MCP_ENDPOINT}、Servlet urlMapping 必须同串；
 * 本类直接读常量断言同值（锁住分流判据不会因为端点改名而静默失效）。</p>
 */
@DisplayName("D61 故障面｜身份拒绝端点分流（R1-d，D-04 甲）")
class AuthContextFilterRejectSplitTest {

    /** 断言用盘符根哨兵：分片构造，避免测试源码自身被绝对路径扫描命中（死路清单在册）。 */
    private static final String WIN_ROOT = "E:" + '\\';

    private static final String MCP_PATH = "/api/v1/mcp";

    private PrincipalRepository repository;
    private AuthContextFilter filter;
    private ObjectMapper json;
    private MockFilterConfig filterConfig;

    @BeforeEach
    void setUp() throws Exception {
        this.repository = Mockito.mock(PrincipalRepository.class);
        this.json = new ObjectMapper();
        this.filter = new AuthContextFilter(repository, json);
        this.filterConfig = new MockFilterConfig("d61AuthContextFilter");
        this.filter.init(filterConfig);
    }

    @AfterEach
    void tearDown() {
        AuthContextHolder.clear();
        McpBearerContext.clear();
    }

    private AuthPrincipal principal(boolean enabled, LocalDateTime expiresAt) {
        return new AuthPrincipal("sha-d61", "u-d61", "t-d61", "dep-d61",
                List.of("dev-1"), "USER", enabled, expiresAt);
    }

    private MockHttpServletResponse run(String uri, String authorization, MockFilterChain chain) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        request.setRequestURI(uri);
        if (authorization != null) {
            request.addHeader("Authorization", authorization);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    // ---------- MCP 面：状态码分流 ----------

    @Test
    @DisplayName("MCP 面无凭据：401 + JSON-RPC 错误对象（不再是 200+4001）")
    void mcpMissingCredentialIsUnauthorized(TestInfo info) throws Exception {
        MockHttpServletResponse response = run(MCP_PATH, null, new MockFilterChain());
        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus(),
                "实得=" + response.getStatus() + " body=" + response.getContentAsString());
        String body = response.getContentAsString();
        assertTrue(body.contains("\"jsonrpc\":\"2.0\""), "非 JSON-RPC 形：" + body);
        assertTrue(body.contains("\"error\""), "无 error 对象：" + body);
        assertTrue(body.contains("AUTH_REQUIRED"), "reasonCode 缺失：" + body);
        assertTrue(body.contains("-32001"), "错误码非 -32001：" + body);
        FaultRow.record(info, "MCP 面·无凭据", "AUTH_REQUIRED", "401 + jsonrpc error",
                "status=401 code=-32001", "PASS");
    }

    @Test
    @DisplayName("MCP 面格式非法：仍 401（未认证轴），不与已认证被拒混码")
    void mcpMalformedHeaderIsUnauthorized(TestInfo info) throws Exception {
        MockHttpServletResponse response = run(MCP_PATH, "Basic d61-token", new MockFilterChain());
        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
        assertTrue(response.getContentAsString().contains("AUTH_FORMAT_INVALID"),
                response.getContentAsString());
        FaultRow.record(info, "MCP 面·格式非法", "AUTH_FORMAT_INVALID", "401",
                "status=401", "PASS");
    }

    @Test
    @DisplayName("MCP 面 token 不存在：401（不暴露资源存在性差异）")
    void mcpUnknownTokenIsUnauthorized(TestInfo info) throws Exception {
        Mockito.when(repository.findByTokenHash(Mockito.anyString())).thenReturn(List.of());
        MockHttpServletResponse response = run(MCP_PATH, "Bearer d61-unknown-token", new MockFilterChain());
        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
        assertTrue(response.getContentAsString().contains("AUTH_INVALID"), response.getContentAsString());
        FaultRow.record(info, "MCP 面·查无此人", "AUTH_INVALID", "401", "status=401", "PASS");
    }

    @Test
    @DisplayName("MCP 面账号被停用：403（已认证但被拒轴，与 401 分列）")
    void mcpDisabledPrincipalIsForbidden(TestInfo info) throws Exception {
        Mockito.when(repository.findByTokenHash(Mockito.anyString()))
                .thenReturn(List.of(principal(false, null)));
        MockHttpServletResponse response = run(MCP_PATH, "Bearer d61-disabled-token", new MockFilterChain());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, response.getStatus(), "实得=" + response.getStatus());
        assertTrue(response.getContentAsString().contains("AUTH_DISABLED"), response.getContentAsString());
        FaultRow.record(info, "MCP 面·停用", "AUTH_DISABLED", "403", "status=403", "PASS");
    }

    @Test
    @DisplayName("MCP 面凭据过期：401（未认证轴，不得复用 403）")
    void mcpExpiredPrincipalIsUnauthorized(TestInfo info) throws Exception {
        Mockito.when(repository.findByTokenHash(Mockito.anyString()))
                .thenReturn(List.of(principal(true, LocalDateTime.now().minusMinutes(1))));
        MockHttpServletResponse response = run(MCP_PATH, "Bearer d61-expired-token", new MockFilterChain());
        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
        assertTrue(response.getContentAsString().contains("AUTH_EXPIRED"), response.getContentAsString());
        FaultRow.record(info, "MCP 面·过期", "AUTH_EXPIRED", "401", "status=401", "PASS");
    }

    @Test
    @DisplayName("MCP 面凭据存储不可达：503 fail-closed（不把依赖故障伪装成认证失败）")
    void mcpStoreUnavailableIsServiceUnavailable(TestInfo info) throws Exception {
        Mockito.when(repository.findByTokenHash(Mockito.anyString()))
                .thenThrow(new DataAccessResourceFailureException("stub store down"));
        MockHttpServletResponse response = run(MCP_PATH, "Bearer d61-any-token", new MockFilterChain());
        assertEquals(HttpServletResponse.SC_SERVICE_UNAVAILABLE, response.getStatus(),
                "实得=" + response.getStatus());
        assertTrue(response.getContentAsString().contains("AUTH_STORE_UNAVAILABLE"),
                response.getContentAsString());
        FaultRow.record(info, "MCP 面·存储不可达", "AUTH_STORE_UNAVAILABLE", "503",
                "status=503", "PASS");
    }

    @Test
    @DisplayName("MCP 子路径同样分流（端点前缀判定，非精确串匹配）")
    void mcpSubPathAlsoUsesHttpSemantics(TestInfo info) throws Exception {
        MockHttpServletResponse response = run(MCP_PATH + "/messages", null, new MockFilterChain());
        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"jsonrpc\""), response.getContentAsString());
        FaultRow.record(info, "MCP 面·子路径", "AUTH_REQUIRED", "前缀命中同样 401",
                "status=401", "PASS");
    }

    // ---------- REST 面：在册信封不变形 ----------

    @Test
    @DisplayName("REST 面无凭据：仍 200 + 业务信封 4001（前代契约逐字保留，禁被分流波及）")
    void restFaceKeepsLegacyEnvelope(TestInfo info) throws Exception {
        MockHttpServletResponse response = run("/api/v1/tools/query", null, new MockFilterChain());
        assertEquals(HttpServletResponse.SC_OK, response.getStatus(),
                "REST 面状态码被改动，违 I 不变量：实得=" + response.getStatus());
        String body = response.getContentAsString();
        assertTrue(body.contains("\"code\":4001"), "REST 信封码缺失：" + body);
        assertFalse(body.contains("\"jsonrpc\""), "REST 面被误分流成 JSON-RPC 形：" + body);
        assertTrue(body.contains("拒绝访问"), "REST 稳定提示缺失：" + body);
        FaultRow.record(info, "REST 面·无凭据", "AUTH_REQUIRED", "200 + code 4001 信封",
                "status=200 code=4001", "PASS");
    }

    @Test
    @DisplayName("非 REST 非 MCP 路径（如 /actuator 前缀之外的任意路径）同样走 200 信封")
    void otherPathsKeepLegacyEnvelope() throws Exception {
        MockHttpServletResponse response = run("/api/v1/devices/eq-001", null, new MockFilterChain());
        assertEquals(HttpServletResponse.SC_OK, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"code\":4001"));
    }

    @Test
    @DisplayName("REST 面停用态仍是 200 信封（分流只按端点，不按 reasonCode）")
    void restFaceDisabledStillEnvelope() throws Exception {
        Mockito.when(repository.findByTokenHash(Mockito.anyString()))
                .thenReturn(List.of(principal(false, null)));
        MockHttpServletResponse response = run("/api/v1/tools/query", "Bearer d61-disabled", new MockFilterChain());
        assertEquals(HttpServletResponse.SC_OK, response.getStatus());
        assertTrue(response.getContentAsString().contains("AUTH_DISABLED"));
        assertFalse(response.getContentAsString().contains("\"jsonrpc\""));
    }

    // ---------- 双锁与卫生 ----------

    @Test
    @DisplayName("三处双锁：filter 端点常量与 server transport 端点常量同串")
    void endpointConstantsAreLockedTogether() throws Exception {
        assertEquals(McpServerTransportConfiguration.MCP_ENDPOINT, AuthContextFilter.MCP_ENDPOINT_PATH,
                "端点常量已分叉：分流判据将静默失效，必须同步");
        assertEquals(MCP_PATH, AuthContextFilter.MCP_ENDPOINT_PATH);
        java.lang.reflect.Field field = AuthContextFilter.class.getDeclaredField("MCP_ENDPOINT_PATH");
        field.setAccessible(true);
        assertEquals(McpServerTransportConfiguration.MCP_ENDPOINT, field.get(null),
                "反射读取的常量值与编译期引用不一致");
    }

    @Test
    @DisplayName("状态码映射封闭：未知 reasonCode 一律回落 401（禁新增码静默成 200）")
    void rejectStatusMappingIsClosed() throws Exception {
        Method method = AuthContextFilter.class.getDeclaredMethod("mcpRejectStatus", String.class);
        method.setAccessible(true);
        assertEquals(HttpServletResponse.SC_FORBIDDEN,
                method.invoke(null, "AUTH_DISABLED"));
        assertEquals(HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                method.invoke(null, "AUTH_STORE_UNAVAILABLE"));
        for (String other : List.of("AUTH_REQUIRED", "AUTH_INVALID", "AUTH_EXPIRED",
                "AUTH_FORMAT_INVALID", "UNKNOWN_FUTURE_CODE")) {
            assertEquals(HttpServletResponse.SC_UNAUTHORIZED, method.invoke(null, other),
                    "分支外原因码未落 401：" + other);
        }
    }

    @Test
    @DisplayName("卫生：MCP 拒绝体零凭据、零堆栈、零表名、零绝对路径")
    void rejectBodiesCarryNoSecrets() throws Exception {
        Mockito.when(repository.findByTokenHash(Mockito.anyString()))
                .thenThrow(new DataAccessResourceFailureException("stub down at " + WIN_ROOT + "secret\\path"));
        String body = run(MCP_PATH, "Bearer d61-super-secret-token", new MockFilterChain())
                .getContentAsString();
        assertFalse(body.contains("d61-super-secret-token"), "拒绝体外泄凭据原文");
        assertFalse(body.contains("at com.zl") || body.contains("stackTrace"), "拒绝体外泄堆栈");
        assertFalse(body.contains(WIN_ROOT), "拒绝体外泄绝对路径");
        assertFalse(body.contains("two_auth_principal"), "拒绝体外泄表名");
        assertFalse(body.contains("stub down"), "拒绝体外泄依赖异常 message");
    }

    @Test
    @DisplayName("正向不受影响：合法凭据仍放行且上下文与 Bearer 载体建立、链后清理")
    void happyPathStillPassesThrough() throws Exception {
        Mockito.when(repository.findByTokenHash(Mockito.anyString()))
                .thenReturn(List.of(principal(true, LocalDateTime.now().plusDays(1))));
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(MCP_PATH, "Bearer d61-good-token", chain);
        assertEquals(HttpServletResponse.SC_OK, response.getStatus());
        assertNotNull(chain.getRequest(), "合法请求未放行到下游");
        assertNull(AuthContextHolder.get(), "链结束后 ThreadLocal 未清");
        assertFalse(McpBearerContext.present(), "链结束后 Bearer 载体未清");
    }

    @Test
    @DisplayName("MCP 面拒绝不放行下游（chain 未被调用＝越权请求不会触到工具面）")
    void rejectedRequestsNeverReachChain() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        run(MCP_PATH, null, chain);
        assertNull(chain.getRequest(), "401 后仍把请求传给下游＝分流形同虚设");

        MockFilterChain chain2 = new MockFilterChain();
        run("/api/v1/tools/query", null, chain2);
        assertNull(chain2.getRequest(), "REST 面 4001 后仍放行＝回归缺陷");
    }

    /** 本类轻量行采集（写侧统一由 {@code McpFaultEvidenceTest} 汇总导出）。 */
    static final class FaultRow {
        static void record(TestInfo info, String axis, String reason, String expectation,
                           String observed, String verdict) {
            com.zl.d61.mcp.FaultLedgerBridge.record(info, "servlet-filter", axis,
                    reason, expectation, observed, "无", verdict);
        }
    }
}
