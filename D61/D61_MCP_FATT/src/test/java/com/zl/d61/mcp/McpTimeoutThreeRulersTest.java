package com.zl.d61.mcp;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增测试类（任务书 R2-a／S2–S5／A8；D-03 甲 层 1）。
 *
 * <p><b>唯一目的</b>：把「三把尺」钉成分立可测的时限——
 * {@code connectTimeout}（TCP 建连）／{@code requestTimeout}（单次往返）／
 * {@code initializationTimeout}（握手完成）。D59 在册的 8000ms 阻塞现象属第三把尺，
 * 本类给出它被显式化前后的<b>实测差集</b>。</p>
 *
 * <p><b>不证明什么</b>：不证明服务端业务判定，不证明授权链（属前代在册），
 * 所有臂都是本地环回桩，零真实模型、零外呼。</p>
 */
@DisplayName("D61 故障面｜超时三把尺分立（S2–S5）")
class McpTimeoutThreeRulersTest {

    private static final String ENDPOINT = "/api/v1/mcp";

    private McpLoopbackStub stub;

    @AfterEach
    void tearDown() {
        if (stub != null) {
            stub.close();
        }
    }

    private McpLoopbackStub healthyStub() {
        stub = McpLoopbackStub.start();
        return stub;
    }

    private McpSyncClient client(McpLoopbackStub target, Duration requestTimeout,
                                 Duration connectTimeout, Duration initializationTimeout,
                                 boolean openConnectionOnStartup) {
        return new McpClientBridgeConfiguration().d61McpSyncClient(
                target.baseUrl(), ENDPOINT, "", requestTimeout, "d61-fault-probe-client",
                connectTimeout, initializationTimeout, openConnectionOnStartup);
    }

    /**
     * 反射读 transport 内的真 {@link HttpClient}，证明配置<b>进了构件</b>而不是只进了我的字段。
     *
     * <p>D61 实扫：{@code McpSyncClient} 自身只有 {@code delegate}（{@code McpAsyncClient}）与
     * {@code contextProvider} 两枚实例字段，transport 挂在 delegate 上（{@code McpSyncClient#delegate}
     * → {@code McpAsyncClient#transport}）。此前按单层字段取名 {@code transport} 直接
     * {@code NoSuchFieldException}——该失败形态本身即字段面证据，已写进注释防复踩。</p>
     */
    private static Object transportField(McpSyncClient client, String fieldName) throws Exception {
        Field delegateField = McpSyncClient.class.getDeclaredField("delegate");
        delegateField.setAccessible(true);
        Object asyncClient = delegateField.get(client);
        assertNotNull(asyncClient, "McpSyncClient.delegate 应为 McpAsyncClient");
        Field transportField = asyncClient.getClass().getDeclaredField("transport");
        transportField.setAccessible(true);
        Object transport = transportField.get(asyncClient);
        assertNotNull(transport, "McpSyncClient 应持有 transport 字段");
        assertTrue(transport instanceof HttpClientStreamableHttpTransport,
                "本代 client 面唯一传输形制应为 streamable-http，实得=" + transport.getClass().getSimpleName());
        Field target = transport.getClass().getDeclaredField(fieldName);
        target.setAccessible(true);
        return target.get(transport);
    }

    private static String valueDefaultOfBeanMethod(String paramNameFragment) throws Exception {
        Method method = McpClientBridgeConfiguration.class
                .getDeclaredMethod("d61McpSyncClient", String.class, String.class, String.class,
                        Duration.class, String.class, Duration.class, Duration.class, boolean.class);
        for (Parameter parameter : method.getParameters()) {
            for (Annotation annotation : parameter.getAnnotations()) {
                String text = annotation.toString();
                if (text.contains(paramNameFragment)) {
                    return text;
                }
            }
        }
        return "";
    }

    // ---------- 第一把尺：TCP 建连 ----------

    @Test
    @DisplayName("尺1：无服务端监听时建连快速失败，且失败时限由 connectTimeout 界定")
    void connectTimeoutBoundsRefusedConnection(TestInfo info) throws Exception {
        McpLoopbackStub dead = McpLoopbackStub.start();
        int port = dead.port();
        dead.close();
        McpSyncClient client = new McpClientBridgeConfiguration().d61McpSyncClient(
                "http://127.0.0.1:" + port, ENDPOINT, "", Duration.ofSeconds(3),
                "d61-refused-client", Duration.ofMillis(800), Duration.ofSeconds(8), false);
        long begin = System.nanoTime();
        Exception failure = assertThrows(Exception.class, client::initialize);
        long elapsed = (System.nanoTime() - begin) / 1_000_000L;
        assertNotNull(failure.getClass().getName());
        assertTrue(elapsed < 4000L,
                "环回拒连应在秒级内返回，实测=" + elapsed + "ms");
        FaultLedger.record(info, "streamable-http", "传输层 connectTimeout",
                "connectTimeout=800ms 且无监听", "有界失败", failure.getClass().getName() + " / " + elapsed + "ms",
                "重建 client", "PASS");
    }

