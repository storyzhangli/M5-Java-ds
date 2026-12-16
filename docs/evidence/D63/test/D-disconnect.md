# V5-D 族｜断连与重连（client 生命周期·健康观测）

- 取证时间：2026-12-16 16:24–16:25（`logs/D63/mvn-23-final-boot.txt`）
- 运行形态：真容器 9090＋真库；每臂独立手搓 client，不触碰容器 bean（防互相污染）
- 结论：**PASS**（本族 4 臂全绿）

## 1. 臂清单与实测值

| 臂 | 类#方法 | 判据 | 实测 | 证据件 |
| --- | --- | --- | --- | --- |
| S44 | `McpTransportCallFlowTest#secondClientLifecycleAndIdempotentClose` | 握手→发现→`closeGracefully` 幂等（二次不抛）；关闭后本地位回落 | 协商 `2025-11-25`＝SDK 默认请求值；`isInitialized()` 握手后真、关闭后假；`listTools()` 恰 6 枚；`firstClose=true`，二次调用不抛 | `44-protocol-negotiated.json`、`44-sdk-list.json`、`44-close.json` |
| S45 | `#callAfterCloseFailsFast` | 关闭后同一 client 再调用必须即时失败，不得悬挂到 `request-timeout`（3s） | `threw=java.lang.RuntimeException`，`message="Client failed to initialize listing tools"`，**elapsedMillis=6**（远小于 3000ms 预算） | `45-call-after-close.json` |
| S46 | `#reconnectRecovers` | 关闭后新建 client 再次握手并发现成功 | `protocolVersion=2025-11-25 tools=6` | `46-reconnect.json` |
| S47 | `#healthSnapshotStructuralGuards` | `Snapshot` 结构判据：`HANDED_BUT_DEAD` 时 `staleLocalFlag()` 为真且绝不判健康 | 三态构造全判定成立：`HANDED_BUT_DEAD`→stale／不健康；`ALIVE`→健康；`NEVER_CONNECTED`→不健康且不 stale | `47-health-states.json` |

## 2. 健康观测的在册实码口径（本轮修正一处任务书误差）

`McpClientHealthProbe.State` 实测为四枚
`NEVER_CONNECTED / HANDED_BUT_DEAD / ALIVE / ABSENT`（`McpClientHealthProbe.java:41-50`），
任务书 §5 写的是 `NOT_HANDSHAKED / HANDSHAKED / ALIVE`——与实码不符。
按 P2 采实码，差异登记 **DEF-D63-01**（文档误差，非代码缺陷）。

判据设计要点（源码锚，逐条已在 S41／S47 取证）：

1. **未 initialize 不发探活帧**（同件 L124）→ 启动期观测只能是 `NEVER_CONNECTED` 或 `ALIVE`，
   不会因探活帧把会话打成异常态。S41 实测即 `NEVER_CONNECTED`（`handed=0 probed=0 alive=0`）。
2. **实探走 `client.ping()`**（同件 L160），预算 `DEFAULT_BUDGET=3000ms`；S41 实测 `elapsedMillis=2`。
3. **本地位不等于对端位**：`staleLocalFlag()` 专治"client 自称已握手而对端会话已失效"
   （`McpTransportSessionNotFoundException` 一类），S47 以构造态钉死该判据。

## 3. 会话失效链路的在册观测

`mvn-19/20/22/23` 日志中均出现
`io.modelcontextprotocol.spec.McpTransportSessionClosedException: MCP session with ID … has been closed`
（例：`mvn-18-boot2.txt` L346）。定性：这是 S45／S46 等臂**故意关闭会话后**的客户端侧异常记录，
不是服务端缺陷；本轮不清洗该日志行（保留原始证据形态），并在报告中说明其来源臂，
防止后续接手者误判为故障。

## 4. 边界与未执行

| 项 | 状态 | 原因 |
| --- | --- | --- |
| 服务端主动销毁会话（`DELETE /api/v1/mcp`）后客户端观测 | `NOT RUN` | 需追加一轮真容器臂；本轮以"客户端主动关闭"覆盖同一 `stale` 语义面 |
| 网络中断／端口占用下的重连退避 | `NOT RUN` | 涉及进程级注入，超出本轮授权范围（不改配置、不动他人进程） |
| 容器 `destroyMethod="closeGracefully"` 的停机顺序 | 部分覆盖：bean 名与 `destroyMethod` 由 G9 冻结守卫按源码锚钉住；真停机链路 `NOT RUN`（surefire 结束即 JVM 退出，无法分离观测） | — |
