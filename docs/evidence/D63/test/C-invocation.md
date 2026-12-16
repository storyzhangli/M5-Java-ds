# V5-C 族｜调用（tools/call 正向·两面并排·写面开态）

- 取证时间：2026-12-16 16:24–16:25（`logs/D63/mvn-23-final-boot.txt`，含 boot 真双开＋真库）
- 结论：**PASS**（本族 13 臂全绿）
- 口径：DEC-14 甲 要求"三面并排 ≥10 臂"。三面＝**MCP 真传输面**／**原生 HTTP 面**／
  **模型出向 ToolCallback 面**，逐臂标注所属面。

## 1. MCP 面正向调用（真传输）

| 臂 | 工具／输入 | 实测帧 | 判定 |
| --- | --- | --- | --- |
| S42 | `get_device_status` | `{"content":[{"type":"text","text":"{…\"status\":\"OK\",\"reasonCode\":\"TOOL_OK\"…}"}],"isError":false}` | PASS（`42-call-get_device_status.json`） |
| S42 | `query_ticket` | 同上，`isError=false` | PASS（`42-call-query_ticket.json`） |
| S42 | `query_spare_part` | 同上 | PASS（`42-call-query_spare_part.json`） |
| S42 | `get_spare_part_stock` | 同上 | PASS（`42-call-get_spare_part_stock.json`） |
| S42 | `search_fault_manual` | 同上（1359B，含命中条目） | PASS（`42-call-search_fault_manual.json`） |
| S42 | 五枚共同判据 | 帧键集恒六（`toolName/status/reasonCode/message/items/totalCount`）；**无 `structuredContent`／无 `_meta`** | PASS（Δ-D62-13 冻结面复证） |
| S42b | `get_ticket_detail` 同主 ref | `{"toolName":"get_ticket_detail","status":"EMPTY","reasonCode":"TOOL_EMPTY","message":"ok_empty","items":[],"totalCount":0}`，`isError=false` | PASS（`42b-detail-same-owner.json`） |
| S42b | `get_ticket_detail` 异主 ref | `{"…,"status":"DENIED","reasonCode":"TOOL_DENIED_SCOPE","message":"denied",…}`，`isError=true` | PASS（`42b-detail-alien-owner.json`） |

**S42 由"六枚"改判为"五枚＋S42b"的实测依据**（mvn-17 boot FAIL 追因，非重构动机）：
`get_ticket_detail` 的入参 `ticketRef` 携带**归属轴**——`ownerTag = sha256(actorUserId)[0..4)`
（`SessionDerivedTicketAdapter.java:179-188`），静态夹具 ref 必判异主 → `TOOL_DENIED_SCOPE` 是正确行为。
把它塞进"正向臂"会制造假绿；改由双态臂取证后两面语义都能被真实钉住。

**真数据正向臂 `NOT RUN`**：真库中夹具用户无会话历史 → `deriveCandidates` 恒空
（同件 L166-168），"取到非空工单详情"需向历史面写合成数据，DEC-02 授权范围不覆盖。见 `verify/not-run.md`。

## 2. 两面并排：同请求同语义（原生 HTTP 面 vs MCP 面）

| 臂 | 场景 | 实测 | 证据 |
| --- | --- | --- | --- |
| S29 | 管理员正向 | 原生面 `data` 11 键 vs MCP 面 6 键；共有键（`status/reasonCode/items/totalCount`）等值 | `06-crossface-admin-device-status.json`（1041B） |
| S28 | USER＋`query_ticket` | 两面同落 `TOOL_DENIED_ROLE` | `05-crossface-user-query-ticket.json` |
| S30 | 越权设备轴 | 两面同落 `TOOL_DENIED_SCOPE` | `07-scope-denial.json` |
| S31 | 帧内自证身份字段 | 两面同落 `TOOL_ARGS_UNKNOWN_FIELD` | `08-self-declared-identity.json` |
| S32 | 写名硬调 MCP | 协议层 `-32602`，零库写 | `09-write-tool-attempt.json` |
| S16–S20 | 错误语义矩阵（构造层） | 正／负 10 臂两面同码；`message` 轴按设计不等值（MCP 取 status 单轴稳定词） | `test/E-privilege.md` §2 |

## 3. 写面开态（DEC-09 乙，第二容器 9091＋真库）

| 臂 | 判据 | 实测值 | 证据件 |
| --- | --- | --- | --- |
| S49 | 三闸齐备 → 原生面建草稿真落库 | `code=200`／`status=OK`／`reasonCode=TOOL_OK`；`draftId=DR-edde1b480eacadd662966ccc254c71df`（35 字符，DR-＋sha256 前 32）；`status=PENDING_APPROVAL`；`faultWindowBucket=499281`；`elapsedMillis=43`；`actor_user_id` 前缀实测行数 **0→1** | `49-write-first.json` |
| S50 | 同业务键重放幂等（I3） | 同 `draftId`；`reused=true`；`elapsedMillis=4`（命中复用路径更快）；库行数仍 **1**（正文不同不入键） | `50-write-replay.json` |
| S51 | MCP 面零写暴露 | `tools/list` 仍 6 枚；`tools/call create_ticket_draft` → `-32602 "Unknown tool: invalid_tool_name"`；写痕增量 0 | `51-*.json` |
| S52 | 自报 `userId`／`tenantId` 属 `forbiddenFields` | `code=4001`＋`msg="TOOL_ARGS_UNKNOWN_FIELD: 白名单外字段（schema additionalProperties=false）"`；`data=null`；不回显自报值；写痕增量 0 | `52-self-reported-identity.json` |
| S53 | 台账零凭据＋身份轴取服务端 | 台账 24 行，零 token 明文、零 `bearer`；库面 `actor_user_id`＝夹具用户、`tenant_id` sha8=`d5e815fd`（服务端 AuthContext 注入值） | `53-ledger-tail.json`、`53-identity-axis.json` |
| S54 | 写白名单权威单点 | `ToolCatalog.java:44` 内 `Set.of("create_ticket_draft")` 恰 1 处；MCP 面两文件零第二份定义 | 见正文判据 |
| S55 | 当代清理 | `{"before":1,"after":0}`；`two-fixture-` 前缀建表数 0 | `55-cleanup.json` ＋ `verify/db-probe-after.txt` |

## 4. 模型出向面（第三面，构造层）

`NativeToolCallingRegressionTest` 的 S01／S34 系列覆盖（详表见 `test/F-native-regression.md`）：
挂载 7 枚（含写面）、`callbackOf` 命中／未命中、双投去重后 7 枚零重名（DEC-10 乙）。

## 5. 边界

- 写面超时后重放的库面结果（"超时＝未知结果"语义）：`NOT RUN`——需真上游延迟，本轮无网络故障注入授权。
- `create_ticket_draft` 的审批闭环（`two_ticket_approval` CAS／抢审）：属 REST 审核 API 面，
  本轮主题为 MCP，不重复取证（沿用 D51/D52 在册结论，登记为跨代引用而非本轮实测）。
