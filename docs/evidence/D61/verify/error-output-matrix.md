# D61 错误输出面矩阵（六层×实测判据）

> 来源：`demo\fault-drill-rows.jsonl`（109 行，run-19）现算摘录；禁词／堆栈判定由 `McpErrorSurfaceTest`＋`McpIllegalFrameInjectionTest`＋`AuthContextFilterRejectSplitTest` 三族断言，非人工目测。
> 三态：本件全部行为**已执行**（PASS 或 FAIL→DEF），无 NOT RUN；`FAIL→DEF` 表示"实测与在册表述不符，已按实测改判并登记缺陷"。

## 1. 层1——服务端 HTTP 面（streamable，桩服务，JDK `HttpServer`）

| 注入 | HTTP | 应答形态 | 可判别性 | 原文/堆栈回显 | 既有会话 | 锚点 |
|---|---|---|---|---|---|---|
| 合法 initialize（基线） | 200 | 会话号＋`id=1` 回填＋版本原样协商 | 是 | 否 | 建立 | F46 |
| 非 JSON 字节 | **400** | 错误体 | 是 | **是（DEF-D61-02）** | **存活**（nextPing=200） | F42 |
| 非 UTF-8 字节 | **400** | 有界拒绝，不升级 500 | 是 | 是（同源） | 存活 | F58 |
| 缺 `jsonrpc` 字段 | **200** | **被执行**并回 `id=3` 应答 | 否（协议宽容度） | 否 | 存活 | F44／DEF-D61-05 |
| 未知 method | 200 | SSE 帧内 `error.code=-32601`，`ct=text/event-stream;charset=UTF-8` | 是（非 500、非静默） | 否 | 存活 | F47 |
| GET 开 SSE 流但无会话 | **400** | 拒绝凭空建流 | 是 | 是（同源） | — | F43 |
| 缺会话头 | **400** | 有会话面须显式带号 | 是 | 是（同源） | — | F53 |
| 伪造会话号 | **404** | 拒绝，不静默新建 | 是 | 是（同源） | — | F50 |
| 非法 Host／Origin | **421／403** | 安全校验**先于**协议解析 | 是 | 否 | — | F52 |
| 通知帧（无 id） | **202** | **空体**（bodyBytes=0） | 是 | 否 | 存活 | F57 |
| 超长体（200KB 填充） | 200 | `respBytes=100`，**零回显** | 是 | **否**（与 400 臂相反） | 存活 | F59 |
| DELETE 终止会话 | 200（空体） | 此后同会话号一律 **404** | 是 | 否 | **终止** | F55 |

**判据要点**：同一"不可解析"缺陷在 HTTP 面是 **400＋会话存活**，在 stdio 面是**整条管道终结**（§4）——跨传输语义分歧，禁止用一侧结论覆盖另一侧。

## 2. 层2——客户端解析面（真 `McpSyncClient` 喂桩应答）

| 桩应答 | 客户端结果 | 是否被吞 | 时长 | 锚点 |
|---|---|---|---|---|
| JSON-RPC `error` 对象 | 抛协议错误（`RuntimeException`） | 否 | 有界 | F45 |
| 截断 JSON | 抛解析异常，**不洗成成功结果** | 否 | 有界 | F51 |
| `id` 类型错配 | 抛异常，**失败有界**（在册 8s 阻塞未复现） | 否 | **1509ms** | F54 |
| HTTP 200＋业务信封 `code=4001` | 传输层判成功、**解析层失败**（S13 在册形态） | 否 | — | F60 |
| 永不回帧 | `RuntimeException`，受 `initializationTimeout` 约束 | 否 | **608ms**（尺3）／**911ms**（尺3×4001 信封） | F97／`test\timeout-three-rulers.md` |

## 3. 拒绝分流面（`AuthContextFilter`，本代 D-04 甲新增，servlet-filter）

| 场景 | 状态码 | 应答体形态 | 与既有契约关系 | 锚点 |
|---|---|---|---|---|
| MCP 面**无**凭据 | **401** | JSON-RPC 错误对象 `code=-32001 / "identity rejected: AUTH_REQUIRED"` | **不再**是 200＋4001（本代新增分流） | F05／F11 |
| MCP 面凭据**过期** | **401** | 同上（**未认证**轴，禁复用 403） | 分轴登记 | F01 |
| MCP 面账号**停用** | **403** | 已认证但被拒轴 | 与 401 分列，不合并 | F08 |
| **REST** 面无凭据 | **200** ＋ 业务信封 `code=4001` | 前代契约**逐字保留** | 证明分流**未波及**非 MCP 面 | F02 |
| 拒绝体卫生 | — | 零堆栈行、零 `Bearer`、零盘符路径（分片构造哨兵断言） | 与 §1 的 400 臂形成**不一致**（→DEF-D61-02 需修的是容器错误体，非本 filter） | `AuthContextFilterRejectSplitTest` 15 例 |

## 4. stdio 管道面（D-09 甲自建 harness，子进程）

| 注入 | 结果 | 会话/流 | 锚点 |
|---|---|---|---|
| 合法 initialize | 单行响应，版本被**降到 stdio 唯一支持的 `2024-11-05`**（帧长 348） | 存活 | F83／F84 |
| 非 JSON 行 | **入站循环终结**：后续帧无应答／写入抛 `Read end dead` | **死流** | F91／DEF-D61-03 |
| **空行** | **同样死流**（判据含空行，同走 `readValue` 异常路径） | **死流** | F82／DEF-D61-03 |
| 缺 `jsonrpc` 字段 | 被执行，回帧含 `d61_local_status` | 存活 | F78／DEF-D61-05 |
| 未知 method | JSON-RPC 错误帧 `-32601 "Method not found: tools/teleport"` | 存活 | F85 |
| `tools/call` 未知工具名 | 可判别错误（帧长 133），不静默成功 | 存活 | F88 |
| 超长单行 | 有界处理、零回显（回帧数=1） | 存活 | F79 |
| `closeGracefully()` | 正常完成、**可重复**（`first=void second=void`） | 终结 | F92／DEF-D61-04 |

## 5. 工具结果层（在册封闭契约，本代未改）

| 判据 | 实测 | 锚点 |
|---|---|---|
| 六键顺序恒定 | `[toolName, status, reasonCode, message, items, totalCount]`，`isError=false`，`items` 透传 | F24 |
| `stableMessage` 七词封闭集 | `ok, ok_empty, args_invalid, denied, data_unavailable, timeout, upstream_error`——七态各出一词，**措辞漂移即契约漂移** | F18 |
| 全量输出卫生 | 工具结果层＋服务端面：**零禁词、零堆栈行（命中 0）** | F19 |
| 三源汇总（层1＋层2＋层3） | 由 `McpErrorSurfaceTest` 13 例汇总断言，非单点取样 | 同上 |

## 6. 结论与红线

1. **可判别性达标**：所有故障均有稳定可断言的形态（状态码／JSON-RPC code／异常类型／时长上界），无"静默成功"臂。
2. **两处不一致已立缺陷**：容器 400 错误体外泄堆栈（DEF-D61-02）；stdio 与 HTTP 面对坏帧的存活语义相反（DEF-D61-03）。
3. **协议宽容度不等于合规**：缺 `jsonrpc` 被执行（DEF-D61-05）在文档中一律写为"实测宽容"，禁写成"已拒收"。
4. **既有授权与契约未被绕过**：REST 面 4001 信封原样（F02）、六键/七词契约原样（F24/F18）、`ToolRegistrationGuard`／`tool-catalog`／三封闭枚举零触碰（`git diff --name-only` 仅三件 M）。
