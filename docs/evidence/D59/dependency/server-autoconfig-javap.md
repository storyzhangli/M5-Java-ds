# D59-A4｜McpServerAutoConfiguration 注解实读（S137-H2 双实例判定）

- 构件：spring-ai-autoconfigure-mcp-server-common-1.1.8.jar｜javap -v 实读（原文 docs\temp_docs\D59\javap-ac-server.txt）。
- 顶层 14 枚类归属复核：`servletMcpSyncServerCustomizer` 定义于 McpServerAutoConfiguration 本体。

## 关键 bean 与条件（现扫逐字）

| bean 方法 | 条件（常量池解码） | 判定 |
|---|---|---|
| stdioServerTransport(ObjectMapper) | @Bean @ConditionalOnMissingBean | 仅 stdio 态产 transport（本仓 stdio=false 不触发） |
| mcpSyncServer(McpServerTransportProviderBase, ...) | @Bean @ConditionalOnProperty(prefix=spring.ai.mcp.server, name=type, havingValue=SYNC, matchIfMissing=true) | **transport 形参＝按类型单点注入**——容器唯一 HttpServletStreamableServerTransportProvider 直连，不产第二实例 |
| mcpAsyncServer(...) | 同型闸 havingValue=ASYNC | 本仓 type=SYNC 不触发 |
| servletMcpSyncServerCustomizer() | @Bean @ConditionalOnWebApplication(SERVLET) @ConditionalOnProperty(name=type, havingValue=SYNC, matchIfMissing=true) | 是 McpSyncServerCustomizer 函数件，**非 transport/servlet 注册实例** |

## S137-H2 判定（静态层）

- autoconfig 顶层类清单+注解面**无任何** HttpStreamable/Sse/Stateless 之外的 servlet transport 工厂 → 「autoconfig 另起一枚 provider/servlet」不成立。
- HttpServletStreamableServerTransportProvider 会话表＝实例内 `ConcurrentHashMap<String, McpStreamableServerSession>`（常量池实锚），头名 `Mcp-Session-Id`（public 常量实锚）——provider bean 单例 ⇒ 会话表单点。
- 推论（待 A6 实测结案）：D58 手工探针 404 的剩余解释集中于**请求侧未回传 Mcp-Session-Id 头**（U01）。真 SDK 客户端必然回传（transport 层内建）→ A6 用真客户端一发即可分家。
- 双 provider 嫌疑**证伪**（与 D58 state「疑双 provider」相悖——E 项登记）。
