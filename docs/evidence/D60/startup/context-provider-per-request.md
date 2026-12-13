# D60 A7｜per-request 身份注入 结案（§4 裁决七冲突点唯一结案位）

口径：`K2-loopback`（真 HTTP 环回，JDK `HttpServer` 真监听口回读服务端**实际收到**的头）＋ `K1-stub` 辅助。
执行件：`McpClientIdentityFrameTest`（10 例全 PASS）｜日期 2026-12-13。

## 结论（先给判定）

**R1-a 成立**：`McpSyncClient` 的 `transportContextProvider` 在**每次调用**求值，customizer 第 5 参读到的即当前请求线程载体值；**同一 `McpSyncClient` 实例可服务两个不同用户而不串身份**。

## 为什么"provider 每调用求值"这条以前只是推测

D59 及之前的证据强度止步于"我在 ThreadLocal 里设了值"。本代把它提到生产链路级：

1. 请求态**不是手工写入**的。`McpBearerContext.set/restore` 实测为**包私有**，从 `com.zl.d60.mcp` 包直接调用不可达——这不是缺陷，正是本代对写入面的收口。因此测试只能通过真实 `AuthContextFilter` 的成功分支建立请求态（`insideAuthenticatedRequest` 走 `restore` 公开口构造 `AuthPrincipal`）。
2. 服务端回读的是**协议栈真正发出的头**，不是我对变量的断言。桩服务在 `handle()` 里读 `exchange.getRequestHeaders().getFirst("Authorization")`，把每条入站帧记进 `ALL_FRAMES`。
3. 因此链路 `认证头 → 校验 → 载体 → provider → customizer → 出帧头` 的每一环都被同一次执行覆盖。

## SDK 侧实物依据（javap 实测，`mcp-core-0.18.3.jar`）

| 项 | 实测结论 |
|---|---|
| `McpSyncClient` 字段 | `private final Supplier<McpTransportContext> contextProvider` —— 是 **Supplier**，故天然是"每次调用取值"而非构造期快照 |
| 构造器 | `McpSyncClient(McpAsyncClient, Supplier<McpTransportContext>)` |
| 内部调用 | `private <T> Mono<T> withProvidedContext(Mono<T>)`＋`lambda$withProvidedContext$0(Context)`，全类约 **10 处**调用点 → 各类请求（含隐式握手）统一过 provider |
| `McpClient$SyncSpec` | 在册方法 `transportContextProvider(Supplier<McpTransportContext>)` 存在，本代据此接线 |
| `McpSyncHttpClientRequestCustomizer` | `customize(HttpRequest$Builder, String, URI, String, McpTransportContext)` —— **第 5 参确为 `McpTransportContext`**（真身包名含 `.customizer.` 子包） |
| `McpTransportContext` | 接口；`KEY`／`EMPTY`／`create(Map)`／`get(String)` 四个在册位齐全 |

> 探针教训（登记）：首次 javap 少写 `.customizer.` 子包，得到"类不存在"。**这不是 SDK 缺该能力**，是我探针用错包名；按 jar 条目枚举纠正后成立。禁把探针缺陷当证据。

## 三态诊断（本代新增的可观测面）

`McpClientBridgeConfiguration` 内置三枚 `AtomicLong` ＋ volatile `lastSource`，把"这一帧到底带的是谁的身份"变成可直接读的计数：

| 计数 | 含义 | 全量累计值（11 帧） |
|---|---|---|
| `userAssertedFrames` | 用户断言身份（来自请求态） | 3 |
| `serviceAccountFrames` | 回落静态服务账号 token | 2 |
| `noHeaderFrames` | 完全不出认证头 | 4 |

`lastSource` 逐臂值（`perArmLastSource`，按用例顺序）：
`none, user, no-header, no-header, user, none, none, none, none, service-account`

**计数与帧数的差额必须解释，不能并排放**：`userAssertedFrames` 等三枚在 `@AfterEach` 被 `resetFrameCounters()` 清零，而臂②为对照目的在**循环内部**额外调了一次 reset，因此 bob 那一轮的 2 帧计入 `ALL_FRAMES`（服务端捕获）但不计入累计。**首跑时我直读的是重置后的 per-arm 值，得到全 0 的假象**；已改为 `CUM_*` 累计口径并加 `note` 字段说明。差额 2 帧即 bob 轮，非丢帧。

## 帧数形态的本代实测修正

单动作出帧数 **≥ 2**（隐式 `initialize` ＋ `ping`），不是任务书预期的 1 帧。首跑 4 条失败**全部是我对帧数的预估错**，认证头断言当时即全部通过——换言之 A7 命题首跑就已成立，失败信息没有指向它，是我先怀疑自己数错了才没误判为功能缺陷。

## 跨身份会话/缓存复用（§4 裁决七冲突点）

- 11 帧 `sessionHeaderState` **恒为 `absent`**：桩服务不回 `Mcp-Session-Id`，故**未产生可判定的跨身份会话复用证据**。
- 客户端工具缓存方面，本代用 `refresh()`／`generation()` 的在册语义做了间接观察，但**不足以定论**。
- 按任务书 §15-13「二者任一未闭即不得宣称多用户就绪」的严格读法：**per-request 注头已闭（可宣称）**；**跨身份会话复用未闭（M48 记 NOT RUN）**。本代因此不写"多用户就绪"结论，只写"身份注入链成立、会话面未验"。

## 本件不证明

不证明服务端业务判定正确（那是 `McpModelIdentityInjectionTest` 的职责）；不证明容器启动后行为一致（M54 NOT RUN）；不证明 `Mcp-Session-Id` 不跨身份复用（证据不足）。
