# D55 验收清单（对应任务书 §15 十四条，逐项件级定位）

迭代号：D55　仓线：`M5-Java-ds`　日期：2026-12-08
判定口径：**PASS**=已执行并通过；**PARTIAL**=已执行但仅在改述/加注口径下成立；**FAIL**=已执行且失败；**NOT RUN**=未执行。
禁把 PARTIAL 写成 PASS，禁把 NOT RUN 写成通过。

| # | 判据 | 判定 | 件级定位与说明 |
|---|---|---|---|
| 1 | F05/F06/F16 三条基线结论在终态仍成立，porcelain 复测 0 | **PARTIAL ×1 ＋ FAIL ×1** | ① F05「零 MCP 依赖」字面**不成立**（SDK 0.18.3 两枚在 compile 树内，`docs/temp_docs/D55/dep-tree-before.log` L218-224），已改述为四条不变量并全绿（`D55-01` §3、守卫 T-M3①②③④）→ PARTIAL，**改述本身待用户认可**；② F06 成立但口径须补「22 主 jar（另有 2 枚 `-sources.jar`，共 24 个 jar 文件）」→ PARTIAL；③ F16 成立：内环五件字节零变化（17188/9779/3298/21572/52428 B，见 `scan/baseline.md` §8）→ PASS；④ **porcelain 复测 0 未达成：终态 5 行**（3 件 M ＋ 2 件 ??），详见下行冲突说明 |
| 2 | R1-a 对照表每行有本仓落点或明确「本仓无此物」 | **PASS** | `docs/proj_docs/D55/D55-01_MCP协议与版本边界核验.md` §2（13 行，逐行含 `com.zl.d55` 类#方法 / `application.yml:行号` / `D55/D55_MCP_PAVB` 路径 / 显式「本仓无此物」）；由 `McpBoundaryGuardTest#tM2_boundaryTableEveryRowHasThisRepoAnchor` 常驻判定 |
| 3 | R1-b 三项各有独立证据件且逐条标证据等级 | **PASS** | `docs/evidence/D55/dependency/starter-evidence.md`（Starter，5 命题）、`sdk-evidence.md`（SDK，9 命题）、`transport-evidence.md`（传输，5＋5 命题）；每条标 A/B/C；另有 `scan/doc-evidence.md` 汇总定级 |
| 4 | `ProtocolVersions` 四枚常量已 `javap` 留痕，文档结论不超出该集合 | **PASS** | `docs/evidence/D55/dependency/protocol-versions.txt`（1468 B，javap stdout 原文逐字）；文档结论见 `D55-01` §5，四枚集合由 T-M6① 锁死；`mcp-json-jackson2` 无该类的对照也在同一件内 |
| 5 | U1 在 ADR 内显式写「无法确认」；若授权则改实测并附树输出 | **PASS（走第三条路径，已说明）** | 实际发生的是第三种情形：**未联网而由 B 级本地证据结案**——`spring-ai-client-chat-1.1.8.pom` L72-76 逐字声明 SDK 0.18.3／compile（`adr/ADR-D55-01` 背景段＋「证据」表 E4；`sdk-evidence.md` #1）。写「无法确认」将与实测冲突，故按 §2 规则（实测优先）记为已确认并附树输出。**D-03 联网授权因此不再需要** |
| 6 | `McpBoundaryGuardTest` 存在且 T-M1~T-M6 全跑；正向桩须证明扫描器真会命中 | **PASS** | `src/test/java/com/zl/d55/mcp/McpBoundaryGuardTest.java`（42899 B / 849 行 / 34 枚 `@Test`，全绿）；正向桩两枚：`tM1_positiveControlProvesScannerIsNotIdle`、`tM2_positiveControlProvesDocScannersWork`（见 `test/surefire-summary.md` §6） |
| 7 | 回归须重跑并给新数（禁复用），失败附原始错误 | **PASS** | 基线跑 320 例现算（`docs/temp_docs/D55/baseline-full-test.log` 206297 B）＋ 终版 354 例（`docs/evidence/D55/test/full-run-final.log` 203761 B，01:42，0F/0E/0S）；三口径分列于 `test/surefire-summary.md` §3；过程失败原始记录在 `docs/temp_docs/D55/guard-first-run.log／guard-run2.log／guard-run3.log`（含两次编译错原文） |
| 8 | 引用清单每条标 URL 与「是否 1.1.x 适用」；非 1.1.x 依据降级为对照 | **PASS** | `D55-01` §9 改为五列表（含「是否 1.1.x 适用」列）；本轮实际未引用任何非 1.1.x 页面，故降级条目数为 0（零命中如实记录） |
| 9 | 术语卡 ≥18 条且每条有「对本仓的可执行含义」栏 | **PASS** | `D55-01` §7：**27 条**（程序计数，判据 `tM5_glossaryHasAtLeastEighteenEntries`），四栏含「本仓落点」，无落点处显式写「本仓无此物」 |
| 10 | ADR 六段齐；考虑过的方案 ≥4 含否决理由；复审触发条件 ≥4 且可判定 | **PARTIAL** | `docs/evidence/D55/adr/ADR-D55-01_依赖与传输选型.md`：六段（背景/约束/选项/决策/后果/证据）齐 ✓；选项 **5 条**含否决理由 ✓；复审触发条件 **7 条**且每条绑定判定命令或断言编号 ✓。**判 PARTIAL 的原因**：任务书要求的六段名与「复审触发条件」在结构上是并列第七段，本文将其置于「后果」与「证据」之间，段落次序与模板字面次序不完全一致（内容无缺）——若验收要求严格次序，请指明 |
| 11 | 架构图为 `graph TD`、外环虚线且节点含「未接入」，图旁有文字声明 | **PASS** | `D55-02` §2：`graph TD` 恰 1 处、无其它 Mermaid 图类型、虚线 `-.->` 3 条、节点含「未接入」7 处、无 HTML 标签；图旁「读图口径」三条文字声明；由 `tM5_diagramMarksNotIntegratedAndUsesDottedEdges` 判定 |
| 12 | S1~S8 逐条三态判定，「不适用」不得写成「已防护」 | **PASS（并扩到 S1~S19）** | `docs/evidence/D55/verify/security-matrix.md`：19 条，**PASS 16 / FAIL 0 / NOT RUN 3**；S7（provider 恰一枚）判 **NOT RUN（缺口）** 而非「已防护」；S14 显式记录「基线态为 FAIL，修复后转 PASS」；S17/S18 判 NOT RUN 并给原因 |
| 13 | 交付目录落点与命名合规，自撰 md/jsonl 纯 LF | **PASS** | `docs/proj_docs/D55/`（2 件）、`docs/evidence/D55/`（8 子目录、46 件）、`docs/temp_docs/D55/`（14 件）、`logs/D55/`（1 件）均存在且落点正确；本代自撰 18 件逐件回读 **CR=0、无 BOM**；`docs` 下文本件现算 35 件（不含 temp_docs）= 纯LF 22 / 含CR 13 / 混合 0；13 件含 CR 者逐件核名为测试程序在 Windows 下自写的运行产物（`approval-ledger-*.jsonl` 10 件、`approval-literal-gate.txt`、`db-recon.txt`、`scenario-summary.txt`），非自撰件 |
| 14 | `temp_docs\D55` 未删；F21 卫生债按 D-05 处置并登记字节差解释 | **PASS** | `docs/temp_docs/D55/` 14 件全在（含任务书 45406 B、扫描留痕 29726 B、前后树各 20489 B、四个守卫过程日志、四个取证脚本）；`.gitignore` 已按 D-05乙 补通配行 `D*/D*/docs/temp_docs/`，`git check-ignore -v` 双路径实测命中（`git/check-ignore.txt`：命中 L82 与 L43）；台账字节差 6616 vs 6605 = 11 B = 行数，归因 `core.autocrlf=true` 换行归一化，非内容变更（`scan/baseline.md` §3） |

