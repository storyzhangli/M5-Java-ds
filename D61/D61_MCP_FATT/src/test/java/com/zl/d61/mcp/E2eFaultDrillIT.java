package com.zl.d61.mcp;

import com.zl.d61.access.AuthPrincipal;
import com.zl.d61.access.AuthTokenHasher;
import com.zl.d61.access.PrincipalRepository;
import com.zl.d61.tool.ToolCallContext;
import com.zl.d61.tool.port.EquipmentQueryPort;
import com.zl.d61.tool.port.model.EquipmentQueryArgs;
import com.zl.d61.tool.port.model.EquipmentStatusView;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.server.McpSyncServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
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
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增门控演练类（任务书 S20／A18；D-10 甲 重建 {@code E2eFaultDrillIT}）。
 *
 * <p><b>为什么必须是 boot 臂</b>：本代其余故障臂都是同 JVM 组件级（真 SDK 构件、假端点）。
 * 只有真容器能回答三个问题：① 真 Tomcat 下 servlet 的 async 支持是否可用
 * （{@code McpIllegalFrameInjectionTest} 里 Mock 载体的 500 是否只是测试限制）；
 * ② {@code AuthContextFilter} 的 MCP 分流（401/403/503）在<b>端到端</b>是否真生效
 * ——这是 D59/D60 在册「200+4001 信封」形态的本代 Δ；
 * ③ 手搓 client bean 与 autoconfig server 在同一上下文里自环时是否仍恰 1+1。</p>
 *
 * <p><b>门控</b>：{@code D61_E2E_DRILL}（pom 已把 {@code -Dd61.e2e.drill=true} 桥接为该系统属性，
 * 本代零新增门控键——D-08 甲）。默认运行态为 <b>skipped</b>，实跑结果另档归档，
 * 未跑时状态件记 {@code NOT RUN}，禁写成通过。</p>
 *
 * <p><b>端口口径</b>：{@code DEFINED_PORT 9090}（与 bridge 缺省 url 同源；
 * RANDOM_PORT 的「先有鸡先有蛋」在 D59 已登记为不可行）。
 * 跑前须确认 9090 空闲——执行轮已实测空闲，若被占用本臂会显式失败而非假绿。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles({"tool", "mcpclient"})
@TestPropertySource(properties = {
        "server.port=9090",
        "spring.ai.mcp.server.enabled=true",
        "app.tool.enabled=true",
        "app.access.enabled=true",
        "app.ai.mode=deepseek",
        "spring.ai.mcp.client.connect-timeout=2s",
        "spring.ai.mcp.client.initialization-timeout=4s",
        "D61_MCP_CLIENT_TOKEN=tk-d61-drill",
})
@Import(E2eFaultDrillIT.DrillFixture.class)
@EnabledIfSystemProperty(named = "D61_E2E_DRILL", matches = "true")
@DisplayName("D61 端到端故障演练（真 Tomcat 自环，门控臂）")
class E2eFaultDrillIT {

    private static final String TOKEN = "tk-d61-drill";
    private static final String DEVICE = "EQ-D61-1";
    private static final String MCP_URL = "http://127.0.0.1:9090/api/v1/mcp";

    /** 身份与端口垫块（stub repo，零真库写面；沿袭 D59 形制）。 */
    @TestConfiguration
    static class DrillFixture {

        @Bean
        @Primary
        com.zl.d61.knowledge.retrieval.service.SimilarityRetrievalService stubSimilarity() {
            return org.mockito.Mockito.mock(
                    com.zl.d61.knowledge.retrieval.service.SimilarityRetrievalService.class);
        }

        @Bean
        @Primary
        com.zl.d61.knowledge.vectorindex.service.VectorReconciliationService stubRecon() {
            return org.mockito.Mockito.mock(
                    com.zl.d61.knowledge.vectorindex.service.VectorReconciliationService.class);
        }

        @Bean
        @Primary
        com.zl.d61.knowledge.vectorindex.service.DocumentVectorIndexService stubDocIndex() {
            return org.mockito.Mockito.mock(
                    com.zl.d61.knowledge.vectorindex.service.DocumentVectorIndexService.class);
        }

