# D62-A9｜E 族｜错误语义跨面矩阵（15 例，S16–S20）

测试类：`<M>\src\test\java\com\zl\d62\mcp\ToolErrorSemanticsTest.java`（289 行）
计数口径：9 枚普通 `@Test` ＋ 1 枚 `@ParameterizedTest`（`@ValueSource` 六枚工具 → 执行 6 次）＝注解 10／执行 **15**
命令：`mvn -o test` → 计入 `logs\D62\mvn-28-final-with-boot.txt`：**15／0F／0E／0skip PASS**

## 1. 逐臂结果

| 臂 | 判据（同一请求，原生 vs MCP） | 实测结果 |
|---|---|---|
| S16 | 六枚只读工具正向臂（管理员）→ `status/reasonCode/items/totalCount` 逐轴等值且为 OK | PASS ×6 |
| S17-a | 无身份 → 两面同落 `TOOL_DENIED_CONTEXT`（原生出自桥接件自带身份闸，MCP 出自 `ToolInvokeService` G3） | PASS（同码不同产出点＝在册架构差，进表 A） |
| S17-b | 非管理员 `query_ticket` → 两面同落 `TOOL_DENIED_ROLE` | PASS |
| S17-c | 跨租户身份＋在册设备轴 → 两面同落 `TOOL_DENIED_SCOPE`（越权与不存在同型，KP4） | PASS |
| S18-a | 有身份＋白名单外字段 → 两面同落 `TOOL_ARGS_UNKNOWN_FIELD`（G1 单点） | PASS |
| S18-b | 登记差异：无身份 **且** 非法参数时两面首选码不同（原生身份闸先于 G1，MCP 面 args 已是 Map 且由 service 侧先判） | PASS（差异定性为"设计"，非缺陷） |
| S18-c | 形制差登记：**非法 JSON 入参臂只在原生面存在**（MCP 面结构上不存在该臂） | PASS |
| S19 | 预算窗口耗尽 → 两面同落 `TOOL_TIMEOUT`；MCP `message` 与权限拒绝**合流为 `denied`**（仅 `reasonCode` 可分） | PASS |
| S20 | 全臂出口零堆栈／零类名／零绝对路径／零 SQL 痕迹（三工具 × 三身份态穷举） | PASS |
| S20-b | 端口抛异常 → 两面同码归因（`TOOL_UPSTREAM_ERROR`），帧体零异常文本（永不外抛纪律） | PASS |

## 2. 15 格矩阵落位（错误态 × 三面）

| 错误态 | 原生回调面 `status/reasonCode` | MCP 面 `status/reasonCode/message/isError` | HTTP 面（boot 实测） |
|---|---|---|---|
| `ARGS_INVALID` | `ARGS_INVALID`／`TOOL_ARGS_INVALID` 或 `TOOL_ARGS_UNKNOWN_FIELD` | 同码；`message=args_invalid`；`isError=true` | `data=null`；`code=4001`；`msg="TOOL_ARGS_UNKNOWN_FIELD: …"` |
| `DENIED`（context） | `DENIED`／`TOOL_DENIED_CONTEXT` | 同码；`message=denied`；`isError=true` | `4001`＋`"TOOL_DENIED_CONTEXT: …"` |
| `DENIED`（role） | `DENIED`／`TOOL_DENIED_ROLE` | 同码；`message=denied` | `4001`＋`"TOOL_DENIED_ROLE: …"` |
| `DENIED`（scope） | `DENIED`／`TOOL_DENIED_SCOPE` | 同码；`message=denied` | `4001`＋`"TOOL_DENIED_SCOPE: 越权：跨租户或设备轴不命中（与不存在同型，KP4）"`（原文见 `logs\D62\mvn-25-full-final.txt` 的 ACCESS_LOG 帧） |
| `UNSUPPORTED` | `UNSUPPORTED`／`TOOL_DATA_UNAVAILABLE` | 同码；`message=unsupported` | `4001`＋对应机器码前缀 |
| `TIMEOUT`（预算） | `DENIED`／`TOOL_TIMEOUT`（台账 `permissionDecision=ALLOW`） | 同码；`message=denied`（与权限拒绝合流） | `4001`＋`"TOOL_TIMEOUT: …（命中闸名）"` |
| `ERROR` | `ERROR`／`TOOL_UPSTREAM_ERROR` | 同码；`message=error`；`isError=true` | `4001`＋`"TOOL_UPSTREAM_ERROR: …"` |
| 传输层非法帧（三面之外） | 不适用 | **本代整改后**：HTTP 400＋`{"jsonrpc":"2.0","id":null,"error":{"code":-32600,"message":"invalid request"}}` | 不适用 |

结论（§15-8）：**同一失败在三面可被客户端判别为同一类**——判别轴是 `reasonCode`（三面同值，12 枚封闭），
而非 `message`（三面文案体系不同：MCP 稳定词 7 词／原生逐态中文／HTTP `"机器码: 描述"`）；
MCP 面另有 `isError` 位，原生与 HTTP 面无对应位（形态差，已在表 A 登记，不判缺陷）。

## 3. I9 口径更正说明

任务书 I9 在册口径是"MCP 传输层 4xx 错误体含堆栈＋请求原文，本代未修则禁写已脱敏"。
本代按 §14 D-13 甲（用户「全部走推荐」）**立项并整改完成**，故文档可写"非法帧错误体已收敛为固定 JSON-RPC 帧"，
且**范围仅限 MCP 传输端点的 4xx**；其余三面（原生/HTTP/MCP 业务态）本就无堆栈外泄（S20 全臂零命中实证）。
整改前后原文对照见 `verify/defects-registered.md` DEF-D62-01 与 `demo/frames/10-illegal-frame.json`。
