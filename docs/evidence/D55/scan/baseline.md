# D55 基线复扫与 F 表对账（A1/A2 留痕）

迭代号：D55　仓线：`M5-Java-ds`　模块：`D55/D55_MCP_PAVB`　日期：2026-12-08
口径声明：本件所有数字均为本轮现算，未沿用任务书 F 表或任何前代数值。
零命中项同样如实记录。工具：PowerShell（`Bash` 在本环境不可用）。

## 1. Git 与工作区基线

| 项 | 实测值 | 采集方式 |
|---|---|---|
| HEAD | `002d0e1` | `git -C <仓根> rev-parse --short HEAD` |
| 提交数 | 2 | `git rev-list --count HEAD` |
| 分支 | master（唯一） | `git branch --list` |
| 起始 porcelain | 0 行（干净） | `git status --porcelain` |
| 跟踪文件数 | 495 | `git ls-files \| Measure-Object` |
| 根 `docs/` 跟踪数 | **0（全未跟踪）** | `git ls-files -- docs` → 空；`ls-tree -r HEAD -- docs` → 空 |
| 唯一被跟踪的 docs 件 | `D55/D55_MCP_PAVB/docs/temp_docs/D55/tool-ledger.jsonl` | `git ls-files \| Select-String '(^|/)docs/'` → 1 条 |
| git 不在 PATH | 是，须用 `D:\SoftwareInstall\Git\cmd\git.exe` | `Get-Command git` 失败 |

## 2. 规模与结构（对照任务书 F01/F02）

| 项 | 任务书 | 实测 | 判定 |
|---|---|---|---|
| main java 文件 | 440 | 440 | 一致 |
| test java 文件 | 16 | 16 | 一致 |
| test resources | 5 | 5 | 一致 |
| 父 pom | `D55/pom.xml` | 6153 B / 130 行 / LF | 一致 |
| 子 pom | `D55/D55_MCP_PAVB/pom.xml` | 11348 B / 250 行 / CRLF 0 | 一致 |
| `@Test` 词面 | 226 | 226 | 一致 |
| 真实 `@Test` 方法 | — | **223** | 词面含 3 处非方法（`@TestPropertySource`、2 处 `@TestConfiguration`，其 1 处在 javadoc） |
| `@ParameterizedTest` | — | **16** | 任务书未记 |
| `@Nested` | — | 1 | 任务书未记 |
| surefire 执行数 | — | **320**（0F/0E/0S） | 三个口径不可互洗 |

真实 `@Test` 方法按文件分布（合计 223）：
`MountSetGuardTest` 42、`CatalogCallbackInvokeTest` 33、`ToolRetryPolicyTest` 30、
`CatalogCallbackInvokeTest` 之外的 `ToolFailureClassifierTest` 18（另有 9 枚参数化）、
`ToolRetryLoopServiceTest` 20（另有 3 枚参数化）、`StubModelToolLoopTest` 17、
`ToolExecRecordLedgerTest` 14、`ToolContractConsistencyTest` 13、
`ToolConfigValidationTest` 8（另有 4 枚参数化）、`D55DbTimeoutSideEffectTest` 8、
`D55StartupWiringTest` 7 + 1 枚 `@Nested`、`ModelFacingSmokeTest` 7、
`ModelFaceDbAcceptanceTest` 6、`D55FaultInjectionTestConfiguration` 2（`@TestConfiguration`，非方法）、
`D55TestKit` 0、`FaultInjectingToolPortExecutor` 0。

## 3. 冻结件与契约实位（Δ9 路径翻案）

任务书与本轮早期记录把契约写作 `docs/frozen/contract/d55-tool-contract-matrix.json`，
**实测该路径不存在**。真实落位是 `src/main/resources/tool-catalog/`：

| 件 | 实测路径 | 字节 | SHA256（前 16 / 全量） |
|---|---|---|---|
| catalog | `…/tool-catalog/tool-catalog.json` | 19965 | `018124a5d3481ee3…` 全量 `018124a5d3481ee3b9644298029341f00e654566e7c56f27b7ac4f37802b498a` |
| matrix | `…/tool-catalog/permission-side-effect-matrix.json` | 32036 | `9b796878067a8fb1…` 全量 `9b796878067a8fb14aaac5c94a13c062d6e4aa4e8b0c6272aab1f9a7886c7b8b` |
| schema×7 | `…/tool-catalog/schema/<tool>.schema.json` | 见下 | 见下 |

schema 实名带 `.schema` 中缀（任务书写成 `<tool>.json`）。逐件字节与 SHA 前 16：

