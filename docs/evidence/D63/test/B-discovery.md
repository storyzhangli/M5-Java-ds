# V5-B 族｜发现（工具集·schema·能力声明·未声明面拒绝）

- 取证时间：2026-12-16 16:24–16:25（`logs/D63/mvn-23-final-boot.txt`）
- 组成：真传输臂（`McpTransportCallFlowTest`）＋ 纯构造臂（`McpSurfaceExpansionTest`）
  ＋ 未声明能力面行为矩阵（`McpUndeclaredCapabilityTest`，DEC-07 甲 的 42 例矩阵）
- 结论：**PASS**（本族 52 臂：真传输 3 ＋ 构造 16 ＋ 矩阵 42 − 交叉复用 9 计入它族，逐臂见下）

## 1. 真传输发现臂

| 臂 | 判据 | 实测结果 | 证据件 |
| --- | --- | --- | --- |
| S26 `toolsListOverRealTransport` | `tools/list` 恰外显 6 枚只读工具，写面不可见 | 名集＝`get_device_status, query_ticket, get_ticket_detail, query_spare_part, get_spare_part_stock, search_fault_manual`；不含 `create_ticket_draft` | `03-tools-list.json`（7161B） |
| S43 `schemaParityOverRealTransport` | 逐枚 `inputSchema` 与 classpath schema 原文 type／properties／required 三轴全等 | 6／6 全等，并留 sha256＋字节数 | `43-schema-sha-*.json`（6 件） |
| S51 `writeToolNeverReachesMcpSurface` | 写闸打开后 MCP 面仍恒六枚；写名 `tools/call` 落 `-32602` | 名集仍 6 枚；错误帧＝`{"jsonrpc":"2.0","id":"63","error":{"code":-32602,"message":"Unknown tool: invalid_tool_name","data":"Tool not found: create_ticket_draft"}}`；库面零写痕 | `51-mcp-list-under-write-gates.json`、`51-mcp-write-attempt.json` |

**DEC-13 乙 的行为证据**：`03-tools-list.json` 内 `get_device_status` 的
`"title":"设备状态检索"` 与契约 `tool-catalog.json:44` 同值（改前母版硬编码"设备状态查询"），
两面 title 异形面已闭合（Δ-D62-A 反向收口成立）。

## 2. 未声明能力面确定性拒绝（DEC-07 甲 ＋ DEC-06 乙）

真容器实测三面（`app.mcp.exposure.{resources,prompts}` 与 server capabilities 三键均关态）：

| 方法 | 响应 | 耗时 | 证据件 |
| --- | --- | --- | --- |
| `resources/list` | `200` ＋ `{"jsonrpc":"2.0","id":"22","error":{"code":-32601,"message":"method not found: capability not declared"}}` | **7ms** | `11-undeclared-resources_list.json` |
| `prompts/list` | 同上形制（`id=23`） | **5ms** | `11-undeclared-prompts_list.json` |
| `completion/complete` | 同上形制（`id=24`） | **5ms** | `11-undeclared-completion_complete.json` |

**这是本轮最关键的行为变更**：D62 在册缺陷 DEF-D62-07 记的是"未声明面既不回 `-32601` 也不回空集，
而是让连接挂到客户端 10s 超时（静默挂起）"。D63 在收敛 servlet 内加第二道职责（按注入的三枚能力键
截击），三面全部确定性拒绝，最慢 7ms，挂起面消除。

防过度截击的负向证据（同一 servlet）：

| 臂 | 输入 | 实测 | 证据件 |
| --- | --- | --- | --- |
| S35-b | 合法 initialize（无会话号＋完整 params） | `status=200` ＋ 正常 result（未被截击） | `35b-initialize-passthrough.json` |
| S35-b | `tools/list` | 正常工具集，无 `-32601` | `03-tools-list.json` |
| S35-c | `notifications/cancelled`（无 id 通知帧） | `status=202`，无截击体 | `11b-notify-passthrough.json` |
| S35-c | 批量帧 `[{…prompts/list…}]` | `status=400` ＋ `-32600 invalid request`（交回 SDK 处理，非截击分支） | `11c-batch-passthrough.json` |
| S40 | GET SSE 订阅 | `STREAM_OPEN`，不写 JSON 体 | `40-get-sse.json` |

构造侧矩阵（`McpUndeclaredCapabilityTest`，42 例，不依赖容器）：V5-B1 三能力键×8 枚方法名穷举真值表、
V5-B2 关态三面全集逐枚被截、V5-B3 工具／基础／通知／客户端出向面一律放行、V5-B4 拒绝体＝生产模板
渲染唯一形制、V5-B5 无 id 轴回填 `null`、V5-B6 顶层取值器 depth 界（`depth>1` 同名键不误取、
转义引号不破坏扫描）、V5-B7 仅「POST＋application/json」进判定分支、V5-B8 超 64KiB 帧不缓冲不截击
（防内存放大）、V5-G1 兼容构造器等价三键全声明且生产不走、V5-G2 主 yml 三能力键确为 false。

## 3. 资源面／prompt 面开态（DEC-06 乙）

| 项 | 状态 | 说明 |
| --- | --- | --- |
| 注册件在册 | 是 | `McpResourceRegistrationConfiguration.java`（12608B／236 行）、`McpPromptRegistrationConfiguration.java`（7152B／127 行）、`McpResourceBoundary.java`（5942B／116 行）、`McpPromptArgumentPolicy.java`（3767B／84 行）——四件均入冻结清单 |
| 开态装配键 | `app.mcp.exposure.{enabled,resources,prompts}` 主 yml `:456/:457/:458` **全 false**（`app: → mcp: → exposure:` 自 `:454-455`；**无 `.completion` 键**） | 开态需显式置真；本代验收口径＝**关态确定性拒绝**（§2 已取证）＋ **注册件行为由构造臂钉** |
| 真容器开态端到端 | `NOT RUN` | 打开 exposure 三键需新增 profile 或改主 yml 声明值，DEC-06 乙授权的是"纳入验收判据"而非"改基线声明值"；已用 `McpSurfaceNoSecondLogicTest#registeredDomainCouplingIsClosedSet` 的封闭登记集覆盖其域耦合，登记见 `verify/not-run.md` |

## 4. 未执行与风险

- `notifications/initialized` 之后的服务端 push（`notifications/message`）：`NOT RUN`——需日志级触发链路。
- 批量帧的合法处理（协议 2025-06-18 已移除 batch）：本轮只证"不被截击误伤"，`-32600` 属 SDK 行为，未判定其对错。
