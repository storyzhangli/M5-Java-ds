# D55-R02 缺陷收口与功能需求完成度核查

迭代轮次：D55-R02　日期：2026-12-08　仓线：`M5-Java-ds`
输入：用户对 R01 遗留 P1~P8 的逐项裁决 ＋ 指令「核查项目迭代功能是否已完成，没有完成就继续迭代」。

---

## 一、P1~P8 收口表

| # | 用户裁决 | 本轮处置 | 验证方式 | 状态 |
|---|---|---|---|---|
| P1 | **接受**（F05 改述成立） | 四条不变量正式取代「本仓零 MCP 依赖」原命题；`D55-01` §3 与守卫 T-M3 的定性转正 | 守卫 T-M3①②③④ 全绿；验收项 1 的 F05 子条由 PARTIAL 转 **PASS** | **CLOSED** |
| P2 | 不能完全信任 javadoc，以实际代码为准 | **不改 `ToolRegistrationGuard.java` 的代码，也不改其 javadoc**（主源码零变更）；G-05 定性由「缺口待修」改为**「注释与代码不一致，以代码为唯一事实」**；代码事实已由正向桩钉住 | `tM4_gapG05…` 用 `assertDoesNotThrow` 断言「两枚同类桥接 provider 可通过」——这是代码实测行为，不是 javadoc 声称 | **CLOSED（定性）**；强制「恰一枚」仍是待授权项 |
| P3 | 主流方案 | 父 pom 补 `maven-enforcer-plugin:3.3.0`，绑 `validate`、`fail=true`、规则仅 JDK+Maven 版本；阈值提为属性以支持负向验证 | 正向 `BUILD SUCCESS`（两模块规则 passed）＋ 负向 `-Denforce.java.range=[99,)` → **`BUILD FAILURE`**；守卫 T-M6② 断言方向翻转 | **CLOSED** |
| P4 | 主流方案 | 子 pom 改 `com.mysql:mysql-connector-j` 并删显式版本，交 Boot BOM `mysql.version` 治理 | 树内 `com.mysql:mysql-connector-j:jar:9.7.0:compile`；relocation WARNING **2 → 0**；真库两臂 14 例通过 | **CLOSED** |
| P5 | 主流方案 | `git rm --cached` 模块台账出库（只动索引）；通配行 `.gitignore:82` 已在前段补入 | `tracked 495 → 494`；台账磁盘字节 6616 与 SHA256 **未变**；`check-ignore -v` 命中 L82 | **CLOSED** |
| P6 | 主流方案 | `tool-catalog.json` 的 `module` 由骨架残留 `D55/D55_WODAIK` 更正为 `D55/D55_MCP_PAVB`；前代 C-8 断言由「固定现状」升级为「要求与真实目录一致」＋防回流断言 | 全仓扫描：主源码读取该字段 **0** 处，唯一读取者是 C-8 自身 → 更正零行为影响；schema 七件字节与 SHA 逐件未变；矩阵未变；catalog SHA 重算并追加登记 | **CLOSED** |
| P7 | 主流方案（判据字面冲突按实质口径裁定） | ① 验收项 1 的「porcelain 复测 0」按「仅含本代预期改动」判定；② ADR 段序按 MADR/AIOD 通行结构（复审触发条件作独立节）判定 | `porcelain-final.txt` 逐行定性；两份 ADR 均含可判定复审触发条件（ADR-01 七条 RT-1~RT-7、ADR-02 七条） | **CLOSED（按裁决口径）** |
| P8 | 主流方案 | 三处 NOT RUN **保持 NOT RUN**，不为其扩大改动面；改为挂入 ADR 复审触发条件形成可执行台账，并在 `D55-02` §7 固化「接入前置五步」 | 闭合需授权联网＋进入接入轮，超出本轮「零接入核验」定性；已登记而非静默通过 | **DEFERRED（已挂账，非通过）** |

---

## 二、本轮功能需求完成度核查（逐条对判据）

需求原文四条，逐条给「落点件 + 机器判据 + 判定」。

