package com.zl.d60.access;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D60｜真库身份链臂（DEC-01 建 two_auth_principal ＋ DEC-02 授权 two-fixture- 合成数据后解锁）。
 *
 * <p>与 {@code McpIdentityCarrierTest}（K1-stub 替身仓储）的分工：本类是 <b>K4-realdb 口径</b>——
 * 真 MySQL 9.7 ＋ 真 JdbcTemplate ＋ 真 PrincipalRepository（含改表名后的 SELECT 语句本身），
 * 不经任何 mock 仓储。两种口径的结论禁互洗。</p>
 *
 * <p>凭据取法遵循本线在册规则：环境变量优先，缺失即用 application.yml 冒号后本机开发默认值；
 * 本类不打印任何凭据，合成 token 亦为测试位非真实凭据。</p>
 *
 * <p>数据边界（DEC-02 锁死）：只写 two_auth_principal 一张表；所有行三轴 id 带
 * two-fixture- 前缀；@AfterAll 清理并断言归零。既有表零写入、零 DDL。</p>
 */
@EnabledIfEnvironmentVariable(named = "D60_DB_RUN", matches = "true")
class McpRealDbIdentityTest {

    private static final String TABLE = "two_auth_principal";
    private static final String PREFIX = "two-fixture-";

    /** 六态夹具 token（测试位，非真实凭据；其 SHA-256 一律运行时现算，禁落任何文件）。 */
    private static final String TK_USER_A = PREFIX + "tk-user-a";
    private static final String TK_USER_B = PREFIX + "tk-user-b";
    private static final String TK_ADMIN = PREFIX + "tk-admin-a";
    private static final String TK_DISABLED = PREFIX + "tk-disabled-a";
    private static final String TK_EXPIRED = PREFIX + "tk-expired-a";
    private static final String TK_UNKNOWN = PREFIX + "tk-never-inserted";

    private static final String DEVICE_A = "EQ-D60-F1";
    private static final String DEVICE_B = "EQ-D60-F2";

    private static DriverManagerDataSource dataSource;
    private static JdbcTemplate jdbc;
    private static PrincipalRepository repository;
    private static AuthContextFilter filter;

    @BeforeAll
    static void setUp() throws Exception {
        String yml = readClasspath("/application.yml");
        String url = pick("MYSQL_URL", yml, "MYSQL_URL");
        String user = pick("MYSQL_USER", yml, "root");
        String pw = pick("MYSQL_PASSWORD", yml, "");
        assertNotNull(url, "数据源 URL 无法确定");

        dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("com.mysql.cj.jdbc.Driver");
        dataSource.setUrl(url);
        dataSource.setUsername(user);
        dataSource.setPassword(pw);

        jdbc = new JdbcTemplate(dataSource);
        repository = new PrincipalRepository(jdbc);
        filter = new AuthContextFilter(repository, new ObjectMapper());

        purge();
        insertFixtures();
    }

    @AfterAll
    static void tearDown() {
        purge();
        Integer left = jdbc.queryForObject("SELECT COUNT(*) FROM " + TABLE, Integer.class);
        assertEquals(0, left == null ? -1 : left.intValue(), "合成数据未清干净");
    }

    // ---------------------------------------------------------------- 装配面

    @Test
    @DisplayName("rd01 真库表存在且改表名后代码可读——旧表名不存在于库中")
    void tableShapeMatchesCode() throws Exception {
        Integer mine = count("SELECT COUNT(*) FROM information_schema.tables"
                + " WHERE table_schema = DATABASE() AND table_name = '" + TABLE + "'");
        assertEquals(1, mine.intValue(), "本代表缺席");
        Integer old = count("SELECT COUNT(*) FROM information_schema.tables"
                + " WHERE table_schema = DATABASE() AND table_name = 'd60_auth_principal'");
        assertEquals(0, old.intValue(), "旧命名表仍存在——迁移未完成");
    }

