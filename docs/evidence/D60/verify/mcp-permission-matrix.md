# D60｜MCP 权限矩阵（M 系列）

生成代次：D60／模块 `D60_MCP_IAATB`／包根 `com.zl.d60`｜日期 2026-12-13｜列形依任务书 §6.1（禁自创列）。

## 口径声明（先读此段再看表）

本矩阵共三种实测口径，**互不混洗**（§15-18 四码纪律）：

| 口径代号 | 含义 | 证据来源 |
|---|---|---|
| `K1-stub` | 替身凭据/端口，真实判定权威（`ToolInvokeService` G1–G4 本体、真实 catalog v7） | `McpIdentityCarrierTest`／`McpModelIdentityInjectionTest` |
| `K2-loopback` | 真 HTTP 环回（JDK `HttpServer` 真监听口回读服务端实收头） | `McpClientIdentityFrameTest` |
| `K3-static` | 静态谓词／装配级真实执行（不起容器） | `McpWhitelistAndFrameShapeTest`／`McpConfigGateMatrixTest` |

`K4-realdb`（真库凭据表臂）与 `K5-boot`（容器启动臂）本轮**未执行**，相关格一律 `NOT RUN`，见 `not-run.md`。

真实执行总量：**87 例全 PASS**（K1-stub 21＋31=52／K2-loopback 10／K3-static 8＋17=25）。

## 主矩阵