| 文件 | 字节 | SHA256 前 16 |
|---|---|---|
| `create_ticket_draft.schema.json` | 3211 | `F7E5DAF0685A3BA8` |
| `get_device_status.schema.json` | 1764 | `D3F8A67B28DA9C1A` |
| `get_spare_part_stock.schema.json` | 1426 | `5BF1B8ADC789B71C` |
| `get_ticket_detail.schema.json` | 1767 | `A02F8D8DFEE5EF11` |
| `query_spare_part.schema.json` | 1817 | `81E80C7F1F6208C1` |
| `query_ticket.schema.json` | 2070 | `15AF176F41879DF5` |
| `search_fault_manual.schema.json` | 2418 | `1C5B0E47AD646F5F` |

catalog 顶层键实测：`catalogVersion, catalogId, module, updatedAt, policy, tools, reasonCodes`；
`catalogVersion=v7`、`catalogId=d55-tool-catalog`、`updatedAt=2026-12-04`、tools=7、
`reasonCodes` 为对象含 12 个属性名。

matrix 顶层键实测：`matrixVersion, catalogVersion, updatedAt, columnOrder, rows, testCases, notImplemented`。
`matrixVersion=v7`、`catalogVersion=v7`、rows=7、`columnOrder` 20 键。

**Δ8 翻案**：matrix 内**不存在** `ledgerColumns` 字段，也**不存在**逐工具 `schema_sha256` 字段
（全文 `sha256` 命中 5 处，逐处回读确认全部位于 `auditFields`／`scopeAxes` 的文本值内，
例如「targetRef=deviceId 的 sha256 摘要」）。
故原计划的两条断言（对 `matrix.ledgerColumns`、对 `matrix.schema_sha256`）不可执行，
已改为：T-M6⑤ 走 `catalog.tools[].schemaRef` ↔ 实际件一一对应且无孤儿；
T-M6⑥ 走台账 21 键自洽 + 键序逐行一致。

台账 `D55/D55_MCP_PAVB/docs/temp_docs/D55/tool-ledger.jsonl`：11 行 × 21 键（`ConvertFrom-Json` 实测），
键序 `ts|toolName|catalogVersion|riskLevel|sideEffect|actorUserId|tenantId|role|action|targetRef|
requestId|traceId|argsSha256|paramCount|permissionDecision|status|reasonCode|resultCount|
elapsedMillis|timeoutMillis|remoteCalled`。
磁盘 6616 B / HEAD 6605 B，差 11 B = 行数（`core.autocrlf=true` 归一化量，非内容变更）。

## 4. MCP 词面扫描（对照 F05/F16/F17）

| 范围 | 词 | 实测命中 | 说明 |
|---|---|---|---|
| `src/main/**`（java+xml+yml） | `mcp` / `Mcp` / `MCP` / `modelcontextprotocol` | **0 / 0 / 0 / 0** | F05 成立（代码面） |
| `src/test/java` | 同上 | 0（守卫件除外） | F05 成立（代码面） |
| `application.yml` | `mcp`（任意大小写） | **0** | F17 成立 |
| 父 pom | `mcp` 小写 | 0 | 成立 |
| 子 pom | `mcp` 小写 | 0 | 成立 |
| 父/子 pom | `MCP` 大写 | 2 + 1 | 均为模块名 `D55_MCP_PAVB` 与 `<artifactId>D55</artifactId>` 语境，属合法标识 |
| 依赖树 | `io.modelcontextprotocol` | **2 构件（compile）** | **F05/I1 在依赖层面不成立**（见 §5） |
| 依赖树 | `org.springframework.ai:` 行内含 mcp | **0** | 改述后的不变量①成立 |
| 本地仓 | `org/springframework/ai` 目录名含 mcp | **0**（共 23 目录） | 成立 |

`ToolCallback` 词面 60 命中集中在 5 个文件，与 F16 一致。

## 5. 三条基线断言被实测推翻（FALSIFIED）

1. **F05/I1「本仓零 MCP 依赖」不成立（依赖层面）**：
   `dep-tree-before.log` L218-224 出现
   `io.modelcontextprotocol.sdk:mcp-json-jackson2:jar:0.18.3:compile` →
   `io.modelcontextprotocol.sdk:mcp-core:jar:0.18.3:compile`，
   并带 `com.networknt:json-schema-validator:2.0.0` → `com.ethlo.time:itu:1.14.0`、
   `jackson-dataformat-yaml:2.21.4`。父链逐字回溯：
   `spring-ai-starter-model-deepseek → spring-ai-autoconfigure-model-chat-client → spring-ai-client-chat:1.1.8`。
   → 已改述为四条不变量，全部落成断言（见 D55-01 §3）。