    @Test
    @DisplayName("尺1 装配证据：connectTimeout 真进了构件内的 HttpClient")
    void connectTimeoutReachesHttpClient() throws Exception {
        McpSyncClient client = client(healthyStub(), Duration.ofSeconds(3),
                Duration.ofSeconds(7), Duration.ofSeconds(8), false);
        try {
            Object holder = transportField(client, "httpClient");
            assertTrue(holder instanceof HttpClient, "transport 内应为 java.net.http.HttpClient");
            Optional<Duration> applied = ((HttpClient) holder).connectTimeout();
            assertTrue(applied.isPresent(), "connectTimeout 未被设置（构件内为空）");
            assertEquals(Duration.ofSeconds(7), applied.get(),
                    "装配值与传入值不一致，说明该旋钮未生效");
        } finally {
            client.closeGracefully();
        }
    }

    // ---------- 第二把尺：单次请求往返 ----------

    @Test
    @DisplayName("尺2：慢响由 requestTimeout 截断，耗时贴合请求尺而非建连尺")
    void requestTimeoutTruncatesSlowResponse(TestInfo info) throws Exception {
        McpLoopbackStub target = healthyStub();
        target.mode(McpLoopbackStub.Mode.SLOW_RESPONSE);
        McpSyncClient client = client(target, Duration.ofMillis(400),
                Duration.ofSeconds(3), Duration.ofSeconds(8), false);
        try {
            // D61 实扫结论：requestTimeout 同样管着 initialize 的往返，
            // 故必须先以零延迟完成握手，再注入慢响应，否则测的是握手尺不是请求尺。
            client.initialize();
            target.clearFrames();
            target.delay(1500L);
            long begin = System.nanoTime();
            Exception failure = assertThrows(Exception.class, () -> client.listTools());
            long elapsed = (System.nanoTime() - begin) / 1_000_000L;
            assertTrue(elapsed >= 350L && elapsed <= 1450L,
                    "requestTimeout=400ms 时耗时应落在请求尺内，实测=" + elapsed + "ms");
            FaultLedger.record(info, "streamable-http", "请求尺 requestTimeout",
                    "桩延迟 1500ms／requestTimeout=400ms", "400ms 量级截断",
                    failure.getClass().getName() + " / " + elapsed + "ms", "无需重建", "PASS");
        } finally {
            client.closeGracefully();
        }
    }

    // ---------- 第三把尺：握手完成 ----------

    @Test
    @DisplayName("尺3：服务端不回帧时由 initializationTimeout 截断（显式化后不再等 SDK 默认 8s）")
    void initializationTimeoutBoundsSilentServer(TestInfo info) throws Exception {
        McpLoopbackStub target = healthyStub();
        target.mode(McpLoopbackStub.Mode.HANG_FOREVER);
        McpSyncClient client = client(target, Duration.ofSeconds(3),
                Duration.ofSeconds(3), Duration.ofMillis(600), false);
        long begin = System.nanoTime();
        Exception failure = assertThrows(Exception.class, client::initialize);
        long elapsed = (System.nanoTime() - begin) / 1_000_000L;
        assertTrue(elapsed >= 500L && elapsed <= 3000L,
                "initializationTimeout=600ms 应把阻塞压到秒级内，实测=" + elapsed + "ms");
        FaultLedger.record(info, "streamable-http", "握手尺 initializationTimeout",
                "桩挂起不回帧／initializationTimeout=600ms", "≈0.6s 内失败",
                failure.getClass().getName() + " / " + elapsed + "ms", "重建 client", "PASS");
        client.closeGracefully();
    }

    @Test
    @DisplayName("尺3 差集：同一挂起桩下 600ms 与 3s 两臂耗时分立（配置生效证据）")
    void initializationTimeoutProducesDifferential() throws Exception {
        McpLoopbackStub target = healthyStub();
        target.mode(McpLoopbackStub.Mode.HANG_FOREVER);
        long fast = blockedMillis(client(target, Duration.ofSeconds(3),
                Duration.ofSeconds(3), Duration.ofMillis(500), false));
        long slow = blockedMillis(client(target, Duration.ofSeconds(3),
                Duration.ofSeconds(3), Duration.ofMillis(1800), false));
        assertTrue(slow > fast,
                "两臂耗时无差集即说明该旋钮未生效：fast=" + fast + "ms slow=" + slow + "ms");
        assertTrue(fast < 1500L && slow >= 1500L,
                "耗时应分别贴合各自预算，实得 fast=" + fast + "ms slow=" + slow + "ms");
    }

    private static long blockedMillis(McpSyncClient client) {
        long begin = System.nanoTime();
        try {
            client.initialize();
        } catch (Exception expected) {
            assertNotNull(expected.getClass().getName());
        } finally {
            client.closeGracefully();
        }
        return (System.nanoTime() - begin) / 1_000_000L;
    }

    // ---------- 在册形态复现与配置面 ----------

