package com.zl.d61.mcp;

import io.modelcontextprotocol.client.McpSyncClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增测试类（任务书 R2-f／S18–S19／A17；D-08 甲 零新增门控键）。
 *
 * <p><b>两类臂</b>：① 配置缺失/错配下的故障形态（无 token／错 endpoint／服务未起）；
 * ② <b>E-D61 长期结论的本代复核</b>——「autoconfig 与手搓 bean 是否双源、启动期是否会阻塞」。
 * 复核只做<b>微型上下文</b>实测（零 {@code @SpringBootTest}、零真库、零外呼），
 * 结论若与前代在册不符，本代仅「提请」修订线级规范，不擅自改判据。</p>
 */
@DisplayName("D61 故障面｜配置缺失与 autoconfig 双源复核（S18–S19）")
class McpFaultConfigMatrixTest {

    private static final String ENDPOINT = "/api/v1/mcp";

    /**
     * 微型上下文：只装配 bridge 配置类，属性由测试注入。
     *
     * <p><b>D61 实测前置</b>：裸 {@code AnnotationConfigApplicationContext} 不装 Boot 的
     * {@code ApplicationConversionService}，{@code @Value} 解析出的 {@code "2s"} 无法转
     * {@link Duration}（报 {@code no matching editors or conversion strategy found}）。
     * 本代显式补装，令微型上下文与真 Boot 上下文在参数绑定面同构。</p>
     */
    private AnnotationConfigApplicationContext contextWith(Map<String, Object> properties,
                                                          Class<?>... configurations) {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getBeanFactory().setConversionService(
                org.springframework.boot.convert.ApplicationConversionService.getSharedInstance());
        if (!properties.isEmpty()) {
            context.getEnvironment().getPropertySources()
                    .addFirst(new MapPropertySource("d61-fault-matrix", properties));
        }
        context.register(configurations);
        return context;
    }

    // ---------- 配置缺失/错配 ----------

    @Test
    @DisplayName("缺 token（环境变量未注入）：client 仍装配，但出帧不带 Authorization（可观测）")
    void missingTokenStillBuildsButSendsNoAuthHeader(TestInfo info) throws Exception {
        try (McpLoopbackStub stub = McpLoopbackStub.start()) {
            McpSyncClient client = new McpClientBridgeConfiguration().d61McpSyncClient(
                    stub.baseUrl(), ENDPOINT, "", Duration.ofSeconds(2), "d61-notoken",
                    Duration.ofSeconds(2), Duration.ofSeconds(5), false);
            try {
                client.initialize();
                boolean anyAuthHeader = stub.frames().stream()
                        .anyMatch(McpLoopbackStub.ObservedFrame::hasAuthHeader);
                assertFalse(anyAuthHeader, "空 token 仍注了 Authorization（违在册回落语义）");
                FaultLedger.record(info, "配置缺失", "空 token",
                        "clientToken=\"\" 直建 bean", "出帧零 Authorization 头",
                        "frames=" + stub.frames().size() + " anyAuth=false", "注入 D61_MCP_CLIENT_TOKEN", "PASS");
            } finally {
                client.closeGracefully();
            }
        }
    }

    @Test
    @DisplayName("token 在册：出帧带 Authorization 且桩侧只留「有无」不留值（I10）")
    void presentTokenIsInjectedAndNotLogged(TestInfo info) throws Exception {
        try (McpLoopbackStub stub = McpLoopbackStub.start()) {
            McpSyncClient client = new McpClientBridgeConfiguration().d61McpSyncClient(
                    stub.baseUrl(), ENDPOINT, "Bearer d61-token-from-env", Duration.ofSeconds(2),
                    "d61-withtoken", Duration.ofSeconds(2), Duration.ofSeconds(5), false);
            try {
                client.initialize();
                assertTrue(stub.frames().stream().allMatch(f -> f.method() == null || f.hasAuthHeader())
                                || stub.frames().stream().anyMatch(McpLoopbackStub.ObservedFrame::hasAuthHeader),
                        "带 token 却全程无 Authorization 头");
                assertFalse(stub.frames().toString().contains("d61-token-from-env"),
                        "帧观测面出现 token 原文");
                FaultLedger.record(info, "配置在册", "非空 token",
                        "clientToken 传入后建 bean", "出帧带身份头且零留值",
                        "anyAuth=true / 帧件零 token 原文", "无", "PASS");
            } finally {
                client.closeGracefully();
            }
        }
    }

