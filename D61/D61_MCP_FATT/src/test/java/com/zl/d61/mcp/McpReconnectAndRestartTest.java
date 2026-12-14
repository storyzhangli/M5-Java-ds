package com.zl.d61.mcp;

import io.modelcontextprotocol.client.McpSyncClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增测试类（任务书 R2-a 续／S6–S8／A10；D-05 甲 JDK 桩模拟服务重启）。
 *
 * <p><b>覆盖四态</b>：连接成功 → 断连（进程消失）→ 服务重启（会话号换新）→ 恢复（重建 client）。
 * 每态记录四位变化表：{@code isInitialized()}／{@code bundle.connected()}／
 * {@code bundle.generation()}／{@code bundle.visibleToolNames()}——
 * 只要「断连后仍全绿」被写进断言，恢复代价（必须重建 bean）就是可核对的实测结论而非推测。</p>
 *
 * <p><b>真进程重启臂（乙案）未采</b>：本类全部走同 JVM 环回桩，
 * 真子进程臂由 {@code E2eFaultDrillIT} 在 {@code D61_E2E_DRILL} 位开启时补（默认 skipped，
 * 已在状态件登记为 NOT RUN 而非 PASS）。</p>
 */
@DisplayName("D61 故障面｜断连·重启·恢复矩阵（S6–S8）")
class McpReconnectAndRestartTest {

    private static final String ENDPOINT = "/api/v1/mcp";

    private final java.util.List<AutoCloseable> cleanup = new java.util.ArrayList<>();

    @AfterEach
    void tearDown() {
        for (AutoCloseable closeable : cleanup) {
            try {
                closeable.close();
            } catch (Exception ignored) {
                // 故障演练期关闭异常属预期，不得让清理反过来改变用例结论。
            }
        }
        cleanup.clear();
    }

    private McpLoopbackStub stub() {
        McpLoopbackStub created = McpLoopbackStub.start();
        cleanup.add(created);
        return created;
    }

