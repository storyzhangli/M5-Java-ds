# D62-A10｜M 族｜MCP server 面扩至只读六枚（16 例，S03–S07）

测试类：`<M>\src\test\java\com\zl\d62\mcp\McpSurfaceExpansionTest.java`（294 行）
被测件：`CatalogMcpToolSpecFactory`（本代新增，210 行）＋ 形制母版 `EquipmentStatusMcpTool`
命令：`mvn -o test -Dtest=McpSurfaceExpansionTest` → 计入 `logs\D62\mvn-28-final-with-boot.txt`：**16／0F／0E／0skip PASS**

## 1. 逐臂结果

| 臂 | 判据 | 实测结果 |
|---|---|---|
| S04-a | 工厂 `create()` 产规格集尺寸＝**6**（扩面前骨架为 1，见 `McpServerTransportConfiguration` run8 注释与 `git/main-diff-raw.txt` 原行 `List.of(单枚)`） | PASS |
| S04-b | 名集逐枚等 `EXPOSED_TOOLS`，且为**稳定序**（禁 `Set.of` 迭代序漂移） | PASS |
| S04-c | 写面 `create_ticket_draft` 不在 MCP 面；catalog 7 − MCP 6 ＝ 写面 1 | PASS（R1-a 头条） |
| S04-d | 风险档闸：R3／R4 不可暴露，R1／R2 可 →「写面不入 MCP」为**结构不变量**而非口头约定 | PASS（`supports()` 判定源＝`ToolDefinitionSpec` 风险档） |
| S04-e | 暴露集无一名落在 catalog 之外（防扩到不存在的名字） | PASS |
| S04-f | 逐枚 `name`/`title`/`description` ＝ catalog 条目原文（声明取契约，不硬编码） | PASS |
| S04-g | 六组件 `ToolAnnotations` 取值恒：`readOnlyHint=true`／`destructiveHint=false`／`idempotentHint=true`／`openWorldHint=false`／`returnDirect=false`（title 取契约） | PASS |
| I3 | 逐枚 `inputSchema`：`type=object`／`properties` 键集＝契约白名单／`additionalProperties=false` | PASS |
| S04-h | schema 原文摘要对账成立（`catalog.schemaSha256` 与 classpath 原文同源，禁重序列化第二份文本） | PASS |
| S04-i | 泛化产物与 D61 母版件逐组件对照：**唯一差＝`annotations.title`**（母版硬编码「设备状态查询」vs 契约「设备状态检索」） | PASS（`assertNotEquals` 锁死失真，登记 Δ-D62-A） |
| S06-a | 无身份 handler → `isError=true`／帧恒 **6 键**／`reasonCode=TOOL_DENIED_CONTEXT` | PASS |
| S06-b | 无身份臂调用后 `AuthContextHolder` 必被清（`finally clear` 成对，防线程池串号） | PASS |
| S05-a | 有身份正向臂（身份走 `McpTransportContext`）→ `isError=false`／OK 态／**端口恰调一次** | PASS |
| S07-a | 帧体自证身份（注入 `userId`/`role`）必被 G1 拒，且拒绝码非 `DENIED_*`（落 `TOOL_ARGS_UNKNOWN_FIELD`） | PASS（服务端身份唯一） |
| S07-b | 每枚暴露工具的正向臂均可达（无一名因夹具缺参而结构性不可测） | PASS（6/6） |
| 装配稳定 | 两次 `create()` 名集与顺序全等（注册面幂等） | PASS |

## 2. 关键运行期发现（进 ADR／对比表）

1. **两面身份取得不同轴**：MCP handler 侧身份只能来自 `McpTransportContext` 的 `d62.mcp.auth.context` 键
   （由 `McpAuthContextBridge#contextExtractor` 在传输层注入）。测试直接传 `null` exchange 时
   `restoreFrom(null)` 会**反向清空 ThreadLocal**（而非"保持原状"）——正向臂因此必须构造带该键的
   `McpTransportContext`（`McpTestHarness` 用 Mockito 替 `transportContext()`）。这条既是测试写法，
   也是「同一身份、两条取得通路」的架构事实。
2. **SDK 0.18 server 端不校验 `inputSchema`**（D61 死路 8 复证）：越权字段必由本项目 G1 拦下（S07-a 实证），
   故委托路径天然覆盖校验缺口，禁止在 MCP 件内自造 schema 校验分支（I2）。
3. **母版件的 title 是失真值**：泛化后以契约为准，MCP `tools/list` 实际外显「设备状态检索」
   （原文见 `demo\frames\03-tools-list.json`），这是本代唯一对外可见字段变化。

## 3. 帧形恒定证据

6 键顺序恒定：`toolName, status, reasonCode, message, items, totalCount`（＋协议层 `isError` 位）。
键集与顺序由 `ToolSurfaceParityTest` 的纯函数层七态穷举钉住（见 `test/surface-parity.md`），
运行期原文见 `demo\frames\06-crossface-admin-device-status.json`。
