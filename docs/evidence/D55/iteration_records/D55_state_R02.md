# D55 状态件 R02（缺陷收口轮代末基线）

迭代号：D55-R02　仓线：`M5-Java-ds`　模块：`D55/D55_MCP_PAVB`　生成：2026-12-08
本件**接替** `D55_state_R01.md` 作为下一代的事实起点；R01 件保留不删（证据只追加）。

## 1. 一句话结论

D55-R02 不是新需求轮，而是把 R01 遗留的 4 项可修缺陷（构建无闸门、JDBC 坐标越权、台账未出库、
catalog 模块名骨架残留）按主流方案收口，并把守卫从「记录缺陷」升级为「保卫决策」；
**功能需求七项经逐条核查判定全部 DONE，本轮无缺项**。

## 2. 终态硬数字（本代现算）

| 项 | R01 终态 | R02 终态 |
|---|---|---|
| HEAD / 提交数 | `002d0e1` / 2 | **未变**（零 commit、零 push） |
| `git ls-files` | 495 | **494**（台账出库 −1） |
| porcelain | 5 行 | **10 行**（M 7 ＋ D 1 ＋ ?? 2） |
| surefire 执行 / F / E / S | 354 / 0 / 0 / 0（01:42） | **354 / 0 / 0 / 0（01:38）** |
| `@Test` 注解 / 词面 / `@ParameterizedTest` / `@Nested` | 257 / 260 / 16 / 1 | **未变**（R02 只改断言内容，未增删用例） |
| 守卫件 | 42899 B／849 行／34 例 | **45193 B／877 行／34 例** |
| 验收 §15 | PASS 11／PARTIAL 2／FAIL 1 | **PASS 14／PARTIAL 0／FAIL 0**（依用户裁决） |
| 安全矩阵 | PASS 16／FAIL 0／NOT RUN 3（S1~S19） | **PASS 18／FAIL 0／NOT RUN 3（S1~S21）** |
| 连接器（树内） | `com.mysql:mysql-connector-j:8.0.33`（经 relocation） | **`com.mysql:mysql-connector-j:jar:9.7.0:compile`** |
| relocation WARNING | 2 条 | **0 条** |
| catalog 指纹 | 19965 B／`018124a5…` | **19967 B／`274e51e2debc895cd29e74993fab2f7d18fa1c139afdd0ca13b447010ef3081d`** |
| 交付件 | proj_docs 2／evidence 46／temp_docs 14 | **proj_docs 2／evidence 53／temp_docs 21** |

## 3. R02 改动清单（7 件，逐项可回退）

| 文件 | 改动 | 裁决来源 |
|---|---|---|
| `D55/pom.xml` | properties 加 `maven-enforcer-plugin.version=3.3.0`、`enforce.java.range=[21,)`、`enforce.maven.range=[3.9,)`；build/plugins 加 enforcer execution（validate 阶段，两枚版本规则） | **P3 主流方案** |
| `D55/D55_MCP_PAVB/pom.xml` | 连接器 `mysql:mysql-connector-java:8.0.33` → `com.mysql:mysql-connector-j`（无版本），并加改因注释（注释刻意避开旧坐标与旧版本号字面量，防自触发扫描） | **P4 主流方案** |
| `src/main/resources/tool-catalog/tool-catalog.json` | 顶层 `module`: `D55/D55_WODAIK` → `D55/D55_MCP_PAVB` | **P6 主流方案** |
| `src/test/java/com/zl/d55/tool/ToolContractConsistencyTest.java` | C-8 由「钉住错值」改为「要求等于真实模块目录」＋防回流断言（原断言消息即写明待拍板） | **P6** |
| `src/test/java/com/zl/d55/mcp/McpBoundaryGuardTest.java` | `T-M6②` 断言方向翻转 + 新增连接器无 `<version>` 断言；`T-M?` mysql 消息去过期的「硬编码 8.0.33」措辞 | **P3／P4／P5 联动** |
| `.gitignore`（R01 已改）＋ git index | 台账 `git rm --cached` 出库（磁盘文件与 SHA 未变） | **P5 主流方案** |
| 文档 | 新增 4 件、追加 4 段（见 §6） | 交付要求 |

**主源码 `src/main/java` 仍零变更**（`git diff --name-only HEAD` 对该目录 0 行；440 件未动）。
`application.yml` 零变更（D-04甲 口径保持）；封闭枚举、契约 schema 七件、矩阵件均未动。

## 4. 关键联动知识（下一代不遵守就会写错）

1. **enforcer 阈值必须是属性形态**（`enforce.java.range`／`enforce.maven.range`）——
   这是能做负向验证的前提：`mvn -o validate -Denforce.java.range=[99,)` 应 `BUILD FAILURE`。
   改回字面量会静默关闭验证通道，守卫 T-M6② 已断言这一点。