        @Bean
        @Primary
        EquipmentQueryPort drillPort() {
            return new EquipmentQueryPort() {
                @Override
                public List<EquipmentStatusView> lookupEquipmentStatus(EquipmentQueryArgs args) {
                    if (!DEVICE.equals(args.deviceId())) {
                        return List.of();
                    }
                    return List.of(new EquipmentStatusView(DEVICE, "MX-900", "CNC", "F-E1",
                            "RUNNING", "2026-12-01", "occasional", false, List.of("vibration")));
                }

                @Override
                public List<EquipmentStatusView> lookupEquipmentStatus(EquipmentQueryArgs args,
                                                                      ToolCallContext ctx) {
                    return lookupEquipmentStatus(args);
                }
            };
        }

        @Bean
        @Primary
        PrincipalRepository drillRepo() {
            PrincipalRepository mock = org.mockito.Mockito.mock(PrincipalRepository.class);
            String hash = AuthTokenHasher.sha256Hex(TOKEN);
            org.mockito.Mockito.when(mock.findByTokenHash(hash)).thenReturn(List.of(
                    new AuthPrincipal(hash, "u-drill", "t-drill", "d-drill",
                            List.of(DEVICE), "USER", true, LocalDateTime.now().plusHours(1))));
            return mock;
        }
    }

    @Autowired
    private McpToolBundle bundle;
    @Autowired
    private List<McpSyncClient> clients;
    @Autowired
    private ApplicationContext context;

    // ---------- 装配与自环 ----------

    @Test
    @DisplayName("drill01 装配计数：client 恰 1、server 恰 1、bundle 在位")
    void assemblyCounts(TestInfo info) {
        assertEquals(1, clients.size(), "client bean 源数已变：" + clients.size());
        assertEquals(1, context.getBeanNamesForType(McpSyncServer.class).length,
                "server bean 双源复现（D59 run-06 防线）");
        assertNotNull(bundle);
        assertEquals(1, context.getBeanNamesForType(McpToolBundle.class).length);
        FaultLedger.record(info, "boot·真 Tomcat", "装配计数",
                "profiles=tool,mcpclient + server/client 双开",
                "client=1／server=1／bundle=1", "1/1/1", "无", "PASS");
    }

    @Test
    @DisplayName("drill02 真容器 async 可用：MCP 工具面自环拿到工具集（Mock 载体的 500 属载体限制）")
    void realContainerSupportsAsyncRoundTrip(TestInfo info) {
        assertTrue(bundle.connected(), "真容器下 client 未握手");
        Set<String> names = bundle.visibleToolNames();
        assertEquals(Set.of("get_device_status"), names, "端到端可见集已变：" + names);
        FaultLedger.record(info, "boot·真 Tomcat", "async 与工具面",
                "同 JVM 双 role 自环（servlet 注册由 Boot 启用 async）",
                "tools/list 成功、可见集恰 1", "names=" + names, "无", "PASS");
    }

    @Test
    @DisplayName("drill03 端到端正向调用：经回调链真实往返并回显 OK")
    void positiveCallRoundTrip(TestInfo info) {
        String out = bundle.callbacks().get(0).call("{\"deviceId\":\"" + DEVICE + "\"}");
        assertNotNull(out);
        assertTrue(out.contains(DEVICE), "回显缺失：" + brief(out));
        assertTrue(out.contains("\"OK\"") || out.contains("TOOL_OK"), "OK 语义缺失：" + brief(out));
        assertFalse(out.contains("stackTrace"), "正向帧出现堆栈键");
        FaultLedger.record(info, "boot·真 Tomcat", "正向往返",
                "带测试 token 的自环调用", "isError=false 且回显设备号", brief(out), "无", "PASS");
    }

    @Test
    @DisplayName("drill04 健康探针在 boot 下判 ALIVE（生产可用观测口，非 connected() 单轴）")
    void healthProbeIsAliveUnderBoot(TestInfo info) {
        McpClientHealthProbe.Snapshot snapshot = McpClientHealthProbe.inspect(clients);
        assertEquals(McpClientHealthProbe.State.ALIVE, snapshot.state(), snapshot.describe());
        assertTrue(snapshot.healthy());
        assertEquals(1, snapshot.alive());
        FaultLedger.record(info, "boot·真 Tomcat", "健康探针",
                "对容器内真 client 探活", "ALIVE／alive=1", snapshot.describe(), "无", "PASS");
    }

