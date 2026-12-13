# D60 A15｜拒绝形态（F34 对照）

D-03 用户选**甲/丙未答复，按默认丙案执行：只取证，不改前代件**。故本件为形态登记，无修复 diff。

## 本代实测形态（断言化，非阅读推断）

所有认证拒绝与工具拒绝一律为：

```
HTTP 状态   200
业务码      4001        （ResultCode.PARAM_INVALID）
msg         含 reasonCode 原文逐字
data        null
凭据回显    无
```

## 与 F34 的对照

| F34 条目 | 本代复现 |
|---|---|
| ① `isError=true` ＋ `TOOL_DENIED_CONTEXT`，且工具**仍出现在 `tools/list`** | 部分复现：`TOOL_DENIED_CONTEXT` 与零数据已由 M10 证实；`tools/list` 可见性需 boot → NOT RUN |
| ② transport 异常形态 | 已由 K2-loopback 观测（桩服务回 JSON-RPC error，客户端抛异常属预期），异常类型与阻塞耗时登记于帧件 |

## 残余风险（未采案的代价，写入威胁模型 T-D60-08）

1. **拒绝不可判别**：HTTP 200＋4001 使网关/WAF 层的"4xx 比例"告警完全失效。
2. **同码复用**：契约版本漂移与参数非法同为 `TOOL_ARGS_INVALID`（M31）；越权与不存在同为 `TOOL_DENIED_SCOPE`（M21，KP4 有意）。前者是可观测性缺陷，后者是安全特性——**两者都叫"拒绝"，但一个该修一个不该修**，本件明确区分。
3. 客户端若只看 HTTP 码，会把全部拒绝当成功。
