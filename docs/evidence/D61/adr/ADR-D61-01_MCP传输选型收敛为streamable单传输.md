# ADR-D61-01：MCP 传输选型收敛为 streamable HTTP 单传输，stdio 仅取故障面

> 决策日期：2026-12-14｜状态：已采纳｜授权依据：任务书 §8 甲案 **D-09（自建最小 stdio harness）**＋ §3.1 第 10 项（不为"多传输支持"而同时实现所有类型）＋ 用户"按这 12 项甲案默认直接开工"
> 实测锚点：`dependency\transport-surface.md`（javap 面）＋ `test\stdio-eof-exit.md`（harness 面）＋ `logs\mvn-run-07/09/13/19`

## 1. 背景与问题

本代要同时回答两件事：① **主链用哪一种传输**（客户端连本地 MCP Server 的协议面）；② **stdio 的故障面**（子进程提前退出、管道坏帧）在不引依赖、不污染测试 JVM 的前提下能不能测。

若按"多传输都支持"的常见写法处理，需要同时接线 stdio／SSE／streamable 三条客户端链，并为此新增依赖、新增配置分支、新增三套故障用例——这与 §3.1 第 10 项的负向约束直接冲突。

## 2. 决策

1. **主链：只保留 streamable HTTP**（`spring.ai.mcp.client.streamable-connections.*`），由 `McpClientBridgeConfiguration` 手搓 `McpSyncClient` 装配；**不接线** SSE 客户端链与 stdio 客户端链。
2. **stdio：不接生产链，只建最小 harness 取故障证据**——以 `ProcessBuilder` 启动同 classpath 的 `D61StdioHarness`，向子进程 stdin 投非法帧并读 stdout，验证坏帧／EOF 的语义（D-09 甲）。
3. **webmvc／webflux 双栈明确为不可用面**：本代以现扫证明构件缺位，结论是"当前依赖面只能走 servlet 栈的 streamable"，而非"选型排除了 reactive"。

## 3. 决策理由（实测支撑，非推定）

| # | 实测事实 | 对决策的作用 |
|---|---|---|
| F1 | `HttpClientSseClientTransport` 与 streamable 客户端 transport 在**结构字段**上均可注头：`SSE.builder()` 暴露 `httpRequestCustomizer/asyncHttpRequestCustomizer/customizeClient/customizeRequest`，streamable 侧另有 `connectionParameters/endpoint/customizeRequest` | 前代在册"传输表缺 SSE 授权注头位"的论据被**证伪**，不能作为选型依据；选型理由须另寻 |
| F2 | webmvc 面 3 枚（`WebMvcSseServerTransportProvider`／`WebMvcStreamableServerTransportProvider`／`WebMvcTransportProviderHelpers`）＋ webflux 面 2 枚（`WebFluxSse…`／`WebFluxStreamable…`）在 `mcp-servlet-0.18.3.jar` 内 **ClassNotFound**，同包 `HttpServletStreamable…` 可加载 | reactive 栈不是"未选"，而是**当前构件面不存在**；据此排除，避免接线即 `ClassNotFoundException` |
| F3 | 同一 servlet transport 面存在**四个**协议版本并存类：`HttpServletStreamableServerTransportProvider`／`-Version0_10`／`-Version0_14`／`-Version1_0`；stdio 面仅 `StdioServerTransportProvider` **一**个类、无版本族 | streamable 的故障面本身已是多版本兼容矩阵（协议版本协商、DELETE 会话、resumable），复杂度集中在这一条链上；同时接三条链会把版本矩阵乘三 |
| F4 | `StdioServerTransportProvider` 的**单参构造**（`McpJsonMapper, Function`）会接管 `System.in/System.out`，在测试 JVM 内构造即污染标准流；该类**无 `builder()`/`of()`** | 若在同一 JVM 内跑 stdio 服务面，测试进程自身 stdio 会被劫持 → 决定 stdio 只在**独立子进程** harness 内跑，不在测试 JVM 内实例化服务面 |
| F5 | 主链故障面 109 条实测行中，超时三把尺、重连/重启、非法帧双点、错误输出面、关闭链、配置矩阵、E2E 真 boot 全部落在 streamable HTTP 上（可覆盖 8 个故障维度的 7 个） | 单传输已足以支撑本代交付物《MCP 故障测试报告》与《传输决策记录》的证据要求 |
| F6 | stdio 客户端面（`StdioClientTransport.close()`）实测为**同步 `Process.waitFor()`、无超时形参**，子进程不退出即调用方阻塞；服务端面 64 行源码 `close()` 为 `FluxSink::complete`＋`Mono.when(...).block()` | stdio 的关闭语义与 streamable 完全不同，若同时接生产链，则 §7.3 的超时预算表须为每种传输各测一轮；本代明确不做，登记为后续可裁决项 |