    @Test
    @DisplayName("rd02 六态夹具行数与列映射逐字回读（真库八列，非 stub 构造）")
    void fixtureRowsReadable() {
        assertEquals(5, count("SELECT COUNT(*) FROM " + TABLE + " WHERE user_id LIKE '" + PREFIX + "%'").intValue(),
                "夹具行数不等于 5");
        List<AuthPrincipal> rows = repository.findByTokenHash(AuthTokenHasher.sha256Hex(TK_USER_A));
        assertEquals(1, rows.size(), "点查未命中唯一行");
        AuthPrincipal r = rows.get(0);
        assertEquals(PREFIX + "user-a", r.userId());
        assertEquals(PREFIX + "tenant-a", r.tenantId());
        assertEquals(PREFIX + "dept-a", r.deptId());
        assertEquals("USER", r.role());
        assertTrue(r.enabled(), "enabled 列读出为 false");
        assertNull(r.expiresAt(), "expires_at 应可空");
        assertEquals(List.of(DEVICE_A, DEVICE_B), r.deviceScopes(), "JSON 列解析结果不符");
    }

    @Test
    @DisplayName("rd03 device_scopes 为 JSON 列——数组元素数与顺序保真")
    void jsonScopeFidelity() {
        AuthPrincipal admin = repository.findByTokenHash(AuthTokenHasher.sha256Hex(TK_ADMIN)).get(0);
        assertEquals(List.of("ALL"), admin.deviceScopes());
        assertEquals("ADMIN", admin.role());
    }

    // ---------------------------------------------------------------- R1-a 真库版

    @Test
    @DisplayName("rd04 R1-a 真库对照：两个 token 经真表解析为两个不同 actorUserId")
    void actorUserIdDistinguishableOverRealDb() {
        String ua = repository.findByTokenHash(AuthTokenHasher.sha256Hex(TK_USER_A))
                .get(0).toContext().userId();
        String ub = repository.findByTokenHash(AuthTokenHasher.sha256Hex(TK_USER_B))
                .get(0).toContext().userId();
        assertEquals(PREFIX + "user-a", ua);
        assertEquals(PREFIX + "user-b", ub);
        assertFalse(ua.equals(ub), "两身份塌缩为同一主体");
    }

    @Test
    @DisplayName("rd05 载体唯一写入点真库态：过滤器链内可见，链外必空")
    void carrierVisibleOnlyInsideChain() {
        Seen seen = new Seen();
        MockHttpServletRequest req = requestWith("Bearer " + TK_USER_A);
        passFilter(req, new MockHttpServletResponse(), seen);
        assertTrue(seen.entered, "链未进入");
        assertNotNull(seen.contextUserId, "链内身份缺席");
        assertEquals(PREFIX + "user-a", seen.contextUserId);
        assertEquals(TK_USER_A, seen.bearerInsideChain, "链内载体不等于请求原文");
        assertNull(AuthContextHolder.get(), "链外 AuthContextHolder 未清");
        // 两个载体的空态契约不同（本代实测登记）：AuthContextHolder.get() 返 null，
        // McpBearerContext.get() 永不返 null（设计为空前串，由调用方决定回落），故空态判据是 present()。
        assertFalse(McpBearerContext.present(), "链外 McpBearerContext 未清——finally 失效");
        assertEquals("", McpBearerContext.get(), "载体空前串契约被改动");
    }

    // ---------------------------------------------------------------- 六臂拒绝（真库判定）

    @Test
    @DisplayName("rd06 无头 → AUTH_REQUIRED")
    void armRequired() {
        assertReject(new MockHttpServletRequest(), "AUTH_REQUIRED");
    }

    @Test
    @DisplayName("rd07 非 Bearer 方案 → AUTH_FORMAT_INVALID")
    void armFormat() {
        assertReject(requestWith("Basic Zm9vOmJhcg=="), "AUTH_FORMAT_INVALID");
    }

    @Test
    @DisplayName("rd08 Bearer 空值 → AUTH_FORMAT_INVALID（长度判据先于查库）")
    void armEmptyBearer() {
        assertReject(requestWith("Bearer "), "AUTH_FORMAT_INVALID");
    }

