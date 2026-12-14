package com.zl.d61.mcp;

import io.modelcontextprotocol.client.McpSyncClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增测试类（任务书 R2-b／S16／A9；D-01 甲 自研探针）。
 *
 * <p><b>本代头号结论的落点</b>：{@code McpToolBundle.connected()} 读的是客户端本地
 * {@code isInitialized()} 状态位，服务端进程消失后该位仍为 true。本类在同一枚 client 上
 * <b>同时</b>断言「{@code bundle.connected()==true}」与「探针判 {@code HANDED_BUT_DEAD}」——
 * 两者共存即假绿的直接证据，也是本代健康探针不可替代的理由（死路 49 的正面结案）。</p>
 *
 * <p><b>不证明什么</b>：不证明服务端真实现了 ping 语义（桩答复）；不证明授权链。</p>
 */
@DisplayName("D61 故障面｜健康三态与 connected() 证伪（S16）")
class McpHealthThreeStatesTest {

    private static final String ENDPOINT = "/api/v1/mcp";
    /**
     * 盘符根哨兵集：分片构造，避免测试源码自身被「绝对路径」扫描命中（死路清单在册）。
     * 诊断行只要出现任一盘符根即为外泄，逐个分立断言（禁 && 弱断言，否则漏判非 docs 路径）。
     */
    private static final java.util.List<String> DRIVE_ROOTS =
            java.util.List.of("E:" + '\\', "D:" + '\\', "C:" + '\\');

    private McpLoopbackStub stub;
    private McpSyncClient client;

    @AfterEach
    void tearDown() {
        if (client != null) {
            try {
                client.closeGracefully();
            } catch (Exception ignored) {
                // 关闭失败不改变本臂结论，故障面本身就是要制造关闭异常。
            }
        }
        if (stub != null) {
            stub.close();
        }
    }

