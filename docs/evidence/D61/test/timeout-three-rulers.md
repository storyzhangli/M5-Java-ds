# D61 A8｜三把尺分立实测（R2-a／S2–S5，逐尺含毫秒与异常类型）

- 测试件：`McpTimeoutThreeRulersTest`（10 例全绿，44.1 s）；台账行 **F94–F98**（`demo\fault-drill-rows.jsonl`）；日志 `logs\mvn-run-10-full-suite.log`、`mvn-run-04-timeout-rulers.log`（首轮 3 例为形制问题，已修）。
- 注入层次：**传输层（Builder 旋钮）**＋ 结果层对照；载体为真 `McpSyncClient` × 真环回桩（随机端口）。

## 1. 三把尺分立表（§6.1 唯一合法表达）

| 尺 | 键/构造位 | 在册默认 | 本代设定 | 注入形态 | 实测异常类型 | **实测毫秒** | 恢复代价 |
|---|---|---|---|---|---|---|---|
| 尺1 建连 | `HttpClientStreamableHttpTransport.Builder.connectTimeout` | 未设（F28 在册未用） | `1s`／boot 上下文 `2s` | 桩端口先起后关（无监听） | `java.lang.RuntimeException` | **4 ms**（F95） | 重建 client |
| 尺2 请求 | `spring.ai.mcp.client.request-timeout` | 3 s | 故障臂 `400ms`（主 yml 不改） | 桩 `SLOW_RESPONSE` 模式（收帧但不回包） | `reactor.core.Exceptions$ReactiveException` | **400 ms**（F96） | **无需重建**（连接面仍可用） |
| 尺3 握手 | `McpClient.SyncSpec.initializationTimeout` | SDK 默认 **8000 ms**（F34 的 8 s 阻塞根因） | `600ms` | 桩 `HANG_FOREVER`（永不回帧） | `java.lang.RuntimeException` | **608 ms**（F94） | 重建 client |
| 尺3 反证 | 同上 | 同上 | `600ms` | 桩回 **4001 业务信封**（非 MCP 帧） | `java.lang.RuntimeException` | **910 ms**（F97） | 重建 client |
| 尺2×层2 交叉 | request/initialization 同臂 | — | 短超时 | 桩回 **id 类型错配** | `RuntimeException` | **1506 ms**（F54，有界，**未演化成 8 s**） | 重建 client |

> **R2-a 判据达成**：三把尺异常类型互不相同、毫秒量级互不相同；F34 的 8000 ms 现象被尺3 显式化**消除**（前值 8000 ms 在册 → 后值 608 ms 实测，前后差集成文）。

## 2. boot 上下文贯通证据（真 Tomcat 内，非组件级模拟）

| 观测 | 实测 | 取法 |
|---|---|---|
| transport 内 `connectTimeout` | `Optional[PT2S]`（F15／drill05） | 反射链 `McpSyncClient.delegate → McpAsyncClient.transport → HttpClientStreamableHttpTransport.httpClient` |
| `openConnectionOnStartup` | `false`（在册默认） | 同上 |
| 健康探针（boot 内） | `ALIVE／alive=1／elapsedMillis=17`（F14／drill04） | `McpClientHealthProbe#inspect` |

> 反射链必须两级：单层取 `McpSyncClient.transport` 抛 `NoSuchFieldException`（已写入测试注释防复踩）。

## 3. 装配面结论（供 ADR 引用）

- `openConnectionOnStartup=true` 确落构件；`resumableStreams` 构件内实测 **true**＝SDK 默认开流恢复（F98，非本代设定值）。
- `McpClientCommonProperties` getter 面实测＝`[getName, getRequestTimeout, getToolcallback, getType, getVersion, isEnabled, isInitialized, isRootChangeNotification]`——**无 `connectTimeout`/`initializationTimeout` 键**（F107）；
  `ConnectionParameters` record 组件实测＝`[url, endpoint]`（F108）⇒ 三把尺经 yml 注入不可行，必须走 builder／手搓 bean。