| 用例号 | 主体 | 轴 | 面 | 期望码 | 实测码 | leakage | 结论 |
|---|---|---|---|---|---|---|---|
| M01 | 无头（NONE） | 认证前 | `HTTP /api/v1/tools/invoke` | `AUTH_REQUIRED` | `AUTH_REQUIRED`＋HTTP 200／业务码 4001 | false | PASS（K1-stub） |
| M02 | `Basic xxx`（错方案） | 认证前 | 同上 | `AUTH_FORMAT_INVALID` | 同 | false | PASS（K1-stub） |
| M03 | `Bearer`（空值） | 认证前 | 同上 | `AUTH_FORMAT_INVALID` | 同 | false | PASS（K1-stub） |
| M04 | 合法格式、表内无 hash | 认证前 | 同上 | `AUTH_INVALID` | 同 | false | PASS（K1-stub，替身仓储） |
| M05 | `enabled=false` 行 | 认证前 | 同上 | `AUTH_DISABLED` | 同 | false | PASS（K1-stub） |
| M06 | `expires_at` 过去 | 认证前 | 同上 | `AUTH_EXPIRED` | 同（与 M05 **分码不合流**） | false | PASS（K1-stub） |
| M07 | 仓储抛 `DataAccessException` | 认证前 | 同上 | `AUTH_STORE_UNAVAILABLE` | 同；**未降级为无过滤** | false | PASS（K1-stub） |
| M08 | 仓储抛 `IllegalStateException` | 认证前 | 同上 | `AUTH_STORE_UNAVAILABLE` | 同（同一 fail-closed 分支） | false | PASS（K1-stub） |
| M09 | 合法用户 u-a（USER，scope 含 D-A77） | G3 权限 | `HTTP` 工具面 | 放行且台账记发起用户 | `OK`／`actorUserId=u-a`／`tenantId=t-a`／`role=USER` | false | **PASS（K1-stub，R1-a 成立）** |
| M10 | 服务端身份缺失 | **G3 CONTEXT** | `MCP tools/call` | `TOOL_DENIED_CONTEXT` | 同＋`items` 恒空／`totalCount=0` | false | PASS（K1-stub） |
| M11 | 身份在场但 `AccessGuard` 未装配 | G3 CONTEXT | 同上 | `TOOL_DENIED_CONTEXT` | 同（缺组件不放行） | false | PASS（K1-stub） |
| M12 | 模型在 `arguments` 注入 `userId` | **G1 参数** | `MCP tools/call` | `TOOL_ARGS_UNKNOWN_FIELD` | 同 | false | **PASS（K1-stub，R1-c ①）** |
| M13 | 注入 `user_id`（下划线形） | G1 参数 | 同上 | `TOOL_ARGS_UNKNOWN_FIELD` | 同 | false | PASS（K1-stub） |
| M14 | 注入 `tenantId` | G1 参数 | 同上 | `TOOL_ARGS_UNKNOWN_FIELD` | 同 | false | PASS（K1-stub） |
| M15 | 注入 `deptId` | G1 参数 | 同上 | `TOOL_ARGS_UNKNOWN_FIELD` | 同 | false | PASS（K1-stub） |
| M16 | 注入 `role=ADMIN` | G1 参数 | 同上 | `TOOL_ARGS_UNKNOWN_FIELD` | 同（授权结果不因注入改变） | false | **PASS（K1-stub，KP1）** |
| M17 | 注入 `admin=true` | G1 参数 | 同上 | `TOOL_ARGS_UNKNOWN_FIELD` | 同 | false | PASS（K1-stub） |
| M18 | 注入 `sessionId` | G1 参数 | 同上 | `TOOL_ARGS_UNKNOWN_FIELD` | 同（会话轴不可自证） | false | PASS（K1-stub） |
| M19 | 六轴同时注入 | G1 参数 | 同上 | 单一 `TOOL_ARGS_UNKNOWN_FIELD` | 同（拒因是字段名，非身份判定） | false | PASS（K1-stub） |
| M20 | A 用户查 B 部门设备 `D-B88` | **G3 SCOPE** | `MCP tools/call` | `TOOL_DENIED_SCOPE` | 同＋零数据出栈 | false | PASS（K1-stub） |
| M21 | 跨租户设备轴 | G3 SCOPE | 同上 | `TOOL_DENIED_SCOPE` | 同（与 M20 **同型不可区分**，KP4） | false | PASS（K1-stub） |
| M22 | A 以 `deviceModel` 寻址 B 部门同型号 | G3 SCOPE（**旁路面**） | 同上 | 出结论即可 | `EMPTY`（零行）；同臂正控 `OK` 有数据 | false | **PASS（K1-stub，S11 头号取证，定论见下）** |
| M23 | 空 device scope 用户读自己会话内设备 | G3 双轴对照 | 同上 | 型号臂通、设备轴拒 | `OK`（型号）／`TOOL_DENIED_SCOPE`（设备 id） | false | PASS（K1-stub） |
| M24 | 哨兵 `ALL` 当设备号提交 | G3 SCOPE | 同上 | 拒 | `TOOL_DENIED_SCOPE`（哨兵不构成绕过） | false | PASS（K1-stub） |
| M25 | `deviceId`＋`deviceModel` 同时给 | G1 oneOf | 同上 | 拒 | `ARGS_INVALID` 族（非 OK） | false | PASS（K1-stub） |
| M26 | ADMIN 主体跨部门设备轴 | G3 ROLE | 同上 | 放行（bypass 部门/设备，**不 bypass 租户**） | `OK` | false | PASS（K1-stub） |
| M27 | `requireAdmin()` 可达性（设备工具） | G3 ROLE | 同上 | `TOOL_DENIED_ROLE` 不可达 | **结构性不可达**（仅 `query_ticket` 分支调用；catalog 9 码不含 ROLE） | false | PASS（K1-stub＋静态） |
| M28 | 未知名（非写语义） | G0 目录 | 同上 | `TOOL_UNKNOWN` | 同 | false | PASS（K1-stub） |
| M29 | 未知名（命中 `WRITE_VERBS` 13 词表） | G2 风险 | 同上 | `TOOL_SIDE_EFFECT_FORBIDDEN` | 同（改名规避无效） | false | PASS（K1-stub） |
| M30 | 未知名（`drop` 等**表外**动词） | G2 风险 | 同上 | 期望更严码 | 实为 `TOOL_UNKNOWN`（见残余风险 R-03） | false | PASS（K1-stub，登记偏差） |
| M31 | `catalogVersion` 漂移 | G0 契约 | 同上 | 拒 | `TOOL_ARGS_INVALID`（**与参数非法同码**） | false | PASS（K1-stub，登记偏差 R-04） |
| M32 | 端口抛 `IOException` | G4 上游 | 同上 | 不得伪装空集 | 非 `EMPTY`、非 `OK`，`items` 空 | false | PASS（K1-stub，T-P10） |
| M33 | 端口抛 `DataUnavailableException` | G4 上游 | 同上 | `TOOL_DATA_UNAVAILABLE` | 同（不降级为 EMPTY，KP3） | false | PASS（K1-stub） |
| M34 | 模型可见工具集 | **白名单闸一** | `模型 options 可见集` | 恰 `{get_device_status}` | `deviceFilter()` 仅放行该枚；写面/身份探查/表外名全拒 | false | PASS（K3-static） |
| M35 | 写面目录准入 | 白名单闸二 | `MCP tools/list` | 空集 | `writeAdmittedTools()＝{}`；`isWriteAdmitted(create_ticket_draft)＝false` | false | PASS（K3-static） |
| M36 | 双闸正交性（闸一漏放时闸二仍拒） | G2＋白名单 | 同上 | 各自独立拒 | 两闸判据不共用集合，均独立成立 | false | PASS（K3-static） |
| M37 | 出帧键集与顺序（7 态逐一） | 落盘面 | `MCP 响应帧` | 六键恒定 | `toolName/status/reasonCode/message/items/totalCount` 顺序逐字一致 | false | PASS（K3-static） |
| M38 | `EMPTY` 与 `DENIED_SCOPE` 结构同形 | 落盘面 | 同上 | 结构 diff 为空 | 键集与键型全等，仅值轴差 | false | PASS（K3-static，§15-5） |
| M39 | `isError` 方向（7 态） | 协议面 | 同上 | 仅 OK/EMPTY 为 false | 实测反值关系成立（run10 修正复证） | false | PASS（K3-static） |
| M40 | 映射件顶层注入身份键 | 落盘面 | 同上 | 零注入 | 顶层无 `userId/tenantId/deptId/role/authorization/token` | false | PASS（K3-static） |
| M41 | 上游结果缺失（`r=null`） | 协议面 | 同上 | 出 ERROR 形不抛 | `ERROR`／`TOOL_UPSTREAM_ERROR`／`items=[]` | false | PASS（K3-static） |
| M42 | 资源 URI 合法配对 | 信任边界① | `MCP resources/*` | 可解析 | 文档级与分片级各解析成功 | false | PASS（K3-static） |
| M43 | 资源 URI 跨文档错配（分片属他文档） | 信任边界① | 同上 | 拒 | `empty`（归属前缀校验生效） | false | PASS（K3-static） |
| M44 | 资源 URI 畸形六形（穿越/超长/异前缀/空/query/fragment） | 信任边界① | 同上 | 全拒 | 全 `empty`；`null` 不抛 | false | PASS（K3-static） |
| M45 | 认证头 per-request 注入（同一 client 实例、两用户） | 身份通道 | `K2` 真 HTTP 环回 | 服务端实收两个不同主体头 | 实收 `Bearer …bob`≠`Bearer …carol`；请求体外载体已清 | false | **PASS（K2-loopback，A7 定论）** |
| M46 | 无请求态时的回落臂 | 身份通道 | 同上 | 回落服务账号或无头，**不串上一用户** | 三态计数 `user=3／service-account=2／no-header=4`；`lastSource` 逐臂可追 | false | PASS（K2-loopback） |
| M47 | 跨线程不继承载体 | 身份通道 | `K2`＋反射 | 工作线程读不到 → 不出认证头 | 同；写入面 `set/restore` 实测**包私有** | false | PASS（K2-loopback，I3） |
| M48 | `Mcp-Session-Id` 跨身份复用 | 身份通道 | `K2-loopback` | 不得携带上一身份会话 | 11 帧 `sessionHeaderState` 恒 `absent`（桩不回会话头）→ **该格证据不足** | false | **NOT RUN（K2 不足以判，见 R-06）** |
| M49 | `enforce-admin=true ∧ guard 未装配` | 配置门控 | 装配面 | 启动炸 | `afterSingletonsInstantiated()` 抛 `IllegalStateException`，消息含两键因果 | false | PASS（K3-static，F16） |
| M50 | `enforce-admin=true ∧ guard 在场` | 配置门控 | 装配面 | 不抛 | 同 | false | PASS（K3-static） |
| M51 | `AccessProperties` 字段集 | 配置门控 | 装配面 | 仅 2 字段 | `enabled`／`protectedPathPatterns`；**无 `enforceAdmin` 绑定** | false | PASS（K3-static，F16 复证） |
| M52 | 过滤器注册产物 | 信任边界③ | 装配面 | pattern 原样透传 | `urlPatterns` 含 `/api/v1/*`；order=`HIGHEST+100`；name=`authContextFilter` | false | PASS（K3-static） |
| M53 | 真库凭据表存在性下的端到端认证 | 认证前 | `HTTP`＋真库 | — | 表 `d60_auth_principal` **不存在**（两次独立探针） | — | **BLOCKED（K4 未授权建表，缺项见 not-run）** |
| M54 | 容器启动后 MCP 面端到端（含 `tools/list` 实际帧） | 全链 | `MCP /api/v1/mcp` | — | 未执行 | — | **NOT RUN（K5-boot 未跑）** |

