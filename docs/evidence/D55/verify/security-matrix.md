# D55 安全边界矩阵（A15 留痕，三态判定）

迭代号：D55　日期：2026-12-08
判定口径：**PASS**=已执行并通过；**FAIL**=已执行但失败；**NOT RUN**=未执行（不得写成通过）。
每条给「本仓落点」与「守卫断言编号」，无落点处显式写「本仓无此物」。

| # | 安全命题 | 本仓落点 | 判定 | 依据 |
|---|---|---|---|---|
| S1 | 默认零工具面对模型 | `application.yml:476` `model-facing: ${APP_TOOL_MODEL_FACING:false}`；`ToolCallbackConfiguration#catalogToolCallbackProvider:46` 双 `@ConditionalOnProperty` | **PASS** | T-M1⑤；基线容器日志两行 `providerCount=0 mounted=[] callbackBeans=0`（既存件 87100 B）＋本代 `docs/evidence/D55/startup/mount-log-line.txt` |
| S2 | 直挂 `ToolCallback` Bean 即否决 | `ToolRegistrationGuard#verifyMount:237-241`（第一道，先于 provider 判定） | **PASS** | T-M4④ 构造 `callbackBeanCount=1` 必抛，消息含「直挂」 |
| S3 | 降级保留件（`Disabled*`）抢注即否决 | `:242-246` | **PASS** | T-M4⑤ 构造非空 `disabledBeans` 必抛，消息含「已装配 bean 中出现降级保留件」；`:371-372` 为采集侧 |
| S4 | 非桥接 provider 即否决（**MCP 版 provider 落点**） | `:247-257`，按 `ClassUtils.getUserClass(...).getSimpleName()` 与 `CatalogToolCallbackProvider` 简名相等判定 | **PASS** | T-M4② 以 `SyncMcpToolCallbackProvider` 简名入参必抛「非桥接」 |
| S5 | 开关与装配脱钩即否决（双向） | `:258-261`（开模型面却无 provider）与 `:262-266`（关模型面却有 provider） | **PASS** | T-M4⑥；`:267-269` 的 `if(!modelFacing) return` 使默认态不误红，已由 T-M4⑧ 正样本钉住 |
| S6 | 挂载名集与契约权威名集不等即否决 | `:270-279`，抛差异集（两侧分别列出） | **PASS** | T-M4⑦ 少一枚即抛「挂载集与契约集不等」 |
| S7 | provider 必须「恰有一枚」 | javadoc `:223` 有此声称，**代码未实现**（只判空/非空） | **NOT RUN（缺口）** | G-05。T-M4③ 用 `assertDoesNotThrow` 钉住「两枚同类 provider 当前可通过」这一现状；补齐后该断言会红以逼撤登记 |
| S8 | MCP 自动装配不可在路 | 依赖树内 `org.springframework.ai:` 行含 mcp = 0；4 枚装配件类反射全部 `ClassNotFoundException` | **PASS** | T-M3②③；`dependency/transitive-risk.md` §1 |
| S9 | MCP 代码引用为零 | 主源码四类词面 0；测试源码除守卫件外 0；`application.yml` mcp 键 0 | **PASS** | T-M1①②③ |
| S10 | SDK 不得被提升为直接依赖 | 两级 pom 内 `io.modelcontextprotocol` 坐标 0（只允许经 spring-ai 传递） | **PASS** | T-M1④ |
| S11 | 凭据门先于工具装配门 | `DeepSeekAiChatService#validateCredential` 在 L110/L138/L158/L181 四出口前置 | **PASS** | 既存 `ModelFacingSmokeTest` 臂④（缺凭据启动必炸）本代全量跑 7 例全绿复证 |
| S12 | 明文密钥入库 | 无 `.env`、无 `application-local.yml`（仓根与 `config/` 两处均无）；`.gitignore` L36-39 覆盖 `**/application-local.yml`、`.env*` | **PASS** | U9 实测；T-M6④ 复核 gitignore 关键行 |
| S13 | 日志与临时件不误提交 | `.gitignore` 本轮新增 `D*/D*/docs/temp_docs/`，`git check-ignore -v` 实测命中模块内台账路径 | **PASS** | T-M6④；留痕 `docs/evidence/D55/git/check-ignore.txt` |
| S14 | 日志落点不越仓 | **本轮修复项**：修复前 `logback-spring.xml:11` 指 `M3-Java-ds/logs`，测试件 `ModelFacingSmokeTest:72/:150` 指 `M4-Java-ds`；修复后三处全指本仓 | **PASS（修复后）** | DEF-01／DEF-02；T-M6③（引号内他仓路径 0）、T-M6④；对照证据 `git/before-after-log-home.txt` |
| S15 | 跨仓禁词 | 主源码零命中；测试源码零他仓字面量；本代交付文档不引用外仓编号/表名 | **PASS** | T-M6③；文档扫描见 T-M2① |
| S16 | 契约防漂移（schema 与台账结构） | `catalog.tools[].schemaRef` ↔ `tool-catalog/schema/*.schema.json` 7 件一一对应、无孤儿；台账 11 行 × 21 键、键序逐行一致 | **PASS** | T-M6⑤⑥ |
| S17 | 装载 starter 后的真实装配行为 | 需引入 spring-ai 的 MCP starter 才能观察 | **NOT RUN** | 离线本地仓 0 件（`dependency/repo-inventory.txt` §1：23 构件目录内 mcp 命名 0）；且属接入动作，超出本轮授权 |
| S18 | Servlet 6.1 vs 6.0 落差的运行期复现 | SDK 的 Servlet 传输类实例化路径 | **NOT RUN** | 不接入即不触发；链条五环已在 `dependency/transitive-risk.md` §3 逐环留证 |
| S19 | 外部更高版本指南被当作本仓事实 | 交付文档 URL 域名白名单 + 四条断言式字样禁令 | **PASS** | T-M2①②；扫描范围刻意排除 `temp_docs`（含任务书原文，纳入会假阳） |

