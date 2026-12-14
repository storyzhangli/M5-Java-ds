# D61 跨代回归与还原复验（A21／I14 四段规程）

> 规程（线级 §5.1 §4.5／I14）：**跑前基线（逐件 SHA256 manifest）→ 跑后归档＋逐件 SHA → 还原 → 复验改动 0**。
> 执行件：`docs\temp_docs\D61\cross-gen-regress.ps1`（后台单轮完成）；原始输出：`docs\temp_docs\D61\crossgen-result.json`＋`logs\mvn-run-15…18-crossgen-D{57,58,59,60}.log`
> 结论：**四代全绿、exit 0、前代树改动 0**（`FileChangesAfterRun=0`），未触发还原步骤（因无改动）。

## 1. 四代实测结果（现算，非手抄）

| 代际 | 模块（父 POM `<modules>` 定位） | exit | 耗时 | `Tests run` | Failures | Errors | Skipped | 测试类文件数 | `@Test` 数 | 测试源码行数 | 类计数 | 跑后文件改动 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| **D57** | `D57_MCP_Tool_EEQ` | 0 | 59s | **55** | 0 | 0 | 0 | 6 | 55 | 1509 | 5 | **0** |
| **D58** | `D58_MCP_RPTB` | 0 | 18s | **92** | 0 | 0 | **6** | 15 | 92 | 2297 | 12 | **0** |
| **D59** | `D59_MCP_CI` | 0 | 98s | **60** | 0 | 0 | **6** | 13 | 60 | 1736 | 10 | **0** |
| **D60** | `D60_MCP_IAATB` | 0 | 57s | **112** | 0 | 0 | **25** | 7 | 112 | 2768 | 7 | **0** |

统计口径：
- `Tests run`＝surefire 套件汇总行（`SuiteSummary` 原文，见 §3）。
- 测试类文件数＝`src/test/java/**/*.java` 计数（含支撑类）；`@Test` 数＝注解命中计数 → **两者不同口径不可互换**（D57：6 文件／5 `@Test` 类＝1 件支撑类）。
- 类计数＝出现于 surefire 报告的不同测试类名数（D58：15 文件／12 类＝3 件支撑类；D59：13 文件／10 类＝3 件）。
- Skipped：D58／D59 各 6、D60 25，均为**前代在册门控**（真库/真模型/真进程臂），非本代引入。

## 2. 与前代在册的差异（Δ 登记）

| 项 | 本代现扫 | 前代在册 | 判定 |
|---|---|---|---|
| **D60 `@Test` 数** | **112**（7 文件／2768 行） | **114** | **Δ 登记**：依"实测优先于在册"以 112 为准；建议后代刷新 D60 在册数（**不回改前代证据件**，I14 前代证据不可变）。已同时登记 `verify\adjudication-pending.md` A-7 |
| D61 骨架 vs D60 语义差异 | SEMANTIC=**2**（且均为本代授权面内 `AuthContextFilter`／`McpClientBridgeConfiguration`）；IDENTICAL=465／COMMENT_ONLY=1／IMPORT_ONLY=16 | 前代"18 排版差异" | 前代**"0 语义差异"口径复证成立**；本代指出前代把同包 import 计入排版差异属**分类不严**（`scan\skeleton-vs-d60.md`） |
| 前代树写盘 | 0 件 | — | 无需还原；还原步骤按规程**条件式跳过**并留痕 |

## 3. 原始汇总行（逐字）

```
D57: [INFO] Tests run: 55, Failures: 0, Errors: 0, Skipped: 0
D58: [INFO] Tests run: 92, Failures: 0, Errors: 0, Skipped: 6
D59: [INFO] Tests run: 60, Failures: 0, Errors: 0, Skipped: 6
D60: [INFO] Tests run: 112, Failures: 0, Errors: 0, Skipped: 25
```

## 4. 结论与边界

1. **本代对前代零污染**：四代跑前后逐件 SHA256 对账，`FileChangesAfterRun=0`（`crossgen-result.json` 的 `ChangedFiles` 字段为空串）。
2. **本代自身改动面**（同轮复证）：`git diff --name-only` = **3 件**（`AuthContextFilter.java`／`McpClientBridgeConfiguration.java`／`application-mcpclient.yml`），未授权面（`ToolRegistrationGuard`／`tool-catalog\**`／三封闭枚举／`McpToolResultMapper`／`ToolInvokeService`／`pom.xml`）命中 **0**；新增未跟踪：`McpClientHealthProbe.java`＋`src/test/java/`＋`docs/evidence/D61/`。
3. **边界**：跨代回归采 `-o` 离线、各代自身 `mvn test`（未跑各代 IT 门控臂）→ 前代门控关闭的臂仍是前代在册 `NOT RUN`，本代不代为执行、不代为改判。
4. **未验证项**：未做四代**并发**跑测（同端口冲突面）；D61 端口 9090 演练前后 listen 数均 0，四代各自使用既有测试端口，未逐项记录。

## 5. 复跑

```powershell
& pwsh -NoProfile -ExecutionPolicy Bypass -File "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\temp_docs\D61\cross-gen-regress.ps1"
# 注意：必须用 pwsh（7）。用 powershell（5.1）会按 GBK 读 UTF-8 无 BOM 脚本致解析崩（§11 死路在册）
```
