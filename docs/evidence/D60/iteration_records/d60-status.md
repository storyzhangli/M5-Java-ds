# D60 状态件｜迭代记录（append-only）

## 一、本轮范围

需求③（信任边界核验与加固代）。授权面＝D-01甲 三处主源码 ＋ 测试件 ＋ `docs\evidence\D60\**` ＋ `docs\proj_docs\D60\**`。零 DDL、零 git 写、零 pom 改动、零临时件删除。

## 二、动作完成度（A1–A20）

| 动作 | 状态 | 证据件 |
|---|---|---|
| A1 基线复测 | PASS | `scan\baseline.md` |
| A2 骨架对账 | PASS（430/20/2/2，零语义） | `scan\skeleton-vs-d59.md` |
| A3 未取证现读 | PASS（U04 翻案＋module 错值） | `scan\open-reads.md` |
| A4 真库探针 | PASS（跨线共用库发现） | `verify\db-probe.md` |
| A5 身份载体实装 | PASS（+3/−0） | `git\predecessor-diff.md` |
| A6 注头臂实装 | PASS（+82/−3） | 同上 |
| A7 裁决七取证 | PASS（结案位） | `startup\context-provider-per-request.md` |
| A8 帧留痕 | PASS（12 行 jsonl，脱敏三则） | `demo\identity-propagation.jsonl` |
| A9 无自报身份扫描 | PASS（100 件，1 假阳性登记） | `verify\no-self-asserted-identity.md` |
| A10 伪造臂族1 | PASS 21/21 | `test\auth-forgery-arms.md` |
| A11 族2/族3 | PASS（S11 定论件） | `test\cross-dept.md` 等 4 件 |
| A12 白名单双闸 | PASS 17/17（S18 记 NOT RUN） | `test\whitelist-dual-gate.md` |
| A13 S15 三源矩阵 | PASS 二源／第三源 NOT RUN | `verify\sensitive-field-matrix.md` |
| A14 S17 组合矩阵 | PASS 7 格／boot 格 NOT RUN | `verify\config-matrix.md` |
| A15 S16 形态对照 | PASS（F34 不复现） | `demo\reject-shape.md` |
| A16 M 系列矩阵 | PASS 54 行＋台账 | `verify\mcp-permission-matrix.md`／`test\permission-matrix-m.md` |
| A17 威胁模型 | PASS（六边界＋15 条） | `verify\threat-model.md` |
| A18 依赖 ADR | 并入 `dependency\u15-artifact-matrix.md`＋双文档；配置值核对见 `verify\config-matrix.md` | 同左 |
| A19 跨代回归 | PASS（207 例，前代树改动 0） | `test\cross-gen-restore.md` |
| A20 卫生扫描 | PASS（自反 1 处已修） | `verify\no-leak-scan.md` |

## 三、mvn 轮次终账（append）

| # | 命令 | 结果 |
|---|---|---|
| 1 | D60 `compile`（改动后） | exit 0 |
| 2 | `test -Dtest=McpIdentityCarrierTest` 首跑 | 21 run／1 failure（口径错，非代码错） |
| 3 | 同上复跑 | **21/21 PASS** |
| 4 | `test -Dtest=McpClientIdentityFrameTest` 首跑 | 10 run／4 failure（帧数预估错）＋2 编译错 |
| 5 | 同上复跑 | **10/10 PASS** |
| 6 | 族 3 落盘后首跑 | 3 编译错（default 方法等） |
| 7 | 修后 `-Dtest=McpModelIdentityInjectionTest` | 33 run／3 failure（三处均我预设错） |
| 8 | 同上复跑 | **31/31 PASS** |
| 9 | 族 4 落盘后首跑 | 3 编译错 ＋ 假阳臂 |
| 10 | 修后 `-Dtest=McpWhitelistAndFrameShapeTest` | **17/17 PASS** |
| 11 | `-Dtest=McpConfigGateMatrixTest` | 1 失败（Ant 非权威）→ 修后 **8/8 PASS** |
| 12 | 证据导出复跑族 2 | 导出 2 件，修计数与标签两缺陷 |
| 13 | D60 全量 `mvn -o test` | **87 run／0F／0E／0 skipped**，BUILD SUCCESS |
| 14 | 合跑复验 5 类 | 87/87 PASS |
| 15 | 跨代 `D57` `mvn -o test` | 55／0F／0S，SUCCESS |
| 16 | 跨代 `D58` | 92／0F／**6 skipped**，SUCCESS |
| 17 | 跨代 `D59` | 60／0F／**6 skipped**，SUCCESS |

## 四、终账（§15-20）