## 三态汇总

| 状态 | 条数 |
|---|---|
| PASS | 16 |
| FAIL | 0 |
| NOT RUN | 3（S7 缺口、S17、S18） |
| 合计 | 19 |

S14 特别说明：该项在**基线态是 FAIL**（两处越仓字面量确证存在并生效——基线全量跑在
`M4-Java-ds\logs\D55\` 生成了 172390 B 日志）。本轮修复后转 PASS，
修复前后对照留痕在 `git/before-after-log-home.txt`，不把「修过」写成「本来就对」。
---

## 追加段：R02 新增两条（构建与供应链面，只追加）

| # | 控制项 | 判据 | 三态 | 证据 |
|---|---|---|---|---|
| S20 | 构建环境版本闸门必须**前置且硬失败**，且可被负向证明 | 父 pom 含 `maven-enforcer-plugin` ＋ `<phase>validate</phase>` ＋ `<fail>true</fail>` ＋ 两枚规则元素；负向臂须 `BUILD FAILURE` | **PASS** | `scan/r02-localrepo-evidence.md` §4（正负两臂日志）、守卫 `tM6_versionsPinnedToProjectBaseline` |
| S21 | JDBC 连接器版本必须**单一来源**，不得在模块 pom 覆盖 BOM | 依赖块内无 `<version>`；坐标为新组 `com.mysql`；树内解析版本 == BOM `mysql.version` | **PASS** | 守卫新增断言（`assertFalse(depBlock.contains("<version>"))`）、`dep-tree-r02.log` L93 |

追加后总口径：**S1~S21 = PASS 18 / FAIL 0 / NOT RUN 3**（NOT RUN 仍为 S7 provider 恰一枚、S17、S18；
三者均已挂 ADR 复审触发条件，未静默计入通过）。