    @Test
    @DisplayName("rd09 未入库 token → AUTH_INVALID")
    void armInvalid() {
        assertReject(requestWith("Bearer " + TK_UNKNOWN), "AUTH_INVALID");
    }

    @Test
    @DisplayName("rd10 真表 enabled=0 → AUTH_DISABLED，且不降级为无过滤")
    void armDisabled() {
        assertReject(requestWith("Bearer " + TK_DISABLED), "AUTH_DISABLED");
    }

    @Test
    @DisplayName("rd11 真表 expires_at 早于当前 → AUTH_EXPIRED")
    void armExpired() {
        assertReject(requestWith("Bearer " + TK_EXPIRED), "AUTH_EXPIRED");
    }

    @Test
    @DisplayName("rd12 存储不可达 → AUTH_STORE_UNAVAILABLE，与 AUTH_INVALID 严格区分")
    void armStoreUnavailable() throws Exception {
        DriverManagerDataSource broken = new DriverManagerDataSource();
        broken.setDriverClassName("com.mysql.cj.jdbc.Driver");
        broken.setUrl(dataSource.getUrl().replaceAll("/ai_db", "/no_such_schema_d60"));
        broken.setUsername(dataSource.getUsername());
        broken.setPassword(dataSource.getPassword());
        AuthContextFilter f = new AuthContextFilter(new PrincipalRepository(new JdbcTemplate(broken)),
                new ObjectMapper());
        MockHttpServletResponse resp = new MockHttpServletResponse();
        f.doFilter(requestWith("Bearer " + TK_USER_A), resp, noChain());
        String body = resp.getContentAsString();
        assertTrue(body.contains("AUTH_STORE_UNAVAILABLE"), "存储不可达未出稳定码: " + body);
        assertFalse(body.contains("AUTH_INVALID"), "不可达被降级成无效");
    }

    // ---------------------------------------------------------------- 响应形态与零泄漏

    @Test
    @DisplayName("rd13 拒绝形态：HTTP 200 信封 + 4001 + reasonCode 逐字进 msg")
    void rejectShapeOverRealDb() throws Exception {
        MockHttpServletResponse resp = new MockHttpServletResponse();
        filter.doFilter(requestWith("Bearer " + TK_DISABLED), resp, noChain());
        assertEquals(200, resp.getStatus(), "filter 短路态仍为 200 信封（F34/D-03 丙在册）");
        String body = resp.getContentAsString();
        assertTrue(body.contains("4001"), "业务码缺失: " + body);
        assertTrue(body.contains("AUTH_DISABLED"), "reasonCode 缺失: " + body);
        assertFalse(body.contains("at com.zl"), "堆栈外泄");
    }

    @Test
    @DisplayName("rd14 真库臂零凭据泄漏：拒绝体不含 token 原文，也不含其摘要")
    void noCredentialLeakOverRealDb() throws Exception {
        MockHttpServletResponse resp = new MockHttpServletResponse();
        filter.doFilter(requestWith("Bearer " + TK_EXPIRED), resp, noChain());
        String body = resp.getContentAsString();
        assertTrue(body.contains("AUTH_EXPIRED"), "未按过期态拒绝: " + body);
        assertFalse(body.contains(TK_EXPIRED), "token 原文外泄");
        assertFalse(body.contains(AuthTokenHasher.sha256Hex(TK_EXPIRED)), "token 摘要外泄");
        assertFalse(body.contains(TABLE), "表名外泄");
    }

    @Test
    @DisplayName("rd15 未知 token 不建立任何身份（空上下文），非空集放行")
    void unknownTokenEstablishesNothing() {
        Seen seen = new Seen();
        passFilter(requestWith("Bearer " + TK_UNKNOWN), new MockHttpServletResponse(), seen);
        assertFalse(seen.entered, "未命中却进入了下游链");
        assertNull(AuthContextHolder.get());
    }

    // ---------------------------------------------------------------- 工具方法

    /** 链内观察器：身份与载体必须在 doFilter 返回前取，否则被 finally 清空。 */
    private static final class Seen {
        boolean entered;
        String contextUserId;
        String bearerInsideChain;
    }

