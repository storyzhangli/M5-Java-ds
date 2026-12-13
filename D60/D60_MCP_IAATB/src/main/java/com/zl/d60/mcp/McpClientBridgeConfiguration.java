package com.zl.d60.mcp;

import com.zl.d60.access.McpBearerContext;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * R01｜MCP client 桥接装配（客户端配置面，R3-a）。
 *
 * <p><b>run-06 实测修订（S146 新立，登记 Δ）</b>：原 D-02 甲路线（autoconfig
 * {@code McpClientAutoConfiguration#mcpSyncClients} + customizer bean）在 boot 端到端臂
 * <b>结构性不可行</b>——autoconfig 于 bean 创建即 initialize，而同 JVM 自环的 servlet
 * 端口要到 refresh 末端才监听（ConnectException → "Client failed to initialize"
 * → 上下文炸）。服务不可用即拒启违背 S2 优雅降级判据。修订＝<b>手搓 transport bean +
 * bundle 侧惰性 initialize</b>；{@code spring.autoconfigure.exclude} 挡 autoconfig 双份
 * client（mcpclient.yml 落位）。customizer 通道实证结论保留于
 * evidence/dependency/client-http-autoconfig.md，本修订与之不冲突（同一注头语义，
 * 换 transport 级实现——P2 手搓探针 full-chain 实测形态同构）。</p>
 *
 * <p>闸：{@code spring.ai.mcp.client.enabled=true} 才装配（主 yml L63 缺省 false，
 * I7 缺省语义不动；开启只发生在测试 profile/命令行）。本件产出的 bean 类型为
 * {@link McpSyncClient}/{@link McpToolBundle}——与 {@code ToolCallback}/
 * {@code ToolCallbackProvider} 零继承关系，守卫 L182/L208/L236/L246 收集面不受影响
 * （裁决三合规形态）。</p>
 *
 * <p><b>D60 R1-a 修订（本代改动，取代本段旧口径）</b>：出帧身份优先取自请求态 {@link McpBearerContext}，经 {@code transportContextProvider} 抵达 customizer 的第 5 参 {@code McpTransportContext}；环境位 {@code D60_MCP_CLIENT_TOKEN} 由「唯一身份来源」降级为 「无用户态时的服务账号回落臂」。改造前该第 5 参被整体忽略，全体终端用户共用同一机器身份（confused deputy）。修复论证与实测见 evidence/D60/startup/；下文旧句仅作历史口径。</p>
 * <p>身份注入通道（裁决四）：token 经环境位 {@code D60_MCP_CLIENT_TOKEN}
 * （Spring placeholder 解析，用户纪律：凭据禁落文件/禁硬编码），空白即不注头——
 * 「无身份 → 4001」负向臂（S6）由此天然可达。</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "spring.ai.mcp.client.enabled", havingValue = "true")
public class McpClientBridgeConfiguration {

    /**
     * 传输上下文键：请求态 Bearer（D60 R1-a）。与服务端 {@code McpAuthContextBridge}
     * 的 {@code d60.mcp.auth.context} 是两个互不相干的键——前者承载「出帧用凭据原文」
     * （仅 client 侧），后者承载「服务端已解析的身份断言」（仅 server 侧）。
     */
    public static final String CTX_KEY_BEARER = "d60.mcp.client.bearer";

    /** 出帧来源计数（进程内累计，仅供守卫/断言读取；跨请求不复位即不可用于并发归因）。 */
    private static final AtomicLong USER_ASSERTED = new AtomicLong();
    private static final AtomicLong SERVICE_ACCOUNT = new AtomicLong();
    private static final AtomicLong NO_HEADER = new AtomicLong();
    private static volatile String lastSource = "none";