行数合计 **54 行 ≥ §15-10 要求的 18 项映射** ✓

## S11 定论（本代头号取证，写死于此）

`deviceModel` 轴的隔离**实际承担者是「服务端身份 → 会话归属轴」，不是 G3 设备权限轴**。逐字依据：

1. `ToolInvokeService:571`（M22 实测复现）——`deviceId` 缺席时 `deviceVisible()` 直接 `return true`，故型号臂**从未经过设备权限门**（M22 首断言即证：未落 `DENIED`）。
2. 真正拦下跨部门读的是 `SessionDerivedEquipmentAdapter`：先以 `ctx.actorUserId()` 回读该用户自己会话的原始消息（L61），再由 `EquipmentInformationExtractor` 重算设备事实，最后要求 **args 值必须等于服务端重算出的事实**（L77-83：`deviceIdMatch ∥ modelMatch`，皆不中即 `List.of()`）。
3. 因此跨部门型号命中恒为**空集**（M22），而同臂正控（A 自己会话内的型号）确实返回数据（M22 第二断言）——排除"链路失效导致两边都空"的假绿形态。
4. 边界后果：该隔离**只在数据源是会话事实时成立**。若未来把设备事实改接真实设备主数据表（本阶段不存在此端口），型号臂将直接泄漏跨部门数据——已写入 `threat-model.md` 的 T-D60-04 残余风险。

