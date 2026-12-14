# D61 传输构件面现扫（A1 之依赖/类面）

> 原始件：`docs\temp_docs\D61\javap-transport-surface.txt`（**15737 B／144 行**，`javap` 于 2026-12-14 11:02 现扫）；扫描脚本 `docs\temp_docs\D61\scan-02-javap-transport.ps1`
> 工具：`D:\SoftwareInstall\JDK\JDK21\bin\{javap,jar}.exe`（21.0.7）；本地仓 `D:\SoftwareInstall\Apache\repository`
> 版本面：`mcp-core-0.18.3`／`spring-ai` 1.1.8／Spring Boot 3.5.16（**依当前 POM 与依赖树实测，不依记忆**）
> 台账锚点：F102／F103／F105／F106／F107／F108／F109／F48／F84／F98／F101（`demo\fault-drill-rows.jsonl`）

## 1. 客户端传输面（3 套，均可加载）

| 类（javap 现扫） | 关键方法位 | 结论 |
|---|---|---|
| `HttpClientStreamableHttpTransport$Builder` | `url`／`endpoint`／`connectionParameters`／`httpRequestCustomizer`／`asyncHttpRequestCustomizer`／`customizeClient`／`customizeRequest`／`openConnectionOnStartup`／`resumableStreams` | **主链采用**；三把尺中的 connect 位在此设 |
| `HttpClientSseClientTransport$Builder` | **有** `httpRequestCustomizer`／`asyncHttpRequestCustomizer`／`customizeClient`／`customizeRequest`；**无** `url`／`endpoint`／`connectionParameters`（只有 `baseUri`＋`sseEndpoint`） | 前代"缺注头位"论据**被推翻**（F106）；真差异在**结构字段**面 |
| `StdioClientTransport` | `close()` 为同步 `Process.waitFor()`，**无超时形参** | 关闭语义与 HTTP 面不同 ⇒ 不进本代生产链（ADR-D61-01） |
| `McpClient$SyncSpec` | 有 `requestTimeout(Duration)`／`initializationTimeout(Duration)`；**无任何 transport 位** | `SyncSpec` 无法换传输或注头 ⇒ 手搓 bean 不可绕（F103） |
| `LifecycleInitializer` | 内部生命周期类（包私有） | 初始化状态机由 SDK 承载，本代不侵入 |

## 2. 服务端传输面（4 套 servlet 系在册）

| 类 | 实测 | 用途 |
|---|---|---|
| `HttpServletStreamableServerTransportProvider` **＋ `-Version0_10`／`-Version0_14`／`-Version1_0`** | **四版并存**（F48） | 版本协商证据；本代故障面在 Version1_0 路径实测 |
| `HttpServletStreamableServerTransportProvider$Builder` | streamable **8 法**（含会话/保活位：`mcpEndpoint`／`keepAliveInterval`／`disallowDelete` 等） | F109 |
| `HttpServletSseServerTransportProvider$Builder` | 在册可用 | 未接生产链 |
| `HttpServletStatelessServerTransport$Builder` | **6 法**，**无 `mcpEndpoint`** | 迁 STATELESS 须重设计端点与会话语义（F109） |
| `StdioServerTransportProvider` | **无 `builder()`／无 `of()`**；单参构造（`McpJsonMapper, Function`）**会接管 `System.in/out`** | 同 JVM 服务面禁令依据（F104 词面复证）；stdio 版本面**仅 1 版** `[2024-11-05]`（F84／F101） |

## 3. 缺位面（要"全传输支持"须先加依赖——授权外）

| 类 | classpath 状态 | 台账 |
|---|---|---|
| `WebMvcSseServerTransportProvider` | **ClassNotFound** | F105 |
| `WebMvcStreamableServerTransportProvider` | **ClassNotFound** | F105 |
| `WebMvcTransportProviderHelpers` | **ClassNotFound** | F105 |
| `WebFluxSseServerTransportProvider` | **ClassNotFound** | F105 |
| `WebFluxStreamableServerTransportProvider` | **ClassNotFound** | F105 |

⇒ 缺位 **5／5**；离线 `-o` 下引用必败。同包 `HttpServletStreamable…` 可加载，证明是**构件缺位**而非扫描方法错误。

## 4. 属性面（AutoConfiguration 侧）

