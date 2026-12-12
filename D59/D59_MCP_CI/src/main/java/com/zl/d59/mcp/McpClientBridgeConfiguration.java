package com.zl.d59.mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * D59 R01｜MCP client 桥接装配（客户端配置面，R3-a）。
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
 * {@link McpSyncClient}/{@link D59McpToolBundle}——与 {@code ToolCallback}/
 * {@code ToolCallbackProvider} 零继承关系，守卫 L182/L208/L236/L246 收集面不受影响
 * （裁决三合规形态）。</p>
 *
 * <p>身份注入通道（裁决四）：token 经环境位 {@code D59_MCP_CLIENT_TOKEN}
 * （Spring placeholder 解析，用户纪律：凭据禁落文件/禁硬编码），空白即不注头——
 * 「无身份 → 4001」负向臂（S6）由此天然可达。</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "spring.ai.mcp.client.enabled", havingValue = "true")
public class McpClientBridgeConfiguration {

    /**
     * 手搓 streamable HTTP client（在册键位读取：streamable-http.connections 段的
     * url/endpoint 值 + client name/request-timeout）。<b>不在 bean 创建期 initialize</b>
     * （S2 保险丝）——握手时机由 {@link D59McpToolBundle} 首用惰性触发。
     */
    @Bean(destroyMethod = "closeGracefully")
    public McpSyncClient d59McpSyncClient(
            @Value("${spring.ai.mcp.client.streamable-http.connections.local.url:http://127.0.0.1:9090}")
                    String baseUrl,
            @Value("${spring.ai.mcp.client.streamable-http.connections.local.endpoint:/api/v1/mcp}")
                    String endpoint,
            @Value("${D59_MCP_CLIENT_TOKEN:}") String clientToken,
            @Value("${spring.ai.mcp.client.request-timeout:3s}") Duration requestTimeout,
            @Value("${spring.ai.mcp.client.name:d59-local-status-client}") String clientName) {
        final String token = clientToken == null ? "" : clientToken.strip();
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder(baseUrl)
                .endpoint(endpoint)
                .httpRequestCustomizer((builder, method, uri, body, context) -> {
                    if (!token.isEmpty()) {
                        builder.setHeader("Authorization", "Bearer " + token);
                    }
                })
                .build();
        return McpClient.sync(transport)
                .clientInfo(new Implementation(clientName, "1.0.0"))
                .requestTimeout(requestTimeout)
                .build();
    }

    /** 工具桥接束：消费本件手搓 client（bundle 空转/惰性语义见类注释）。 */
    @Bean
    public D59McpToolBundle d59McpToolBundle(java.util.List<McpSyncClient> mcpSyncClients) {
        return new D59McpToolBundle(mcpSyncClients);
    }
}
