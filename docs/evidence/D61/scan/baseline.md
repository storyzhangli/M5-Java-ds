# D61 A1｜基线复测与 F01–F03 对账

- 采集时间：2026-12-14（执行轮）；命令均为本机现跑，Shell＝PowerShell 7.6.4。
- 作用域：仅 `M5-Java-ds\D61\D61_MCP_FATT`（线级规则 §0.2：默认只扫目标代际；跨代读取限 §15 验收 14 所需的前代 `src/test`）。

## 1. Git 与工作区基线

| 项 | 实测值 | 命令 |
|---|---|---|
| 分支 | `master` | `git rev-parse --abbrev-ref HEAD` |
| HEAD | `f719383 2026-12-14 10:30:48 +0800 D61 项目基础骨架` | `git log -1 --format='%h %ad %s' --date=iso` |
| D61 受控文件数 | **492** | `git ls-files D61/*` 计数 |
| 开工前 porcelain | 0 行（干净） | `git status --porcelain` |
| 收工 porcelain | 6 行（归属见 `git\predecessor-diff.md`） | 同上 |

## 2. 规模与包分布（`src/main/java/com/zl/d61`，现扫）

| 口径 | 数值 |
|---|---|
| main java 文件数 | **454**（含根主类 1 ＋ 22 个包目录） |
| `src/test/java` 文件数（收工态） | 14 ＝ 11 个 `*Test`/`*IT` ＋ 3 个支撑件 |
| `@Test` 注解数 | **138**（11 件之和） |
| 测试源码行数 | 4097 |
| `src/test/resources` 文件数 | 6（含 `application-mcpclient.yml`／`application-e2e.yml` 等；**无 `logback-test.xml`**） |

包分布（java 件数）：`knowledge=144｜tool=88｜prompt=24｜rerank=24｜rag=21｜experiment=18｜history=15｜hybrid=15｜equipment=12｜access=11｜e2e=11｜model=9｜service=9｜config=7｜logging=6｜conversation=6｜dto=5｜two=6｜common=4｜observability=3｜controller=2｜mcp=13｜根直属=1`。

**MCP 主题包 `com.zl.d61.mcp` 现值 13 件**（前代在册 12 ＋ 本代新增 `McpClientHealthProbe.java`）：
`EquipmentStatusMcpTool／LocalStatusTool／McpAuthContextBridge／McpClientBridgeConfiguration／McpClientHealthProbe／McpPromptArgumentPolicy／McpPromptRegistrationConfiguration／McpResourceBoundary／McpResourceRegistrationConfiguration／McpServerTransportConfiguration／McpStdioServerMain／McpToolBundle／McpToolResultMapper`。

## 3. 环境基线（现测）

| 项 | 实测 |
|---|---|
| JDK | `D:\SoftwareInstall\JDK\JDK21`（21.0.7），`java/javap/jar` 同名工具链 |
| Maven | `D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16`（3.9.16），一律 `-o` 离线 |
| 本地仓 | `D:\SoftwareInstall\Apache\repository` |
| MCP Java SDK | `io.modelcontextprotocol.sdk:mcp-core:0.18.3`（`jar tf` 实物核对） |
| Spring Boot／Spring AI | 3.5.16／1.1.8（模块 POM 现读） |
| MySQL 3306／Redis 6379 | 开工即在监听（`Get-NetTCPConnection`） |
| 9090 端口 | 开工前 listen 数 0；演练轮（`DEFINED_PORT`）结束后复测 listen 数 **0**（§7 要求前后各测一次） |

## 4. 与任务书 F01–F03 对账（Δ 登记）

| 任务书在册 | 本代实测 | 判定 |
|---|---|---|
| F01 模块坐标 `D61\D61_MCP_FATT`、包根 `com.zl.d61` | 一致 | 一致 |
| F02 main java 453 | **454** | Δ：差 1 件＝本代新增 `McpClientHealthProbe.java`（授权内） |
| F03 `test java 0／@Test 0` | 收工态 14 件／138 枚 | Δ：本代测试族建设结果，非漂移 |
| HEAD `f719383` | 一致 | 一致 |

> 编译基线复测：`mvn -o compile` → **PASS 28.7 s**（`logs\mvn-run-01-compile-baseline.log`），基线可用后方进入改动面。

---

## 追加段（run-19 后，只追加不复写）

| 项 | 上表口径（改动前） | run-19 终态 | 归因 |
|---|---|---|---|
| 测试源码行数 | 4097 | **4101** | 卫生改造：`AuthContextFilterRejectSplitTest`（＋2 行常量与注释、哨兵改拼装）、`McpErrorSurfaceTest`（＋4 行盘符根常量，禁词面扩 E／D／C）、`McpHealthThreeStatesTest`（`DRIVE_ROOTS` 常量＋弱 `&&` 断言拆为分立断言） |
| `@Test` 数 | 138 | **138**（不变） | 本段只改断言形态，未增删用例 |
| 套件结果 | 129（run-10，未含 drill） | **138／F 0／E 0／S 0**（run-19 合并轮） | 11 类＋`E2eFaultDrillIT` 同 JVM |
| 台账 | 109 行（run-12） | **109 行**（run-19 重生成，102 PASS／6 FAIL→DEF／1 NOT RUN） | 行数不变，内容按终态断言刷新 |