# ADR-D57-01｜MCP servlet 面自注册与 autoconfig 收敛（D-01 甲 + run6/run8 实测偏差申报）

- 代次：D57-R01｜日期：2026-12-10｜状态：已采纳（本执行轮实测定版）
- 关联：任务书 §4 裁决一/二/三/六、§14 D-01/D-02/D-03/D-04/D-10、scan-facts C29/C33/C39、U12

## 1 背景与 D56 三选的正面回答（裁决六：禁再顺延）

D56 实测 `spring-ai-starter-mcp-server-webmvc` 与 `autoconfigure-mcp-server-webmvc` 两构件 DIR_ABSENT（`-o` 不可得），
并留下三选：联网补件／降级接受（HTTP/SSE 服务面不可达）／顺延 D57。本代以甲案实测闭合该悬念：

**webmvc 缺位 ≠ servlet 面不可达。** 传输类 `HttpServletStreamableServerTransportProvider` 就在在册的
`mcp-core:0.18.3` 内（C29，extends HttpServlet，A4 javap 复证），自挂 `ServletRegistrationBean` 即可获得
MCP Streamable HTTP 服务面——零新依赖、零联网、零顺延。boot1b 生产态实测：
`d57_mcp_tool_spec_registered endpoint=/api/v1/mcp` + 端点四臂全 4001 fail-closed（boot-frames-dualtrue.jsonl）。

## 2 决策与实测链

| 决策点 | 结果 | 实测锚 |
|---|---|---|
| D-01 甲 servlet 自注册 | 成立 | run10+ 探针 8/8；boot1b conditions 全 matched |
| A5 servlet-api 来源 | `tomcat-embed-core:10.1.55:compile` 传递在位，零补件 | dependency tree（mvn-tree-before-02.log） |
| D-02 甲 ≤4 件 | 守（4 件，bean 形态变、件数不变） | §6.2 |
| D-03 甲 /api/v1/mcp | 成立：A1 无 Bearer→4001 AUTH_REQUIRED（生产进程） | boot-frames-dualtrue.jsonl |
| D-04 甲 contextExtractor | 成立：extract 与 handler 同 servlet 线程（http-nio-exec-N），restore 命中 | D57THREAD（run11/run14 留痕） |
| D-10 甲 三处双锁 | yml L48 == EquipmentStatusMcpTool.SERVER_NAME == LocalStatusTool.SERVER_NAME | Contract C3 |

## 3 偏差申报一：server 装配权威移交 autoconfig（D-01 甲内部偏差）

run6 实测：上下文出现 **2 枚 McpSyncServer**——`spring-ai-autoconfigure-mcp-server-common:1.1.8` 的
`McpServerAutoConfiguration#mcpSyncServer(McpServerTransportProviderBase, ...)` 检测到我们的 transport bean
即自建 server，与手搓 bean 并存。**这推翻 D56「webmvc 缺位⇒自动装配不可达」预判**（§2 否证登记之一）：
缺位的只是 starter 自带 transport 那半装配；本代自带 transport bean 后 autoconfig 装配闭环。

处置（最小收敛）：撤本代手搓 McpSyncServer bean，改为向 autoconfig 的工具收集口供给——
run8 二次实测：收集口 `ObjectProvider<List<SyncToolSpecification>>.getIfAvailable()` **只认声明类型为
List 的 bean**（同 jar 先例 `ToolCallbackConverterAutoConfiguration#syncTools` 返回 List），
单枚 record 型 bean 不被取到（tools/list=0 实证）→ 本代 `d57EquipmentToolSpecs` 以
`List<McpServerFeatures.SyncToolSpecification>` 形态注册。run10 起全绿，C2 断言
「McpSyncServer 恰 1 枚且名=mcpSyncServer」定版。

代价与守护：serverInfo name/version 权威从代码常量移至 `spring.ai.mcp.server.name/version`（yml L48/49），
常量一致性由 Contract C3 三处双锁断言接管；capabilities.tools 面由 autoconfig 依 properties 判定
（`isTool()`，帧件 F1 断言 capabilities.tools 在位）。transport provider 与 ServletRegistration
仍归本代自研件（bean 同枚性由 C8 assertSame 守护）。

## 4 偏差申报二：securityValidator Host 通配（421 根因）

run6 五臂 421 Misdirected Request：`DefaultServerTransportSecurityValidator` 对 Host 头精确比对，
而测试轨 RANDOM_PORT 下 Host=`127.0.0.1:<随机端口>`。反编译见常量池含 `:*` 通配 token，
白名单补 `127.0.0.1:*` / `localhost:*`（并保留无端口形态）后 run7 起消失。
Origin 白名单维持 9090 两值（浏览器面；SDK/HttpClient 不发 Origin，实测跳过 Origin 校验臂成立）。

## 5 缺陷登记

- **E-D57-1 骨架装配缺口（前代缺陷，测试侧垫块，主码零改动）**：application-tool.yml 以
  `app.vectorstore.pgvector.enabled=false` 关 3 个 gated 服务，但 RagRetrievalService.java:25、
  AiSyncController.java:42、KnowledgeDocumentLifecycleController 构造器硬依赖→tool 轨全 boot 必炸。
  D55/D56 从未跑 tool 轨全 boot 故从未暴露。处置：3 枚 @Primary Mockito 装配垫块（Objenesis 旁路，
  非业务假绿声明在 FixtureConfig javadoc）；修复建议留 D58（给 RAG 链补条件或拆构造依赖，属前代区须另行授权）。
- **E-D57-2 SDK 声明面 oneOf 结构性剥离**：`McpSchema$JsonSchema` record 仅 6 固定槽
  （type/properties/required/additionalProperties/defs/definitions，javap 实证），
  `inputSchema(mapper,String)` 必经该 record → catalog 冻结的 oneOf 在 tools/list 声明面不可见。
  强制面不受损：G1 validateArgs 以 catalog 原文为唯一权威（Frame F8 实证缺臂仍拒）。
  双面证据=Contract C6（内存 catalog 有 oneOf ∧ MCP 帧无）。SDK 升级前不可修，如实登记。
- **E-D57-3 CallToolResult.isError 参位反**：`new CallToolResult(List,Boolean)` 第二分量是 isError
  而非 success（record javap 实证），初版把 OK 臂写成 isError=true；run10 帧件暴露、run11 修正，
  并补正向断言（OK 帧 isError=false）防回归。

## 6 备选与放弃理由

- 乙（starter webmvc）：构件 DIR_ABSENT + 禁联网硬约束，不可行（D56 已证，本代复证缺位面不再触碰）。
- 丙（纯 stdio 负向臂）：无身份通道，仅存 D56 对照臂（McpStdioServerMain/LocalStatusTool，stdio=false 静默），不投放 servlet 面。
- 双 server 共存+exclude autoconfig：属性 hack（type=ASYNC 等）脱轨且键位污染 I 区，弃。
- 手搓 server + 撤 List-bean 改 customizer：`Optional<McpSyncServerCustomizer>` 虽在注入表，但会再造第二权威源（工具注册双通道），违「单一权威」工程纪律，弃。

## 7 验证汇总

mvn run10~run14：探针 8 + 五类 55 全绿零 skip（run14 BUILD SUCCESS）；跨代 D56 57（6 skip=子进程门控臂口径继承）+ D55 守卫 76 全绿；boot1（关态负向）/boot1b（双真态）独立进程实据；R1-b 四件前后 SHA 逐字一致。