## 判据自身的冲突（须用户裁决，不擅自消化）

**验收项 1 末句「porcelain 复测 0」与 §8③「不 commit」互斥**：本轮授权动作包含修改三个已跟踪文件
（`.gitignore`、`logback-spring.xml`、`ModelFacingSmokeTest.java`），在不 commit 的前提下
`git status --porcelain` 必然非 0。终态实测 5 行，逐行定性见 `docs/evidence/D55/git/porcelain-final.txt`：

- ` M .gitignore` → D-05乙 授权动作；
- ` M logback-spring.xml` → D-02甲 授权动作（DEF-02 修复）；
- ` M ModelFacingSmokeTest.java` → DEF-01 修复（本代测试件，L2）；
- `?? src/test/java/com/zl/d55/mcp/` → 本代新增守卫件（未跟踪，预期）；
- `?? docs/` → 根 docs 骨架即未跟踪（`git ls-files -- docs` = 0），交付件落此，预期。

无任何未预期改动，且 tracked 台账 `git diff HEAD -- …/tool-ledger.jsonl` 为 **0 行**（本轮零写入）。
若验收口径应为「porcelain 仅含本代预期改动」，则本项转 PASS；若坚持字面 0，则须授权 commit（L1，未授）。

## 汇总

| 判定 | 条数 |
|---|---|
| PASS | 11 |
| PARTIAL | 2（#1 的 F05/F06 改述、#10 段序） |
| FAIL | 1（#1 末句 porcelain=0，与 §8③ 互斥） |
| NOT RUN（项内子条） | 3 处（S7／S17／S18，另 #1 的改述待认可） |
---

