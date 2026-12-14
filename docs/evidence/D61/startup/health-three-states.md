# D61 A6｜健康三态判定件（自研 `McpClientHealthProbe`，D-01 甲）

- 交付件：`D61/D61_MCP_FATT/src/main/java/com/zl/d61/mcp/McpClientHealthProbe.java`（**184 行／8843 B**，UTF-8 无 BOM＋LF；SHA256 `2A3B2F39…FEB84A`）。
- 零 pom／零新端点／零 actuator（D-01 甲）；测试件 `McpHealthThreeStatesTest` **12 例全绿**（`logs\mvn-run-10-full-suite.log`）。

## 1. 状态模型（三态分立，禁止互相降级）

| 状态 | 判据 | 本代实测臂 |
|---|---|---|
| `ABSENT` | 容器内无 client bean／入参列表为空 | 「态 ABSENT」例：与「从未连上」分列 |
| `NEVER_CONNECTED` | 已交 client 但未握手（`isInitialized()==false`） | 「态 NEVER_CONNECTED」例：**探针不发帧**（零副作用） |
| `ALIVE` | 已握手且 `ping()` 在预算内返回 | 「态 ALIVE」例：唯一可称健康的态 |
| `HANDED_BUT_DEAD` | 已握手但探活失败／超预算 | 「头号结论」例：服务端停后判此态 |

`Snapshot` 携带 `state／handed／probed／alive／elapsedMillis／budgetMillis／lastFailure／describe()`；
默认预算＝**3000 ms**，与在册 `spring.ai.mcp.client.request-timeout=3s` 同值（专例断言防「探测比调用更慢」）。

## 2. 关键设计判据（逐条有臂）

1. **零凭据外泄**：`describe()` 不含 token／URL／响应体（卫生例实测；I10）。
2. **入参防御**：预算非正 → `PROBE_BUDGET_INVALID`；列表含 `null` 元素不致命（主源码为此把 `List.copyOf` 改为 `ArrayList` 并留注释）。
3. **无缓存**：两次 `inspect()` 各自实时探活，桩侧帧计数增长可证（重复观测例）。
4. **聚合语义**：多枚 client 时 `anyMatch` 判 `ALIVE` 且计数分立；全死聚合判 `HANDED_BUT_DEAD`、`alive=0`。

## 3. 在册健康信号对照（F22 四处 → 本代补第五处）

| 在册读口 | 语义 | 能否当健康 |
|---|---|---|
| `McpToolBundle#connected()` | 客户端本地标志 | **不能**（见 `test\health-vs-liveness.md`） |
| `McpSyncClient#isInitialized()` | 是否握过手 | 不能 |
| `LocalStatusTool` 快照位 | 服务端自述 | 部分（服务侧视角） |
| `McpAuthContextBridge` 帧计数 | 身份轴观测 | 不能 |
| **本代 `McpClientHealthProbe#inspect()`** | 主动 `ping()` 三态 | **可以**（唯一可称健康的态为 `ALIVE`） |