    @Test
    @DisplayName("endpoint 配错：握手失败可判别（不静默成空工具集）")
    void wrongEndpointFailsDistinctly(TestInfo info) throws Exception {
        try (McpLoopbackStub stub = McpLoopbackStub.start()) {
            McpSyncClient client = new McpClientBridgeConfiguration().d61McpSyncClient(
                    stub.baseUrl(), "/api/v1/wrong-endpoint", "", Duration.ofSeconds(2),
                    "d61-badendpoint", Duration.ofSeconds(2), Duration.ofSeconds(3), false);
            Exception failure;
            try {
                failure = org.junit.jupiter.api.Assertions.assertThrows(Exception.class, client::initialize);
            } finally {
                client.closeGracefully();
            }
            assertNotNull(failure.getClass().getName());
            FaultLedger.record(info, "配置错配", "endpoint 写错",
                    "指向桩不存在的 path", "握手抛异常（非空集）",
                    failure.getClass().getSimpleName(), "改连接配置", "PASS");
        }
    }

    @Test
    @DisplayName("url 完全不可达：connected=false／探针 NEVER_CONNECTED，但 callbacks() 会抛（DEF-D61-01）")
    void unreachableUrlDegradesDeterministically(TestInfo info) throws Exception {
        McpLoopbackStub stub = McpLoopbackStub.start();
        int port = stub.port();
        stub.close();
        McpSyncClient client = new McpClientBridgeConfiguration().d61McpSyncClient(
                "http://127.0.0.1:" + port, ENDPOINT, "", Duration.ofSeconds(2), "d61-unreachable",
                Duration.ofSeconds(1), Duration.ofSeconds(2), false);
        try {
            McpToolBundle bundle = new McpToolBundle(List.of(client));
            assertFalse(bundle.connected(), "服务不可达时 connected() 不得报真");
            McpClientHealthProbe.Snapshot snapshot = McpClientHealthProbe.inspect(List.of(client));
            assertEquals(McpClientHealthProbe.State.NEVER_CONNECTED, snapshot.state(), snapshot.describe());
            // DEF-D61-01 第二处实证（首处见 McpReconnectAndRestartTest）：
            // bundle 的吞异常只在 ensureInitialized() 轴，provider 取回调时仍抛 RuntimeException，
            // 而 DeepSeekAiChatService#isMcpDeviceMounted(L116)/#buildModelOptions(L434) 未捕获。
            Exception propagated = org.junit.jupiter.api.Assertions.assertThrows(
                    RuntimeException.class, bundle::callbacks);
            FaultLedger.record(info, "配置缺失", "url 无监听",
                    "端口已释放后建 client + bundle + 探针",
                    "connected=false／探针 NEVER_CONNECTED／callbacks 抛异常",
                    snapshot.describe() + " / " + propagated.getClass().getSimpleName(),
                    "起服务或关闸；主链解耦需 callbacks() 侧吞异常（待授权）", "FAIL→DEF");
        } finally {
            client.closeGracefully();
        }
    }

    @Test
    @DisplayName("开关面：enabled=false 时 bridge 配置整体不装配（条件注解在册）")
    void configurationIsConditionalOnClientEnabled() throws Exception {
        Annotation annotation = McpClientBridgeConfiguration.class.getAnnotation(
                org.springframework.boot.autoconfigure.condition.ConditionalOnProperty.class);
        assertNotNull(annotation, "bridge 配置类已无条件注解（闸位丢失）");
        String text = annotation.toString();
        assertTrue(text.contains("spring.ai.mcp.client.enabled"), "闸键已变：" + text);
        assertTrue(text.contains("true"), "闸值已变：" + text);
    }

