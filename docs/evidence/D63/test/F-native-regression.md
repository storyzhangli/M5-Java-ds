# V5-F 族｜原生 Tool Calling 回归（MCP 接入后不得破坏原链路）

- 取证时间：2026-12-16 16:24–16:25（`logs/D63/mvn-23-final-boot.txt`）
- 载体：`NativeToolCallingRegressionTest`（25 例， DisplayName 前缀 S01-x／S34-x）
- 结论：**PASS**（25/25，0 失败 0 错误 0 skip）

## 1. 挂载面回归（S01 系列，19 臂）

| 臂 | 判据 | 实测要点 |
| --- | --- | --- |
| S01-a | 挂载枚数＝7（`catalog.names()` 全集，含写面） | 7 枚，序定 |
| S01-b | 原生面比 MCP 面多一枚，多的正是写面 | 7 vs 6，差集＝`{create_ticket_draft}`（两面枚数差的唯一解释） |
| S01-c | 逐枚 `ToolDefinition` 的 name／description／inputSchema 取契约 | 全等 |
| S01-c2 | 形制差登记：原生面 `inputSchema` 是**原文 String**，MCP 面是解析后的 JsonSchema 对象 | 已入架构对比表（同一契约两种载体，交接必读） |
| S01-d | `callbackOf` 命中与未命中（写面可取，野名返回空） | PASS |
| S01-e | 无身份调用 → `DENIED／TOOL_DENIED_CONTEXT`；拒绝视图恒 7 键；端口零调用 | PASS |
| S01-f | 桥接件自带身份闸（不经 service）→ 与 MCP 面同码不同产出点 | 登记为架构差异 |
| S01-g | 权限体系未装配（guard 缺席）→ 同码 `TOOL_DENIED_CONTEXT`（G3 防御分支） | PASS |
| S01-h | 管理员正向 → `OK`／端口恰调一次／入参原样到端口／OK 视图带治理键 | PASS |
| S01-i | `query_ticket` 非管理员 → `DENIED`＋权限细分码（真实 `requireAdmin` 臂） | PASS |
| S01-j | 越权设备轴 → `DENIED／TOOL_DENIED_SCOPE`（与不存在同型 KP4） | PASS |
| S01-k | 模型自证身份（注 `userId`／`role`）→ G1 `ARGS_INVALID`，端口零调用 | PASS |
| S01-l | 未注册名 → `DENIED／TOOL_UNKNOWN`（**实测非 UNSUPPORTED**，语义事实入册） | PASS |
| S01-m | 写语义名（未注册）→ `TOOL_SIDE_EFFECT_FORBIDDEN`（G0 写语义闸） | PASS |
| S01-n | 端口缺装配 → `UNSUPPORTED／TOOL_DATA_UNAVAILABLE`（码→态映射实测） | PASS |
| S01-o | guard 缺席时权限判定先于装配判定（优先级实证） | PASS |
| S01-p | 链账本代逐枚实测：一次 `call` 恰计一跳 | PASS（在册"未实测项"本轮补证） |
| S01-q | provider 幂等：两次 `getToolCallbacks` 名集与枚数全等 | PASS |
| S01-r | 非法 JSON 入参 → `ARGS_INVALID`（桥接件 `parseArgs` 臂，永不外抛） | PASS |

## 2. 同名双投与去重（S34 系列，DEC-10 乙 的行为证据）

MCP 接入后，模型出向工具集存在两个来源：原生 provider（7 枚）与 MCP client bundle
（`d63McpToolBundle`，白名单 1 枚 `get_device_status`）。二者同名 → 若不处理，Spring AI 会在
同一 `ToolCallback[]` 内出现重名回调，模型侧看到重复工具。

| 臂 | 判据 | 实测 |
| --- | --- | --- |
| S34-a | 双投（provider 7 ＋ bundle 同名 1）→ 去重后合并 **7 枚、零重名** | PASS（`DeepSeekAiChatService#dedupeByName`；该文件在 `mvn-06`／`mvn-10` 两轮 test-compile FAIL 后修正，`mvn-11` targeted 67 例首绿，终版 `mvn-23` 绿） |
| S34-a2 | 去重必须**保序且首次胜出**（provider 体存活，bundle 同名替身被丢） | PASS；日志自证 `d63_model_facing_duplicate_dropped before=… after=… names=…` |
| S34-a3 | 单源路径不进去重分支（零差异承诺） | PASS：`provider≠null ∧ bundle≠null` 才调 `dedupeByName`，单源逐字原样 `addAll` |
| S34-b | 零注入 → `options` 无工具且**逐字回落原表达式** | PASS（字节等价比较，非语义近似） |
| S34-c | 仅 provider（MCP client 关）→ 7 枚无重名，即在册基线可见集 | PASS |
| S34-d | 仅 bundle（model-facing 关）→ 模型只见白名单 1 枚 | PASS（"server 6／client 1"不对称的运行期后果实测） |

## 3. 与 D62 的关系（禁跨代推定）

- D62 终版 104 例只描述 `com.zl.d62`，**不作为 D63 结果引用**；本族 25 例是 D63 自跑的
  `com.zl.d63` 版本（测试母版按区分大小写移植后改造为 D63 行为口径）。
- D62 遗留的"装配处同名去重缺失"（Δ-D62 系列）由 DEC-10 乙 在本轮闭合；闭合证据即 S34-a／a2。

## 4. 边界与未执行

| 项 | 状态 | 说明 |
| --- | --- | --- |
| 真模型（非 mock）下的工具选择行为 | `NOT RUN` | surefire 强制注入 `app.ai.mode=mock`（模块 POM 在册系统属性），真调用需另行授权与密钥，本轮零密钥 |
| ToolCallback 与 `internalToolExecutionEnabled=false` 的手动执行回路 | `NOT RUN` | 属模型执行编排，不在 MCP 主题内 |
| 链账本的三轴阈值运行期表现 | 部分：S01-p 实测一跳计数；预算三轴不等式（`250+1×3000≤10000`）为配置静态对账 | — |