## 4. 不做的备选方案及理由

| 备选 | 不做的理由（含实测/规则依据） |
|---|---|
| B1 同时接线 stdio＋SSE＋streamable 三条客户端链 | 直接违反 §3.1 第 10 项负向约束；且 F2 显示 reactive 构件缺位，SSE 服务端面在 webmvc 上不可用，接线即需新增依赖——属未授权变更（AGENTS §6.2 不擅自增加依赖） |
| B2 用 `spring.ai.mcp.client.stdio.connections.*` 测子进程故障 | 需真实拉起外部 `npx`/可执行体：① 属 §3.2 未授权外部命令面；② 离线环境不可靠（本机 `-o` 离线构建）；③ 与 D-09 甲"自建最小 harness"相比引入不可控进程。改用同 classpath 的 `D61StdioHarness`（纯 JDK `DataInputStream` 行协议）替代 |
| B3 在测试 JVM 内直接构造 `StdioServerTransportProvider` 造 stdio 服务面 | F4 实测：单参会接管 `System.in/out`，测试进程标准流被劫持（run-09 前已识别，run-09 又因误用不存在的 `builder()` 编译 FAIL）。结论：服务面 stdio 不在本 JVM 测 |
| B4 把 stdio 判据登记为"无法验证"直接跳过 | F5/F6 显示自建 harness 可跑（15 例），无成本地放弃负向约束第 10 项之外的证据面。空结果≠失败、未执行≠通过（AGENTS §1.3），能做而不做即 `NOT RUN` 欠账 |
| B5 以"传输差异（SSE 缺注头位）"作为本 ADR 的主要论据 | **已按实测撤销**：F1 证伪。论据改挂 F2 结构字段差＋F3 版本族规模差＋F4 进程模型差，撤销过程见本件 §5 偏差申报 |

## 5. 偏差申报（相对任务书在册结论）

1. **撤销前代在册论据**：任务书 §5.4/§5.7 与 §11 死路第 45 条称"传输表缺 SSE 授权注头位"。本代 javap 现扫（`javap-transport-surface.txt`）证明 `HttpClientSseClientTransport.Builder` **存在** `httpRequestCustomizer/asyncHttpRequestCustomizer/customizeClient/customizeRequest` → 该论据**不成立**，本 ADR 不再引用。
2. **替换后的成立差集**（同一实测）：SSE builder 无 `url/endpoint/connectionParameters` 三位（只有 `baseUri`＋`sseEndpoint`＋`customizeRequest`）；`connectionParameters` 真身为 `McpStreamableHttpClientProperties$ConnectionParameters`（record，组件仅 `url`／`endpoint`）。⇒ 身份注头与连接超时仍须手搓 bean（ADR-D61-02），不因 SSE 可注头而改变结论。
3. **形态修正**：任务书 §6.6 规定 ADR 五段；本件按线级 §5.9 长期结论采用**六段**（＋偏差申报＋缺陷登记），沿用 D57/D58/D59/D60 已交付形制。

## 6. 遗留风险（含实测边界）