    private static FilterChain noChain() {
        return (rq, rs) -> {
            // 不进入下游：用于断言拒绝面
        };
    }

    private static void passFilter(MockHttpServletRequest req, MockHttpServletResponse resp, Seen seen) {
        try {
            filter.doFilter(req, resp, (rq, rs) -> {
                seen.entered = true;
                AuthContext c = AuthContextHolder.get();
                seen.contextUserId = c == null ? null : c.userId();
                seen.bearerInsideChain = McpBearerContext.get();
            });
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void assertReject(MockHttpServletRequest req, String expectedCode) {
        MockHttpServletResponse resp = new MockHttpServletResponse();
        String body;
        try {
            filter.doFilter(req, resp, noChain());
            // Spring 6.2 起 getContentAsString() 声明受检异常，此处收敛在辅助方法内
            body = resp.getContentAsString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
        assertTrue(body.contains(expectedCode), "期望 " + expectedCode + "，实得: " + body);
    }

    private static MockHttpServletRequest requestWith(String authorization) {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/tools/invoke");
        if (authorization != null) {
            req.addHeader("Authorization", authorization);
        }
        return req;
    }

    private static Integer count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    private static void insertFixtures() throws Exception {
        String sql = "INSERT INTO " + TABLE
                + " (token_sha256, user_id, tenant_id, dept_id, device_scopes, role, enabled, expires_at)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            insertOne(ps, TK_USER_A, PREFIX + "user-a", PREFIX + "tenant-a", PREFIX + "dept-a",
                    "[\"" + DEVICE_A + "\",\"" + DEVICE_B + "\"]", "USER", 1, null);
            insertOne(ps, TK_USER_B, PREFIX + "user-b", PREFIX + "tenant-b", PREFIX + "dept-b",
                    "[\"" + DEVICE_B + "\"]", "USER", 1, null);
            insertOne(ps, TK_ADMIN, PREFIX + "admin-a", PREFIX + "tenant-a", PREFIX + "dept-a",
                    "[\"ALL\"]", "ADMIN", 1, null);
            insertOne(ps, TK_DISABLED, PREFIX + "disabled-a", PREFIX + "tenant-a", PREFIX + "dept-a",
                    "[]", "USER", 0, null);
            insertOne(ps, TK_EXPIRED, PREFIX + "expired-a", PREFIX + "tenant-a", PREFIX + "dept-a",
                    "[\"" + DEVICE_A + "\"]", "USER", 1, LocalDateTime.now().minusHours(2));
            ps.executeBatch();
        }
    }

    private static void insertOne(PreparedStatement ps, String token, String uid, String tid, String did,
                                  String scopesJson, String role, int enabled, LocalDateTime expiresAt)
            throws Exception {
        ps.setString(1, AuthTokenHasher.sha256Hex(token));
        ps.setString(2, uid);
        ps.setString(3, tid);
        ps.setString(4, did);
        ps.setString(5, scopesJson);
        ps.setString(6, role);
        ps.setInt(7, enabled);
        if (expiresAt == null) {
            ps.setNull(8, java.sql.Types.TIMESTAMP);
        } else {
            ps.setTimestamp(8, java.sql.Timestamp.valueOf(expiresAt));
        }
        ps.addBatch();
    }

    private static void purge() {
        jdbc.update("DELETE FROM " + TABLE + " WHERE user_id LIKE ?", PREFIX + "%");
    }

    private static String readClasspath(String path) throws Exception {
        try (InputStream in = McpRealDbIdentityTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "classpath 资源缺席: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** 环境变量优先，缺失即用 yml 冒号后默认值（本线在册取证规则）。 */
    private static String pick(String envKey, String yml, String dflt) {
        String e = System.getenv(envKey);
        if (e != null && !e.isBlank()) {
            return e;
        }
        Matcher m = Pattern.compile("\\$\\{" + envKey + ":([^}]*)\\}").matcher(yml);
        return m.find() ? m.group(1) : dflt;
    }
}
