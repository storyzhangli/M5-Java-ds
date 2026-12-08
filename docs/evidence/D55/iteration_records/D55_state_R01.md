# D55 状态件 R01（代末交接基线）

迭代号：D55　仓线：`M5-Java-ds`（M5 首代）　模块：`D55/D55_MCP_PAVB`
生成：2026-12-08　性质：**下一代的唯一事实起点**。本件之外的历史数字（含 M4 各代）不得作为本仓事实引用。

## 1. 一句话结论

D55 是 MCP 协议与版本边界的**核验轮（零接入）**：把「不接入 MCP」从文档声明变成 34 条常驻断言，
并用实测推翻了任务书三条基线断言（F05 依赖、F07 定性、U1 不可证），修复两条跨仓路径缺陷。

## 2. 终态硬数字（全部本代现算）

| 项 | 值 |
|---|---|
| HEAD | `002d0e1`（本轮零 commit、零 push，2 提交数未变） |
| porcelain | 5 行（3 M ＋ 2 ??，逐行定性见 `git/porcelain-final.txt`） |
| 跟踪文件 | 495（`docs/` 根目录 0 件被跟踪，唯一跟踪的 docs 件是模块内台账） |
| main java | 440 件 |
| test java | **17 件**（基线 16 ＋ 本代守卫 1） |
| `@Test` 注解 / 词面 / 执行 | **257 / 260 / 354** |
| 终版回归 | **354 例，0F / 0E / 0S，BUILD SUCCESS，01:42** |
| 基线回归（改动前） | 320 例，0F / 0E / 0S，02:11 |
| MCP SDK 在路 | `mcp-core:0.18.3` ＋ `mcp-json-jackson2:0.18.3`（compile，传递） |
| spring-ai 的 MCP 构件在路 | **0** |
| MCP 代码引用（主源码） | **0**（四类词面全零） |
| `application.yml` 内 mcp 键 | **0** |
| 协议版本 | 四枚：`2024-11-05 / 2025-03-26 / 2025-06-18 / 2025-11-25`（无 `2026-07-28`） |
| 交付件 | proj_docs 2 件、evidence 46 件（8 子目录）、temp_docs 14 件、logs 1 件 |

## 3. 本代改动了什么（仅四处，全部可回退）

| 文件 | 改动 | 授权来源 |
|---|---|---|
| `src/test/java/com/zl/d55/mcp/McpBoundaryGuardTest.java` | 新增（42899 B / 849 行 / 34 例） | §8②（新测试件）＋ D-08甲／D-09乙 |
| `src/test/java/com/zl/d55/tool/callback/ModelFacingSmokeTest.java` | L72、L150 两处路径 `M4-Java-ds` → `M5-Java-ds` | DEF-01 修复（L2，本代测试件） |
| `src/main/resources/logback-spring.xml` | L11 默认 `LOG_HOME` 由 `M3` 改 `M5`；L5 注释同步 | D-02甲 |
| `.gitignore` | 尾追加通配行 `D*/D*/docs/temp_docs/` ＋ 说明注释 | D-05乙 |

**零改动清单（同样重要）**：`application.yml`（D-04甲）、两级 `pom.xml`（D-01甲）、
catalog／matrix／schema 五件冻结契约（字节与 SHA 复核一致）、`ToolRegistrationGuard.java` 等内环五件、
数据库（零建表零 ALTER）。前后依赖树 240 树行逐行零差异。

## 4. 下一代必须知道的五条事实（否则会把结论写错）

1. **MCP SDK 已在 compile classpath**，是骨架的传递依赖，不是历史残留。
   正确不变量是四条（零 spring-ai MCP 构件／零装配在路／零代码引用／SDK 已在路），
   不是「零 MCP 依赖」。写「零 MCP 依赖」即为失实。
2. **`@ConditionalOnClass(McpSchema)` 的类条件已满足**：引入任一 starter 即触发自动装配，
   且 `enabled` 带 `matchIfMissing=true`（不写 false 就算开）。
3. **守卫已是默认拒绝**（provider 简名相等白名单），接入 MCP 不是「击穿守卫」而是「被守卫炸掉」；
   接入前必须先动守卫（G-05：未强制恰有一枚）。
4. **真正的版本落差在 Servlet API**（SDK 6.1.0 provided vs BOM 6.0.0 vs 运行时 tomcat 10.1.55=6.0），
   不是 jackson／reactor（两侧都被 BOM 上抬，方向安全）。
