# D55 R1-b 证据件③　传输层侧核验

迭代号：D55　日期：2026-12-08　对应任务书 §15 第 3 条

## 核验命题

「1.1.8 提供哪些 MCP 传输形态？本仓是否有任何传输层在路？键位处于什么状态？」

## 1.1.8 的传输形态（C 级，来自已核对版本的类页/参考页）

`McpClientAutoConfiguration` 的装配后置声明列出**五种**传输自动配置（`afterName`）：

| # | 传输形态 | 自动配置类归属 | 键位前缀 | 本仓状态 |
|---|---|---|---|---|
| 1 | 标准输入输出（子进程） | `McpClientStdioAutoConfiguration` | `spring.ai.mcp.client.stdio` | **本仓无此物**（`application.yml` mcp 键 0） |
| 2 | HttpClient 版 SSE | `McpSseClientAutoConfiguration` | `spring.ai.mcp.client.sse` | **本仓无此物** |
| 3 | HttpClient 版 Streamable HTTP | `McpClientHttpStreamsAutoConfiguration` | **`spring.ai.mcp.client.streamable-http`**（任务书键位表漏记的一枚） | **本仓无此物** |
| 4 | WebFlux 版 SSE | webflux 侧同名族 | 复用 `spring.ai.mcp.client` 公共键 | **本仓无此物** |
| 5 | WebFlux 版 Streamable HTTP | webflux 侧同名族 | 复用公共键 | **本仓无此物** |

server 侧另有 2 枚前缀：`spring.ai.mcp.server`、`spring.ai.mcp.server.streamable-http`。

## 本仓传输面的实测

| # | 命题 | 结论 | 等级 |
|---|---|---|---|
| 1 | `application.yml` 内是否有任何 mcp 键（含传输键） | **0**（大小写全查） | A（T-M1③） |
| 2 | 依赖树内是否有 MCP 传输实现构件 | **0**（树内 MCP 仅 SDK 两枚，且无 webflux/webmvc 的 MCP 传输装配件） | A（T-M3①②） |
| 3 | 装配件是否可加载 | **否**（4 枚类名反射全部不可加载） | A（T-M3③） |
| 4 | webflux / reactor-netty 是否在路 | **在路**（`spring-webflux 6.2.19`、`reactor-netty-http 1.2.18`） | A（`dep-tree-before.log`） |
| 5 | Servlet API 是否在路 | **不在路**（provided 不传递，树内 `jakarta.servlet` 命中 0；本地仓四版本 jar 全不在场） | A＋B（见 `transitive-risk.md` §3） |

## 由 #4/#5 推出的传输选型边界（若将来接入）

本仓现有 HTTP 栈对 MCP 三种传输的支持度并不对称，这是本轮新证、任务书未记的事实：

| 传输 | 本仓可行性 | 阻碍/依据 |
|---|---|---|
| stdio | 可行（不需要 HTTP 栈，也不需要 Servlet） | 但需要新增 starter 构件 → 离线必失败（`starter-evidence.md` #4） |
| Streamable HTTP（WebFlux 侧） | **相对最可行**：`spring-webflux` + `reactor-netty-http` 已在路（#4），Reactor 版本已被 BOM 上抬到 3.7.19（高于 SDK 声明的 3.7.0，方向安全） | 仍需 starter 在路 |
| SSE / Streamable HTTP（HttpClient 侧） | 可行（JDK 21 自带 `java.net.http`） | 无额外阻碍 |
| Servlet 形态（server 侧） | **有落差风险**：SDK 按 Servlet 6.1.0 编译，本仓运行时由 `tomcat-embed-core 10.1.55` 提供 Servlet 6.0（#5） | 见 `transitive-risk.md` §3 五环链条；本代不触发 |

结论：**若将来真要接入，优先序是 WebFlux 侧 Streamable HTTP → HttpClient 侧 → stdio → 避开 Servlet 形态**，
且第一道必须先过的坎是守卫（`ToolRegistrationGuard` 的 provider 唯一性），不是网络或协议。
本表述为「对照/参考」性质，不构成任何接入承诺（本轮 D-01甲 为零接入纯核验）。

## 文档与实测的键位差（已回写 D55-01 §3 与 ADR）

任务书 §6/§12 的键位表列了 4 枚 client 前缀，1.1.8 constant-values 页实为 **5 枚**
（多出 `.streamable-http`），且 client 公共属性另有 **`initialized`** 键、
`type` 门控带 `matchIfMissing=true`（默认 SYNC 即造三枚 Bean）。
本件按实测口径记录，ADR 的键位表已按 5+2 枚补齐。

## 未执行项

| 项 | 状态 | 原因 |
|---|---|---|
| 任一传输的真实握手/心跳/重连行为 | **NOT RUN** | 本轮零接入，无传输层在路 |
| Servlet 6.1 与 6.0 的方法签名冲突复现 | **NOT RUN** | 需实例化 SDK 的 Servlet 传输类，超出零接入范围 |
