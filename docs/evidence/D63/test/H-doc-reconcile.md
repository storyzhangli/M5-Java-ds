# V5-H 族｜文档对账与声明一致性（本轮交付物自身的质量门）

- 取证时间：2026-12-16 16:24–16:40
- 性质：本族不新增测试类，而是对"文档声明 ↔ 实测事实"逐轴对账；任何一条对不上都记 FAIL 并回填。
- 结论：**PASS（含 5 条口径修正与 2 条新增事实）**

## 1. 数量轴对账

| 声明 | 声明位置 | 现扫/实测 | 判定 |
| --- | --- | --- | --- |
| MCP 面只读六枚 | 冻结清单 `exposedTools`、`CatalogMcpToolSpecFactory.EXPOSED_TOOLS` L71-77 | 真帧 `tools/list`＝6 枚 | PASS |
| catalog 七枚（含写面） | `tool-catalog.json` | 原生面挂载 7 枚（S01-a） | PASS |
| schema 6 枚 | 制定轮扫描件 C 表 | **7 枚** | **口径修正**（漏数写工具 schema），见 `scan/a4-post-execution-rescan.md` §2 |
| 身份表 9 列 | `schema-two-auth-principal.sql` | 真库回读 9 列 | PASS |
| `ToolStatus` 7／`ToolReasonCode` 12 | D62 在册值 | 现扫 7／12（末位常量与短名常量两条正则陷阱需处理） | PASS（计数方法修正见 a4 §5） |
| 骨架 main java 456 件 | 扫描件 C 表 | 22 子包合计恰 456 | PASS |
| 测试规模 ≥61 臂／≥110 例 | 任务书 §5／DEC-14 甲 | 146 注解臂／198 执行例 | PASS（超额） |
| `@Test`=0（骨架未落测试） | 扫描件 C 表 | 执行轮后 11 个 `*Test.java`／146 注解 | PASS（本轮补齐） |

## 2. 行为轴对账（文档说法 ↔ 实测帧）

| 文档说法 | 实测 | 判定 |
| --- | --- | --- |
| "Spring AI 1.1.8 的 MCP server 走 `spring-ai-starter-mcp-server-webmvc`" | 依赖树**无该 starter**；server 侧仅 `spring-ai-autoconfigure-mcp-server-common:1.1.8`，传输由 SDK `HttpServletStreamableServerTransportProvider` 自注册 servlet 承载 | **新增事实**（写进架构件与使用说明，防照 2.x 指南配 starter） |
| "协议版本 2025-06-18 是唯一支持值" | SDK 默认协商得 **2025-11-25**（`McpSchema.LATEST_PROTOCOL_VERSION` javap 实测） | **口径修正**（a4 §4） |
| "server instructions 会外显" | 真帧无 `instructions` 键（198B 帧，D62/D63 两轮一致） | **口径修正**（Δ-D63-02，按实测钉缺席） |
| "未声明能力面会挂到超时" | D63 起三面 5–7ms 确定性 `-32601` | **缺陷已闭合**（DEF-D62-07 → DEC-07 甲） |
| "端点别名 404" | 未映射路径由全局兜底返回 **HTTP 200**＋信封 | **新增事实**（DEF-D63-03 登记，判据改用"是否 JSON-RPC 帧"） |
| "`McpClientHealthProbe.State` 为 NOT_HANDSHAKED／HANDSHAKED／ALIVE" | 实码四枚 `NEVER_CONNECTED／HANDED_BUT_DEAD／ALIVE／ABSENT` | **口径修正**（DEF-D63-01，文档误差） |

## 3. 引用与锚点对账

- 本轮交付物内出现的每个 `File.java:NN` 锚点均已现读定位（`PrincipalRepository.java:20-22`、
  `ToolCatalog.java:44/105-120/157-167`、`ToolInvokeService.java:231/657/905`、
  `AuthContextFilter.java:41/:143`、`SessionDerivedTicketAdapter.java:130-139/:155/:180/:183-187`、
  `McpClientHealthProbe.java:41/:67/:72/:91/:102/:156`、`ToolInvokeController.java:27/37/62-67`、
  `GlobalExceptionHandler.java:185-186`）。零虚构行号。
- 外部引用只使用已核对的版本口径（Spring AI 1.1.x／MCP Java SDK 0.18.3／MCP 协议 2025-06-18），
  **未把 Spring AI 2.x 指南结论复制进 1.1.x**（本轮唯一"2.x 风格"说法已被依赖树实测否证）。
- 跨线禁词检查：本代全部数字/路径/进程均出自 `AI-Learning-two-lp\M5-Java-ds`，
  未混用 one 线同名 `D62/D63` 的任何数值。

## 4. 交付物完备性对账（任务书 §4 四项当日交付物）

| 交付物 | 落盘件 | 状态 |
| --- | --- | --- |
| ① MCP v5 里程碑 | `milestone/mcp-v5-milestone.md` | 本轮产出（含"回溯指派"声明，DEC-01 甲） |
| ② 测试报告 | `test/acceptance-report.md` ＋ 八族逐臂件 A–H | 本轮产出 |
| ③ 架构图 | `architecture/mcp-v5-architecture.md`（`graph TD` 三张） | 本轮产出 |
| ④ 使用说明 | `deploy/deployment-and-connection-guide.md` | 本轮产出 |
| 冻结基线 | `freeze/freeze-manifest.json` ＋ `.md` | 本轮产出（json 先行，md 为孪生人读件） |
| ADR | `adr/ADR-D63-01_…`、`adr/ADR-D63-02_…` | 本轮产出 2 枚 |
| 裁决登记 | `verify/adjudication.md` | 本轮产出（14 项裁决＋用户原话＋日期） |
| 状态件 | `iteration_records/d63-status.md` | 本轮产出 |

## 5. 残留不一致（如实申报，不掩盖）

1. `permission-side-effect-matrix.json` 内 **2 处表名仍写异代名**——DEC-05 乙 授权面只覆盖
   `application-tool.yml` 两枚账本键，改矩阵文件需另行授权。登记 **DEF-D63-04**。
2. 主 yml L439／L505 的账本落点、catalog 的 `"module":"D61/D61_MCP_RPTB"` 与
   `"ledgerFile":"docs/temp_docs/D61/tool-ledger.jsonl"`、POM 的 `pdfbox.fontcache`
   指向 D61、surefire 键名 `D61_E2E_RUN`／`D61_E2E_DRILL` —— 均**未授权改**，登记 **DEF-D63-05**（打包为一条代次残留项）。
3. `.gitattributes` 为新建件，下次 checkout 会发生行尾归一（分类型声明，未写 `* text=auto`，
   故不会 mass modified；当前 porcelain 为 7M＋4?? 已实测）——状态件 §四 报告。
4. 前代 temp_docs 下 3 件 jsonl（合计 83031B）仍在盘上，**按用户指令未删除**。

> 帧件形制现算：`demo/frames` 共 54 件，含 `recordName` 包壳键者 **24** 件（SSE／纯文本类），原生 JSON 应答者 **30** 件（逐件 ConvertFrom-Json 现扫）。
