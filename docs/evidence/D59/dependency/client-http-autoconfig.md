# D59-A5｜StreamableHttpHttpClientTransportAutoConfiguration 实读

- 构件：spring-ai-autoconfigure-mcp-client-httpclient-1.1.8.jar（AutoConfiguration.imports 恰 2 行，F25 在册）。

## 方法与注解（javap -v 现扫）

```
public List<NamedClientMcpTransport> streamableHttpHttpClientTransports(
    McpStreamableHttpClientProperties,
    ObjectProvider<ObjectMapper>,
    ObjectProvider<McpSyncHttpClientRequestCustomizer>,     ← ★
    ObjectProvider<McpAsyncHttpClientRequestCustomizer>)
```

- @Bean
- @ConditionalOnClass({McpSchema, McpSyncClient})
- @ConditionalOnProperty(prefix="spring.ai.mcp.client", name=["enabled"], havingValue="true", **matchIfMissing=true**)
  - 显式 false（主 yml L63）即短路；matchIfMissing=true 仅在键缺席时生效——I7 主 yml 显式 false 安全。

## 两个决定性发现

1. **身份注头通道在 autoconfig 路线即成立**：方法注入 `ObjectProvider<McpSyncHttpClientRequestCustomizer>`——容器内注册一枚 customizer bean 即被 streamable transport 采用。**无需手搓 transport** 即可注 Authorization（裁决四甲的 autoconfig 形态；A8 手搓臂仍做组件级对照）。
2. 装配产物为 `List<NamedClientMcpTransport>` → `McpClientAutoConfiguration#mcpSyncClients` 消费（F25 在册签名）→ connections 空集时该 list 为空 → 零 client bean（S1 断言依据）。

## 与 U02 对账

- U02 三项全部闭合：条件（上）；bean 方法名 streamableHttpHttpClientTransports；空集短路（connections Map 空 → transports list 空 → mcpSyncClients 空 list）。
