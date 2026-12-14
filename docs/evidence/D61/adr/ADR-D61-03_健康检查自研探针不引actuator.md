# ADR-D61-03：健康检查用自研 `McpClientHealthProbe`，不引 actuator

> 决策日期：2026-12-14｜状态：已采纳｜授权依据：任务书 §8 甲案 **D-01（自研健康探针，零 pom 变更）**＋ 用户"按这 12 项甲案默认直接开工"
> 实测锚点：`startup\health-three-states.md`＋`test\health-vs-liveness.md`＋`dependency\initialized-probe.md`＋`logs\mvn-run-06b/08/10/19`

## 1. 背景与问题

任务书 §3.1 第 1 项要求"完善客户端连接配置、健康检查和安全关闭"。健康检查有两条路：**甲**——自研探针类，只读地判 MCP 连接三态；**乙**——引入 Spring Boot Actuator 的 `HealthIndicator` 体系。

约束：本代授权面内不得改 `pom.xml`／新增依赖（AGENTS §3.1 默认禁止、§6.2 不擅自增加依赖）。

## 2. 决策

1. **采甲**：新增 `com.zl.d61.mcp.McpClientHealthProbe`（184 行／8843 B，UTF-8 无 BOM＋LF），输出三态 `UP / DOWN / NOT_CONFIGURED`，附 `elapsedMillis`／`lastFailure` 诊断字段。
2. **探针只读、不自愈**：探针不触发重连、不改客户端状态；重连由业务调用路径承担。
3. **不占用 `/actuator/**` 端点面**，判据以库内单测＋E2E 真 boot 两径暴露（drill04 探针 `ALIVE/elapsedMillis=17`）。

## 3. 决策理由（实测支撑）

| # | 实测事实 | 对决策的作用 |
|---|---|---|
| F1 | 本代 `mvn dependency:tree` 复扫：构件内**无** `spring-boot-starter-actuator`（前代在册结论现扫复证） | 乙方案必须新增依赖 → 越出授权面（§3.1 零 pom），甲方案零 pom 即可交付 |
| F2 | `McpSyncClient#connected()` 实测**不可用作健康判据**：无监听场景下 `connected()` 返回 **true**，而真正的 `initialize` 失败以 `McpError[-32000] Client failed to initialize listing tools / Caused by: ConnectException` 呈现（尺1 臂，4ms） | 若直接把 SDK 状态方法当健康检查，会输出"假绿"。自研探针因此以**实际一次轻量往返**＋异常面判定，而非读状态位 |
| F3 | `McpClientProperties` 无 `enabled` 类开关可区分"未配置连接"与"配置了但连不上"（F1 的 getter 集实测见 ADR-D61-02） | 三态中 `NOT_CONFIGURED` 必须由自研逻辑从配置面推断，actuator 默认指示器给不出该区分 |
| F4 | 探针三态 12 例（`McpHealthThreeStatesTest`）全绿；含"探针不得改写客户端状态"“诊断行不得外泄盘符路径"两枚负向臂 | 自研件的语义被本代测试自证，不是"写了就算有" |
| F5 | 慢应答臂：尺2 400ms／`ReactiveException`；探针侧 `HANDED_BUT_DEAD/elapsedMillis=3/lastFailure=ReactiveException` | 探针能在**已交包但无响应**的中间态给出可解释结论，覆盖 actuator 简单 `up/down` 无法表达的场景 |

## 4. 不做的备选方案及理由

| 备选 | 不做的理由 |
|---|---|
| B1 引 `spring-boot-starter-actuator` ＋ 写 `HealthIndicator` | 新增依赖＋暴露 `/actuator/**` 新端点面（属公共接口面），双重越权；且 K8s liveness 语义下暴露新端点还需配套鉴权，本代授权面未含 |
| B2 直接用 `McpSyncClient#connected()` 当健康检查 | F2 已实测证伪（假绿），AGENTS §1.4"空结果不等于失败／建表成功不等于数据可查"同理——状态位为真不等于链路可用 |
| B3 探针内自动重连（自愈式健康检查） | 会把健康检查变成业务副作用：与"重连由调用路径承担"的既有语义冲突，且使 `NEVER_CONNECTED 零帧`（实测）这类取证不可复现。本代明确只读，自愈登记为后续可裁决项 |
| B4 只做单测、不做 boot 内实测 | 跨代在册 Δ：前代曾以 builder/单测替代 boot 内实测。本代以 drill04 在真 Tomcat boot 内跑探针，避免"装配在场但运行时不可用" |

## 5. 偏差申报

1. **形制**：§6.6 规定 ADR 五段，本件按线级 §5.9 采用六段（＋偏差申报＋缺陷登记），沿用 D57–D60 已交付形制。
2. **新增负向臂**：`McpHealthThreeStatesTest` 的"诊断行不外泄盘符路径"臂在写盘后触发**自扫命中**——断言源码自身写了 `"E:\"` 字面量（正是 §11 死路清单在册的"为断言无绝对路径而写字面量被自扫命中"）。已改分片构造（`"E:" + '\\'`，并扩至 E／D／C 三盘根）并复跑 run-19 全绿，本件如实登记该返工。
3. **口径**：`elapsedMillis` 是本机观测（F5 的 3ms／17ms），不作跨环境阈值承诺。

## 6. 遗留风险

| 风险 | 实测边界 | 处置 |
|---|---|---|
| R1 探针一次往返即一次真实调用 | 无监听时 4ms 抛错，但**每次探测都会建连**；高频探测等于持续打连接 | 文档给出建议：探测由外部编排调用，本代不提供定时调度（引调度器需新依赖，越权） |
| R2 无端点面＝无现成监控接入 | 不暴露 `/actuator/health`，运维侧需自行调用探针或经测试路径 | 已在 `verify\adjudication-pending.md` 登记为"是否提供受控内部端点"待裁决 |
| R3 `NOT_CONFIGURED` 判定依赖配置键字面 | 若后代改 `streamable-connections` 键名，三态推断会失真 | 由 `McpFaultConfigMatrixTest` 的 S18/S19 双臂锁住配置源缺失行为，改名即红 |
| R4 与业务健康语义未打通 | 探针只判 MCP 连接，不含 DB／模型侧健康 | 明确作用域声明，禁止后代把该探针当全应用健康 |
