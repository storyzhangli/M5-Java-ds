# D61 A3｜E-D61 结案：桥接件启动期熔断命题的本代复测（含改判）

- 前代在册命题（Δ-D61-6 转述，D59/D60）：「`McpClientBridgeConfiguration` 的 bean 创建即 `initialize()`，
  故服务端不可用时**容器启动被结构性拒起**；该结论可能只在 `initialized=true` 语义下成立，待复核」。
- 本代手段：微型上下文（只装桥接件，属性注入）＋ 真环回桩端口先起后关（模拟「无监听」）＋ 显式计时。
- 测试件：`McpFaultConfigMatrixTest`（11 例全绿，日志 `logs\mvn-run-10-full-suite.log`／`mvn-run-12-consolidated.log`）。

## 1. 实测四问四答

| # | 问题 | 实测 | 判词 |
|---|---|---|---|
| 1 | enabled=true 时容器内 `McpSyncClient` 枚数 | **恰好 1 枚**（无第二源） | 桥接件单源成立 |
| 2 | 该 bean 创建后是否已握手（`isInitialized()`） | **false**（`openConnectionOnStartup` 在册默认 false） | 「bean 创建即 initialize」**不成立** |
| 3 | 服务端无监听时 `context.refresh()` 是否被卡／炸 | **有界返回**（实测 elapsed < 15000 ms 断言，实际数十 ms；无 failure） | 「启动期结构性拒起」**不成立** |
| 4 | 服务端无监听时首用（`bundle.callbacks()`）会怎样 | **抛 `RuntimeException: Client failed to initialize listing tools`** | 熔断发生在**首用期**，非启动期 |

## 2. 改判（E-D61 结案）

> 前代口径「bean 创建即 initialize ⇒ 启动即拒起」**在本代实测下不成立**；正确表述是：
> **桥接件把握手推迟到首次使用，启动期安全；首用期若服务端不可达，`McpToolBundle#callbacks()` 抛未捕获 RuntimeException，
> 影响面为主链 `DeepSeekAiChatService` 调用点（L116／L434 无 try/catch）**。

该改判即本代 **DEF-D61-01** 的实质内容（详见 `verify\defects-registered.md`）。

## 3. 与线级规范的关系（D-11 甲：只提请，不擅改）

- 线级 `AGENTS.md` §5.9 记载的是「`toolcallback.enabled` 在排除 autoconfig 后不再生效」——本代实测**复证该结论仍成立**，无需改动。
- Δ-D61-6 所指的「E-D61 长期结论」若在册文档含「启动即拒起」表述，**本代按甲案只提请修订**，
  提请文本已写入 `verify\adjudication-pending.md` 第 1 项；线级件零改动（`git diff --name-only` 见 `git\predecessor-diff.md`，无 AGENTS.md）。

## 4. 残余（不得当作已结案的部分）

| 项 | 状态 | 缺项 |
|---|---|---|
| autoconfig 路线在 `initialized=false` 下的启动面 | **NOT RUN** | 需在同一上下文启用 `McpClientAutoConfiguration` 并处置与桥接件双源并存（授权外） |
| `openConnectionOnStartup=true` 臂 | 已测（装配位可读，构造期即建连的失败形态） | 见 `test\reconnect-matrix.md` §3 |
| 真 boot 内首用抛异常对主链的影响 | **NOT RUN**（真实模型外呼属授权外） | 见 `verify\not-run.md` N-4 |