    /**
     * provider 由 {@code McpSyncClient} 在**调用线程**求值（构造期固化的只是 Supplier 本身，
     * 不是它的返回值）——因此请求态 ThreadLocal 可读。此结论属 A7 实测项，
     * 本方法只搬运身份，不做任何判定，也不写日志回显凭据（I9）。
     */
    static McpTransportContext currentRequestContext() {
        String bearer = McpBearerContext.get();
        if (bearer.isEmpty()) {
            return McpTransportContext.EMPTY;
        }
        return McpTransportContext.create(Map.of(CTX_KEY_BEARER, bearer));
    }

    /** customizer 侧读取：上下文缺失或类型不符一律回落空串（fail-safe，不提权）。 */
    static String bearerFrom(McpTransportContext context) {
        if (context == null) {
            return "";
        }
        Object value = context.get(CTX_KEY_BEARER);
        return value instanceof String s ? s : "";
    }

    public static long userAssertedFrames() {
        return USER_ASSERTED.get();
    }

    public static long serviceAccountFrames() {
        return SERVICE_ACCOUNT.get();
    }

    public static long noHeaderFrames() {
        return NO_HEADER.get();
    }

    /** 仅回显来源枚举（user / service-account / none / 未注头），绝不回显凭据内容。 */
    public static String lastFrameSource() {
        return lastSource;
    }

    public static void resetFrameCounters() {
        USER_ASSERTED.set(0);
        SERVICE_ACCOUNT.set(0);
        NO_HEADER.set(0);
        lastSource = "none";
    }

    /**
     * 手搓 streamable HTTP client（在册键位读取：streamable-http.connections 段的
     * url/endpoint 值 + client name/request-timeout）。<b>不在 bean 创建期 initialize</b>
     * （S2 保险丝）——握手时机由 {@link McpToolBundle} 首用惰性触发。
     */
    @Bean(destroyMethod = "closeGracefully")
    public McpSyncClient d60McpSyncClient(
            @Value("${spring.ai.mcp.client.streamable-http.connections.local.url:http://127.0.0.1:9090}")
                    String baseUrl,
            @Value("${spring.ai.mcp.client.streamable-http.connections.local.endpoint:/api/v1/mcp}")
                    String endpoint,
            @Value("${D60_MCP_CLIENT_TOKEN:}") String clientToken,
            @Value("${spring.ai.mcp.client.request-timeout:3s}") Duration requestTimeout,
            @Value("${spring.ai.mcp.client.name:d60-local-status-client}") String clientName) {
        final String staticToken = clientToken == null ? "" : clientToken.strip();
        // D60 R1-a 修复：出帧身份优先取「请求态」断言（ctx 第 5 参，改造前该参数被整体忽略），
        // 静态服务账号位退为回落臂——它代表机器身份，不再是全体终端用户的共用身份。
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder(baseUrl)
                .endpoint(endpoint)
                .httpRequestCustomizer((builder, method, uri, body, context) -> {
                    String bearer = bearerFrom(context);
                    if (!bearer.isEmpty()) {
                        builder.setHeader("Authorization", "Bearer " + bearer);
                        USER_ASSERTED.incrementAndGet();
                        lastSource = "user";
                        return;
                    }
                    if (!staticToken.isEmpty()) {
                        builder.setHeader("Authorization", "Bearer " + staticToken);
                        SERVICE_ACCOUNT.incrementAndGet();
                        lastSource = "service-account";
                        return;
                    }
                    NO_HEADER.incrementAndGet();
                    lastSource = "no-header";
                })
                .build();
        return McpClient.sync(transport)
                .clientInfo(new Implementation(clientName, "1.0.0"))
                .requestTimeout(requestTimeout)
                .transportContextProvider(McpClientBridgeConfiguration::currentRequestContext)
                .build();
    }

    /** 工具桥接束：消费本件手搓 client（bundle 空转/惰性语义见类注释）。 */
    @Bean
    public McpToolBundle d60McpToolBundle(java.util.List<McpSyncClient> mcpSyncClients) {
        return new McpToolBundle(mcpSyncClients);
    }
}
