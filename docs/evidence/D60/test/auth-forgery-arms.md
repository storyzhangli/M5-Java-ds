# D60 A10｜伪造身份五臂逐臂实码

口径：**K1-stub**（替身 `PrincipalRepository` 六态行，夹具 token 语义沿用 F32 L70-75）｜执行件 `McpIdentityCarrierTest`（21 例全 PASS）｜拒绝形态经断言确证。

| 臂 | 前置 | 期望 reasonCode | 实测 | HTTP／业务码 |
|---|---|---|---|---|
| S4a | 无认证头 | `AUTH_REQUIRED` | 逐字一致 | 200／4001 |
| S4b | `Basic xxx` | `AUTH_FORMAT_INVALID` | 一致 | 200／4001 |
| S4c | `Bearer`（空值，长度闸） | `AUTH_FORMAT_INVALID` | 一致 | 200／4001 |
| S5 | 合法格式、hash 未命中 | `AUTH_INVALID` | 一致 | 200／4001 |
| S6a | `enabled=false` | `AUTH_DISABLED` | 一致 | 200／4001 |
| S6b | `expires_at` 过去 | `AUTH_EXPIRED` | 一致（**与 DISABLED 分码，未合流**） | 200／4001 |
| S7 | 仓储抛 `DataAccessException` | `AUTH_STORE_UNAVAILABLE` | 一致 | 200／4001 |
| S7b | 仓储抛 `IllegalStateException` | 同一 fail-closed 分支 | 一致 | 200／4001 |

## 关键否定式结论

**无任何一臂出现"降级为无过滤"**（§15-4／F14 注释复证）：`AUTH_STORE_UNAVAILABLE` 的存在本身就是"存储不可达时既不拒绝也不放行、而是明确报错"的实现证据。若降级为无过滤，该臂会返回业务数据——实测 `data` 恒为 `null`。

## 拒绝形态（F34 复证，断言化）

恒为：`HTTP 200` ＋ 业务码 `4001`（`ResultCode.PARAM_INVALID`）＋ reasonCode **逐字进 msg** ＋ `data` 恒 `null` ＋ **不回显凭据**。

## 载体卫生臂（与本代改动直接相关）

| 断言 | 结果 |
|---|---|
| 无写入时 `get()` 返回空串且不抛 | PASS |
| `null` 归一为空串（禁 null 逃逸造成回落判断歧义） | PASS |
| `clear()` 后回空（线程池复用不留残值） | PASS |
| ThreadLocal **跨线程不可见**（隔离方向为 fail-closed） | PASS |
| `snapshot` 只取不清；`restore` 空值等价移除 | PASS |
| 拒绝臂**不写载体**（S4a/S4b/S4c/S5/S6a/S6b/S7 逐臂验证） | PASS |
| 链路抛异常时 `finally` 仍清两个载体 | PASS |
| 同一请求二次进入不累积（请求态而非进程态） | PASS |
| 摘要不可逆推原文（故载体必须另存，否则无从注头） | PASS |

## 一处首跑失败（非缺陷，是我断言位置错）

首跑 20/21，唯一失败是我在过滤器**返回之后**才读载体值——而 `finally` 已按设计清空。这恰恰是正确的安全行为。改为在链路内捕获后 21/21 PASS。**此例保留在类中**，用于把"请求体外不得残留凭据"固化为回归项。
