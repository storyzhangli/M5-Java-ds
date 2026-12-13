# D60 A12｜白名单双闸（S13/S14）＋ stdio 真空（S18）

口径：**K3-static**（真实谓词与真实目录对象，不起容器）。

## S13 模型可见集

| 断言 | 结果 |
|---|---|
| `McpToolBundle.deviceFilter()` 放行 `get_device_status` | PASS |
| 拒绝 `create_ticket_draft`／身份探查名／表外名 | PASS（三臂各一） |
| `DEVICE_TOOL_WHITELIST` 恰 1 枚且不可变 | PASS（`Set.of` 形态＋快照比对） |
| 遍历 catalog 全部工具名，非设备工具**一律不在**白名单 | PASS（集合级扫描，非抽样） |

## S14 写面结构性不可达（双闸正交）

| 闸 | 判据 | 实测 |
|---|---|---|
| 闸一（模型可见性） | `deviceFilter` 谓词 | 写面工具被拒 |
| 闸二（目录写准入） | `catalog.writeAdmittedTools()` ＝ 空集；`isWriteAdmitted("create_ticket_draft")` ＝ false | 写面整体未放行 |
| 正交性 | 两闸判据不共用集合，各自独立成立 | PASS |

一处**实物纠正**：`isWriteAdmitted` 只存在于 `ToolCatalog`，**不在** `ToolDefinitionSpec` 上；我首版按 `spec.isWriteAdmitted()` 写，编译拦下。

## S18 stdio 面身份真空 — **NOT RUN**

未执行，原因如实记录：D59 的 `McpPipeHarness`／`McpTestFixtures`／stdio server 三件**未入 D60 骨架**（F04），重建属 D-08；本代优先完成 R1-a/R1-c 与越权三臂，未做子进程重建。按 I12，即使执行也**禁止**据 stdio 臂得出任何"授权通过"结论。登记于 `not-run.md` 第 3 格。

## 附带（§15-6 三面零命中的达成情况）

`create_ticket_draft` 在 **模型可见集**、**目录写准入**、**白名单**三面零命中＝PASS（K3-static）；
"三面"中的**运行期 `tools/list` 真实帧**未取（需 boot），该子项 NOT RUN——不以静态断言冒充运行期证据。