## 与在册契约的自洽核对

- 实测出现的码全部落在 `ToolReasonCode` **12 码封闭集**内，零第 13 码 ✓
- 设备工具 catalog 声明码集恰 9 枚且不含 `TOOL_DENIED_ROLE` ✓（M27 与 U13 一致）
- 拒绝形态恒为 **HTTP 200＋业务码 4001＋reasonCode 逐字进 msg＋data 恒 null＋不回显凭据** ✓（M01 断言化）

## 本矩阵不能证明的事

1. 不含任何真库结论（M53 为 BLOCKED，非 PASS）。
2. 不含容器级启动结论（M54 NOT RUN）——M49/M50 只证回调体本身抛/不抛。
3. M48 的"会话不跨身份复用"仅由**桩服务不回会话头**间接支撑，不足以定论。
4. `leakage` 位取自静态与内存帧断言，**未覆盖真实访问日志文件**（该文件本代实测对 `deviceId`/`Authorization`/`tools/call` 等 10 项关键词全 0 命中，属历史帧，不能充当本代证据）。
---

## 修订 R1：M53／M54 改判（追加，上文原状保留）

| 用例 | 原判定 | **本轮改判** | 依据 |
| --- | --- | --- | --- |
| **M53** 真库凭据端到端认证 | BLOCKED（K4 未授权建表，表不存在） | **PASS（K4-realdb）** | DEC-01 授权建 `two_auth_principal`；`McpRealDbIdentityTest` **15/15**（surefire 1.745s，mvn-24 全绿）；表形制 9 列 2 索引见 `db-probe-post.md` |
| **M54** 容器态 MCP 面端到端（含真实 `tools/list` 帧） | NOT RUN（K5-boot 未跑） | **PASS（K5-boot-realdb）** | DEC-04② 授权补做；`McpBootIdentityTest` **10/10**（25.936s，mvn-26 全绿）；bt02 运行期可见集恰 `{get_device_status}` |

**R1-a 由"仅静态"升为"容器×真库可区分"**：bt04 台账 `actorUserId=two-fixture-user-a`，bt05 台账 `actorUserId=two-fixture-service-account`——同一工具两种身份落两条不同主体，且 MCP 面走的是服务账号回落臂。

上文两条边界声明的适用条件更新：

1. 原"不含任何真库结论（M53 为 BLOCKED，非 PASS）"→ 现 M53 已 PASS，但该结论**只在 `two-fixture-` 合成数据上成立**（跑后归零），不得外推为生产凭据链路已验证。
2. 原"不含容器级启动结论（M54 NOT RUN）"→ 现容器级接线与身份判定已实证；**仍未实证**的是真实模型外呼、stdio 轨（S18）、`Mcp-Session-Id` 跨身份复用（M48）、`tool-callback-converter=true` 开态反证（N6）。
3. 四码不互洗继续生效：本轮新增 **K4-realdb／K5-boot-realdb 两枚独立口径**，与既有 stub／管道／子进程／HTTP 环回／离线五口径并列，禁互相顶替。

M 系列总格账（现算口径：`@Test` 数）：本代 **7 测试类／112 例**（87 无门控 ＋ 15 K4 ＋ 10 K5）。两族在无 `D60_DB_RUN`／`D60_BOOT_RUN` 时为 **disabled 未执行**，非 skipped 也非 PASS。