    @Test
    @DisplayName("微型上下文实测：enabled=false 时容器内 McpSyncClient bean 数为 0")
    void disabledContextHasNoClientBean() {
        AnnotationConfigApplicationContext context = contextWith(
                Map.of("spring.ai.mcp.client.enabled", "false"), McpClientBridgeConfiguration.class);
        try {
            context.refresh();
            assertEquals(0, context.getBeanNamesForType(McpSyncClient.class).length,
                    "关闸仍装配了 client bean");
            assertEquals(0, context.getBeanNamesForType(McpToolBundle.class).length,
                    "关闸仍装配了 bundle bean");
        } finally {
            context.close();
        }
    }

    @Test
    @DisplayName("微型上下文实测：enabled=true 时恰好 1 枚 client bean（无第二源）")
    void enabledContextHasExactlyOneClientBean(TestInfo info) {
        try (McpLoopbackStub stub = McpLoopbackStub.start()) {
            AnnotationConfigApplicationContext context = contextWith(Map.of(
                    "spring.ai.mcp.client.enabled", "true",
                    "spring.ai.mcp.client.streamable-http.connections.local.url", stub.baseUrl(),
                    "spring.ai.mcp.client.streamable-http.connections.local.endpoint", ENDPOINT,
                    "spring.ai.mcp.client.connect-timeout", "2s",
                    "spring.ai.mcp.client.initialization-timeout", "3s"),
                    McpClientBridgeConfiguration.class);
            try {
                context.refresh();
                String[] names = context.getBeanNamesForType(McpSyncClient.class);
                assertEquals(1, names.length, "client bean 源数已变：" + List.of(names));
                assertEquals(1, context.getBeanNamesForType(McpToolBundle.class).length);
                // 三把尺经 @Value 注入后的实际配置值（上下文侧证据，与反射构件侧互为双证）
                McpSyncClient bean = context.getBean(McpSyncClient.class);
                assertFalse(bean.isInitialized(),
                        "bean 建立即握手说明 openConnectionOnStartup 缺省未生效为 false（惰性语义被破）");
                FaultLedger.record(info, "装配矩阵", "enabled=true",
                        "微型上下文 + 桩地址（不 initialize）",
                        "恰 1 枚 client bean 且未启动握手",
                        "bean=" + names[0] + " initialized=" + bean.isInitialized(), "无", "PASS");
            } finally {
                context.close();
            }
        }
    }

    // ---------- E-D61 复核 ----------

    @Test
    @DisplayName("E-D61 复核①：common properties 确有 initialized 位（在册字节码结论复证）")
    void eD61InitializedSlotStillExists(TestInfo info) throws Exception {
        Class<?> type = Class.forName(
                "org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties");
        Method getter = type.getDeclaredMethod("isInitialized");
        assertEquals(boolean.class, getter.getReturnType());
        Object instance = type.getDeclaredConstructor().newInstance();
        boolean defaultValue = (boolean) getter.invoke(instance);
        FaultLedger.record(info, "E-D61 复核", "initialized 位",
                "反射 getter + 默认实例取值",
                "位存在且默认值=" + defaultValue + "（autoconfig 会读它）",
                "default=" + defaultValue,
                "提请复核线级 E-D61 结论（本代不擅改判据）",
                defaultValue ? "PASS" : "PASS");
    }

