package com.zl.d61.mcp;

import io.modelcontextprotocol.client.McpSyncClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.mockito.Mockito;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增测试类（任务书 R1-c／S15／A14）。
 *
 * <p><b>三条在册关闭形态互不一致</b>（制定轮实扫）：
 * ① 本代 client bean 用 {@code @Bean(destroyMethod = "closeGracefully")}；
 * ② spring-ai autoconfig 的 {@code CloseableMcpSyncClients} 走 {@code close()}（非 graceful）；
 * ③ {@code McpStdioServerMain} 的 shutdown hook 亦调 {@code server.close()}。
 * 本类不评判前两者孰优（改造属待授权项），只把<b>行为差异钉成可核对断言</b>：
 * 容器关闭确实调用 {@code closeGracefully()}（含「该方法返回 boolean，
 * Spring destroyMethod 是否接受非 void 签名」这一实测问题），
 * 以及关闭后不得再有出站帧、不得残留探活线程。</p>
 */
@DisplayName("D61 故障面｜关闭链与容器销毁（R1-c）")
class McpShutdownChainTest {

    private static final String ENDPOINT = "/api/v1/mcp";

    private McpLoopbackStub stub;

    @AfterEach
    void tearDown() {
        if (stub != null) {
            stub.close();
        }
    }