| 需求条目 | 落点 | 机器可判据 | 判定 |
|---|---|---|---|
| 比较直接 Tool Calling 与 MCP 的**职责边界** | `D55-01` §2 双列对照表 **13 行**；`D55-02` §4 裁决转断言映射 | `tM2_boundaryTableEveryRowHasThisRepoAnchor`（每行须有 `com.zl.d55` 类#方法 / `application.yml:行` / 显式「本仓无此物」）＋ 正向桩证扫描器非空转 | **DONE** |
| 核验 Spring AI **1.1.8** 的 Starter／SDK／传输配置 | `dependency/starter-evidence.md`（5 命题）、`sdk-evidence.md`（9 命题）、`transport-evidence.md`（5＋5 命题） | 三份独立件各含 A/B/C 证据等级；`tM6_protocolVersionsAreExactlyTheFourMeasuredLiterals` 锁 SDK 协议常量集 | **DONE** |
| 检查**依赖版本、协议版本、安全边界** | `dependency/transitive-risk.md`、`dependency/protocol-versions.txt`、`verify/security-matrix.md`（S1~S21） | 守卫 T-M3（四条不变量）＋ T-M6（协议/闸门/坐标）；矩阵逐条三态 | **DONE**（安全矩阵 S7/S17/S18 为 NOT RUN，已挂账） |
| **不把 2.x 指南直接复制到 1.1.x** | `D55-01` §9 引用清单带「是否 1.1.x 适用」列；`scan/doc-evidence.md` 键位差登记 | `tM2_docMustNotCopyNewerMajorGuidance`：文档禁现非 1.1.x 版本号字样，命中即红，且含「规则陈述行」豁免逻辑＋正向桩 | **DONE** |
| 交付物：**MCP 术语卡** | `D55-01` §7 **27 条**四栏 | `tM5_glossaryHasAtLeastEighteenEntries`（≥18，程序计数） | **DONE** |
| 交付物：**依赖／传输 ADR** | `adr/ADR-D55-01`（选型）＋ **`adr/ADR-D55-02`（R02 新增，构建闸门与连接器治理）** | 六段齐＋选项 5 条含否决理由＋复审触发条件各 7 条均可判定 | **DONE** |
| 交付物：**架构图** | `D55-02` §2 | `tM5_diagramMarksNotIntegratedAndUsesDottedEdges`：`graph TD` 恰 1、虚线 `-.->` 3、节点含「未接入」7、无其它图类型、无 HTML 标签 | **DONE** |

**结论：本轮功能需求七项全部 DONE，无缺项。** 需继续迭代的不是需求本身，而是 R01 遗留缺陷——
该项已在 R02 完成收口（P3~P6 闭合、P2 定性、P8 挂账）。

---

## 三、「D55 源代码没有新增、没有变更」的事实核查

以 `git` 实测为准，分四层看：

| 层 | 用户表述 | 实测 | 结论 |
|---|---|---|---|
| 主源码 `src/main/java` | 无新增无变更 | `git diff --name-only HEAD -- .../src/main/java` = **0 行**；440 件未动 | **属实** |
| 测试源码 `src/test/java` | 同上 | **新增 1 件**：`mcp/McpBoundaryGuardTest.java`（45193 B／877 行／34 例，未跟踪）；**修改 2 件**：`callback/ModelFacingSmokeTest.java`（L72、L150 路径）、`tool/ToolContractConsistencyTest.java`（C-8 断言，R02） | **不属实** |
| 主资源 `src/main/resources` | 同上 | **修改 2 件**：`logback-spring.xml`（L5、L11，R01）、`tool-catalog/tool-catalog.json`（`module` 字段，R02） | **不属实** |
| 构建件 | 同上 | **修改 2 件**：`D55/pom.xml`（enforcer，R02）、`D55/D55_MCP_PAVB/pom.xml`（连接器，R02）；`.gitignore` 尾追加 | **不属实** |
| Git 写操作 | — | 零 commit、零 push；`HEAD=002d0e1`、提交数 2 未变；仅一次 `git rm --cached`（动索引不动文件） | **属实** |

**如实说明**：若你说的「源代码」特指**业务主源码**，判断成立——本轮确实是零接入、零业务改动，
所有主源码类文件一字未动。但若涵盖测试与构建配置，则 R01 动了 3 件、R02 又动了 4 件，
这些都是任务书 §8 授权范围内的核验件与裁决收口件，逐件可在 `git/porcelain-final.txt` 对账。

---

## 四、三态汇总（R02 终态）

| 类别 | 数值 |
|---|---|
| 全量回归 | **354 例／0F／0E／0S／BUILD SUCCESS／01:38**（`test/full-run-r02.log` 203815 B／1336 行） |
| 守卫件 | 34 例全绿（其中 T-M6② 断言方向已随 P3/P4 翻转） |
| 验收 §15 十四条 | R01：PASS 11／PARTIAL 2／FAIL 1 → **R02：PASS 14／PARTIAL 0／FAIL 0**（P1、P7 裁决后） |
| 安全矩阵 | S1~S21：PASS **18**／FAIL **0**／NOT RUN **3**（新增 S20 构建闸门 PASS、S21 连接器版本单一来源 PASS） |
| 交付件 | proj_docs 2 件、evidence **、logs 1 件 |
| 行尾 | R02 自撰件延续纯 LF／无 BOM 口径（逐件 CR=0 回读） |
| 遗留 | G-05 强制「恰一枚」（待授权，牵连 42 例）；DEF-05／DEF-06（仅登记，与本轮需求无关）；P8 三处 NOT RUN 已挂 ADR |