2. **F07「SDK 系历史拉取件、与 D55 骨架无关」定性错误**：它是骨架的传递依赖。
   落仓时间戳 2026-10-25 18:54:57 与 `spring-ai-client-chat-1.1.8.pom` 的 18:54:56 仅差 1 秒，
   正是同一次解析拉取（时间戳只证明首次入仓，不证明与骨架无关）。
3. **F06「jar 共 22 个」口径需补**：实测 24 个 jar 文件 = 22 主 jar + 2 `-sources.jar`。

另外 `U1`（1.1.8 配套 SDK 版本离线不可证）由 B 级证据结案：
本地 `spring-ai-client-chat-1.1.8.pom`（4585 B，无 `<parent>`）L72-76 逐字声明
`io.modelcontextprotocol.sdk` / `mcp-json-jackson2` / `0.18.3` / `compile` → **0.18.3**。
D-03 联网授权因此不再需要。

## 6. 本轮新发现（任务书未记）

| 编号 | 内容 | 证据 | 定级 |
|---|---|---|---|
| **G-05** | 守卫 provider 判定只区分空/非空，未实现 javadoc L223 声称的「恰有一枚」；两枚同类桥接 provider 可通过 | `ToolRegistrationGuard#verifyMount:258-266` + `McpBoundaryGuardTest#tM4_gapG05_duplicateBridgeProvidersStillPass` | 中（缺口，非缺陷） |
| **DEF-01** | 本仓测试件 `ModelFacingSmokeTest.java` L72/L150 把日志落点硬编码到 `M4-Java-ds`（仓线外），基线全量跑实测在 `M4-Java-ds\logs\D55\` 生成 172390 B 日志，而本仓 `logs` 递归 0 文件 | 跑前后目录对照 | **高（跨仓写入 + 断言读他仓）** |
| **DEF-02** | `logback-spring.xml` L11 默认 `LOG_HOME` 指 `M3-Java-ds/logs`，L5 注释自述同一事实；与本仓交付目录约定不一致 | 文件原文 + `M3-Java-ds\logs\D55\D55-access.log` 87100 B 既存件 | **高（默认落点越仓）** |
| **DEF-03** | 父 pom 无 `maven-enforcer-plugin`（`enforcer` 命中 0），版本闸门仅靠 L25-28 properties 与 compiler 段声明，不阻断 JDK/Maven 漂移 | `Select-String D55\pom.xml -Pattern enforcer` → 0 | 中 |
| **DEF-04** | 子 pom L80-82 硬编码 `mysql:mysql-connector-java:8.0.33`，relocation 到 `com.mysql:mysql-connector-j:8.0.33` 并打 2 条 WARNING；父 pom L40 自述「禁散落硬编码版本」，Boot BOM L150 管理 `mysql.version=9.7.0` | `dep-tree-before.log` WARNING 原文；父 pom 行号 | 中（与本轮需求②相关，按相关性闸门只登记不修） |
| **G-07** | `tool-catalog.json` 的 `policy.notes` 尾部自称已完成 module 事实性更正，实测 `module="D55/D55_WODAIK"` 未改 | 文件原文 | 低（声明与实测冲突，以实测为准） |
| **Δ10** | F24/U8 无需自跑：`M3-Java-ds\logs\D55\D55-access.log`（87100 B，16:44→17:28）内含 `Starting … using Java 21.0.7` 与两行 `tool_model_facing_mount modelFacing=false providerCount=0 mounted=[] callbackBeans=0 disabledAdapterBeans=[]` | 既存件（读须 `-Encoding UTF8`） | 取证捷径 |

## 7. 取证过程中踩到的方法坑（留痕，防复发）

1. `Select-String` 不加 `-Encoding UTF8` 读日志 → `com\.zl\.d55` 命中从 31 变 0（假阴）。
2. 在 `[regex]::Matches()` 实参位置写管道 → PowerShell 解析失败（本代第 2 次踩）。
3. `for-each` 遍历 `java.util.regex.Matcher` → 编译错（Matcher 非 Iterable），须 `while(find())`。
4. `Files.readAllBytes` 在只 catch `NoSuchAlgorithmException` 的方法内 → 编译错。
5. javap 的 stderr 是 GBK 原生编码，直接落 UTF-8 文件必成乱码；
   证据件只转录 stdout 原文，stderr 结论改由 jar 条目计数佐证。
6. 未实测就写断言（本代两次）：`maven-enforcer-plugin 存在`、`SDK pom 用 <jakarta.servlet-api.version>` 属性形态——
   均被守卫首跑判红，已按实测更正。**这正是守卫的价值**：它同样会拦住下一代的想当然。

## 8. 内环件实测尺寸（供后续定位）

| 文件 | 字节 | 行数 |
|---|---|---|
| `tool/callback/CatalogBackedToolCallback.java` | 17188 | 331 |
| `tool/callback/CatalogToolCallbackProvider.java` | 9779 | 232 |
| `tool/config/ToolCallbackConfiguration.java` | 3298 | 58 |
| `tool/config/ToolRegistrationGuard.java` | 21572 | 389 |
| `tool/ToolInvokeService.java` | 52428 | 930 |
| `service/DeepSeekAiChatService.java` | — | 449（8 个模型出口，4 带 options 4 不带） |
| `src/test/java/com/zl/d55/mcp/McpBoundaryGuardTest.java`（本代新增） | 36760+ | 753 |
---

## 追加段：R02 收口留痕（2026-12-08，只追加不涂改）

上文 §52-53 的契约指纹登记保持原样，以下为 R02 新增事实。

### R-A 契约件指纹变更（P6）

| 件 | R01 登记 | R02 实测 | 差异原因 |
|---|---|---|---|
| `tool-catalog.json` | 19965 B / SHA `018124a5d3481ee3b9644298029341f00e654566e7c56f27b7ac4f37802b498a` | **19967 B** / SHA **`274e51e2debc895cd29e74993fab2f7d18fa1c139afdd0ca13b447010ef3081d`** | 顶层 `module` 由骨架残留 `D55/D55_WODAIK` 更正为 `D55/D55_MCP_PAVB`（+2 B） |
| `permission-side-effect-matrix.json` | 32036 B / `9b796878…7886c7b8b` | 同 | 未动 |
| schema 七件 | 见上文 | 字节与 SHA 前 16 位逐件一致 | 未动，故 `MountSetGuardTest` T-D-3 不受影响（R02 该类 42 例全绿交叉印证） |

影响面取证：主源码读取 `catalog.module` 的代码 **0 处**，全仓唯一读取者是前代
`ToolContractConsistencyTest#catalogModuleMismatchIsPinnedNotSilentlyFixed`（C-8，现名
`catalogModuleFieldMatchesRealModule`），其原消息即写明「待用户拍板是否授权修」，R02 据裁决同步。