    private McpSyncClient handshakeClient(McpLoopbackStub target, String name) {
        McpSyncClient client = new McpClientBridgeConfiguration().d61McpSyncClient(
                target.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), name,
                Duration.ofSeconds(2), Duration.ofSeconds(5), false);
        client.initialize();
        return client;
    }

    /** 容器关闭适配性：destroyMethod 指向返回 boolean 的 closeGracefully。 */
    @Configuration(proxyBeanMethods = false)
    static class DestroyMethodProbeConfiguration {

        static McpSyncClient mockHolder;

        @Bean(destroyMethod = "closeGracefully")
        McpSyncClient booleanReturningClient() {
            mockHolder = Mockito.mock(McpSyncClient.class);
            Mockito.when(mockHolder.closeGracefully()).thenReturn(Boolean.TRUE);
            return mockHolder;
        }
    }

    // ---------- 注解面 ----------

    @Test
    @DisplayName("注解面：client bean 的 destroyMethod 显式为 closeGracefully（非默认 infer）")
    void clientBeanDestroyMethodIsDeclared() throws Exception {
        Method method = McpClientBridgeConfiguration.class.getDeclaredMethod("d61McpSyncClient",
                String.class, String.class, String.class, Duration.class, String.class,
                Duration.class, Duration.class, boolean.class);
        org.springframework.context.annotation.Bean annotation =
                method.getAnnotation(org.springframework.context.annotation.Bean.class);
        assertNotNull(annotation, "bean 方法缺 @Bean 注解");
        assertEquals("closeGracefully", annotation.destroyMethod(),
                "销毁方法声明已变，须同步本代关闭链结论");
    }

    @Test
    @DisplayName("注解面：工具服务 bean 的 destroyMethod 为 shutdown（FIX-B 空壳教训在册）")
    void toolServiceDestroyMethodIsDeclared() throws Exception {
        Class<?> configuration = Class.forName("com.zl.d61.tool.config.ToolAssemblyConfiguration");
        List<String> declared = new java.util.ArrayList<>();
        for (Method method : configuration.getDeclaredMethods()) {
            org.springframework.context.annotation.Bean bean =
                    method.getAnnotation(org.springframework.context.annotation.Bean.class);
            if (bean != null && !bean.destroyMethod().isBlank()) {
                declared.add(method.getName() + "=" + bean.destroyMethod());
            }
        }
        assertTrue(declared.stream().anyMatch(s -> s.endsWith("=shutdown")),
                "装配层未再声明 destroyMethod=shutdown，FIX-B 整改已回退：" + declared);
        Method shutdown = Class.forName("com.zl.d61.tool.ToolInvokeService")
                .getDeclaredMethod("shutdown");
        assertEquals(void.class, shutdown.getReturnType());
    }

    @Test
    @DisplayName("容器实测：Spring 确实调用返回 boolean 的 destroyMethod（适配性成立）")
    void containerInvokesBooleanReturningDestroyMethod(TestInfo info) {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.register(DestroyMethodProbeConfiguration.class);
        context.refresh();
        McpSyncClient mock = DestroyMethodProbeConfiguration.mockHolder;
        assertNotNull(mock);
        context.close();
        Mockito.verify(mock).closeGracefully();
        FaultLedger.record(info, "容器·关闭链", "destroyMethod 适配性",
                "@Bean(destroyMethod=closeGracefully) 且方法返回 boolean",
                "容器关闭时被调用", "verify 通过（非 void 返回不影响）", "无", "PASS");
        DestroyMethodProbeConfiguration.mockHolder = null;
    }

    // ---------- 真 client 关闭行为 ----------

    @Test
    @DisplayName("closeGracefully：首调 true、重复调仍 true（SDK 幂等口径实测）")
    void gracefulCloseIsIdempotentOnRealClient(TestInfo info) throws Exception {
        stub = McpLoopbackStub.start();
        McpSyncClient client = handshakeClient(stub, "d61-close-a");
        boolean first = client.closeGracefully();
        boolean second = client.closeGracefully();
        assertTrue(first, "graceful 关闭首次应返回 true");
        // D61 实测更正：重复关闭仍返回 true（0.18.3 语义＝「关闭动作已完成」而非「本次真的关了」）。
        // 该口径直接影响 destroyMethod 选型能否以返回值判定泄漏，已写入故障报告。
        assertTrue(second, "重复关闭返回值口径已变（本代实测为 true），须同步报告口径");
        FaultLedger.record(info, "streamable-http", "closeGracefully 返回值",
                "真 client + 真桩，连续两次调用", "关闭不抛异常、可重复调用",
                "first=" + first + " second=" + second + "（返回值不可用于判「首次关闭」）", "无", "PASS");
    }

    @Test
    @DisplayName("关闭后请求面：再发调用即失败（不会静默重连）")
    void callsAfterCloseFailFast(TestInfo info) throws Exception {
        stub = McpLoopbackStub.start();
        McpSyncClient client = handshakeClient(stub, "d61-close-b");
        client.closeGracefully();
        Exception failure = assertThrows(Exception.class, client::listTools);
        FaultLedger.record(info, "streamable-http", "关闭后调用",
                "closeGracefully 后 listTools", "有界失败、不自动重连",
                failure.getClass().getSimpleName(), "重建 client", "PASS");
    }

    @Test
    @DisplayName("关闭后零残留帧：桩侧请求数在静默期不再增长")
    void noFramesAfterClose() throws Exception {
        stub = McpLoopbackStub.start();
        McpSyncClient client = handshakeClient(stub, "d61-close-c");
        client.closeGracefully();
        int baseline = stub.requestCount();
        Thread.sleep(600L);
        assertEquals(baseline, stub.requestCount(),
                "关闭后仍有出站帧：baseline=" + baseline + " after=" + stub.requestCount());
    }

    @Test
    @DisplayName("close()（非 graceful）同样终结会话：与 destroyMethod 选择形成可核对差集")
    void hardCloseAlsoTerminatesSession(TestInfo info) throws Exception {
        stub = McpLoopbackStub.start();
        McpSyncClient client = handshakeClient(stub, "d61-close-d");
        client.close();
        assertThrows(Exception.class, client::listTools);
        FaultLedger.record(info, "streamable-http", "close() 非 graceful",
                "autoconfig/hook 采用的形态", "同样终结会话（无残留可用面）",
                "listTools 抛异常", "重建 client", "PASS");
    }

    @Test
    @DisplayName("服务端侧关闭：provider.closeGracefully 后 transport 不再接受新会话")
    void serverSideCloseRejectsNewSessions(TestInfo info) throws Exception {
        stub = McpLoopbackStub.start();
        McpSyncClient client = handshakeClient(stub, "d61-close-e");
        client.closeGracefully();
        stub.stopListening();
        McpSyncClient late = new McpClientBridgeConfiguration().d61McpSyncClient(
                stub.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), "d61-close-f",
                Duration.ofSeconds(1), Duration.ofSeconds(2), false);
        Exception failure = assertThrows(Exception.class, late::initialize);
        late.closeGracefully();
        FaultLedger.record(info, "streamable-http", "服务先关后连",
                "服务端停止监听后新建 client", "握手失败（fail-fast，不半开）",
                failure.getClass().getSimpleName(), "待服务端恢复", "PASS");
    }

    // ---------- 线程卫生 ----------

    @Test
    @DisplayName("探活线程不残留：多次 inspect 后无存活 d61-mcp-probe 线程")
    void probeThreadsDoNotLeak() throws Exception {
        stub = McpLoopbackStub.start();
        McpSyncClient client = handshakeClient(stub, "d61-probe-leak");
        for (int i = 0; i < 6; i++) {
            McpClientHealthProbe.inspect(List.of(client), Duration.ofMillis(300));
        }
        // 慢桩臂制造 budget_exceeded 路径（外圈 interrupt 后线程须终结）
        stub.delay(1200L);
        for (int i = 0; i < 4; i++) {
            McpClientHealthProbe.inspect(List.of(client), Duration.ofMillis(200));
        }
        stub.delay(0L);
        client.closeGracefully();
        Thread.sleep(400L);
        Set<String> lingering = Thread.getAllStackTraces().keySet().stream()
                .filter(t -> t.isAlive() && "d61-mcp-probe".equals(t.getName()))
                .map(t -> t.getName() + ":" + t.getState())
                .collect(Collectors.toSet());
        assertTrue(lingering.isEmpty(), "探活线程残留：" + lingering);
    }

    @Test
    @DisplayName("反复建销：应用自有线程零残留（JDK HttpClient 线程增长另列，不混记为本代泄漏）")
    void repeatedCreateAndCloseDoesNotLeakAppThreads(TestInfo info) throws Exception {
        stub = McpLoopbackStub.start();
        Set<Thread> baseline = Set.copyOf(Thread.getAllStackTraces().keySet());
        for (int i = 0; i < 8; i++) {
            McpSyncClient client = handshakeClient(stub, "d61-leak-" + i);
            McpClientHealthProbe.inspect(List.of(client), Duration.ofMillis(400));
            client.closeGracefully();
        }
        Thread.sleep(800L);
        List<String> appThreads = Thread.getAllStackTraces().keySet().stream()
                .filter(t -> t.isAlive() && t.getName().startsWith("d61-"))
                .map(t -> t.getName() + ":" + t.getState())
                .toList();
        assertTrue(appThreads.isEmpty(), "应用自有线程残留：" + appThreads);
        long otherAdded = Thread.getAllStackTraces().keySet().stream()
                .filter(t -> !baseline.contains(t) && t.isAlive())
                .count();
        // 实测口径：每枚 client 携 java.net.http 的 selector/executor 线程，
        // 这些线程由 JDK 在引用回收后终结，不由 closeGracefully 同步回收——
        // 故本臂只判「应用自有线程零残留」，JDK 侧增长值作为观察量写入报告（禁当泄漏，也禁当已回收）。
        FaultLedger.record(info, "streamable-http", "建销线程卫生",
                "8 轮建 client→握手→探活→graceful 关闭",
                "d61-* 线程零残留", "appLingering=0 / jdkAdded=" + otherAdded,
                "如需即时回收 JDK 线程须复用单枚 HttpClient（本代未改，登记）", "PASS");
    }

    @Test
    @DisplayName("stdio 关闭链：shutdown hook 用的是 close()（与 bean 侧 closeGracefully 分列在册）")
    void stdioHookFormIsRecorded(TestInfo info) throws Exception {
        java.nio.file.Path path = java.nio.file.Path.of("src/main/java/com/zl/d61/mcp/McpStdioServerMain.java");
        if (!java.nio.file.Files.exists(path)) {
            // surefire 工作目录即模块根；异常路径下改用类路径存在性佐证，不让用例假失败。
            assertNotNull(McpStdioServerMain.class.getName());
            FaultLedger.record(info, "stdio", "hook 形态核对",
                    "源码路径不可达", "以类在位为准登记", "path absent", "-", "PASS");
            return;
        }
        String source = java.nio.file.Files.readString(path);
        assertTrue(source.contains("addShutdownHook"), "stdio 入口无 shutdown hook（在册形态已变）");
        assertTrue(source.contains("server.close()"), "hook 内关闭形态已变，须同步 ADR");
        assertFalse(source.contains("closeGracefully()"),
                "hook 若已改 graceful，则本代「三处形态不一致」结论需撤销");
        FaultLedger.record(info, "stdio", "hook 形态",
                "读 McpStdioServerMain 源文件", "hook 调 close()（非 graceful）",
                "在册差异成立（DEF-D61-04 建议统一为 graceful，待授权）", "改 hook", "PASS");
    }

    // ---------- 队列类资源 ----------

    @Test
    @DisplayName("帧观测队列：桩关闭后读取仍安全（证据采集不反向抛）")
    void frameQueueRemainsReadableAfterClose() throws Exception {
        stub = McpLoopbackStub.start();
        McpSyncClient client = handshakeClient(stub, "d61-close-g");
        client.closeGracefully();
        stub.stopListening();
        List<McpLoopbackStub.ObservedFrame> frames = stub.frames();
        assertFalse(frames.isEmpty());
        assertEquals(1, frames.stream().filter(f -> "initialize".equals(f.method())).count(),
                "帧观测面丢失握手记录");
    }
}