| 风险 | 实测边界与影响 | 本代处置 |
|---|---|---|
| R1 单传输=单点 | 主链全部故障证据来自 streamable HTTP＋JDK `HttpServer` 桩（非真 Spring Server）。真 Tomcat 侧另有 9 条 E2E 行佐证，但**跨进程 kill／restart／EOF 三臂门控关闭记 BLOCKED**（`d61.e2e.drill=true` 门控，§3.2） | 已在故障报告 §6.5 逐行标注桩/真面；进程级故障以 stdio harness 臂独立取证，不冒充 HTTP 面结论 |
| R2 版本族未逐一演练 | F3 的四个 servlet 版本类仅证明**并存可加载**，未做四版本逐一互操作矩阵 | 登记 `verify\adjudication-pending.md` 后续项；本代只主张"主链版本协商由 SDK 处理，故障面在 Version1_0 路径实测" |
| R3 stdio 生产面为零 | 本代 stdio 只有故障 harness 证据（15 例），无 stdio 业务链、无 stdio 的超时预算表与身份注入方案 | 在传输决策记录中写明"stdio 仅故障面覆盖"，避免被误读为已支持 stdio 生产 |
| R4 桩与真 Tomcat 的 async 语义差 | run-04 实测：JDK `HttpServer` 同步派发时客户端 6000ms 不超时（帧永不回时），而真 Tomcat async 面 910ms 落 4001 信封 → 同一注入点在桩/真面结论不同 | 桩侧结论一律标注 transport 字段；凡涉 async/挂起语义的判据以 E2E 真 boot 行为准（drill04/05/07） |
| R5 reactive 栈未来接入成本 | F2 显示需另引 webflux 构件；届时三把尺与非法帧双点须整体复测，本代结论不可平移 | 已在本件 §2.3 明确"当前构件面"限定语，防止后代误引 |

---

## §7 修订追加（run-19 后，依官方文档核对，只追加不复写）

**修订对象**：§3 决策理由 F2 与 §4 B1 的表述精度。

1. **原表述**：「webmvc 面 3 枚＋webflux 面 2 枚在 classpath **ClassNotFound**」。
   **追加事实（本代现扫）**：模块测试 classpath 共 **277 枚 jar**，逐 jar `jar -tf` 过滤 `WebMvc|WebFlux` → **命中 0**；在册 mcp/spring-ai 相关 jar 中只有 `spring-ai-starter-mcp-client-1.1.8`（客户端 HttpClients 系＋stdio）与 `spring-ai-autoconfigure-mcp-server-common-1.1.8`（服务端**公共**自动配置），**未引** `spring-ai-starter-mcp-server-webmvc`／`spring-ai-starter-mcp-client-webflux`。
2. **原因补正（非"上游无此类"）**：官方文档《Model Context Protocol (MCP) :: Spring AI Reference》载明 Java 包迁移（Java Package Relocation）——`WebMvcStreamableServerTransportProvider`／`WebMvcSseServerTransportProvider`／`WebFluxSseServerTransportProvider` 等已迁至 `org.springframework.ai.mcp.server.webmvc.transport`／`…webflux.transport` 包，需对应 starter 构件方可加载。
   → 故 F2 的准确表述是：**在本模块当前依赖闭包内不可加载（包路径与构件双双缺位），而非该能力不存在**。
3. **对决策的影响**：**不改变结论**（选型仍为 servlet 栈 streamable 单传输），但理由强度由"构件缺位"调整为"当前依赖闭包缺位且补齐属新增依赖（授权外）"。§4 B1 的"须新增依赖"表述本就成立，本条为口径精确化。
4. **外部引用（按线级 §5.6 形制）**：
   - 《Model Context Protocol (MCP) :: Spring AI Reference｜模型上下文协议（MCP）Spring AI 参考》：https://docs.spring.io/spring-ai/reference/api/mcp/mcp-overview.html
   - 《MCP Client Boot Starter :: Spring AI Reference｜MCP 客户端 Boot 启动器参考》：https://docs.spring.io/spring-ai/reference/api/mcp/mcp-client-boot-starter-docs.html
   - 《Java & Spring MCP :: Spring AI Reference｜Java 与 Spring 的 MCP 支持总览》：https://docs.spring.io/spring-ai-mcp/reference/overview.html
   - 上述为当前在线版本文档；与本项目 spring-ai 1.1.8 的版本对应页（`…/reference/1.1/api/mcp/…` 路径形制已在检索结果中出现于 `mcp-security.html`）——**该路径下 overview 页 URL 本代未逐字核验，标注"无法确认"**，结论以本地构件 javap 实测为准。