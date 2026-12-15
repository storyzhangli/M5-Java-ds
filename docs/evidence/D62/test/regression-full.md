# D62-A17｜全量回归（终版，两种口径）

> 本件为**终版**：S35（资源面／prompt 面暴露事实）加入后重跑，替换早前"103 例"在册口径（`mvn-28`／`mvn-29` 为 S35 之前的快照，保留不删）。

## 1. 命令与结果（PowerShell）

```powershell
# Shell: PowerShell（工作目录＝模块根；仓根无 pom.xml）
$env:JAVA_HOME='D:\SoftwareInstall\JDK\JDK21'
$env:MAVEN_OPTS='-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8'
[Console]::OutputEncoding=[Text.Encoding]::UTF8
Set-Location 'E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D62\D62_MCP_NATIVE'

# 口径一：默认跑（不置门控 → B／D 族整体 skip）
Remove-Item Env:\D62_BOOT_RUN -ErrorAction SilentlyContinue
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o test `
  2>&1 | Tee-Object -LiteralPath '..\..\logs\D62\mvn-33-final-default.txt'
# → Tests run: 104, Failures: 0, Errors: 0, Skipped: 9 ／ BUILD SUCCESS ／ exit=0

# 口径二：含 boot 族（真容器＋真传输＋真库夹具）
$env:D62_BOOT_RUN='true'
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o test `
  2>&1 | Tee-Object -LiteralPath '..\..\logs\D62\mvn-34-final-with-boot.txt'
# → Tests run: 104, Failures: 0, Errors: 0, Skipped: 0 ／ BUILD SUCCESS ／ exit=0
```

## 2. 统计口径（四类分列，禁混用）

| 口径 | 数值 | 说明（现扫，非记忆） |
|---|---|---|
| 测试文件数 | **8** | `src/test/java` 下 java 件（现扫） |
| 测试类数 | **6** | M／N／X／E／Z／B-D；另 2 件为支撑类 `ToolSurfaceFixture`、`McpTestHarness`（`@Test`＝0，现扫确认） |
| 测试注解数 | **87** | **83 `@Test` ＋ 4 `@ParameterizedTest`**（逐件正则分扫，`@Test` 正则不含 `@ParameterizedTest`） |
| 实际执行数 | **104** | surefire 汇总（含参数化展开）；注解 87 → 执行 104 的差额全部来自 4 枚参数化展开 |
| 失败／错误／跳过 | **0／0／0**（含 boot）；**0／0／9**（默认跑） | 跳过＝B／D 族 9 臂整族门控，非静默假绿 |

`@ParameterizedTest` 展开明细（4 枚注解 → +17 次执行）：X 族 1 枚（`@EnumSource(ToolStatus)` 七态穷举）→ 7；E 族 1 枚（`@ValueSource` 六工具）→ 6；Z 族 2 枚（S21 工具面 6 件、S24-b 2 件）→ 6＋2；合计 21 次执行替代 4 个注解位（净 ＋17）。

## 3. 族级结果（surefire 原文，`mvn-34-final-with-boot.txt`）

| 族 | 测试类 | 执行 | F | E | skip | 耗时 |
|---|---|---|---|---|---|---|
| M MCP 扩面 | `com.zl.d62.mcp.McpSurfaceExpansionTest` | 16 | 0 | 0 | 0 | 1.528 s |
| Z 零第二套 | `com.zl.d62.mcp.McpSurfaceNoSecondLogicTest` | 18 | 0 | 0 | 0 | 0.776 s |
| B／D boot 真链路 | `com.zl.d62.mcp.McpTransportCallFlowTest` | **9** | 0 | 0 | 0（默认跑 9） | 34.19 s |
| E 错误语义 | `com.zl.d62.mcp.ToolErrorSemanticsTest` | 15 | 0 | 0 | 0 | 0.533 s |
| X 形制对照 | `com.zl.d62.mcp.ToolSurfaceParityTest` | 23 | 0 | 0 | 0 | 0.096 s |
| N 原生回归 | `com.zl.d62.tool.callback.NativeToolCallingRegressionTest` | 23 | 0 | 0 | 0 | 0.647 s |
| **合计** | 6 类 | **104** | **0** | **0** | **0** | — |

## 4. 与任务书 §15 规模判据对账

| 判据 | 要求 | 实测 | 结论 |
|---|---|---|---|
| 总数下限 | ≥71 例 | 104 | **PASS** |
| 默认跑族 | ≥55 例 | 95（M16＋N23＋X23＋E15＋Z18） | **PASS** |
| B 族 | ≥10 例 | 与 D 族合并为 **9 臂**（S26–S33＋S35） | 偏差 **Δ-D62-R1**（覆盖判据未减、臂数未拆；`verify/adjudication.md` §4.3、`verify/defects-registered.md` 已登记，待用户裁决是否回填） |
| D 族 | ≥6 例 | 同上（合并计数） | 同上 |

## 5. 工作区差异复核（A17 必做）

`git status --porcelain` 终态 **7 条**，仅出现授权对象（详见 `git/head-before-after.md`）：`M` 2 件（`EquipmentStatusMcpTool.java`、`McpServerTransportConfiguration.java`）＋`??` 5 项（工厂、错误体收敛 servlet、`src/test/java/`、`docs/evidence/D62/`、`logs/`）。
**未授权文件零变更**：`pom.xml`／两个 `application*.yml`／`logback-spring.xml`／catalog 与 matrix 与 schema／`ToolInvokeService`／`McpToolBundle`／资源面注册件全部 0 变更。

## 6. 测试副作用核查

| 副作用面 | 基线 | 运行后（现测） | 判定 |
|---|---|---|---|
| `two_auth_principal` 行数 | 0（探针实测） | **0**（`@AfterAll` 按 `two-fixture-%` 清理；boot 臂连接即成功本身即表在册旁证） | **PASS** |
| `two-fixture-` 前缀表 | 0 | 0（本代零建表） | **PASS** |
| 写面相关表 | 库内不存在（存在性计数 0） | 未触碰；S32 为拒绝向臂 | **PASS**（正向落库 `NOT RUN`＝N-D62-05） |
| 台账文件 | — | 测试侧覆盖为 `target/d62-boot-ledger.jsonl`，**未写** `docs/temp_docs/D61/**` 前代台账 | **PASS** |
| `docs/temp_docs/D62/` | 制定轮 2 件 | 追加 case-index／db 探针等，**零删除**（用户明令） | **PASS** |
| `logs/D62/` | mvn-01…mvn-32 | 追加 **mvn-33／mvn-34**，零删除 | **PASS** |
| 监听端口 9090 | 未占用 | 跑毕释放（现扫无 9090 监听） | **PASS** |
