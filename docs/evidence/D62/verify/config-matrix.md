# 配置矩阵（§7 键位 × 本代可否动 × 实测值）

现扫依据：`C05↔F15`（`application.yml`，**33523 B，与 D61 同字节**）、`C06↔F14`（两个 pom）、`C07↔F16`、`logs/D62/mvn-18-dep-tree.txt`、`logs/D62/mvn-32-test-boot-s35.txt`

## 1. 主矩阵

| 键 | 在册现值（行号） | 本代可否动 | 本代实测／结论 |
| --- | --- | --- | --- |
| `spring.ai.mcp.server.enabled` | false（默认） | 默认禁改；**测试 profile 内开＝允许** | boot 臂经 `@TestPropertySource` 置 true → 起 servlet 并注册 6 枚（`d62_mcp_tool_specs_registered count=6`） |
| `spring.ai.mcp.server.protocol` | `STREAMABLE`（L47） | **禁改**（L1）；STDIO 不可配属死路 | 注释点名 `ServerProtocol` 实测 `{SSE,STREAMABLE,STATELESS}`，无 STDIO（`S15` 复证 f14 Binder 实证口径） |
| `spring.ai.mcp.server.name` | `d62-equipment-status-server`（L48，"三处双锁"） | 若扩面须三处同步（yml／`EquipmentStatusMcpTool.SERVER_NAME`／`LocalStatusTool.SERVER_NAME`） | 实测三处一致；`initialize` 回帧 `serverInfo.name` 同值（`frames/01`）→ 名实相符，无漏改 |
| `spring.ai.mcp.server.request-timeout` | `3s`（L51／L67） | 禁改 | 未动；S19 预算臂实测走 `ToolBudgetPolicy`（`WINDOW=60_000`，`ToolBudgetPolicy.java:41-51`） |
| `spring.ai.mcp.server.tool-callback-converter` | **false**（L56，I1 运行态闸） | **禁改** | 只做**关态复证**（`S15`）：内环 `ToolCallback → SyncToolSpecification` 零转换，本代工厂直接产出 `SyncToolSpecification`，不经注解扫描 |
| `spring.ai.mcp.client.enabled`／`.name` | false／`d62-local-status-client`（L62-66） | profile 内可开 | 本 profile 下 client 自动配置**被排除**（DEF-D62-02 补全项）→ `tool_model_facing_mount providerCount=0`；client 白名单仍 **1 枚**（`C11↔F07/F12`） |
| `app.tool.enabled`／`app.tool.model-facing` | false／`${APP_TOOL_MODEL_FACING:false}`（L520） | 默认禁改 | `enabled=true`（测试属性）＋`model-facing` 保持默认 false → 日志实测 `modelFacing=false providerCount=0`（§15 R2 的"装配面自证"由此得） |
| `app.tool.allow-write` | `${APP_TOOL_ALLOW_WRITE:false}`（L467）；`application-tool.yml` L49 `false` | 默认禁改 | 三闸缺一 → `TOOL_SIDE_EFFECT_FORBIDDEN`（`ToolInvokeService.java:232` 注释；`ToolProperties.java:46/54` 默认值即 fail-closed）→ 详见 `test/write-tool-arm.md` |
| **MCP 暴露集（本代新增概念）** | 无此键（D61 现况硬编码单枚） | **默认不加配置键**（D-01 推荐＝Java 常量集） | 落地为 `CatalogMcpToolSpecFactory.EXPOSED_TOOLS` 常量集；实测 6 枚。**未扩公共属性面**，符合 D61 `ADR-D61-02`"手搓 bean 承载不扩公共属性面"范式 |
| `D61_MCP_BASE_URL`／`D61_SYNC_RETRY_ENABLED`／`D61_FAULT_INJECTION_ENABLED` | 代次残留占位符（`application-mcpclient.yml` L31／`application.yml` L227／L232） | 只登记（Δ-D62-7）；改＝L1 且须五处同批 | 实测残留仍在（`C08/C09↔F17/F19`）→ 本代仅登记，未改 |
| surefire 桥接键 | `spring.profiles.active`／`D61_E2E_RUN`／`D61_E2E_DRILL`／`mcp.subprocess.run`／`app.ai.mode`／`pdfbox.fontcache`／`app.ai.api-key`（7 键）＋`environmentVariables`＝`AI_MODE,AI_API_KEY` | 只登记 | **Δ-D62-7 直接由此得出**：pom 属性名与桥接键名代次不一致（`D61_*` 键名配 `d62.*` 属性）。本代测试改走**环境变量**门控 `D62_BOOT_RUN`（D-11 甲） |
| `<M>\pom.xml` 内 `d62.e2e.run=false`／`d62.e2e.drill=false`／`d62.mcp.subprocess.run=false`（L26/27/33） | false | 禁改 | L22/L30 点名的 `E2eRoundIT`／`E2eFaultDrillIT`／`McpSubprocessRoundTripTest` **三者 D62 全不存在** → 空转属性，登记不整改（`C06↔F14`） |
| `io.openai` 依赖占位符 `${opanai.java.verison}` | L46-47，拼写即错（`verison`） | 禁改（零 pom 变更） | 实测 `Contains('${opanai.java.verison}')=True` → 在册缺陷延续，本代不触碰 |

## 2. 依赖版本实测（1.1.x 口径，禁套 2.x 指南）

| 构件 | 实测版本 | 来源 |
| --- | --- | --- |
| Spring AI 全系（含 `spring-ai-autoconfigure-mcp-server-common` L177、`spring-ai-starter-mcp-client` L181） | **1.1.8** | `mvn-18-dep-tree.txt` |
| `io.modelcontextprotocol.sdk:mcp`／`mcp-core`／`mcp-json-jackson2` | **0.18.3** | 同上 |
| `org.springaicommunity:mcp-annotations` | 0.9.0 | 同上 |
| `spring-webmvc`／`tomcat-embed-core`／`jackson-databind` | 6.2.19／10.1.55／2.21.4 | 同上 |
| `spring-ai-starter-mcp-server-webmvc` | **不存在**（D-02 甲的直接证据） | pom 现扫＋依赖树 |
| 协议版本握手 | `2025-06-18` | `frames/01-initialize.json` |

## 3. 差异与登记项汇总

| 编号 | 内容 | 处置 |
| --- | --- | --- |
| Δ-D62-7 | pom 属性名（`d62.*`）与 surefire 桥接键名（`D61_E2E_RUN` 等）代次错配 | 只登记；测试侧改环境量门控 |
| Δ-D62-9 | D61 在册"module 事实性更正断言"随测试剥离在 D62 不存在 | 登记（`C04↔F04` notes） |
| Δ 残留（catalog 侧） | `module=D61/D61_MCP_RPTB`、`ledgerFile=docs/temp_docs/D61/tool-ledger.jsonl`、`catalogVersion` 仍 v7、`catalogId` 已改 `d62-tool-catalog` | 本代未改（改＝契约面，L1）；`C04↔F04`＋`C08/C09↔F17/F19` |
| DEF-D62-02 | `application-mcpclient.yml:8` 单值 `exclude` 覆盖主 yml 列表 | 测试侧绕过；**是否授权整改待用户** |