    @Test
    @DisplayName("drill05 三把尺在 boot 上下文里的实际生效值（@Value→构件贯通）")
    void configuredTimeoutsReachTransport(TestInfo info) throws Exception {
        McpSyncClient client = clients.get(0);
        java.lang.reflect.Field delegate = McpSyncClient.class.getDeclaredField("delegate");
        delegate.setAccessible(true);
        Object async = delegate.get(client);
        java.lang.reflect.Field transportField = async.getClass().getDeclaredField("transport");
        transportField.setAccessible(true);
        Object transport = transportField.get(async);
        java.lang.reflect.Field httpClientField = transport.getClass().getDeclaredField("httpClient");
        httpClientField.setAccessible(true);
        java.net.http.HttpClient httpClient = (java.net.http.HttpClient) httpClientField.get(transport);
        assertEquals(Duration.ofSeconds(2), httpClient.connectTimeout().orElseThrow(),
                "connect-timeout 未在 boot 上下文生效");
        java.lang.reflect.Field openField = transport.getClass()
                .getDeclaredField("openConnectionOnStartup");
        openField.setAccessible(true);
        assertEquals(Boolean.FALSE, openField.get(transport),
                "open-connection-on-startup 未在 boot 上下文生效");
        FaultLedger.record(info, "boot·真 Tomcat", "三把尺贯通",
                "TestPropertySource 注入 2s/4s + 缺省 false",
                "构件内 connectTimeout=2s／openConnectionOnStartup=false",
                "connect=" + httpClient.connectTimeout() + " open=false", "无", "PASS");
    }

    // ---------- HTTP 面故障形态（本代 Δ 的端到端直证） ----------

    @Test
    @DisplayName("drill06 Δ 直证：裸 POST 无 Authorization 得 401 + JSON-RPC 错误体（不再 200+4001）")
    void noAuthNowYieldsHttpUnauthorized(TestInfo info) throws Exception {
        Response response = send("POST", "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}", null);
        assertEquals(401, response.status(),
                "MCP 面身份拒绝未在端到端改为 HTTP 语义（本代 R1-d 未落地）：" + brief(response.body()));
        assertTrue(response.body().contains("\"jsonrpc\":\"2.0\""),
                "非 JSON-RPC 错误形：" + brief(response.body()));
        assertTrue(response.body().contains("AUTH_REQUIRED"), brief(response.body()));
        assertFalse(response.body().contains("\"code\":4001"),
                "MCP 面仍是 REST 业务信封（分流未生效）：" + brief(response.body()));
        FaultLedger.record(info, "boot·真 Tomcat", "R1-d 分流",
                "裸 POST（无 Authorization）", "401 + jsonrpc error -32001",
                "status=401 / " + brief(response.body()), "带合法凭据", "PASS");
    }

    @Test
    @DisplayName("drill07 非法帧端到端：合法 token + 垃圾体 → 400（且错误体在册含堆栈，DEF-D61-02）")
    void illegalFrameOverRealHttp(TestInfo info) throws Exception {
        Response response = send("POST", "这不是JSON{{{", TOKEN);
        assertEquals(400, response.status(), "实得=" + response.status() + " " + brief(response.body()));
        assertTrue(response.body().contains("stackTrace"),
                "错误体已不再含堆栈（DEF-D61-02 若已修复须同步撤销本断言）");
        assertFalse(response.body().contains("tk-d61-drill"), "错误体外泄 token 原文");
        assertFalse(response.body().contains("jdbc:"), "错误体外泄连接串字面");
        FaultLedger.record(info, "boot·真 Tomcat", "非法帧端到端",
                "合法 token + 非 JSON 体", "400 有界；错误体含堆栈（DEF-D61-02 登记）",
                "status=400 / leakStack=true", "需包装错误体（待授权）", "FAIL→DEF");
    }