### R-B DEF 状态更新

| 编号 | R01 状态 | R02 状态 | 依据 |
|---|---|---|---|
| DEF-01 跨仓日志路径 | 本代即修 | **CLOSED（持续性复验通过）**：末次跑后 `M5-Java-ds\logs` 有件、`M4-Java-ds` 侧冻结于 18:13 不再增长 | `git/before-after-log-home.txt` |
| DEF-02 `logback` 默认 LOG_HOME 指 M3 | 本代即修 | **CLOSED**：`M3-Java-ds` 侧冻结于 17:28 未动 | 同上 |
| DEF-03 父 pom 无 enforcer | 仅登记 | **CLOSED**：补 `maven-enforcer-plugin:3.3.0`，绑 `validate`，负向臂实测 `BUILD FAILURE` | `adr/ADR-D55-02` §4/§6、`scan/r02-localrepo-evidence.md` §4 |
| DEF-04 子 pom 连接器旧坐标＋显式版本 | 仅登记 | **CLOSED**：改 `com.mysql:mysql-connector-j` 无版本，树内 9.7.0，relocation WARNING 2→0 | `scan/r02-localrepo-evidence.md` §3 |
| F21 台账卫生债 | 逐代补 gitignore 第 7 次 | **CLOSED**：`git rm --cached` 出库，`tracked 495→494`，磁盘字节与 SHA 未变 | 同上 §5 |
| **DEF-05（新）** | — | `ModelFaceDbAcceptanceTest.java:625` 往运行报告写 `"module": "D55_ToolCalling_SA"`（上一代模块名）。仅登记未修：无断言消费该值，改动牵连前代件且与本轮需求无关 | 同上 §7 |
| **DEF-06（新）** | — | 父 pom properties L24 属性名拼写 `<opanai.java.verison>`（应为 `openai.java.version`）。仅登记未修：全仓无引用，重命名属 L1 | 同上 §7 |

### R-C 依赖面变更（本轮唯一 classpath 改动）

`dependency:tree`（`docs/temp_docs/D55/dep-tree-r02.log`，267 行，exit=0）与 R01 前树对比，
差异**仅一处**：连接器由 `8.0.33`（经 relocation）变为 `com.mysql:mysql-connector-j:jar:9.7.0:compile`。
MCP 相关两枚（`mcp-core:0.18.3`／`mcp-json-jackson2:0.18.3`）位置与版本**未变**，
`jakarta.servlet-api` 树内命中仍为 **0**，一级依赖 23 个未变。