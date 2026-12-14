# D61 A11／A12｜服务重启臂（S8–S9）：实际异常类型与恢复动作

- 授权路线：**D-05 甲**（JDK `com.sun.net.httpserver.HttpServer` 桩模拟重启，随机端口，零 pom、零新依赖）。
- 测试件：`McpReconnectAndRestartTest`／`McpFaultConfigMatrixTest`／`E2eFaultDrillIT`；台账行 **F09、F10、F55、F67、F69、F73、F76**。

## 1. 重启的三种可观测等价形态（本代实做）

| 形态 | 注入 | 实测 | 触发异常/状态 | 恢复所需动作 |
|---|---|---|---|---|
| 会话终止（DELETE） | 客户端/裸投 `DELETE /api/v1/mcp` | `delete=200`，此后同会话号 **404**（F55／boot 端到端 F09 同形） | `McpTransportSessionNotFoundException` 族（SDK 映射为 `RuntimeException`） | 重新 `initialize` 换新会话号 |
| 会话号伪造 | 携带不存在的 `Mcp-Session-Id` | **404 拒绝**，不静默新建会话（F50） | 同上 | 端点侧应视为攻击面而非重试面 |
| 端口消失（进程级重启的最坏情形） | 桩 `close()` 后旧 client 调用 | `RuntimeException: Client failed to initialize listing tools` 或 `ReactiveException`（F64／F68） | 首用重握手在不可达时抛 | **重建 client**（旧 client 不自愈，F69） |

## 2. 非预期状态码与关闭面

| 臂 | 实测 | 判读 |
|---|---|---|
| `405 Method Not Allowed`（对端点发非法方法） | 传输层**如实抛出** `RuntimeException`，不静默成空结果（F62） | 状态码可判别 |
| 服务端 `closeGracefully()` 后 | transport 不再接受新会话（F76） | 服务端侧关闭有效 |
| `close()`（非 graceful） | 会话同样终结，`listTools` 抛异常（F73） | 与 `closeGracefully()` 构成可核对差集（返回值语义不同，见 `startup\shutdown-chain.md`） |

## 3. 真进程重启臂（乙案）状态

**NOT RUN**：本代采甲案，未做「起 Boot 进程→kill→重启＋WMI 终判」。
缺项与替代证据：组件级 404/rotateSession 臂 ＋ stdio 子进程门控臂（`d61.mcp.subprocess.run=false` 默认关闭）；详见 `verify\not-run.md` N-3。
**禁写「重启安全」**：本件只给「旧 client 不自愈、须重建」的可复现结论。