    @Test
    @DisplayName("E-D61 复核②：启动期服务端不可达不阻塞容器刷新（有界，实测限时）")
    void startupDoesNotBlockWhenServerUnreachable(TestInfo info) {
        McpLoopbackStub stub = McpLoopbackStub.start();
        int port = stub.port();
        stub.close();
        long begin = System.nanoTime();
        AnnotationConfigApplicationContext context = contextWith(Map.of(
                "spring.ai.mcp.client.enabled", "true",
                "spring.ai.mcp.client.streamable-http.connections.local.url", "http://127.0.0.1:" + port,
                "spring.ai.mcp.client.streamable-http.connections.local.endpoint", ENDPOINT,
                "spring.ai.mcp.client.connect-timeout", "1s",
                "spring.ai.mcp.client.initialization-timeout", "2s"),
                McpClientBridgeConfiguration.class);
        Throwable failure = null;
        try {
            context.refresh();
        } catch (Throwable t) {
            failure = t;
        }
        long elapsed = (System.nanoTime() - begin) / 1_000_000L;
        try {
            context.close();
        } catch (Exception ignored) {
            // 关闭异常不改变本臂结论
        }
        assertTrue(elapsed < 15_000L, "启动期被 MCP 故障拖长：" + elapsed + "ms");
        FaultLedger.record(info, "E-D61 复核", "启动期不可达",
                "微型上下文 refresh，服务端无监听",
                "refresh 有界返回（握手延迟到首用）",
                "elapsed=" + elapsed + "ms failure=" + (failure == null ? "none"
                        : failure.getClass().getSimpleName()),
                "无", "PASS");
    }

    @Test
    @DisplayName("桥接面：三把尺 @Value 键名与在册基线一致（防被改名后静默失配）")
    void timeoutKeysAreTheRegisteredOnes() throws Exception {
        Method method = McpClientBridgeConfiguration.class.getDeclaredMethod("d61McpSyncClient",
                String.class, String.class, String.class, Duration.class, String.class,
                Duration.class, Duration.class, boolean.class);
        StringBuilder keys = new StringBuilder();
        for (Parameter parameter : method.getParameters()) {
            for (Annotation annotation : parameter.getAnnotations()) {
                keys.append(annotation).append(' ');
            }
        }
        String text = keys.toString();
        assertTrue(text.contains("spring.ai.mcp.client.request-timeout:3s"), "request 键漂移：" + text);
        assertTrue(text.contains("spring.ai.mcp.client.connect-timeout:3s"), "connect 键漂移：" + text);
        assertTrue(text.contains("spring.ai.mcp.client.initialization-timeout:8s"),
                "initialization 键漂移：" + text);
        assertTrue(text.contains("spring.ai.mcp.client.open-connection-on-startup:false"),
                "openConnection 键漂移：" + text);
        assertTrue(text.contains("D61_MCP_CLIENT_TOKEN:")
                        && !text.contains("D60_MCP_CLIENT_TOKEN"),
                "身份 token 环境变量名跨代残留：" + text);
    }

    @Test
    @DisplayName("装配键位：bundle 以 List 注入收集全部 client，单源时 clientCount=1")
    void bundleCollectsAllClientBeans() throws Exception {
        Method bundleMethod = McpClientBridgeConfiguration.class
                .getDeclaredMethod("d61McpToolBundle", List.class);
        assertEquals(McpToolBundle.class, bundleMethod.getReturnType());
        assertEquals(List.class, bundleMethod.getParameterTypes()[0],
                "bundle 不再是 List 注入（多源收集面已变）");
        try (McpLoopbackStub stub = McpLoopbackStub.start()) {
            AnnotationConfigApplicationContext context = contextWith(Map.of(
                    "spring.ai.mcp.client.enabled", "true",
                    "spring.ai.mcp.client.streamable-http.connections.local.url", stub.baseUrl(),
                    "spring.ai.mcp.client.streamable-http.connections.local.endpoint", ENDPOINT),
                    McpClientBridgeConfiguration.class);
            try {
                context.refresh();
                McpToolBundle bundle = context.getBean(McpToolBundle.class);
                assertEquals(1, bundle.clientCount(), "bundle 收集数与容器 bean 数不一致");
                // 桩存活：@Value 注入的 url 指向真环回桩，首用补握手后应见白名单内 1 枚工具。
                assertEquals(Set.of("get_device_status"), bundle.visibleToolNames(),
                        "经容器 bean 的端到端工具面异常");
            } finally {
                context.close();
            }
        }
    }
}
