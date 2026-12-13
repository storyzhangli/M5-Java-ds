package com.zl.d60.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d60.access.AuthTokenHasher;
import com.zl.d60.tool.port.EquipmentQueryPort;
import com.zl.d60.tool.port.model.EquipmentQueryArgs;
import com.zl.d60.tool.port.model.EquipmentStatusView;
import io.modelcontextprotocol.client.McpSyncClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D60｜boot 容器态 × 真库身份臂（DEC-04② 本轮授权补做；DEC-01 建表后可行）。
 *
 * <p>与 D59 的 {@code McpClientBootTest}（S147 形）关键差异：D59 用 <b>stub PrincipalRepository</b>
 * ＋ 静态 token，身份从未过真表；本代 <b>不桩 PrincipalRepository</b>，六态夹具行落
 * 真库 two_auth_principal，故本类是 <b>K5-boot-realdb 口径</b>——容器接线 ＋ 真库判定
 * 同时成立。结论禁与 K1-stub／K2-loopback／K3-static／K4-realdb 互洗。</p>
 *
 * <p>基座形制沿用 S147 在册结论：profile 去 tool 轨 pgvector 组合 ＋ 知识链三 service
 * {@code @Primary} Mockito 垫块；client 由本仓桥接件手搓（mcpclient.yml 已 exclude
 * autoconfig client，S146：bean 创建即 initialize，同 JVM 自环必炸）。端口 DEFINED_PORT 9090
 * ——RANDOM_PORT 的先有鸡先有蛋不可行性为前代在册。</p>
 *
 * <p>数据边界：仅写 two_auth_principal，三轴 id 带 two-fixture- 前缀，@AfterAll 清理并归零。</p>
 */
