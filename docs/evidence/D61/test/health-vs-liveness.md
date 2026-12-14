# D61 A7｜`connected()` 语义证伪（R1-b 判据核心）

- 测试件：`McpHealthThreeStatesTest`（12 例）＋ `McpReconnectAndRestartTest`（11 例）；日志 `logs\mvn-run-10-full-suite.log`／`mvn-run-12-consolidated.log`。
- 命题（死路 49／Δ-D61-7）：把 `isInitialized()`/`connected()` 当「服务端健康」必假绿。**本代证伪成立**。

## 1. 证伪实验形制

| 步骤 | 操作 | 观测 |
|---|---|---|
| ① | 起真环回桩 → 建 `McpSyncClient` → `initialize()` | `connected()==true`／`isInitialized()==true`／可见工具 1 枚 |
| ② | **关闭桩监听**（模拟服务端进程消失） | 同一 client：`connected()` **仍为 true**、`isInitialized()` **仍为 true** |
| ③ | 同刻调用 `McpClientHealthProbe.inspect(...)` | 判 `HANDED_BUT_DEAD`（`alive=0`、`lastFailure` 有值、`elapsedMillis` 有界） |
| ④ | 真发起工具调用 | 抛异常（不静默成空结果） |

**判定**：`connected()` 的 true 只代表「本端握过手」，与「对端存活」不等价 ⇒ 健康面必须另立（本代即 §3 的主动探活）。

## 2. 态间不可降级（防反向误读）

- `HANDED_BUT_DEAD` 不被洗成 `NEVER_CONNECTED`（专例断言）：否则「曾连上后掉线」与「从未连上」不可分，运维无从判断。
- `ABSENT` 与 `NEVER_CONNECTED` 分列（专例）：区分「没装配」与「装配了没连」。

## 3. 结论对交付物的作用

`McpClientHealthProbe` 因此不是 `connected()` 的包装，而是**主动 `ping()` ＋ 预算**的新华判据；
文档 2 的落地建议即以本件为唯一健康口径（`connected()` 仅保留为「本地握手位」）。
