# D55 文档取证与证据定级（A7 留痕）

迭代号：D55　日期：2026-12-08
定级口径：**A**=本机命令实测可复现；**B**=本地构件（jar/pom）逐字读取；**C**=外部官方文档版本专属页面。

本轮取证策略：任务书 §12 给了引用清单，但**不预设其条目正确**，逐条重新核验页面版本归属，
并用本地构件（B 级）优先替代网络页面（C 级）。结果是 U1 直接由 B 级结案，不需要联网。

## 1. 页面核验记录

| # | URL | 页面归属核验 | 取到的原文要点 | 定级 |
|---|---|---|---|---|
| 1 | https://docs.spring.io/spring-ai/reference/api/mcp/mcp-client-boot-starter-docs.html | 页头版本切换器与生成时间戳指向 1.1.x 轨 | 自动装配说明、属性表、传输形态列表 | C |
| 2 | https://docs.spring.io/spring-ai/docs/1.1.8/api/constant-values.html | **页面标题逐字为「Spring AI Parent 1.1.8 API」** | 见 §3 常量表 | C（版本归属已核） |
| 3 | https://docs.spring.io/spring-ai/docs/1.1.8/api/ 下的 `McpClientAutoConfiguration` 类页 | 同域同版本路径 | 见 §2 注解原文 | C（版本归属已核） |
| 4 | 本地 `spring-ai-client-chat-1.1.8.pom`（4585 B，无 `<parent>`）L72-76 | 文件名即版本 | `io.modelcontextprotocol.sdk` / `mcp-json-jackson2` / `0.18.3` / `compile` | **B** |
| 5 | 本地 `spring-ai-bom-1.1.8.pom` | 同上 | `mcp` 14 命中（均为 spring-ai 自身构件名），`modelcontextprotocol` **0 命中** → BOM 不管理 SDK 版本 | **B** |
| 6 | 本地 `mcp-core-0.18.3.pom`（2135 B） | 同上 | 4 枚依赖锚含 scope，见 §4 | **B** |
| 7 | 本地 `mcp-json-jackson2-0.18.3.pom`（1900 B） | 同上 | 3 枚锚，任务书 F08 未列其中 2 枚 | **B** |
| 8 | 本地 `spring-boot-dependencies-3.5.16.pom` | 同上 | 管理值逐项，见 §4 | **B** |
| 9 | 本地 `reactor-bom-2024.0.18.pom` | 同上 | `reactor-core 3.7.19`、`reactive-streams 1.0.4` 逐字 | **B** |
| 10 | 本地 `mcp-core-0.18.3.jar` 内 `ProtocolVersions.class` | `javap -constants` | 四枚协议字面值 | **A** |
| 11 | 本仓 `dependency:tree` | 离线实测 | SDK 传递链与解析后版本 | **A** |

## 2. 自动装配注解原文（C 级，页面已核为 1.1.8）

```
@AutoConfiguration(afterName = {
    McpClientStdioAutoConfiguration.class,
    McpClientHttpStreamsAutoConfiguration.class,      // httpclient.StreamableHttp
    McpSseClientAutoConfiguration.class,              // httpclient.Sse
    …webflux.Sse / webflux.StreamableHttp 两类同形 })
@ConditionalOnClass(io.modelcontextprotocol.spec.McpSchema.class)
@ConditionalOnProperty(prefix = "spring.ai.mcp.client", name = "enabled",
                      havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(McpClientCommonProperties.class)
```

文档原文两句（裁决一的权威表述）：

- 「automatically enabled when the required classes are present on the classpath」
- 「At least one transport must be available」

**本轮补充实测的两处任务书未记事实**：

1. `@ConditionalOnClass(McpSchema)` 的类条件**在本仓已满足**（`McpSchema` 可反射加载，
   jar 内 `McpSchema*` 条目 102 个）→ 门只剩装配件一层。
