# D61 A10｜断连重连矩阵与 `resumableStreams` 差集（R2-b／S6–S7）

- 测试件：`McpReconnectAndRestartTest`（11 例全绿）；台账行 **F61、F62、F64、F66–F70**；日志 `logs\mvn-run-10-full-suite.log`。

## 1. 断连前后四位变化表（§15 验收 7 必列）

| 观测位 | 断连前（桩存活） | 断连后（桩停止监听） | 判读 |
|---|---|---|---|
| `McpSyncClient.isInitialized()` | true | **true（不回落）** | 本地握手位与存活无关（死路 49 复证） |
| `McpToolBundle.connected()` | true | **true（不回落）** | 同上，禁当健康 |
| `McpClientHealthProbe.inspect()` | `ALIVE／alive=1` | **`HANDED_BUT_DEAD／alive=0／lastFailure=ReactiveException`** | 唯一诚实位（F36） |
| `generation`（refresh 通道） | 1 | 递增到 **2**（`tools/list` 帧数=3，F61） | 工具列表变化可核通道成立 |
| `visibleToolNames()` | `[get_device_status]` | 仍为缓存值（`callbacks=1`，F70） | 断连不主动清空缓存，需显式 refresh |
| 真发起调用 | 正常返回 | **抛 `reactor.core.Exceptions$ReactiveException`**（F64） | 失败可判别，不静默成空 |

## 2. 恢复代价（逐档）

| 场景 | 实测 | 恢复所需动作 | 是否需重建 |
|---|---|---|---|
| 服务端重启后旧会话 | `RuntimeException` ＋ 桩侧 `404` 帧数=1（F67） | 重新 `initialize` 取新会话号 | 客户端内部可换会话，**旧 client 不自愈**（F69：stale 仍抛） |
| 服务地址变更（新桩新端口） | 旧 client 调用持续失败；新建 client `tools=1` 即恢复（F69） | **重建 client bean** | 是 |
| 仅慢应答（未断连） | 尺2 截断后连接面仍可用（F96） | 无需重建 | 否 |
| 握手前经 bundle 首用 | 自动补握手成功（F66） | 无（惰性保险丝） | 否 |

## 3. `resumableStreams` 两臂差集

| 臂 | 设定 | 构件实测值 | 说明 |
|---|---|---|---|
| 臂 A | builder 不显式设 | **true** | SDK 0.18.3 默认开流恢复（F98）——本代更正：在册「未启用」清单需把该项改判为「默认已开」 |
| 臂 B | `openConnectionOnStartup=true` | 构件内 `openConnectionOnStartup=true`＋`resumableStreams=true`（F98） | 两旋钮彼此独立，建连开关不影响流恢复位 |

## 4. 会话头观测（帧卫生口径）

`initialize` 请求**不带** `Mcp-Session-Id`，握手后 `ping` **带**（F65）⇒ 会话跨身份复用风险面在册（M48 遗留，本代 drill08 只覆盖同进程 `DELETE` 后同号 404，跨进程复用仍 NOT RUN，见 `verify\not-run.md` N-5）。
