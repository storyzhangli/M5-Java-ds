# D57 security-boundary-matrix｜MCP servlet 面三层防护实测矩阵

- 采集：2026-12-10（run6~run14 + boot1/boot1b）｜口径：D57 实测（非前代在册）

## 三层证明（身份/协议/名集正交）

| 层 | 载体 | 拒绝形态 | 实据 |
|---|---|---|---|
| L1 AuthContextFilter（/api/v1/* fail-closed） | 无 Bearer→AUTH_REQUIRED；非 Bearer→FORMAT_INVALID；未命中→INVALID；禁用→DISABLED；过期→EXPIRED；存储异常→STORE_UNAVAILABLE | HTTP 200 + Result 4001 信封（继承 REST 面混码口径），**initialize 不成立、零协议帧** | Identity I1~I7（fixture 六臂）；boot1b A1/A2/A4（生产进程）；Assembly noAuthRejected |
| L2 securityValidator（SDK 传输层头校验） | Host 白名单精确+:* 通配；Origin 白名单 9090 两值 | 421 Misdirected Request（"Invalid Host header"） | run6 五臂 421=生效实据；run7 加 :* 后消失=修复复验（ADR §4） |
| L3 名集面（catalog 唯一工具注册） | tools/list 恰 {get_device_status}；写名/对照臂名不在册 | JSON-RPC error -32602（协议层，非 result+isError） | Assembly toolsList/writeToolUnreachable；Frame F12；Contract C7 |

## 端口与暴露面

- boot 前：9090 FREE（scan/baseline.md 第三时点）；boot1b 后：应用监听集 = **{9090} 单端口**，零新增、无 0.0.0.0/外网监听（Get-NetTCPConnection -OwningProcess 全量列口实数）。
- 测试轨 RANDOM_PORT（http-nio-auto-N），不落固定端口。
- stdio 面：spring.ai.mcp.server.stdio=false（Contract C8 键位断言），无子进程投放。

## 身份不可篡改（R2-6 四要件）

1. 端点落保护前缀：/api/v1/mcp ∈ {"/api/v1/*"}（AuthConfiguration urlPatterns 缺省，零配置改动）。
2. 身份可溯：Bearer→sha256→findByTokenHash→AuthContext→extract(transportContext)→restore（A8 同线程实据 D57THREAD）。
3. MCP 入参无身份键（静态）：EquipmentStatusMcpTool handler 不读 arguments 用户字段；死路 20 grep 零命中（见 no-leak 件）。
4. MCP 入参无身份键（动态）：Identity I12——arguments 塞 userId/role 仍按 ThreadLocal 身份判拒（DENIED_SCOPE/UNKNOWN_FIELD 双容），身份从参数取会假绿成 OK 的反证臂。

## 拒绝臂零泄露

- filter 臂：稳定 reasonCode，零堆栈零 token 明文（AuthContextFilter.java:99 注释口径 + 实测帧）。
- 映射臂：message ∈ 7 词封闭表（Mapper 族 keyOrderAndWordClosure）；fixture 异常文案「synthetic frame fault」禁外带（Frame F9 断言）。