    private McpSyncClient client(McpLoopbackStub target, String name) {
        McpSyncClient created = new McpClientBridgeConfiguration().d61McpSyncClient(
                target.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), name,
                Duration.ofSeconds(2), Duration.ofSeconds(5), false);
        cleanup.add(created);
        return created;
    }

    @Test
    @DisplayName("连接成功基线：握手后四位全绿且可见工具恰 1 枚")
    void healthyBaselineFourSlots(TestInfo info) {
        McpLoopbackStub target = stub();
        McpSyncClient client = client(target, "d61-reconnect-a");
        McpToolBundle bundle = new McpToolBundle(List.of(client));
        client.initialize();

        assertTrue(client.isInitialized());
        assertTrue(bundle.connected());
        assertEquals(0, bundle.generation(), "未经 refresh 时 generation 应为 0（基线）");
        Set<String> names = bundle.visibleToolNames();
        assertEquals(Set.of("get_device_status"), names, "白名单外工具不得进入模型面");
        FaultLedger.record(info, "streamable-http", "连接成功基线",
                "桩 HEALTHY + 白名单 1 枚", "四位全绿",
                "initialized=true connected=true generation=0 names=" + names, "无", "PASS");
    }

    @Test
    @DisplayName("断连：桩停止监听后工具调用抛异常，但本地状态位不回落")
    void disconnectThrowsButFlagStays(TestInfo info) {
        McpLoopbackStub target = stub();
        McpSyncClient client = client(target, "d61-reconnect-b");
        client.initialize();
        target.stopListening();

        Exception failure = assertThrows(Exception.class, client::listTools);
        assertTrue(client.isInitialized(), "断连后本地状态位仍为 true（在册机制）");
        assertNotNull(failure.getClass().getName());
        FaultLedger.record(info, "streamable-http", "断连（进程消失）",
                "initialize 成功后桩 stop", "调用抛异常 + 状态位不回落",
                failure.getClass().getName() + " / isInitialized=" + client.isInitialized(),
                "重建 client", "PASS");
    }

    @Test
    @DisplayName("服务重启：会话号换新后旧会话请求得 404，客户端可判别为会话失效")
    void serverRestartExpiresSession(TestInfo info) {
        McpLoopbackStub target = stub();
        target.mode(McpLoopbackStub.Mode.SESSION_EXPIRED_404);
        McpSyncClient client = client(target, "d61-reconnect-c");
        client.initialize();
        String issued = target.currentSession();

        target.rotateSession();
        Exception failure = assertThrows(Exception.class, () -> client.ping());
        List<McpLoopbackStub.ObservedFrame> afterRotate = target.frames().stream()
                .filter(f -> f.status() == 404).toList();
        assertFalse(afterRotate.isEmpty(), "重启臂未产生 404 观测即说明桩未按会话判据工作");
        assertTrue(afterRotate.get(0).hasSessionHeader(), "404 请求应携带旧会话头");
        FaultLedger.record(info, "streamable-http", "服务重启·旧会话失效",
                    "握手取会话 " + issued + " 后 rotateSession",
                    "后续请求 404，异常可判",
                    failure.getClass().getName() + " / 404帧数=" + afterRotate.size(),
                    "重建 client（重新握手取新会话）", "PASS");
    }

    @Test
    @DisplayName("恢复代价：新桩（新地址）下旧 client 不可自愈，重建 client 即恢复")
    void recoveryRequiresRebuildingClient(TestInfo info) {
        McpLoopbackStub first = stub();
        McpSyncClient stale = client(first, "d61-reconnect-d");
        stale.initialize();
        first.stopListening();
        assertThrows(Exception.class, stale::listTools);

        McpLoopbackStub second = stub();
        assertThrows(Exception.class, stale::listTools, "旧 client 指向已死地址，不得自愈");

        McpSyncClient rebuilt = client(second, "d61-reconnect-e");
        rebuilt.initialize();
        assertNotNull(rebuilt.listTools(), "重建 client 后立即恢复可用");
        FaultLedger.record(info, "streamable-http", "恢复路径",
                "旧 client 指向死桩 + 新桩另起", "旧不自愈／重建即恢复",
                "stale 仍抛异常；rebuilt tools=" + rebuilt.listTools().tools().size(),
                "重建 client bean", "PASS");
    }

    @Test
    @DisplayName("refresh 通道：generation 递增且工具面稳定（工具列表变化的可核通道）")
    void refreshAdvancesGeneration(TestInfo info) {
        McpLoopbackStub target = stub();
        McpSyncClient client = client(target, "d61-reconnect-f");
        McpToolBundle bundle = new McpToolBundle(List.of(client));
        client.initialize();
        Set<String> before = bundle.visibleToolNames();
        assertEquals(0, bundle.generation());
        bundle.refresh();
        bundle.refresh();
        assertEquals(2, bundle.generation(), "两次 refresh 应累计两代");
        assertEquals(before, bundle.visibleToolNames(), "桩面工具未变时可见集须稳定");
        int listed = (int) target.frames().stream().filter(f -> "tools/list".equals(f.method())).count();
        assertTrue(listed >= 2, "缓存失效后必须重新 listTools，实测帧数=" + listed);
        FaultLedger.record(info, "streamable-http", "工具列表变化通道",
                "连续两次 refresh", "generation 2 + 重新拉取",
                "generation=" + bundle.generation() + " tools/list帧=" + listed, "无", "PASS");
    }

    @Test
    @DisplayName("断连后的 bundle 行为：connected() 仍真、callbacks() 不升级为业务异常")
    void bundleDegradesGracefullyAfterDisconnect(TestInfo info) {
        McpLoopbackStub target = stub();
        McpSyncClient client = client(target, "d61-reconnect-g");
        McpToolBundle bundle = new McpToolBundle(List.of(client));
        client.initialize();
        bundle.callbacks();
        target.stopListening();

        assertTrue(bundle.connected(), "在册假绿现象，须与探针结论并列登记");
        McpClientHealthProbe.Snapshot snapshot = McpClientHealthProbe.inspect(List.of(client));
        assertEquals(McpClientHealthProbe.State.HANDED_BUT_DEAD, snapshot.state());
        List<org.springframework.ai.tool.ToolCallback> callbacks = bundle.callbacks();
        assertNotNull(callbacks, "缓存态读取不得因断连抛业务异常（优雅降级）");
        FaultLedger.record(info, "streamable-http", "bundle 降级面",
                "断连后读 callbacks/connected", "零异常抛出 + 缓存仍在",
                "connected=true / state=" + snapshot.state() + " / callbacks=" + callbacks.size(),
                "重建 client 后 refresh()", "PASS");
    }

    @Test
    @DisplayName("握手前调用：未 initialize 的 client 经 bundle 首用补握手（惰性保险丝）")
    void lazyFirstUseCompletesHandshake(TestInfo info) {
        McpLoopbackStub target = stub();
        McpSyncClient client = client(target, "d61-reconnect-h");
        McpToolBundle bundle = new McpToolBundle(List.of(client));
        assertFalse(client.isInitialized(), "前置：未握手");
        Set<String> names = bundle.visibleToolNames();
        assertTrue(client.isInitialized(), "首用应触发补握手");
        assertEquals(Set.of("get_device_status"), names);
        FaultLedger.record(info, "streamable-http", "惰性首用",
                "未 initialize 直接读 callbacks", "补握手成功",
                "isInitialized=" + client.isInitialized() + " names=" + names, "无", "PASS");
    }

    @Test
    @DisplayName("服务不可用首用：connected() 诚实为假，但 callbacks() 实测抛异常（DEF-D61-01）")
    void unavailableServerPropagatesFromCallbacks(TestInfo info) {
        McpLoopbackStub target = stub();
        target.stopListening();
        McpSyncClient client = client(target, "d61-reconnect-i");
        McpToolBundle bundle = new McpToolBundle(List.of(client));

        // 轴 1（在册语义成立）：connected() 吞连接异常、诚实返回 false。
        assertFalse(bundle.connected(), "连接失败时 connected() 不得报真");
        assertFalse(client.isInitialized(), "连接失败须诚实保持未初始化");

        // 轴 2（在册表述不成立）：首用取回调时 provider 抛 RuntimeException，
        // 而 DeepSeekAiChatService#isMcpDeviceMounted(L116) 与 #buildModelOptions(L434) 均未捕获
        // → 「对话主链对 MCP 面故障零耦合」只在 connected() 轴成立，在 callbacks() 轴不成立。
        RuntimeException failure = assertThrows(RuntimeException.class, bundle::callbacks);
        FaultLedger.record(info, "streamable-http", "服务端不可用·首用",
                "地址无监听时读 connected()/callbacks()",
                "connected=false（符合在册）／callbacks 抛异常（与在册表述不符）",
                "connected=false / " + failure.getClass().getName() + ": " + briefMessage(failure),
                "需在 callbacks() 侧加吞异常，或调用点包 try（本代未改，见 DEF-D61-01）", "FAIL→DEF");
    }

    /** 异常摘要（去换行、限长，禁把整段响应体写进证据件）。 */
    private static String briefMessage(Throwable t) {
        String text = String.valueOf(t.getMessage()).replaceAll("\\s+", " ");
        return text.length() <= 160 ? text : text.substring(0, 160) + "...";
    }

    @Test
    @DisplayName("会话头观测：握手后请求带会话头，握手请求本身不带（帧卫生口径核对）")
    void sessionHeaderOnlyOnSubsequentRequests(TestInfo info) {
        McpLoopbackStub target = stub();
        McpSyncClient client = client(target, "d61-reconnect-j");
        client.initialize();
        client.ping();
        List<McpLoopbackStub.ObservedFrame> frames = target.frames();
        McpLoopbackStub.ObservedFrame initialize = frames.stream()
                .filter(f -> "initialize".equals(f.method())).findFirst().orElseThrow();
        McpLoopbackStub.ObservedFrame ping = frames.stream()
                .filter(f -> "ping".equals(f.method())).findFirst().orElseThrow();
        assertFalse(initialize.hasSessionHeader(), "initialize 阶段客户端尚无会话号");
        assertTrue(ping.hasSessionHeader(), "握手后的请求应复用会话号");
        FaultLedger.record(info, "streamable-http", "会话头生命周期",
                "initialize→ping 两帧对照", "首帧无／次帧有",
                "initialize.hasSession=" + initialize.hasSessionHeader()
                        + " ping.hasSession=" + ping.hasSessionHeader(),
                "无", "PASS");
    }

    @Test
    @DisplayName("凭据面：桥接注入的身份头在桩侧只以「有无」留痕，帧件零凭据值（I10）")
    void authHeaderObservedOnlyAsPresence() {
        McpLoopbackStub target = stub();
        McpSyncClient client = new McpClientBridgeConfiguration().d61McpSyncClient(
                target.baseUrl(), ENDPOINT, "Bearer d61-secret-token", Duration.ofSeconds(2),
                "d61-reconnect-k", Duration.ofSeconds(2), Duration.ofSeconds(5), false);
        cleanup.add(client);
        client.initialize();
        List<McpLoopbackStub.ObservedFrame> frames = target.frames();
        assertTrue(frames.stream().anyMatch(McpLoopbackStub.ObservedFrame::hasAuthHeader),
                "身份头未注入则本代授权链前提不成立");
        String dump = frames.toString();
        assertFalse(dump.contains("d61-secret-token"), "帧观测面泄漏凭据原文");
    }

    @Test
    @DisplayName("405 臂：传输层把非预期状态码如实抛出（不静默成空结果）")
    void methodNotAllowedSurfaces(TestInfo info) {
        McpLoopbackStub target = stub();
        target.mode(McpLoopbackStub.Mode.METHOD_NOT_ALLOWED);
        McpSyncClient client = client(target, "d61-reconnect-l");
        Exception failure = assertThrows(Exception.class, client::initialize);
        FaultLedger.record(info, "streamable-http", "非法方法面 405",
                "桩一律 405", "握手失败且不静默", failure.getClass().getName(),
                "修服务端方法面", "PASS");
    }
}
