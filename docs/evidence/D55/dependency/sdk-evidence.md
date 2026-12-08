# D55 R1-b 证据件②　SDK 侧核验

迭代号：D55　日期：2026-12-08　对应任务书 §15 第 3 条

## 核验命题

「1.1.8 配套的 MCP Java SDK 是哪个版本？它以什么 scope 在本仓？它的类是否已在路？」

## 结论

| # | 命题 | 结论 | 等级 | 出处 |
|---|---|---|---|---|
| 1 | 配套 SDK 版本 | **0.18.3** | **B（本地构件逐字，不需联网）** | 本地 `spring-ai-client-chat-1.1.8.pom`（4585 B，无 `<parent>`）L72-76：`io.modelcontextprotocol.sdk` / `mcp-json-jackson2` / `<version>0.18.3</version>` / `<scope>compile</scope>` |
| 2 | SDK 是否在本仓 classpath | **是，且是 compile** | A | `dep-tree-before.log` L218-224；父链 `spring-ai-starter-model-deepseek → autoconfigure-model-chat-client → spring-ai-client-chat:1.1.8` |
| 3 | SDK 构件数 | **2 枚**：`mcp-core`、`mcp-json-jackson2` | A＋B | `dependency/repo-inventory.txt` §2（各 5 件：jar＋pom＋2×sha1＋`_remote.repositories`） |
| 4 | `spring-ai-bom` 是否管理 SDK 版本 | **否** | B | `spring-ai-bom-1.1.8.pom` 内 `modelcontextprotocol` **0 命中**（`mcp` 14 命中全为 spring-ai 自身构件名）→ SDK 版本由 `spring-ai-client-chat` 的 pom 单点决定，不受 BOM 管辖 |
| 5 | `McpSchema` 是否在路（决定自动装配类条件） | **在路** | A | `McpBoundaryGuardTest#tM3_sdkSchemaClassIsAlreadyPresent`；`mcp-core-0.18.3.jar` 内 `io/modelcontextprotocol/spec/McpSchema*` 条目 **102**，jar 总条目 322，`io/modelcontextprotocol/` 前缀 312 |
| 6 | `ProtocolVersions` 归属构件 | **只在 `mcp-core`** | A | `mcp-core-0.18.3.jar` 内该类 1 条；`mcp-json-jackson2-0.18.3.jar` 内 0 条（取错件会得到「类不存在」的假结论，故本轮显式留此对照） |
| 7 | SDK 声明的四枚依赖锚 | slf4j-api 2.0.16 / jackson-annotations 2.20 / reactor-core 3.7.0 / **jakarta.servlet-api 6.1.0（provided）** | B | 本地 `mcp-core-0.18.3.pom`（2135 B）L38/L44/L50/L54-57 逐行 |
| 8 | `mcp-json-jackson2` 的额外锚 | jackson-databind 2.20.1、mcp-core 0.18.3、**`com.networknt:json-schema-validator 2.0.0`** | B | 本地 `mcp-json-jackson2-0.18.3.pom`（1900 B）—— 任务书 F08 只列 4 锚，实测多出 2 枚（validator 及其传递 `com.ethlo.time:itu:1.14.0`、`jackson-dataformat-yaml`） |
| 9 | 落仓时间 | 2026-10-25 18:54:57（与 `spring-ai-client-chat-1.1.8.pom` 的 18:54:56 差 1 秒） | A | `dependency/repo-inventory.txt` §3 |

## 由 #9 直接推翻的任务书 F07

F07 定性「SDK 系历史拉取件、与 D55 骨架无关」。时间戳差 1 秒说明两者出自**同一次依赖解析**，
而 #2 的父链又说明它挂在骨架的直接依赖之下——因此它是**骨架的传递依赖**，不是历史残留。
时间戳只能证明「首次入仓时间」，不能证明「与骨架无关」，这是本轮把 F07 判为失实的关键推理。

## 由 #4 得出的版本管辖结论

`spring-ai-bom` 不管理 SDK → 一旦本仓需要 SDK 的其它版本，只有两条路：
(1) 升 spring-ai（受 D55 版本冻结约束，禁）；(2) 本仓显式声明 SDK 坐标
（被 T-M1④ 禁止，因为那会把 SDK 从 spring-ai 的编译期配套关系中解绑）。
两条都封死后，**本仓可使用的 MCP SDK 版本只有 0.18.3 这一个事实**，
文档中所有 MCP 能力描述都必须以 0.18.3 的实测集合为上限（见 §15 第 4 条的 I6 约束）。

## 与不变量的关系

#2 与 #5 是「与不变量①②③方向相反的事实」，必须写进文档而非藏起来：

- 不变量①（零 spring-ai MCP 构件）成立；
- 不变量②（零装配在路）成立——成立的原因是**装配件不在路**，不是因为 SDK 不在路；
- 不变量③（零代码引用）成立；
- 而 #2/#5 说明：**这三条离失效只差一个 starter 坐标**。