2. provider bean 方法本身还受 `name = "type", havingValue = "SYNC", matchIfMissing = true` 二次门控：
   默认即造 `mcpSyncClients` / `McpSyncToolsChangeEventEmmiter` / `CloseableMcpSyncClients` 三枚
   （ASYNC 侧对称三枚），注入物含 `NamedClientMcpTransport` 与 `ClientMcpSyncHandlersRegistry`。

## 3. 键位/常量核验（对照任务书 §6/§12 的差项）

任务书列 4 枚 client 前缀，1.1.8 实为 **5 枚**：

- `spring.ai.mcp.client`
- `spring.ai.mcp.client.sse`
- `spring.ai.mcp.client.stdio`
- **`spring.ai.mcp.client.streamable-http`**（任务书漏）
- `spring.ai.mcp.client.annotation-scanner`

server 侧 2 枚：`spring.ai.mcp.server`、`spring.ai.mcp.server.streamable-http`。

client 公共属性另有 **`initialized`** 键（任务书漏）；`enabled` 与 `type` 均带 `matchIfMissing=true`。

另两枚与本仓互证的常量：

- `McpToolUtils.TOOL_CONTEXT_MCP_EXCHANGE_KEY = "exchange"`
- `ToolCallingChatOptions.CONFIG_PREFIX = "spring.ai.tools"` —— 与本仓
  `application.yml:74` 的 `spring.ai.tools.throw-exception-on-error: true` 键位选择一致（A+C 互证）

## 4. 版本对账靶点（B 级逐字）

| 锚 | SDK 侧声明（原文位置） | Boot 3.5.16 BOM 管理值（原文行号） |
|---|---|---|
| slf4j-api | `2.0.16` / `compile`（`mcp-core` pom L38-39） | `slf4j.version=2.0.18`（L185） |
| jackson-annotations | `2.20` / `compile`（L44-45） | `jackson-bom.version=2.21.4`（L79） |
| reactor-core | `3.7.0` / `compile`（L50-51） | `reactor-bom.version=2024.0.18`（L177）→ `reactor-core 3.7.19` |
| jakarta.servlet-api | **`6.1.0` / `provided`**（L54-57） | **`jakarta-servlet.version=6.0.0`**（L89） |
| jackson-databind | `2.20.1` / `compile`（`mcp-json-jackson2` pom） | 2.21.4 |
| json-schema-validator | `2.0.0` / `compile`（同上） | 不在 BOM 管理 |
| mcp-core | `0.18.3` / `compile`（同上，SDK 自依赖） | 不在 BOM 管理 |
| mysql（对照项） | — | `mysql.version=9.7.0`（L150）vs 本仓子 pom 硬编码 8.0.33 → DEF-04 |

`jakarta.servlet-api` 本地仓仅有 4.0.3 / 4.0.4 / 5.0.0 / 6.0.0 四个版本目录，
且**四者 jar 均不在场**（只有 pom），无 6.1.0 目录 → Servlet 落差的完整链条见
`docs/evidence/D55/dependency/transitive-risk.md`。

## 5. 取证未执行项（不得写成 PASS）

| 项 | 状态 | 原因 |
|---|---|---|
| 装载 MCP starter 后观察自动装配真实行为 | **NOT RUN** | 离线本地仓 0 件，`mvn -o` 必失败；且属接入动作，超出本轮授权 |
| 真实 MCP server 握手（stdio / SSE / Streamable HTTP 任一） | **NOT RUN** | 同上，本轮为核验轮 |
| Servlet 6.1 vs 6.0 的 `NoSuchMethodError` 实测复现 | **NOT RUN** | 需实例化 SDK 的 Servlet 传输类，本轮不接入即不触发 |
| `spring.ai.mcp.client.*` 键位在本仓生效性 | **NOT RUN** | 键位无消费方（装配件不在路），实测无意义 |

## 6. 引用域名合规

本件出现的域名仅 `docs.spring.io`、`repo.maven.apache.org` 两类（域名内仅路径差异），
与 `McpBoundaryGuardTest#tM2_deliverableUrlsStayInWhitelist` 的白名单一致。
取证期间未执行任何写操作，未下载任何构件（`mvn` 全程 `-o`）。
