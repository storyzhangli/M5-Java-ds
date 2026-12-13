# D60 A3｜未取证 6 处现读结案

| 留问 | 实测结论 |
|---|---|
| `ToolCallLedgerEntry` L26 | `String argsSha256`；整件 **21 列** |
| `PermissionCaseRecord` L24 | `E2eVerdict verdict` |
| `Result<T>` 形态（U03） | **非 record**，为 `Integer code, String msg, T data` 三字段 |
| `logs\D60\D60-access.log` 内容（U09） | 12122 B／52 行；`deviceId`／`deviceModel`／`faultCode`／`observedSymptoms`／`highRiskMentioned`／`Authorization`／`Bearer`／`tools/call`／`tools/list`／`get_device_status` **10 项全 0 命中** → 属历史帧，不能充当本代 S15 证据 |
| `McpResourceBoundary`／`McpPromptArgumentPolicy` 身份耦合（U12） | 二者**不读取身份**；边界为 URI 段字符集＋白名单＋归属前缀，与本代身份通道无耦合点 |
| `tool-catalog` vs D59 逐字节 diff（U04） | **见下，任务书 F28/F05 结论被推翻** |

## U04 翻案（本代第一处失实登记）

F28/F05 只核了**字节数相同**。我核 SHA：`tool-catalog.json` 两侧同为 **19967 B**、`permission-side-effect-matrix.json` 同为 **32036 B**，但 **SHA 不同**；逐行 diff 得 10 与 16 条差异，**全为 `d59→d60` 字样替换**。7 枚 schema 文件则逐字节全同（3211/1764/1426/1767/1817/2070/2418）。

> 教训：同尺寸不等于同内容。契约对账必须用 SHA，字节数只能作为初筛。

## catalog 现值与在册缺陷复发

```
"catalogId":  "d60-tool-catalog"
"module":     "D60/D60_MCP_RPTB"     ← 错值，D58 的模块名
"ledgerFile": "docs/temp_docs/D60/tool-ledger.jsonl"
```

`module` 字段错值属上一代 G-07 同类"骨架残留错值"缺陷**在本代再次复发**。该件位于 §15-17「`tool-catalog\**` 零触碰」硬禁改区，且 D-11甲 规定"实测后只登记偏差、不改 catalog"——两处一致指向**本代只登记、不修改**。已写入 `verify\adjudication-pending.md` 供用户裁决是否破例即修。

## U13／U14 结案（定论级）

- **U13**：`guard.requireAdmin()` 只在 `"query_ticket"` 分支调用（`ToolInvokeService:281`），对 `get_device_status` **结构性不可达**；与 catalog 9 枚 `possibleReasonCodes` 不含 `TOOL_DENIED_ROLE` 自洽。本代已把该结论断言化（M27）。
- **U14**：`requireOwnedSession` 真身在 `ChatHistoryService.java:283`（**不在** 113 行的 `SessionDerivedEquipmentAdapter` 里）。catalog 的 `evidenceAnchor: L283` 数字对得上文件、对不上名字——锚点表述不精确，登记为文档问题。