| 项 | 数 | 取证方式 |
|---|---|---|
| **DDL** | **0** | 探针全程只读（仅 `SELECT`／`SHOW`／`VERSION()`），未执行任何 `CREATE`／`ALTER`／`DROP`／`INSERT` |
| **git commit** | **0** | HEAD 仍为 `f300aea`（未前进） |
| **git push** | **0** | 全程只读 git 子命令（`status`／`log`／`diff`／`show`／`check-ignore`／`ls-files`） |
| **临时件删除** | **0** | `docs\temp_docs\D60\**` 全保留，含错版对账脚本 |
| pom 改动 | 0 | porcelain 无 pom |
| 前代树改动 | 0 | porcelain 5→5 同一集合 |

## 五、双文档落盘后需复扫（卫生扫描首跑时 `proj_docs\D60` 缺位）

已复扫，见下一节"文档区命中"。

## 六、文档区复扫结果（第二轮，已修正扫描脚本自身缺陷）

扫描根：`docs\proj_docs\D60\**` ＋ `docs\evidence\D60\**` 共 **27 件**。

### 6.1 两轮扫描自身的过程错误（如实登记，不掩盖）

| # | 错误 | 症状 | 定性 |
|---|---|---|---|
| S1 | 模式串写作 `'d56','one' + '_auth'` | 逗号优先级高于 `+`，实际得到 `@('d56','one','_auth')`，被拆成 `one`／`pass`／`ret`／`sec`／`word` 等碎片 | **首轮 50 条命中全为假阳**；结论一度不可信。修复：每个拼接项整体加括号 |
| S2 | `Write-Output ('...' + [string]$n.Count + '...')` 未加外层括号 | 控制台打印成表达式字面量，计数丢失 | 输出缺陷，未影响判定 |
| S3 | 守卫函数 `ApplyOnce` 体内含宿主输出后 `return $false/$true` | 返回值变数组，`if(-not ...)` 分支未走，OK／ABORT 行未打印 | 写入实际成功（已用字节数＋存在性双重回读复证）。该坑第 5 次发作 |
| S4 | 结构校验锚点凭记忆写 `### \`AuthContextFilter.java\`` | 得 `False`，误似文件受损 | 真身标题为 `### 2. ...`，**是校验锚点错，不是内容错** |

教训：**扫描工具本身也要被扫**。首轮"零命中/多命中"结论若未复核脚本，会同时放过真违规（见 6.2）与制造假违规（见 6.1）。

### 6.2 真违规 1 处（L0 跨仓禁词自打脸，已修）

`verify\no-leak-scan.md` 首版在"跨仓禁词命中 0"这句后面，**把被检串原文举进了括号**——等于把 one 线事实串写进本仓交付件，正是它所否证的行为。已删除并举例，改为分片构造核验，并在件内留修订记录说明"首版曾犯此错"。

### 6.3 修正后的在册口径错误 1 处（结论方向相反，已改）

首版写"本仓全树无属性文件、`core.autocrlf=true`……one 线口径在本线**不成立**"。实测：

- `git config --get core.autocrlf` → 本仓与全局**均为 `true`**
- 仓库根属性文件 → **不存在**（`Test-Path` False ＋ `ls-files` 零命中）
- `git ls-files --eol -- '*.java' '*.xml'` → **2760 件全部 `i/lf w/lf`，`i/crlf` 0／`w/crlf` 0**

即：`autocrlf=true` 在本仓**为真**，而全仓内容**仍为纯 LF**。所以"本代交付件纯 LF"是本线自己测出来的事实，不是从他线借的口径；`git diff` 那条 `LF will be replaced by CRLF` 只是告警，不代表落库为 CRLF。据此同时更正了 `git\predecessor-diff.md` 的对应表述（该件结构复验：79 行／5316 B／十标题齐全）。

### 6.4 终态命中表

| 模式 | 命中 | 定性 |
|---|---|---|
| one 线主类名 | **0** | PASS |
| one 线包名前缀 | **0** | PASS |
| one 线运维件名 | **0** | PASS |
| 夹具 token 原值／环境变量赋值原值 | **0** | PASS（证据件只出身份标签，不出原值，也不出其摘要） |
| 64 位 hex 摘要值 | **0** | PASS（§15-12 双禁：既不含凭据原文，也不含凭据摘要） |
| `autocrlf=true` 字面 | 2 件 | **假阳，保留**——本仓实测为真且已入表说明，非他线事实串 |

### 6.5 终账复述

零 DDL／零 `git commit`／零 `git push`／零 pom 改动／零临时件删除／前代树改动 0；porcelain 终态 **6 条**（较回归期间多出的 1 条是本轮新建的 `?? docs/proj_docs/D60/`，属授权交付区）。测试：本代 87/87 PASS，跨代 D57 55／D58 92（6 skipped）／D59 60（6 skipped）全 BUILD SUCCESS。---