5. **三个测试计数口径不可互洗**：注解 257／词面 260／执行 354。

## 5. 遗留与待裁决（8 条）

| # | 事项 | 层级 | 需要谁做什么 |
|---|---|---|---|
| P1 | F05／I1 的改述（「零 MCP 依赖」→ 四条不变量）是否接受 | **L0 判据改写** | 用户认可后，验收项 1 才能出 PASS |
| P2 | G-05：provider「恰有一枚」未强制 | L1（改守卫语义） | 用户授权后修；牵连 `MountSetGuardTest` 42 例 |
| P3 | DEF-03：父 pom 无 `maven-enforcer-plugin` | L2 | 用户决定是否补 JDK/Maven 版本闸门 |
| P4 | DEF-04：子 pom 硬编码 `mysql-connector-java:8.0.33` ＋ 2 条 relocation WARNING | L2（改 pom） | 用户授权后统一到 BOM 的 `mysql.version` |
| P5 | 模块内台账 `tool-ledger.jsonl` 已被骨架跟踪，gitignore 对其无效 | L1（`git rm --cached`） | 用户授权后才能出库；本轮只补通配行阻断新增 |
| P6 | G-07：`catalog.policy.notes` 自称已完成 module 更正，实测 `module="D55/D55_WODAIK"` 未改 | L1（动冻结件） | 用户裁决是否本代纠正 |
| P7 | §15 第 10 条的 ADR 段序要求；第 1 条的 porcelain=0 与 §8③ 互斥 | 判据冲突 | 用户裁决口径（内容无缺，仅字面次序／字面 0） |
| P8 | 自动装配行为、真实握手、Servlet 落差复现三处 **NOT RUN** | 依赖 D-03/D-01 改判 | 若要闭合，须授权联网＋接入轮（超出 D55 定性） |

上一代 M4 窗口另留 7 条待拍板，因 M4 与 M5 是**两条不同仓线**，不进入本仓事实基线，
仅在用户明确要求时才跨线引证（且必须标「对照，非本仓事实」）。

## 6. 本代交付件索引

```
docs/proj_docs/D55/
  D55-01_MCP协议与版本边界核验.md            23342 B   结论／对照表／术语卡 27 条／引用清单
  D55-02_MCP边界核验说明与实践指南.md          10206 B   可复制命令／架构图／迁移方法论
docs/evidence/D55/
  scan/baseline.md                          11264 B   A1/A2 复扫＋Δ1-Δ10 翻案＋G/DEF 登记
  scan/doc-evidence.md                       6517 B   A7 页面核验与 A/B/C 定级
  dependency/repo-inventory.txt              2745 B   A3 本地仓清单
  dependency/protocol-versions.txt           1468 B   A4 javap 原文
  dependency/transitive-risk.md              5624 B   A5 版本对账＋Servlet 五环链条
  dependency/starter-evidence.md             3279 B   R1-b①
  dependency/sdk-evidence.md                 3862 B   R1-b②
  dependency/transport-evidence.md           4124 B   R1-b③
  adr/ADR-D55-01_依赖与传输选型.md            10872 B   六段＋7 条可判定复审触发条件
  test/full-run-final.log                  203761 B   终版原始日志
  test/surefire-summary.md                   ~5 KB    逐类明细＋三口径
  verify/security-matrix.md                  5281 B   S1~S19 三态
  verify/acceptance-checklist.md             ~7 KB    §15 十四条逐项
  git/before-after-log-home.txt              1783 B   DEF-01/02 修复前后对照
  git/check-ignore.txt                        873 B   D-05乙 生效证明
  git/porcelain-final.txt                    1705 B   终态与零授权动作清单
  （chain/ db/ demo/ fault/ observability/ startup/ verify/*.json 为测试程序运行产物，一并留证）
docs/temp_docs/D55/                          14 件    任务书＋前后树＋基线跑＋四次守卫过程＋取证脚本
logs/D55/D55-access.log                    517123 B   末次跑后运行日志（挂载行 15 条）
```

## 7. 环境指针（换机即用）

- `mvn = D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd`（一律 `-o`）
- `JAVA_HOME = D:\SoftwareInstall\JDK\JDK21`；`javap` 同目录
- `git = D:\SoftwareInstall\Git\cmd\git.exe`（**PATH 内无 git**）
- 本地仓 = `D:\SoftwareInstall\Apache\repository`
- 跑 mvn 前必设 UTF-8 三件套；日志/yml 读取必加 `-Encoding UTF8`；`Bash` 不可用，仅 PowerShell
