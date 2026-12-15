# D62-A8｜X 族｜两面结果形制与逐字段对照（23 例，S08–S15）

测试类：`<M>\src\test\java\com\zl\d62\mcp\ToolSurfaceParityTest.java`（409 行）
命令：`mvn -o test -Dtest=ToolSurfaceParityTest` → 计入 `logs\D62\mvn-28-final-with-boot.txt`：**23／0F／0E／0skip PASS**
夹具：同一 `ToolSurfaceFixture` 实例同时喂原生桥接件出口（`CatalogBackedToolCallback#call`）与 MCP handler
（工厂产物 + `McpTestHarness` 构造的 `McpTransportContext`），保证"同请求同身份同端口数据"。

## 1. 逐臂结果

| 臂 | 判据 | 实测结果 |
|---|---|---|
| S08-a | MCP 帧键集恒 **6 枚**且有序（纯函数层，`ToolStatus` 七态穷举） | PASS（`isError` 仅 OK/EMPTY 为 false） |
| S08-b | 即拒臂真链路键集差恰＝`{attemptCount}`（原生多一枚"端口零调用"自证键） | PASS |
| S08-c | 放行臂键集差＝治理键子集（**无** `attemptCount`） | PASS |
| S12 | 口径复核：两臂差集的**并集**＝在册"7 枚治理键" | PASS（在册数字成立的条件被钉住；单臂恒不等于 7） |
| S09-a | 同请求无身份 → 两面 `status/reasonCode/items/totalCount` 等值 | PASS |
| S09-b | 同请求管理员正向 → 四轴等值且为 OK | PASS |
| S09-c | 同请求越权 → 两面同落 `TOOL_DENIED_SCOPE`（无双标，KP1） | PASS |
| S09-d | `reasonCode` 两面同值的**机理**：原生取 `name()`，MCP 取 `code()`，而 `ToolReasonCode#code()` 实现即 `return name()` | PASS（12 枚封闭集下恒等） |
| S15 | 同线程 ThreadLocal 有身份但 exchange 无快照 → MCP 面仍拒 | PASS（两面身份来源不同轴） |
| S11 | MCP `message` 取 `status` 单轴稳定词，与原生人读文案**不等值**（设计如此） | PASS |
| S10 | 三枚 DENIED 细分码（CONTEXT／SCOPE／ROLE）：MCP `message` 合流为 `denied`，`reasonCode` 保留细分 | PASS（I4 精确表述，修正前代"粒度全丢"口径） |
| N1-a | `items`：null→空数组；String 元素→原文；Map 元素→对象；`totalCount` 直取不重算 | PASS |
| N1-b | MCP 帧恒不产 `structuredContent`／`meta`（在册 `McpToolResultMapper` 仅 `public static toCallToolResult(ToolExecutionResult)` 一个出口，实证非推断） | PASS |
| S14 | 预算拒绝态保持 `TOOL_TIMEOUT`，不被吞成 `DENIED_*` | PASS |
| S13 | `toolName` 为帧内自述键；空值落 `unknown` 占位 → 同名双投只能靠**帧外上下文**判别 | PASS |
| null 入参 | 出 ERROR 形而不抛（上游契约破坏的兜底臂） | PASS |
| S11b | 全态帧形矩阵（`@ParameterizedTest` 按 `ToolStatus` 七枚穷举） | PASS |

计数口径：本类 16 枚普通 `@Test` ＋ 1 枚 `@ParameterizedTest`（注解计 1、执行计 7）＝注解 17／执行 **23**。

## 2. 三面结果形制（本代实测唯一权威表，禁照抄前代）

| 面 | 产出点 | 键集 | `message` 轴 | 错误位 |
|---|---|---|---|---|
| MCP server 面 | `McpToolResultMapper.toCallToolResult` | 恒 **6**：`toolName,status,reasonCode,message,items,totalCount` | 有，`stableMessage` 按 status 单轴取 **7 词** | 协议层 `isError = !(OK∥EMPTY)` |
| 原生模型回调面 | `CatalogBackedToolCallback#view/viewWithItems`（private，只能经 `call()` 出口观测） | 即拒 **7**（＋`attemptCount`）／放行 **10–12**（＋`elapsedMillis,timeoutMillis,budgetGate,perTurn`，`entry!=null` 时再＋`traceId,requestId`） | 有，逐态中文人读文案 | **无对应位**（形态差，非缺陷） |
| 原生 HTTP 面 | `ToolInvokeController#invoke` | OK/EMPTY → `Result.success(data)`，data 恒 **11**：`toolName,status,reasonCode,items,totalCount,elapsedMillis,timeoutMillis,traceId,budgetUsed,budgetLimit,perTurn`；拒绝态 → `data=null`，`code=4001`＋`msg="机器码: 枚举中文描述"` | **无** `message` 键 | HTTP 状态恒 200＋业务码 `4001` |
| 传输层（三面之外） | SDK／本代收敛件 | 非法帧 → HTTP 4xx＋JSON-RPC 错误帧 | 不经判定权威 | 见 DEF-D62-01 整改 |

三条必须写进交付物①的结论：
1. **"三面键集互不相同"是设计事实**（Δ-D62-10），一致性判据只能是治理值等价（D-04 甲）。
2. 在册"原生比 MCP 多 7 键"**只在跨臂并集意义下成立**（S12），单臂即拒面差 1 枚、放行面差 4–6 枚。
3. HTTP 面的拒绝态把 `reasonCode` 从 data 移进 `msg` 前缀（`ToolInvokeController.java:61-68`），
   跨面自动比对脚本若只读 data 会漏判——本代 boot 族按信封分流取值（`NativeCall#reasonCode()`）。