## 追加段：R02 复判（依据用户对 P1~P8 的裁决，只追加）

上表为 R01 原判，保留不涂改。用户 2026-12-08 裁决后：

| # | R01 原判 | R02 复判 | 变更依据 |
|---|---|---|---|
| 1 | PARTIAL＋FAIL | **PASS** | ① P1 接受改述 → F05 子条定性转正；② P7 裁决「porcelain 按仅含本代预期改动判定」→ 字面冲突消解；③ F16 复核：内环五件字节仍零变化 |
| 6 | PASS | **PASS（增强）** | 守卫在 R02 由「钉住缺陷」翻转为「保卫决策」：新增 `validate` 绑定、`fail=true`、连接器无显式版本三组断言 |
| 7 | PASS | **PASS（新跑次）** | R02 另立 `full-run-r02.log`：354 例 0F/0E/0S（未复用 R01 数字） |
| 10 | PARTIAL | **PASS** | P7 裁决：复审触发条件作独立节属通行 ADR 结构；且 R02 新增 ADR-D55-02，两份 ADR 各含 7 条可判定触发条件 |
| 12 | PASS（16/0/3） | **PASS（18/0/3）** | 安全矩阵追加 S20（构建闸门）、S21（连接器版本单一来源），两条均 PASS |
| 13 | PASS | **PASS（复校）** | R02 新增 4 件自撰文本逐件 CR=0／无 BOM；temp_docs 由 14 件增至 20 件且零删除 |
| 14 | PASS | **PASS（升级闭合）** | P5 已 `git rm --cached` 出库：`tracked 495→494`、台账磁盘 6616 B 与 SHA 未变、`check-ignore` 命中 L82；F21 卫生债不再逐代累积，11 B 字节差问题随出库消解 |

**§15 十四条终判：PASS 14／PARTIAL 0／FAIL 0。**

仍未闭合项（不计入 §15，属遗留台账）：P8 的三处 NOT RUN（S7／S17／S18）已挂 ADR 复审触发条件，
定性为 DEFERRED 而非通过；G-05 是否强制「恰有一枚 provider」仍待单独授权（牵连 `MountSetGuardTest` 42 例）。