2. **enforcer 版本被离线仓锁死在 3.3.0**，不是社区最新；换机先测在场性（ADR-D55-02 RT-1）。
3. **规则集刻意保守**：无 `requireUpperBoundDeps`／`dependencyConvergence`，因树内存在上抬与收敛差异，
   叠加会把可接受现状判死（RT-6 给引入流程）。
4. **连接器禁在子 pom 写 `<version>`**，否则再次覆盖 BOM（RT-3 有断言）。驱动已从 8.0.33 抬到 9.7.0，
   若出现 JDBC 认证/时区/类型映射类异常按 RT-5 处置（受控例外须用属性，不得裸写版本）。
5. **`catalog.module` 无任何主源码消费者**（全仓唯一读取者是 C-8），但**仍有断言钉它**——
   改这个字段必须同步改 C-8，否则红。骨架第 6 次复发同名错值的防线就是这条防回流断言。
6. **`.gitignore` 对已跟踪件无效**：P5 之前 7 代都只补 gitignore 而未出库，卫生债因此逐代累积；
   本代用 `git rm --cached` 才真正闭合。今后新增 temp_docs 文件会被 L82 通配自动挡住。
7. **三个测试计数口径仍不可互洗**：注解 257／词面 260／执行 354。R02 未改变它们。
8. **P2 的定性是方法论**：`ToolRegistrationGuard` 的 javadoc 声称「恰有一枚 provider」，
   代码只判空/非空 → 一律以代码实测为准，javadoc 不作证据；本代据此未动主源码。

## 5. 遗留（R03 待办）

| # | 事项 | 层级 | 备注 |
|---|---|---|---|
| L1 | **G-05**：是否强制「容器内恰有一枚桥接 provider」 | L1（改主源码守卫语义） | 牵连 `MountSetGuardTest` 42 例；当前由正向桩钉住「两枚可通过」的事实 |
| L2 | **P8 三处 NOT RUN**（S7 provider 恰一枚、S17 真实握手、S18 自动装配行为） | 需授权联网＋进入接入轮 | 已挂 ADR-D55-01/02 复审触发条件，定性 DEFERRED，**不得写成通过** |
| L3 | **DEF-05**：`ModelFaceDbAcceptanceTest.java:625` 报告字段残留上一代模块名 | L2 | 无断言消费，与本轮需求无关 |
| L4 | **DEF-06**：父 pom 属性名拼写 `opanai.java.verison` | L1（重命名） | 全仓无引用 |
| L5 | 跨仓：M4 线 7 条待拍板仍未答复 | 另一条仓线 | 不进本仓事实基线，需跨线引证时须标「对照，非本仓事实」 |

## 6. R02 新增/追加件索引

```
新增
  docs/evidence/D55/scan/r02-localrepo-evidence.md      在场版本／影响面扫描／前后对照／双向验证／台账无损
  docs/evidence/D55/adr/ADR-D55-02_构建闸门与连接器版本治理.md   六段＋RT-1~RT-7 可判定
  docs/evidence/D55/verify/r02-defect-closure.md         P1~P8 收口表＋需求完成度核查＋源码变更事实核查
  docs/evidence/D55/iteration_records/D55_state_R02.md   本件
  docs/evidence/D55/test/full-run-r02.log               203815 B／1336 行（R02 全量，另立不覆盖）
  docs/temp_docs/D55/dep-tree-r02.log                    267 行（P4 后依赖树，WARNING 归零）
  docs/temp_docs/D55/r02-enforcer-positive.log           正向：两模块两规则 passed
  docs/temp_docs/D55/r02-enforcer-negative.log           负向：BUILD FAILURE（闸门有效证明）
  docs/temp_docs/D55/patch-r02-{p3-p4,p5-p6,guard,docs-append}.ps1   四个补丁脚本留痕
追加（原段不涂改）
  docs/evidence/D55/scan/baseline.md          → 14289 B  追加 R02 收口段（R-A/R-B/R-C）
  docs/evidence/D55/test/surefire-summary.md  →  7409 B  追加 R02 轮次
  docs/evidence/D55/verify/security-matrix.md →  6263 B  追加 S20／S21
  docs/evidence/D55/verify/acceptance-checklist.md → 9625 B  追加 R02 复判（终判 14 PASS）
```

## 7. 环境指针（沿用 R01，无变化）

`mvn=D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd`（一律 `-o`）｜
`JAVA_HOME=D:\SoftwareInstall\JDK\JDK21`｜`git=D:\SoftwareInstall\Git\cmd\git.exe`（PATH 无 git）｜
本地仓 `D:\SoftwareInstall\Apache\repository`｜仅 PowerShell，Bash 不可用｜
跑 mvn 前设 UTF-8 三件套，读日志/yml 必加 `-Encoding UTF8`。
