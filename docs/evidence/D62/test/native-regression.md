# D62-A7｜N 族｜原生 Tool Calling 回归（23 例，S01／S34）

测试类：`<M>\src\test\java\com\zl\d62\tool\callback\NativeToolCallingRegressionTest.java`（终扫 **424 行／22999 B**；骨架剥离后本族自建，S34 四臂与 3 个 helper 计入）
夹具：`com.zl.d62.tool.ToolSurfaceFixture`（真 catalog／真 `ToolInvokeService`／真 G1–G4／真台账，唯一受控替身＝端口桩）
命令：`mvn -o test -Dtest=NativeToolCallingRegressionTest` → `logs\D62\mvn-27-test-n-s34.txt`：**Tests run: 23, F 0, E 0, skip 0，BUILD SUCCESS**

## 1. 逐臂结果（23／23 PASS）

| 臂 | 判据（断言对象） | 实测结果 |
|---|---|---|
| S01-a | `provider.getToolCallbacks()` 枚数＝7 且名集逐枚等 `catalog.names()` | PASS（7 枚，含写面） |
| S01-b | 原生名集 − MCP 名集 ＝ `{create_ticket_draft}` | PASS（两面枚数差的唯一解释） |
| S01-c | 逐枚 `ToolDefinition` 的 name/description/inputSchema 取契约 | PASS |
| S01-c2 | 形制差登记：原生 `inputSchema` 为原文 String，MCP 面为解析后的 JsonSchema 对象 | PASS（登记为在册差异，见对比表"schema 载体"行） |
| S01-d | `callbackOf` 命中（含写面）／野名返回空 | PASS |
| S01-e | 无身份 → `DENIED`＋`TOOL_DENIED_CONTEXT`＋拒绝视图恒 7 键＋**端口调用数＝0** | PASS |
| S01-f | 桥接件自带身份闸（不经 service）→ 与 MCP 面同码不同产出点 | PASS（架构差异，进表 A"身份来源"行） |
| S01-g | guard 缺席 → 同码 `TOOL_DENIED_CONTEXT`（G3 防御分支） | PASS |
| S01-h | 管理员正向 → OK／端口恰调一次／入参原样到端口／OK 视图带治理键 | PASS |
| S01-i | `query_ticket` 非管理员 → `TOOL_DENIED_ROLE`（真 `requireAdmin` 臂） | PASS |
| S01-j | 越权设备轴 → `TOOL_DENIED_SCOPE`（与不存在同型 KP4） | PASS |
| S01-k | 模型自证身份（注 `userId`/`role`）→ G1 `ARGS_INVALID`＋端口零调用 | PASS |
| S01-l | 未注册名 → **`DENIED`／`TOOL_UNKNOWN`**（实测非 `UNSUPPORTED`） | PASS（语义事实登记，修正前代推测口径） |
| S01-m | 写语义名（未注册）→ `TOOL_SIDE_EFFECT_FORBIDDEN`（G0 闸） | PASS |
| S01-n | 端口缺装配 → `UNSUPPORTED`／`TOOL_DATA_UNAVAILABLE` | PASS（走 D55 继承的码→态映射表） |
| S01-o | guard 缺席时权限判定先于装配判定 | PASS（禁写成"装配缺失致错"） |
| S01-p | 链账本代逐枚实测：一次 `call` 恰计一跳 | PASS（补上代在册"未实测"项） |
| S01-q | provider 幂等：两次 `getToolCallbacks` 名集与枚数全等 | PASS |
| S01-r | 非法 JSON／空白入参 → `ARGS_INVALID`／`TOOL_ARGS_INVALID`，端口零调用，永不外抛 | PASS |
| S34-a | 双投（provider 7 ＋ bundle 同名单枚）→ 合并 **8 枚、唯一名 7、`get_device_status` 出现 2 次**，不抛 | PASS（R2-e／§15-9 收口） |
| S34-b | 零注入 → options 工具集空＋`model` 位不变（F08 L407-409 零差异承诺） | PASS |
| S34-c | 仅 provider（client 关）→ 7 枚无重名 | PASS |
| S34-d | 仅 bundle（model-facing 关）→ 模型只见白名单 1 枚 | PASS（server 6／client 1 不对称的运行期后果） |

## 2. R2-e（同名双投）结论（本代实测，禁推测）

装配点 `DeepSeekAiChatService#buildModelOptions` 两次 `merged.addAll(...)`（provider 在前、bundle 在后）**无去重**：
双开态下模型可见集为 **1 名 2 体**（`get_device_status` 重复入列，共 8 项），`DeepSeekChatOptions` 构造与取值**不报错**，
即框架层不收敛重名。上游（DeepSeek 请求体）是否报错属真实外呼面，本代按卫生纪律（零真实模型外呼）标 **NOT RUN**
（见 `verify/not-run.md` N-D62-03）。处置按 D-06 甲只登记不改（进 `verify/defects-registered.md` DEF-D62-06）。

取证方式说明：走反射调用私有装配点（`buildModelOptions(String)`），原因是公共 `chat(..)` 出口会连带触发凭据校验与
模型调用，污染本判据；反射只读装配产物，不改任何语义。桩位仅两处且均在允许面：`ChatModel`（模型出口）、
`McpToolBundle`（client 束替身，`callbacks()` 返回真 provider 的同名 callback，形制与生产一致）。

## 3. 夹具纪律（mvn-05 实测教训固化）

端口桩的调用计数是实例态，若 `@BeforeAll` 静态共享会跨例累计（`foreignIdentityRejectedAtG1` 首跑因此假失败）；
本族与 X／E 族一律 **每例重建夹具**，且断言端口计数用 delta 式。预算默认值（`MAX_INVOCATIONS_DEFAULT=16`）
在同实例第 17 次调用后落 `INVOCATION_WINDOW` 拒绝，静态共享必然污染结果——此为重建的第二条硬理由。