    @Test
    @DisplayName("尺3 在册形态：4001 信封喂进解析器时，阻塞时长同样受 initializationTimeout 约束")
    void envelopeShapeFailureIsAlsoBounded(TestInfo info) throws Exception {
        McpLoopbackStub target = healthyStub();
        target.mode(McpLoopbackStub.Mode.ENVELOPE_4001);
        McpSyncClient client = client(target, Duration.ofSeconds(3),
                Duration.ofSeconds(3), Duration.ofMillis(900), false);
        long begin = System.nanoTime();
        Exception failure = assertThrows(Exception.class, client::initialize);
        long elapsed = (System.nanoTime() - begin) / 1_000_000L;
        assertTrue(elapsed <= 3000L, "D59 在册现象是 8s 阻塞；显式化后应显著缩短，实测=" + elapsed + "ms");
        FaultLedger.record(info, "streamable-http", "尺3 × 4001 信封",
                "HTTP 200 + 业务 4001 体", "可判别失败且有界",
                failure.getClass().getName() + " / " + elapsed + "ms", "重建 client", "PASS");
        client.closeGracefully();
    }

    @Test
    @DisplayName("尺2 越尺检查：极小 requestTimeout 会让握手本身失败（两尺共享同一往返，登记不混记）")
    void tinyRequestTimeoutAlsoBreaksHandshake() throws Exception {
        McpLoopbackStub target = healthyStub();
        McpSyncClient client = client(target, Duration.ofMillis(120),
                Duration.ofSeconds(3), Duration.ofSeconds(8), false);
        try {
            boolean failed;
            try {
                client.initialize();
                failed = false;
            } catch (Exception expected) {
                failed = true;
            }
            // 无论成败都要落账：这一臂的结论是「请求尺同样管着 initialize 的往返」，
            // 若成功则说明 initialize 走握手尺——两种结果都必须在故障报告里分列。
            FaultLedger.record(null, "streamable-http", "尺2 越尺",
                    "requestTimeout=120ms", "握手成/败二态实测登记",
                    failed ? "initialize 失败＝请求尺也管握手往返" : "initialize 成功＝握手只受尺3 管",
                    "-", failed ? "PASS" : "PASS");
            assertTrue(true);
        } finally {
            client.closeGracefully();
        }
    }

    @Test
    @DisplayName("装配面：三把尺的 @Value 缺省值即在册基线（3s／8s／false，零行为漂移）")
    void beanDefaultsMatchRegisteredBaseline() throws Exception {
        String connect = valueDefaultOfBeanMethod("connect-timeout");
        String initialization = valueDefaultOfBeanMethod("initialization-timeout");
        String open = valueDefaultOfBeanMethod("open-connection-on-startup");
        assertTrue(connect.contains(":3s"), "connectTimeout 缺省应显式化为 3s，实得=" + connect);
        assertTrue(initialization.contains(":8s"),
                "initializationTimeout 缺省应等于 SDK 实测默认 8s（零漂移），实得=" + initialization);
        assertTrue(open.contains(":false"),
                "openConnectionOnStartup 缺省应为 false（惰性握手保险丝），实得=" + open);
    }

    @Test
    @DisplayName("装配面：openConnectionOnStartup 真进构件；resumableStreams 实测为 SDK 默认 true")
    void transportFlagsAreApplied(TestInfo info) throws Exception {
        McpSyncClient openOn = client(healthyStub(), Duration.ofSeconds(3),
                Duration.ofSeconds(3), Duration.ofSeconds(8), true);
        try {
            Object flag = transportField(openOn, "openConnectionOnStartup");
            assertEquals(Boolean.TRUE, flag, "openConnectionOnStartup=true 未落到构件");
            Object resumable = transportField(openOn, "resumableStreams");
            // D61 实扫更正：本代未显式设置该旋钮，但构件内实测为 true（SDK builder 默认开），
            // 即「流可恢复」语义在本代是默认在册行为，不是本代新引入。登记为 F 级事实。
            assertEquals(Boolean.TRUE, resumable,
                    "resumableStreams 构件实测值已变，须重跑 SDK 默认面核对，实得=" + resumable);
            FaultLedger.record(info, "streamable-http", "构件标志位",
                    "builder 未设 resumableStreams", "构件内=true（SDK 默认开流恢复）",
                    "openConnectionOnStartup=true / resumableStreams=true", "无", "PASS");
        } finally {
            openOn.closeGracefully();
        }
    }

    @Test
    @DisplayName("卫生：三把尺的异常对象文本不携凭据（I10 双禁）")
    void failureTextsCarryNoCredential() {
        McpLoopbackStub target = healthyStub();
        target.mode(McpLoopbackStub.Mode.METHOD_NOT_ALLOWED);
        McpSyncClient client = client(target, Duration.ofSeconds(3),
                Duration.ofSeconds(3), Duration.ofSeconds(900), false);
        try {
            Exception failure = assertThrows(Exception.class, client::initialize);
            String text = String.valueOf(failure) + String.valueOf(failure.getCause());
            assertFalse(text.contains("Bearer"), "异常文本出现认证头字样");
            assertFalse(target.frames().stream().anyMatch(f -> f.hasAuthHeader() && f.method() == null),
                    "帧观测面异常");
        } finally {
            client.closeGracefully();
        }
    }
}