| 类 | 实测成员 | 结论 |
|---|---|---|
| `McpClientCommonProperties` | getters＝`[getName, getRequestTimeout, getToolcallback, getType, getVersion, isEnabled, isInitialized, isRootChangeNotification]` | **无** per-connection 超时键（F107）；`isInitialized()` 存在，默认 **true**（F29 → E-D61 复证，D-11 甲只"提请"） |
| `McpStreamableHttpClientProperties$ConnectionParameters` | `record`，components＝`[url, endpoint]` | autoconfig 路线**证伪**（F108）：超时与身份均须手搓 bean |
| `McpSyncClientCustomizer` | **仅 1 个方法**，入参 `SyncSpec` | 官方扩展点可调两把尺、**不能换 transport**（F103） |

## 5. 跨传输能力对照（本代实测的两条硬差）

| 维度 | streamable HTTP | stdio |
|---|---|---|
| 声明支持版本 | `2024-11-05, 2025-03-26, 2025-06-18, 2025-11-25`（4 版） | `2024-11-05`（1 版） |
| 协商行为 | 基线请求版本**原样协商**（F46） | 客户端声明高版本被**降到** `2024-11-05`（F83，帧长 348） |
| 单条不可解析帧 | 400 且会话存活（F42） | **死流**（F91／F82，含空行）→ DEF-D61-03 |
| 构件字段 | `openConnectionOnStartup=true`／`resumableStreams=true`（SDK 默认，F98） | 无会话概念 |

## 6. 结论

1. **零新增依赖达成全部交付**：client 3 套／server 4 套在册类可加载即足以覆盖本代故障面，未改 `pom.xml`（`git diff --name-only` 3 件不含 pom）。
2. **三把尺只能经 builder 注入**由 §1＋§4 双向锁死（`SyncSpec` 无 transport 位 ＋ `ConnectionParameters` 仅两分量）→ ADR-D61-02 决策依据。
3. **"多传输全实现"不是选型保守，而是构件面缺位**（§3 五枚 ClassNotFound）→ ADR-D61-01 论据。

## 7. 修订追加（run-19 后，依 POM/classpath 现扫＋官方文档）

| 项 | 现扫结果（口径） |
|---|---|
| 模块测试 classpath jar 总数 | **277**（`dependency:build-classpath` → `docs\temp_docs\D61\cp-test.txt`） |
| 其中含 `WebMvc`／`WebFlux` 类名的 jar | **0**（逐 jar `jar -tf` 过滤） |
| 在册 mcp 系构件 | `mcp-0.18.3`／`mcp-core-0.18.3`／`mcp-json-jackson2-0.18.3`／`mcp-annotations-0.9.0`／`spring-ai-mcp-1.1.8`／`spring-ai-mcp-annotations-1.1.8` |
| 在册 starter/autoconfig | `spring-ai-starter-mcp-client-1.1.8`（客户端 stdio＋HttpClient HTTP/SSE＋Streamable-HTTP）／`spring-ai-autoconfigure-mcp-client-common`／`…-client-httpclient`／`spring-ai-autoconfigure-mcp-server-common` |
| **未引**（故 §3 缺位成立） | `spring-ai-starter-mcp-server-webmvc`／`spring-ai-starter-mcp-server-webflux`／`spring-ai-starter-mcp-client-webflux` |
| pom 内 mcp 相关声明 | `spring-ai-autoconfigure-mcp-server-common`＋`spring-ai-starter-mcp-client`（`<artifactId>` 现扫 2 处） |

**口径精确化**：§3 的"ClassNotFound"应读作"**在本模块当前依赖闭包内不可加载**"——官方文档载明该类已迁至 `org.springframework.ai.mcp.server.webmvc.transport`／`…webflux.transport` 包，补齐需新增 starter（AGENTS §6.2 不擅自增加依赖）。选型结论不变。
引用：《Model Context Protocol (MCP) :: Spring AI Reference｜模型上下文协议 Spring AI 参考》：https://docs.spring.io/spring-ai/reference/api/mcp/mcp-overview.html ；《MCP Client Boot Starter :: Spring AI Reference｜MCP 客户端 Boot 启动器参考》：https://docs.spring.io/spring-ai/reference/api/mcp/mcp-client-boot-starter-docs.html