@EnabledIfEnvironmentVariable(named = "D60_BOOT_RUN", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles({"tool", "mcpclient"})
@TestPropertySource(properties = {
        "server.port=9090",
        "spring.ai.mcp.server.enabled=true",
        "app.tool.enabled=true",
        "app.access.enabled=true",
        "app.ai.mode=deepseek",
        // 服务账号回落臂（无请求态时用），夹具值非真实凭据
        "D60_MCP_CLIENT_TOKEN=two-fixture-tk-service-account",
        "app.tool.ledger-path=target/d60-boot-ledger.jsonl",
})
@Import(McpBootIdentityTest.BootTestFixture.class)
class McpBootIdentityTest {

    private static final String PREFIX = "two-fixture-";
    private static final String TK_USER_A = PREFIX + "tk-user-a";
    private static final String TK_SERVICE = PREFIX + "tk-service-account";
    private static final String DEVICE = "EQ-D60-B1";
    private static final String TABLE = "two_auth_principal";

    private static final Path LEDGER = Paths.get("target", "d60-boot-ledger.jsonl");
    private static final Path ACCESS_LOG =
            Paths.get("E:/AI/project/AI-Learning-two-lp/M5-Java-ds/logs/D60/D60-access.log");



    @Autowired
    private McpToolBundle bundle;
    @Autowired
    private List<McpSyncClient> clients;
    @Autowired
    private ApplicationContext context;

    /** 知识链垫块（pgvector 组合缺席位）＋ 设备端口桩；<b>不含 PrincipalRepository</b>。 */
    @TestConfiguration
    static class BootTestFixture {

        @Bean
        @Primary
        com.zl.d60.knowledge.retrieval.service.SimilarityRetrievalService stubSimilarity() {
            return org.mockito.Mockito.mock(
                    com.zl.d60.knowledge.retrieval.service.SimilarityRetrievalService.class);
        }

        @Bean
        @Primary
        com.zl.d60.knowledge.vectorindex.service.VectorReconciliationService stubRecon() {
            return org.mockito.Mockito.mock(
                    com.zl.d60.knowledge.vectorindex.service.VectorReconciliationService.class);
        }

        @Bean
        @Primary
        com.zl.d60.knowledge.vectorindex.service.DocumentVectorIndexService stubDocIndex() {
            return org.mockito.Mockito.mock(
                    com.zl.d60.knowledge.vectorindex.service.DocumentVectorIndexService.class);
        }

        @Bean
        @Primary
        EquipmentQueryPort bootPort() {
            return args -> {
                if (!DEVICE.equals(args.deviceId())) {
                    return List.of();
                }
                return List.of(new EquipmentStatusView(DEVICE, "MX-900", "CNC", "F-E1",
                        "RUNNING", "2026-12-01", "occasional", false, List.of("vibration")));
            };
        }
    }

    @BeforeAll
    static void setUp() throws Exception {
        Files.deleteIfExists(LEDGER);
        purge();
        insertFixtures();
    }

    @AfterAll
    static void tearDown() {
        purge();
    }

    // ------------------------------------------------------------------ 装配面

    @Test
    @DisplayName("bt01 容器装配：client 在场、server 恰一枚、bundle 非空")
    void assemblyWiring() {
        assertFalse(clients.isEmpty(), "桥接 client bean 缺席（S146 fuse 未生效？）");
        assertEquals(1, context.getBeanNamesForType(
                        io.modelcontextprotocol.server.McpSyncServer.class).length,
                "McpSyncServer 实例数不为恰 1");
        assertNotNull(bundle, "McpToolBundle bean 缺席");
        assertTrue(bundle.clientCount() >= 1, "bundle 内 client 数为 0");
    }

    // ------------------------------------------------------------------ §15-6 真实 tools/list

    @Test
    @DisplayName("bt02 真实 HTTP 自环发现：模型可见集恰 get_device_status 一枚（运行期帧，非静态推断）")
    void realToolsListFrame() {
        assertTrue(bundle.connected(), "MCP 握手未完成，无真实 tools/list 帧");
        Set<String> visible = bundle.visibleToolNames();
        assertEquals(Set.of("get_device_status"), visible,
                "运行期模型可见集不等于白名单单枚: " + visible);
    }

    @Test
    @DisplayName("bt03 三面零命中复证：写面工具不在运行期可见集与回调表内")
    void writeSurfaceAbsentAtRuntime() {
        Set<String> visible = bundle.visibleToolNames();
        for (String name : List.of("create_ticket", "update_ticket", "delete_document",
                "sync_knowledge", "reset_session", "close_ticket")) {
            assertFalse(visible.contains(name), "写面出现在运行期可见集: " + name);
        }
        bundle.callbacks().forEach(cb ->
                assertFalse(cb.getToolDefinition().name().contains("create_"),
                        "回调表混入写面: " + cb.getToolDefinition().name()));
    }

    // ------------------------------------------------------------------ R1-a 容器 × 真库

    @Test
    @DisplayName("bt04 R1-a 真库容器态：HTTP 面夹具用户 → 台账 actorUserId 逐字等于库中行")
    void httpSurfaceActorFromRealDb() throws Exception {
        String body = post("/api/v1/tools/invoke",
                "{\"toolName\":\"get_device_status\",\"catalogVersion\":\"v7\","
                        + "\"args\":{\"deviceId\":\"" + DEVICE + "\"},\"dryRun\":false}",
                "Bearer " + TK_USER_A);
        assertTrue(body.contains("\"OK\"") || body.contains("TOOL_OK"), "正臂未放行: " + body);
        JsonNode last = lastLedgerEntry();
        assertEquals(PREFIX + "user-a", last.get("actorUserId").asText(),
                "台账 actorUserId 不等于真库发起用户");
        assertEquals(PREFIX + "tenant-a", last.get("tenantId").asText());
        assertEquals("USER", last.get("role").asText());
    }

    @Test
    @DisplayName("bt05 R1-a 可区分对照：同一工具、MCP 面走服务账号回落臂 → 第二个 actorUserId")
    void mcpSurfaceActorIsServiceAccount() {
        String out = bundle.callbacks().get(0)
                .call("{\"deviceId\":\"" + DEVICE + "\"}");
        assertNotNull(out);
        JsonNode last = lastLedgerEntry();
        assertEquals(PREFIX + "service-account", last.get("actorUserId").asText(),
                "MCP 面台账身份不等于服务账号夹具（注头链或回落臂异常）");
        assertFalse(last.get("actorUserId").asText().equals(PREFIX + "user-a"),
                "两身份塌缩为同一主体——R1-a 对照不成立");
    }

    // ------------------------------------------------------------------ 越权与拒绝形态（容器态）

    @Test
    @DisplayName("bt06 无身份裸 POST /api/v1/mcp：被全局过滤器拦下（保护面覆盖 mcp 端点）")
    void mcpEndpointBehindFilter() throws Exception {
        String body = post("/api/v1/mcp",
                "{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"initialize\",\"params\":{}}", null);
        assertTrue(body.contains("AUTH_REQUIRED") || body.contains("4001"),
                "MCP 端点未被身份门禁覆盖: " + body);
    }

    @Test
    @DisplayName("bt07 容器态伪造身份不可注入：args 带 userId 仍被闭集拒（G4）")
    void modelCannotSelfAssertIdentity() throws Exception {
        String body = post("/api/v1/tools/invoke",
                "{\"toolName\":\"get_device_status\",\"catalogVersion\":\"v7\",\"args\":"
                        + "{\"deviceId\":\"" + DEVICE + "\",\"userId\":\"someone-else\"},"
                        + "\"dryRun\":false}",
                "Bearer " + TK_USER_A);
        assertTrue(body.contains("TOOL_ARGS_UNKNOWN_FIELD") || body.contains("TOOL_ARGS_INVALID")
                        || body.contains("4001"),
                "自报身份未被拒绝: " + body);
        assertFalse(body.contains("someone-else"), "回显了注入值");
    }

    // ------------------------------------------------------------------ S15 第三源（访问日志）

    @Test
    @DisplayName("bt08 S15 第三源：新帧确实进访问日志，且凭据头已脱敏、正文含设备事实")
    void accessLogThirdSource() throws Exception {
        assertTrue(Files.exists(ACCESS_LOG), "访问日志文件未生成: " + ACCESS_LOG);
        // 臂内自给：JUnit 默认执行顺序不保证在 bt04 之后，故本例自己发一次请求再读增量
        long before = Files.size(ACCESS_LOG);
        post("/api/v1/tools/invoke",
                "{\"toolName\":\"get_device_status\",\"catalogVersion\":\"v7\",\"args\":"
                        + "{\"deviceId\":\"" + DEVICE + "\"},\"dryRun\":false}",
                "Bearer " + TK_USER_A);
        String appended = readAppended(ACCESS_LOG, before);
        assertFalse(appended.isEmpty(), "本轮未产生任何新日志帧");
        assertTrue(appended.contains("/api/v1/tools/invoke"), "新帧未含工具调用路径");
        assertFalse(appended.contains(TK_USER_A), "访问日志出现 token 原文");
        assertFalse(appended.contains(AuthTokenHasher.sha256Hex(TK_USER_A)), "访问日志出现 token 摘要");
        // 在册脱敏清单含 authorization（headers 面），故头值应为占位符而非原文
        assertTrue(appended.contains("*****") || !appended.toLowerCase().contains("bearer"),
                "Authorization 头未见脱敏痕迹");
        assertTrue(appended.contains(DEVICE) || appended.contains("MX-900"),
                "响应正文未含设备事实——若为 false 则本代设备字段入日志的判断需重估");
    }

    // ------------------------------------------------------------------ 帧卫生与幂等

    @Test
    @DisplayName("bt09 真实往返帧卫生：零堆栈零驱动字样零绝对路径")
    void frameHygieneOverRealHttp() {
        String out = bundle.callbacks().get(0).call("{\"deviceId\":\"" + DEVICE + "\"}");
        assertFalse(out.contains("at com.zl"), "堆栈外泄");
        assertFalse(out.toLowerCase().contains("jdbc"), "驱动细节外泄");
        assertFalse(out.contains(PREFIX), "夹具身份串外泄");
    }

    @Test
    @DisplayName("bt10 refresh 幂等：真实 HTTP 面差集重取集合不变")
    void refreshIdempotent() {
        Set<String> before = bundle.visibleToolNames();
        bundle.refresh();
        bundle.refresh();
        assertEquals(before, bundle.visibleToolNames(), "refresh 后运行期可见集漂移");
        assertTrue(bundle.generation() >= 0, "generation 计数异常");
    }

    // ------------------------------------------------------------------ 工具

    private static String post(String path, String json, String authorization) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL("http://127.0.0.1:9090" + path).openConnection();
        con.setRequestMethod("POST");
        con.setDoOutput(true);
        con.setConnectTimeout(10000);
        con.setReadTimeout(30000);
        con.setRequestProperty("Content-Type", "application/json");
        con.setRequestProperty("Accept", "application/json, text/event-stream");
        if (authorization != null) {
            con.setRequestProperty("Authorization", authorization);
        }
        try (OutputStream os = con.getOutputStream()) {
            os.write(json.getBytes(StandardCharsets.UTF_8));
        }
        int code = con.getResponseCode();
        InputStream in = code >= 400 ? con.getErrorStream() : con.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        if (in != null) {
            in.transferTo(bo);
        }
        return bo.toString(StandardCharsets.UTF_8);
    }

    private static JsonNode lastLedgerEntry() {
        try {
            List<String> lines = Files.readAllLines(LEDGER, StandardCharsets.UTF_8);
            assertFalse(lines.isEmpty(), "台账无行——工具调用未落审计");
            ObjectMapper mapper = new ObjectMapper();
            for (int i = lines.size() - 1; i >= 0; i--) {
                if (!lines.get(i).isBlank()) {
                    return mapper.readTree(lines.get(i));
                }
            }
            throw new IllegalStateException("台账全空");
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String readAppended(Path file, long from) throws Exception {
        byte[] all = Files.readAllBytes(file);
        int start = (int) Math.min(from, all.length);
        return new String(all, start, all.length - start, StandardCharsets.UTF_8);
    }

    private static void insertFixtures() throws Exception {
        String sql = "INSERT INTO " + TABLE + " (token_sha256, user_id, tenant_id, dept_id,"
                + " device_scopes, role, enabled, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = openRaw(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, TK_USER_A, PREFIX + "user-a", PREFIX + "tenant-a", PREFIX + "dept-a",
                    "[\"" + DEVICE + "\"]", "USER", 1);
            bind(ps, TK_SERVICE, PREFIX + "service-account", PREFIX + "tenant-a", PREFIX + "dept-a",
                    "[\"" + DEVICE + "\"]", "USER", 1);
            ps.executeBatch();
        }
    }

    private static void bind(PreparedStatement ps, String token, String uid, String tid, String did,
                             String scopes, String role, int enabled) throws Exception {
        ps.setString(1, AuthTokenHasher.sha256Hex(token));
        ps.setString(2, uid);
        ps.setString(3, tid);
        ps.setString(4, did);
        ps.setString(5, scopes);
        ps.setString(6, role);
        ps.setInt(7, enabled);
        ps.setNull(8, java.sql.Types.TIMESTAMP);
        ps.addBatch();
    }

    private static void purge() {
        try (Connection c = openRaw(); PreparedStatement ps = c.prepareStatement(
                "DELETE FROM " + TABLE + " WHERE user_id LIKE ?")) {
            ps.setString(1, PREFIX + "%");
            ps.executeUpdate();
        } catch (Exception ex) {
            throw new IllegalStateException("夹具清理失败", ex);
        }
    }

    /** 环境变量优先，缺失即用 application.yml 冒号后开发默认值；不打印任何凭据。 */
    private static Connection openRaw() throws Exception {
        String yml = Files.readString(Paths.get("src/main/resources/application.yml"));
        String url = pick("MYSQL_URL", yml);
        String user = pick("MYSQL_USER", yml);
        String pw = pick("MYSQL_PASSWORD", yml);
        return DriverManager.getConnection(url, user, pw);
    }

    private static String pick(String key, String yml) {
        String e = System.getenv(key);
        if (e != null && !e.isBlank()) {
            return e;
        }
        Matcher m = Pattern.compile("\\$\\{" + key + ":([^}]*)\\}").matcher(yml);
        return m.find() ? m.group(1) : "";
    }

}
