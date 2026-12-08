# D55 测试执行汇总（A13 留痕）

迭代号：D55　日期：2026-12-08　原始日志：`docs/evidence/D55/test/full-run-final.log`（203761 B / 1333 行）
执行命令（PowerShell，UTF-8 三件套齐备）：

```powershell
[Console]::OutputEncoding=[Text.Encoding]::UTF8
$env:JAVA_HOME='D:\SoftwareInstall\JDK\JDK21'
$env:MAVEN_OPTS='-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8'
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o -f `
  'E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D55\D55_MCP_PAVB\pom.xml' test
```

## 1. 终版结果

```
[INFO] Tests run: 354, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  01:42 min
```

## 2. 逐类明细（15 行 surefire 输出，含 1 枚 `@Nested` 拆分）

| # | 测试类 / 显示名 | 执行数 | F | E | S | 耗时 |
|---|---|---|---|---|---|---|
| 1 | `com.zl.d55.mcp.McpBoundaryGuardTest`（**本代新增**） | **34** | 0 | 0 | 0 | 1.709 s |
| 2 | `tool.audit.ToolExecRecordLedgerTest` | 14 | 0 | 0 | 0 | 0.806 s |
| 3 | 回调运行语义（真治理面＋计数端口） | 33 | 0 | 0 | 0 | 0.984 s |
| 4 | 真库三臂＋六场景判定＋WARN 取证 | 6 | 0 | 0 | 0 | 6.826 s |
| 5 | 桥接挂载冒烟（真容器七臂） | 7 | 0 | 0 | 0 | 34.04 s |
| 6 | 挂载集结构与守卫否决线（静态） | 42 | 0 | 0 | 0 | 1.781 s |
| 7 | 桩模型＋真 ToolCallingManager 端到端 | 17 | 0 | 0 | 0 | 0.439 s |
| 8 | `tool.config.ToolConfigValidationTest` | 32 | 0 | 0 | 0 | 0.193 s |
| 9 | `tool.config.ToolRetryPolicyTest` | 30 | 0 | 0 | 0 | 0.048 s |
| 10 | 臂1 `@SpringBootTest` 默认容器态 | 7 | 0 | 0 | 0 | 3.509 s |
| 11 | 容器装载臂（`@Nested` 外层壳，0 例） | 0 | 0 | 0 | 0 | 15.70 s |
| 12 | 真库超时副作用取证 | 8 | 0 | 0 | 0 | 7.717 s |
| 13 | `tool.ToolContractConsistencyTest` | 13 | 0 | 0 | 0 | 0.796 s |
| 14 | `tool.ToolFailureClassifierTest` | 76 | 0 | 0 | 0 | 0.138 s |
| 15 | `tool.ToolRetryLoopServiceTest` | 35 | 0 | 0 | 0 | 18.12 s |
| | **合计** | **354** | **0** | **0** | **0** | 01:42 |

## 3. 三个计数口径（必须分列，禁互洗）

| 口径 | 基线（改动前） | 终版（改动后） | 说明 |
|---|---|---|---|
| `@Test` 注解词面 | 226 | 260 | 含 3 处非方法命中（`@TestPropertySource`、2 处 `@TestConfiguration`） |
| 真实 `@Test` 方法 | 223 | **257** | 词面 − 3；本代守卫件贡献 34 枚（`McpBoundaryGuardTest.java`：42899 B / 849 行 / 34 枚） |
| `@ParameterizedTest` | 16 | 16 | 本代未新增参数化 |
| `@Nested` | 1 | 1 | 未变 |
| **surefire 执行数** | **320** | **354** | 参数化展开后的真实执行条数 |

- 本代新增执行 **34** 条（320 → 354 的差值恰为 34，与本代守卫件的 `@Test` 枚数一致，交叉核对通过）。
- 基线 320 由本代**首跑现算**得到（`docs/temp_docs/D55/baseline-full-test.log`，
  206297 B，18:13，exit=0），未复用任何前代数字，符合 §15 第 7 条「禁复用基线数字」。

## 4. 执行顺序上的两次对照跑（过程留痕）

| 次序 | 目的 | 结果 | 日志 |
|---|---|---|---|
| 基线跑（改动前） | 把 U7「本仓测试能否跑通」钉成实测 | 320 例，0F/0E/0S，BUILD SUCCESS，02:11 | `docs/temp_docs/D55/baseline-full-test.log` |
| 守卫择跑 ×4 | 迭代收敛守卫断言 | run1 红 13 → run2 编译错 → run3 红 6 → run4 **34/34 绿** | `docs/temp_docs/D55/guard-first-run.log 与 guard-run2/3/4.log（22677/3988/12195/3273 B）` |
| 终版全量（改动后） | 交付判定 | 354 例，0F/0E/0S，BUILD SUCCESS，01:42 | `docs/evidence/D55/test/full-run-final.log` |

守卫从红到绿的 13→6→0 收敛过程本身就是证据链：它说明每条断言都真的在执行、真的会失败，
而不是写成常量真。其中 3 条红是**守卫把我自己的失实断言拦下来**（见下 §5）。

## 5. 守卫首跑拦下的三条失实断言（本轮方法学收获）

| 断言 | 我原先写的 | 实测 | 结果 |
|---|---|---|---|
| T-M6② | 「父 pom 有 `maven-enforcer-plugin` 版本闸门」 | `enforcer` 命中 **0** | 断言改述为「现状即无闸门」并显式 `assertFalse`，同时新登记 **DEF-03** |
| T-M3⑤ | 「SDK pom 用 `<jakarta.servlet-api.version>6.1.0</...>` 属性形态」 | 实为 `<dependency>` 内 `<version>6.1.0</version>` + `<scope>provided</scope>`（L54-57） | 断言改为按实际文本形态匹配 |
| T-M6⑤⑥ | 「matrix 有 `schema_sha256` 与 `ledgerColumns` 字段，路径在 `docs/frozen/contract/`」 | 该路径不存在；实名 `permission-side-effect-matrix.json` 在 `src/main/resources/tool-catalog/`；两字段均不存在（5 处 `sha256` 全在文本值内） | 判据重设计：走 `catalog.tools[].schemaRef` ↔ 实际件一一对应 + 台账 21 键自洽 |

三条都属「先写理想再倒推」的典型失误。若不跑守卫，它们会以 PASS 的形态进入文档。

## 6. 正向桩与扫描器有效性（§15 第 6 条）

守卫新增两枚正向桩，专门防止「禁词扫描器空转假绿」：

- `T-M1⓪`：同一套扫描 machinery 必须能命中已知词（`DisplayName` ≥10 条）、
  必须能命中构造的他仓路径样本、且不得命中裸注释；
  同时断言主源码枚举 ≥400 件并含已知件名（防根路径拼错导致全盘空扫）。
- `T-M2⓪`：URL 切词逻辑喂一个已知越界 URL 必须被抓到；
  2.x 字样探测必须命中一条、豁免一条规则陈述行。

## 7. 未执行与遗留

| 项 | 状态 | 说明 |
|---|---|---|
| 装载 MCP starter 后的装配行为 | **NOT RUN** | 离线本地仓 0 件；属接入动作 |
| 真实模型端点调用 | **NOT RUN** | 全程 `app.ai.mode=mock` + `api-key=invalid-test-key-not-for-authentication`，零网络 |
| G-05 修复（provider 恰有一枚） | 未做 | 牵连 `MountSetGuardTest` 42 例，超出本轮授权；已用 `assertDoesNotThrow` 钉住现状 |
| DEF-04（mysql 硬编码）修复 | 未做 | 改 pom 属另一条目授权，仅登记 |
---

## 追加段：R02 轮次（缺陷收口后复跑，只追加）

R01 段落的数字与 `test/full-run-final.log`（203761 B／1333 行／01:42）保持有效，作为改动前基线留证。
R02 在完成 P3~P6 收口后**另立新日志件**（不覆盖），结果如下：

```
[INFO] Tests run: 354, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  01:38 min
```

- 原始件：`docs/evidence/D55/test/full-run-r02.log`（203815 B／1336 行）
- 执行数 **354 未变**：R02 只改断言内容、未增删 `@Test`（守卫仍 34 枚，`@Test` 注解 257／词面 260 口径不变）
- 真库臂在驱动升为 9.7.0 后通过：`A10 真库超时副作用取证` 8 例（7.722 s）、`A10/A11/A15 真库三臂` 6 例
- 契约一致性类在 catalog 更正后通过：`ToolContractConsistencyTest` 13 例（0.944 s），其中 C-8 已改为要求与真实模块目录一致
- 构建期 enforcer 在本次跑内实际执行（`enforcer:3.3.0:enforce` 出现于 `D55` 与 `D55_MCP_PAVB` 两段）

R02 过程中出现过一次守卫红（非缺陷，是断言自身失实被抓）：`T-M6②` 原写
`parent.contains("RequireJavaVersion")`，而 pom 内元素名是小写 XML 形态 `<requireJavaVersion>`，
实跑报 `Failures: 1` → 改为按 XML 元素名判定后 34 例全绿。这是本代第三次由守卫拦下「未实测断言」。