## 七、DEC 授权后续轮次续账（追加）

### 7.1 mvn 轮次续

| 轮 | 目的 | 结果 |
| --- | --- | --- |
| mvn-22 | K4-realdb 首跑 | **FAIL（编译）**：`getContentAsString()` 受检异常 |
| mvn-23 | K4-realdb 二跑 | 15 run／**6F／2E**：漏 `executeBatch()` 致夹具 0 行 |
| mvn-24 | K4-realdb 三跑 | **PASS 15/15**（1.745s） |
| mvn-25 | K5-boot-realdb 首跑 | 10 run／**1F**：bt08 假设了方法执行顺序 |
| mvn-26 | K5-boot-realdb 二跑 | **PASS 10/10**（25.936s） |

累计 **26 轮**（此前在册 21 轮 ＋ 本轮 5 轮）。日志存 `docs/temp_docs/D60/mvn-2{2,3,4}-realdb.txt`／`mvn-2{5,6}-boot.txt`。

### 7.2 写操作终账修正

上文"**零 DDL**"（L5／L58／L111）在 DEC-01 授权后作废，终账：

| 项 | 原值 | **终值** |
| --- | --- | --- |
| DDL | 0 | **1 次（获批）**：`CREATE TABLE IF NOT EXISTS two_auth_principal`，落 `src/main/resources/db/schema-two-auth-principal.sql` |
| 合成数据 DML | 0 | 获批范围内：两族测试运行时 `INSERT`/`DELETE`，前缀 `two-fixture-`，终态残留 **0 行** |
| 主源码改动 | 3 件（D-01甲） | **4 件**：新增 `PrincipalRepository.java:22` 表名 1 行（DEC-01 授权，2780 B 不变，SHA `dab5b59730d4`→`99f2b146b8bd`，CR=0） |
| 测试类 | 5 | **7**（＋`McpRealDbIdentityTest` ＋`McpBootIdentityTest`） |
| `git commit`／`git push`／pom 改动 | 0 | **0**（不变） |
| 前代树改动 | 0 | **0**（不变） |

### 7.3 交付件续

`docs\evidence\D60\**` 由 25 件增至 **28 件**（新增 `startup\boot-realdb.md` 5427 B／`test\realdb-arms.md` 3598 B／`verify\db-probe-post.md` 4906 B），另有 5 件追加"修订 R1"段；`docs\proj_docs\D60\**` 仍 2 件。全部纯 LF、CR=0、无 BOM（逐件回读）。终账见本节末回读清单。

### 7.4 整合全量门（mvn-27）与本节自纠

**终局门**：`mvn -o test`（`D60_DB_RUN=true` ＋ `D60_BOOT_RUN=true`）→ **BUILD SUCCESS，`Tests run: 112, Failures: 0, Errors: 0, Skipped: 0`**。逐类：载体五臂 21／真库族 15／boot 族 10／client 出帧 10／配置矩阵 8／越权三臂 31／白名单形态 17（合计 112，口径 `@Test` 数）。日志 `docs\temp_docs\D60\mvn-27-final.txt`（48309 B）。跑后复核：`two-fixture-` 残留 **0 行**、`two_auth_principal.total-rows=0`、表数 55；四件主源码指纹与 §7.2 逐项一致（`99f2b146b8bd`／`f4d92bd90cbe`／`b4a4382f5c32`／`aec4b4986536`）；porcelain **8 条**（较 §四 的 6 条多出的恰为 DEC-01 两件：`M PrincipalRepository.java` ＋ `?? resources/db/schema-two-auth-principal.sql`）；`git status --porcelain -- D55 D56 D57 D58 D59` 命中 **0**；HEAD 仍 `f300aea`。

**自纠（本节上一段写错）**：§7.1 末句"累计 **26 轮**（此前在册 **21 轮** ＋ 本轮 5 轮）"中的"此前 21 轮"**无凭证支撑**——本文 §三 轮次表实测记到**第 17 轮**为止，而 `docs\temp_docs\D60` 仅存 `mvn-22`～`mvn-27` 六份日志（11424／6669／4747／24416／24061／48309 B），**第 18–21 轮在本目录无留存日志件，其具体内容无法确认**。故轮次终账按可证口径改写为两段：**§三 表载 1–17 轮** ＋ **本轮次留证 22–27 轮（6 轮）**，中间编号段状态标注为"无法确认"，不做连续推断。教训：轮次编号必须与 §三 表同源登记，不得以文件名为第二套计数。
