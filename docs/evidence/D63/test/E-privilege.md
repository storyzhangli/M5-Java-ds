# V5-E 族｜越权与信任边界（身份轴·范围轴·角色轴·跨面同码）

- 取证时间：2026-12-16 16:24–16:25（真容器 9090＋真库 `two_auth_principal` 夹具；构造层矩阵另计）
- 结论：**PASS**（真链路 8 臂 ＋ 构造矩阵 10 臂 ＋ 写面 1 臂，全绿）

## 1. 真链路越权臂（HTTP／JSON-RPC 实测）

| 臂 | 场景 | 实测 | 证据件 |
| --- | --- | --- | --- |
| S27 | 无 `Authorization` 头的 MCP 帧 | `status=401`，**未进 handler**（身份闸在传输层，不产出 200＋DENIED 的伪成功） | `04-no-bearer-reject.json` |
| S38 | 无效 Bearer | `status=401` ＋ `{"jsonrpc":"2.0","id":null,"error":{"code":-32001,"message":"identity rejected: AUTH_INVALID"}}`；零堆栈、零凭据回显 | `38-bad-token.json` |
| S39-alias | `/api/v1/mcp/`（尾斜杠）＋无效凭据 | `status=401` → 别名不构成鉴权绕过（`AuthContextFilter.java:143` 的 `startsWith(MCP_ENDPOINT_PATH + "/")`） | `39-endpoint-trailing-slash-bad-token.json` |
| S28 | USER 角色调 `query_ticket` | 两面同落 `TOOL_DENIED_ROLE` | `05-crossface-user-query-ticket.json` |
| S30 | 设备 scope 不命中 | 两面同落 `TOOL_DENIED_SCOPE`（与"资源不存在"同型，KP4 不泄漏存在性） | `07-scope-denial.json` |
| S31 | 帧体／args 内自报 `userId`／`role` | 两面同落 `TOOL_ARGS_UNKNOWN_FIELD`——自报身份一律无效 | `08-self-declared-identity.json` |
| S32 | 写语义名经 MCP 面 | 协议层 `-32602 Unknown tool`，且库面零写痕 | `09-write-tool-attempt.json` |
| S42b | `get_ticket_detail` 异主 `ticketRef` | `DENIED / TOOL_DENIED_SCOPE`；同主无候选则 `EMPTY / TOOL_EMPTY`——归属轴可判别且不与"不存在"混码 | `42b-detail-alien-owner.json`、`42b-detail-same-owner.json` |

身份夹具真库形制（`two_auth_principal` 实测，探针件 `verify/db-probe-*.txt`）：
9 列，PK `token_sha256 CHAR(64)`，`role enum('USER','ADMIN')`，`device_scopes JSON`；
两枚夹具行分别为 USER（单设备）与 ADMIN（双设备），跑完归零。

## 2. 构造层错误语义矩阵（`ToolErrorSemanticsTest`，10 臂）

| 臂 | 判据 | 实测要点 |
| --- | --- | --- |
| S16 | 同请求（管理员）两面 `status/reasonCode/items/totalCount` 逐轴等值 | PASS，两面均 OK |
| S17-a | 无身份 → 两面同 `TOOL_DENIED_CONTEXT`（原生出自桥接件，MCP 出自 G3） | 同码不同产出点，已登记为架构差异（见 `architecture`） |
| S17-b | 非管理员 `query_ticket` → 两面同 `TOOL_DENIED_ROLE` | PASS |
| S17-c | 跨租户身份＋在册设备轴 → 两面同 `TOOL_DENIED_SCOPE` | PASS |
| S18-a | 白名单外字段 → 两面同 `TOOL_ARGS_UNKNOWN_FIELD`（G1 单点） | PASS |
| S18-b | 无身份＋非法参数：两面**首选码不同**（原生身份闸先于 G1） | 形制差登记，非缺陷 |
| S18-c | 非法 JSON 入参臂只在原生面存在（MCP 面 args 已是 Map） | 形制差登记 |
| S19 | 预算窗口耗尽 → 两面同 `TOOL_TIMEOUT`；MCP 的 `message` 与权限拒绝合流为 `denied` | PASS（`reasonCode` 保留细分，`message` 合流——I4 精确表述） |
| S20 | 全臂出口零堆栈／零类名／零绝对路径／零 SQL 痕迹（三工具×三身份态） | PASS |
| S20-b | 端口抛异常 → 两面同码归因，帧体零异常文本 | PASS（"永不外抛"纪律成立） |

## 3. 写面越权（真库，第二容器 9091）

| 臂 | 判据 | 实测 |
| --- | --- | --- |
| S51 | 写闸已开（`allow-write=true`＋白名单点名）时，MCP 面仍不得见写工具 | `tools/list` 恰 6 枚且无 `create_ticket_draft`；写名调用 `-32602`；写痕增量 0 |
| S52 | `args` 内自报 `userId`／`tenantId`（`forbiddenFields` 在册 18 项） | `code=4001`＋`TOOL_ARGS_UNKNOWN_FIELD: 白名单外字段（schema additionalProperties=false）`；`data=null`；文案不回显自报值；写痕增量 0 |
| S53 | 库面身份轴必须等于服务端 AuthContext | `actor_user_id`＝夹具用户、`tenant_id` sha8=`d5e815fd`（非客户端自报值） |

## 4. 信任边界的三条硬结论（进 ADR-D63-01）

1. **身份只有一个来源**：`d63.auth.context` ThreadLocal（`AuthContextFilter.java:38`），
   MCP 面经 `McpAuthContextBridge` 从 transportContext 恢复；帧体／args 内的任何身份字段一律被参数门拒绝。
   实测三面（MCP／原生／模型出向）在该判据上同码。
2. **写面唯一入口是原生 HTTP 面**，且需三闸（配置 ∧ Java 白名单 ∧ R4 ∧ 非 prod）；
   MCP 面在装配期就被风险档闸剥除写工具——即使配置全开也无法经 MCP 触达写端口。
3. **拒绝必须"可判别但不泄漏"**：`DENIED_CONTEXT／SCOPE／ROLE` 三细分只在 `reasonCode` 保留，
   `message` 合流为 `denied`；跨租户与不存在同型（KP4），不给探测面差异。

## 5. 边界与未执行

- 令牌过期（`expires_at` 已过期行）与 `enabled=0` 两态的真库臂：本轮夹具未覆盖 → `NOT RUN`
  （构造层由 D60 在册 `PrincipalRepositoryTest` 口径承接，跨代引用，不当作本轮实测）。
- 多租户并发抢审（CAS 影响行数）：属审批面，不在本轮 MCP 主题内。
