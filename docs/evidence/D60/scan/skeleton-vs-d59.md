# D60 A2｜骨架 vs D59 终态 差异全量定性

## 结果

452 vs 452 → **相同 430／差异 20／仅 D60 2／仅 D59 2**，与 F04/C04 独立复现一致。

- 仅 D60：`D60SpringAiApplication.java`、`mcp\McpToolBundle.java`
- 仅 D59：`D59SpringAiApplication.java`、`mcp\D59McpToolBundle.java`

## 20 件差异定性（结论：零语义差异）

| 件 | 差异条数 | 性质 |
|---|---|---|
| 13 件 | 各 1–4 | 纯同包 import／注释文字 |
| `McpClientBridgeConfiguration` | 10 | 命名 4＋注释 6 |
| `DeepSeekAiChatService` | 17 | import 7＋命名 6＋注释 4 |
| `ToolInvokeService` | 4 | 同包 import |
| `GroupExperimentSummary` | 3 行位移 | 见下"人工定性" |
| `ChunkingComparison` | 1 行 | 同上 |

**人工定性（死路 7 要求，未靠自动分类结案）**：`GroupExperimentSummary` 与 `ChunkingComparison` 在脚本里落到"待人工定性"，我逐行比对后定案——前者系 D60 多 2 行同包 import＋1 空行导致全文位移（正文逐行相同），后者多 1 行同包 import。故 20 件差异**无一处语义**。

## 本步踩坑与纠正（留痕，不删错版）

首版脚本 `scan-04-skeleton.ps1` 只归一文件内容、**未归一相对路径**（`\com\zl\d59\` vs `\com\zl\d60\`），跑出「452 件全部仅 D60／差异 0」的荒谬结果。发现契机是"任务书说 20 件、脚本说 0 件"这一矛盾；加 `Nr()` 路径归一后重跑得到上表。**错版脚本与输出保留未删**（temp 件由用户处置），作为留痕件自身警告过的 Dv02 复发实例。

## D59 test 件清单（13 件，本代基座缺口来源）

`McpPipeHarness 17269`｜`McpClientBootTest 9267`｜`McpStdioSubprocessTest 8362`｜`McpLeakStaticScanTest 5308`｜`McpClientAssemblyGateTest 5189`｜`McpToolsChangedTest 4843`｜`McpTestFixtures 4754`｜`McpToolDiscoveryTest 4035`｜`McpClientDisconnectTest 3953`｜`McpClientTimeoutTest 4128`｜`McpChatPathContractTest 3496`｜`D59McpStdioServerMain 1911`｜`McpToolFilterReadonlyTest 2291`

其中 `McpPipeHarness`／`McpTestFixtures`／stdio server 三件未入 D60 骨架（F04）→ stdio/管道臂须重建（D-08），本代选择**不重建**并将相关格记 NOT RUN，理由见 `verify\not-run.md`。