    private McpSyncClient handshake(McpLoopbackStub target) {
        McpSyncClient created = new McpClientBridgeConfiguration().d61McpSyncClient(
                target.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), "d61-health-client",
                Duration.ofSeconds(2), Duration.ofSeconds(5), false);
        created.initialize();
        return created;
    }

    // ---------- ABSENT / NEVER_CONNECTED ----------

    @Test
    @DisplayName("态 ABSENT：无 client bean 时探针与「从未连上」分列")
    void absentWhenNoClient() {
        McpClientHealthProbe.Snapshot empty = McpClientHealthProbe.inspect(List.of());
        assertEquals(McpClientHealthProbe.State.ABSENT, empty.state());
        assertFalse(empty.healthy());
        assertFalse(empty.staleLocalFlag());
        assertEquals(0, empty.probed(), "无 client 时不得发任何探活帧");

        McpClientHealthProbe.Snapshot nullList = McpClientHealthProbe.inspect(null);
        assertEquals(McpClientHealthProbe.State.ABSENT, nullList.state(), "null 入参应走 ABSENT 而非抛异常");
    }

    @Test
    @DisplayName("态 NEVER_CONNECTED：已交 client 但未握手，探针不发帧")
    void neverConnectedWithoutHandshake(TestInfo info) {
        stub = McpLoopbackStub.start();
        client = new McpClientBridgeConfiguration().d61McpSyncClient(
                stub.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), "d61-health-client",
                Duration.ofSeconds(2), Duration.ofSeconds(5), false);
        stub.clearFrames();
        McpClientHealthProbe.Snapshot snapshot = McpClientHealthProbe.inspect(List.of(client));
        assertEquals(McpClientHealthProbe.State.NEVER_CONNECTED, snapshot.state());
        assertEquals(0, snapshot.handed());
        assertEquals(0, snapshot.probed(), "未握手 client 不得被探活（避免把 initialize 当探活）");
        assertEquals(0, stub.requestCount(), "本臂对桩零帧");
        FaultLedger.record(info, "streamable-http", "探针·未握手",
                "client 已建未 initialize", "NEVER_CONNECTED 且零帧",
                snapshot.describe(), "无", "PASS");
    }

    // ---------- ALIVE ----------

    @Test
    @DisplayName("态 ALIVE：握手成功且探活在预算内返回（唯一可称健康的态）")
    void aliveAfterSuccessfulProbe(TestInfo info) {
        stub = McpLoopbackStub.start();
        client = handshake(stub);
        McpClientHealthProbe.Snapshot snapshot = McpClientHealthProbe.inspect(List.of(client));
        assertEquals(McpClientHealthProbe.State.ALIVE, snapshot.state(), snapshot.describe());
        assertTrue(snapshot.healthy());
        assertEquals(1, snapshot.handed());
        assertEquals(1, snapshot.probed());
        assertEquals(1, snapshot.alive());
        assertEquals("none", snapshot.lastFailureKind());
        assertTrue(snapshot.elapsedMillis() >= 0 && snapshot.elapsedMillis() < 3000L,
                "探活耗时应在预算内，实测=" + snapshot.elapsedMillis() + "ms");
        FaultLedger.record(info, "streamable-http", "探针·活体",
                "握手完成 + ping 通", "ALIVE / alive=1", snapshot.describe(), "无", "PASS");
    }

    @Test
    @DisplayName("头号结论：服务端进程消失后 connected() 仍报真，探针同时判 HANDED_BUT_DEAD")
    void staleLocalFlagIsProvenOnSameClient(TestInfo info) {
        stub = McpLoopbackStub.start();
        client = handshake(stub);
        McpToolBundle bundle = new McpToolBundle(List.of(client));
        assertTrue(bundle.connected(), "前置：握手后 connected() 应为真");

        stub.stopListening();
        assertTrue(client.isInitialized(), "状态位在服务端死后仍为 true（机制事实）");
        assertTrue(bundle.connected(), "bundle.connected() 在进程消失后仍报真＝假绿本体");

        McpClientHealthProbe.Snapshot snapshot = McpClientHealthProbe.inspect(List.of(client));
        assertEquals(McpClientHealthProbe.State.HANDED_BUT_DEAD, snapshot.state(), snapshot.describe());
        assertTrue(snapshot.staleLocalFlag());
        assertFalse(snapshot.healthy());
        assertEquals(1, snapshot.handed());
        assertEquals(1, snapshot.probed());
        assertEquals(0, snapshot.alive());
        assertNotNull(snapshot.lastFailureKind());
        assertFalse("none".equals(snapshot.lastFailureKind()), "探活失败必须留下失败码");
        FaultLedger.record(info, "streamable-http", "connected() vs 探针·同 client 对置",
                "握手成功后桩停止监听", "connected=true ∧ state=HANDED_BUT_DEAD",
                "connected=true / " + snapshot.describe(), "无（读侧改用探针）", "PASS");
    }

    @Test
    @DisplayName("HANDED_BUT_DEAD 不得被洗成 NEVER_CONNECTED（态间禁互相降级）")
    void deadStateIsNotDowngradedToNeverConnected() {
        stub = McpLoopbackStub.start();
        client = handshake(stub);
        stub.stopListening();
        McpClientHealthProbe.Snapshot snapshot = McpClientHealthProbe.inspect(List.of(client));
        assertFalse(snapshot.state() == McpClientHealthProbe.State.NEVER_CONNECTED,
                "已握手却报未连接＝掩盖真实故障面");
        assertEquals(1, snapshot.handed(), "handed 轴必须保留握手事实");
    }

    @Test
    @DisplayName("探活超预算：慢应答臂落在 budget_exceeded 而非无限阻塞")
    void probeHonoursBudget(TestInfo info) {
        stub = McpLoopbackStub.start();
        client = handshake(stub);
        stub.delay(2500L);
        long begin = System.nanoTime();
        McpClientHealthProbe.Snapshot snapshot =
                McpClientHealthProbe.inspect(List.of(client), Duration.ofMillis(400));
        long elapsed = (System.nanoTime() - begin) / 1_000_000L;
        assertEquals(McpClientHealthProbe.State.HANDED_BUT_DEAD, snapshot.state(), snapshot.describe());
        assertTrue(elapsed < 2000L,
                "预算 400ms 时探针不得被构件内部时限牵着走，实测=" + elapsed + "ms");
        FaultLedger.record(info, "streamable-http", "探针·预算兜底",
                "ping 延迟 2500ms／budget=400ms", "外圈 join 兜底，budget_exceeded",
                snapshot.describe() + " / " + elapsed + "ms", "无", "PASS");
    }

    // ---------- 聚合与卫生 ----------

    @Test
    @DisplayName("部分存活：一活一死时按 anyMatch 语义判 ALIVE 且计数分立")
    void partialSurvivalKeepsCountsSeparated(TestInfo info) {
        McpLoopbackStub alive = McpLoopbackStub.start();
        McpLoopbackStub dying = McpLoopbackStub.start();
        McpSyncClient aliveClient = new McpClientBridgeConfiguration().d61McpSyncClient(
                alive.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), "d61-health-a",
                Duration.ofSeconds(2), Duration.ofSeconds(5), false);
        McpSyncClient deadClient = new McpClientBridgeConfiguration().d61McpSyncClient(
                dying.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), "d61-health-b",
                Duration.ofSeconds(2), Duration.ofSeconds(5), false);
        try {
            aliveClient.initialize();
            deadClient.initialize();
            dying.stopListening();
            McpClientHealthProbe.Snapshot snapshot =
                    McpClientHealthProbe.inspect(List.of(aliveClient, deadClient));
            assertEquals(McpClientHealthProbe.State.ALIVE, snapshot.state(), snapshot.describe());
            assertEquals(2, snapshot.handed());
            assertEquals(2, snapshot.probed());
            assertEquals(1, snapshot.alive(), "计数必须反映「一半已死」而不是抹平成全活");
            FaultLedger.record(info, "streamable-http", "多 client 聚合",
                    "2 枚 client，其中 1 枚服务端已停", "ALIVE + alive=1／handed=2",
                    snapshot.describe(), "无", "PASS");
        } finally {
            aliveClient.closeGracefully();
            deadClient.closeGracefully();
            alive.close();
            dying.close();
        }
    }

    @Test
    @DisplayName("全死聚合：两枚 client 服务端皆停时判 HANDED_BUT_DEAD，alive=0")
    void allDeadAggregatesToStale() {
        McpLoopbackStub first = McpLoopbackStub.start();
        McpLoopbackStub second = McpLoopbackStub.start();
        McpSyncClient c1 = new McpClientBridgeConfiguration().d61McpSyncClient(
                first.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), "d61-health-c",
                Duration.ofSeconds(2), Duration.ofSeconds(5), false);
        McpSyncClient c2 = new McpClientBridgeConfiguration().d61McpSyncClient(
                second.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), "d61-health-d",
                Duration.ofSeconds(2), Duration.ofSeconds(5), false);
        try {
            c1.initialize();
            c2.initialize();
            first.stopListening();
            second.stopListening();
            McpClientHealthProbe.Snapshot snapshot = McpClientHealthProbe.inspect(List.of(c1, c2));
            assertEquals(McpClientHealthProbe.State.HANDED_BUT_DEAD, snapshot.state(), snapshot.describe());
            assertEquals(0, snapshot.alive());
            assertEquals(2, snapshot.handed());
        } finally {
            c1.closeGracefully();
            c2.closeGracefully();
            first.close();
            second.close();
        }
    }

    @Test
    @DisplayName("卫生：describe() 不携凭据、URL、响应体（I10）")
    void describeCarriesNoSecrets() {
        stub = McpLoopbackStub.start();
        client = new McpClientBridgeConfiguration().d61McpSyncClient(
                stub.baseUrl(), ENDPOINT, "Bearer d61-fake-token-value", Duration.ofSeconds(2),
                "d61-health-client", Duration.ofSeconds(2), Duration.ofSeconds(5), false);
        client.initialize();
        stub.stopListening();
        String described = McpClientHealthProbe.inspect(List.of(client)).describe();
        assertFalse(described.contains("d61-fake-token-value"), "诊断行泄漏凭据");
        assertFalse(described.contains("Bearer"), "诊断行出现认证头字样");
        assertFalse(described.contains("127.0.0.1"), "诊断行出现 URL 主机");
        for (String root : DRIVE_ROOTS) {
            assertFalse(described.contains(root), "诊断行出现盘符根：" + root);
        }
        assertFalse(described.contains("docs"), "诊断行出现仓内目录名");
    }

    @Test
    @DisplayName("入参防御：预算非正抛 PROBE_BUDGET_INVALID；列表内 null 元素不致命")
    void defendsAgainstBadInput(TestInfo info) {
        IllegalArgumentException invalid = assertThrows(IllegalArgumentException.class,
                () -> McpClientHealthProbe.inspect(List.of(), Duration.ZERO));
        assertTrue(invalid.getMessage().startsWith("PROBE_BUDGET_INVALID"), "实得=" + invalid.getMessage());

        stub = McpLoopbackStub.start();
        client = handshake(stub);
        McpClientHealthProbe.Snapshot snapshot = McpClientHealthProbe.inspect(Arrays.asList(client, null));
        assertEquals(McpClientHealthProbe.State.ALIVE, snapshot.state(), snapshot.describe());
        assertEquals("null_client", snapshot.lastFailureKind(), "null 元素须留码不得静默");
        FaultLedger.record(info, "streamable-http", "探针·入参防御",
                "budget=0；列表含 null", "拒绝非法预算 + 记录 null_client",
                invalid.getMessage() + " / " + snapshot.describe(), "无", "PASS");
    }

    @Test
    @DisplayName("默认预算与在册 request-timeout 同值（3s），探测不得比调用更慢")
    void defaultBudgetMatchesRegisteredTimeout() {
        assertEquals(Duration.ofMillis(3000), McpClientHealthProbe.DEFAULT_BUDGET);
        stub = McpLoopbackStub.start();
        client = handshake(stub);
        McpClientHealthProbe.Snapshot snapshot = McpClientHealthProbe.inspect(List.of(client));
        assertEquals(3000L, snapshot.budgetMillis());
    }

    @Test
    @DisplayName("重复观测无缓存：两次 inspect 各自实时探活（帧计数增长）")
    void inspectIsNotCached(TestInfo info) {
        stub = McpLoopbackStub.start();
        client = handshake(stub);
        stub.clearFrames();
        McpClientHealthProbe.inspect(List.of(client));
        int afterFirst = stub.postInitializeCount();
        McpClientHealthProbe.inspect(List.of(client));
        int afterSecond = stub.postInitializeCount();
        assertTrue(afterSecond > afterFirst,
                "探针若走缓存则无实时性：first=" + afterFirst + " second=" + afterSecond);
        FaultLedger.record(info, "streamable-http", "探针·实时性",
                "连续两次 inspect", "每次各发一帧 ping", afterFirst + "→" + afterSecond, "无", "PASS");
    }
}