    @Test
    @DisplayName("drill08 会话终止端到端：DELETE 后同号请求得 404（真容器路径）")
    void sessionTerminationOverRealHttp(TestInfo info) throws Exception {
        Response init = send("POST", "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\","
                + "\"params\":{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{},"
                + "\"clientInfo\":{\"name\":\"d61-drill\",\"version\":\"1.0.0\"}}}", TOKEN);
        assertEquals(200, init.status(), "握手失败：" + brief(init.body()));
        String session = init.header("Mcp-Session-Id");
        assertNotNull(session, "握手未回会话号");
        Response deleted = sendAs("DELETE", session);
        assertTrue(deleted.status() == 200 || deleted.status() == 204,
                "DELETE 期望 200/204，实得=" + deleted.status());
        Response after = send("POST", "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"ping\"}", TOKEN, session);
        assertEquals(404, after.status(), "DELETE 后同号应 404，实得=" + after.status());
        FaultLedger.record(info, "boot·真 Tomcat", "会话终止",
                "握手取号 → DELETE → 同号码 ping", "200/204 后 404",
                "delete=" + deleted.status() + " ping=" + after.status(), "重新握手", "PASS");
    }

    @Test
    @DisplayName("drill09 服务重启臂在 boot 内不可行：登记为 NOT RUN 并给出恢复代价口径")
    void restartArmIsNotRunnableInsideBoot(TestInfo info) {
        // 本代结论：MCP server 面随主应用同进程，boot 内无法单独重启；
        // 「服务重启」只能由子进程臂（d61.mcp.subprocess.run）或外部起停复现，
        // 组件级等价臂见 McpReconnectAndRestartTest。此处显式记 NOT RUN，禁写 PASS。
        FaultLedger.record(info, "boot·真 Tomcat", "服务重启",
                "boot 内同进程 server", "需进程级重启",
                "NOT RUN（boot 内不可行；等价臂=组件级 404/rotateSession，真进程臂=子进程门控）",
                "整进程重启（或子进程臂）", "NOT RUN");
        List<String> verdicts = FaultLedger.rows().stream()
                .map(row -> String.valueOf(row.get("verdict")))
                .filter("NOT RUN"::equals)
                .toList();
        assertFalse(verdicts.isEmpty(), "重启臂未落 NOT RUN 即等于把未执行写成通过");
        assertTrue(FaultLedger.rows().stream()
                        .anyMatch(row -> "服务重启".equals(row.get("injectionPoint"))
                                && "NOT RUN".equals(row.get("verdict"))),
                "故障台账里找不到重启臂的 NOT RUN 记录");
    }

    // ---------- 裸 HTTP 工具 ----------

    private record Response(int status, String body, String session) {
        String header(String name) {
            return "Mcp-Session-Id".equals(name) ? session : null;
        }
    }

    private static Response send(String method, String body, String token) throws Exception {
        return send(method, body, token, null);
    }

    private static Response send(String method, String body, String token, String session) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(MCP_URL).openConnection();
        con.setRequestMethod(method);
        con.setConnectTimeout(3000);
        con.setReadTimeout(8000);
        con.setRequestProperty("Content-Type", "application/json");
        con.setRequestProperty("Accept", "application/json, text/event-stream");
        con.setRequestProperty("MCP-Protocol-Version", "2025-06-18");
        if (token != null) {
            con.setRequestProperty("Authorization", "Bearer " + token);
        }
        if (session != null) {
            con.setRequestProperty("Mcp-Session-Id", session);
        }
        if (body != null && !body.isEmpty()) {
            con.setDoOutput(true);
            con.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
        }
        int status = con.getResponseCode();
        InputStream stream = status >= 400 ? con.getErrorStream() : con.getInputStream();
        String text = stream == null ? "" : readAll(stream);
        String sessionId = con.getHeaderField("Mcp-Session-Id");
        con.disconnect();
        return new Response(status, text, sessionId);
    }

    private static Response sendAs(String method, String session) throws Exception {
        return send(method, "", TOKEN, session);
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) > 0) {
            out.write(buffer, 0, read);
        }
        in.close();
        return out.toString(StandardCharsets.UTF_8);
    }

    private static String brief(String text) {
        if (text == null || text.isEmpty()) {
            return "EMPTY";
        }
        String flat = text.replaceAll("\\s+", " ");
        return flat.length() <= 200 ? flat : flat.substring(0, 200) + "...";
    }
}
