# D62-A1｜基线复扫（执行轮现扫，非沿用制定轮）

统计口径：全部数字由本轮 PowerShell 命令现算，扫描时点在执行轮改造**之后**，并单列改造前基线（改造前基线取自制定轮 `D62-taskbook-scan-facts.md`，本轮以 `git status` 差异反向核验）。

## 1. 仓库与模块定位

| 项 | 实测值 | 取证方式 |
|---|---|---|
| 仓根 | `E:\AI\project\AI-Learning-two-lp\M5-Java-ds` | 用户给定 |
| 模块根 | `D62\D62_MCP_NATIVE`（包根 `com.zl.d62`） | `Get-ChildItem` |
| 仓根 `pom.xml` 存在 | **否** → mvn 必须 `Push-Location` 进模块目录执行 | `Test-Path` |
| 模块 `pom.xml` 行数 | 292 行 | 现扫 |
| Maven 坐标 | `org.ai.m5ds.qw:D62_MCP_NATIVE:jar:1.0-SNAPSHOT` | `mvn -o dependency:tree` 首行 |
| HEAD | `ee55359 D62 项目基础骨架`（2026-12-15 12:13） | `git log --oneline -1` |
| 工作区起点差异（tracked） | 0 行 | `git status --porcelain` |

## 2. 规模口径（区分文件数／类数／测试注解数／执行数）

| 口径 | 改造前（骨架 HEAD 时点） | 改造后（本轮现扫） | 差 |
|---|---|---|---|
| `src/main/java/*.java` 文件数 | 454 | **456** | +2（`CatalogMcpToolSpecFactory.java` 与后补的 `McpErrorBodySanitizingServlet.java`；本表首扫时点为 +1，终扫值见下行注） |
| `src/main/resources` 文件数 | 31 | 31 | 0（D-11 甲：未增删配置资源） |
| `com.zl.d62.mcp` 包件数 | 13 | **15** | +2（同上；Z 族 `coverageIsNonEmpty` 断言值即 15） |
| `com.zl.d62.tool` 包件数（含子包） | 88 | 88 | 0 |
| `src/test/java/*.java` 文件数 | 0 | **8**（6 测试类 + 1 harness + 1 fixture） | +8 |
| 测试注解数 | 0 | **87**（**83 `@Test` ＋ 4 `@ParameterizedTest`**，终扫逐件分扫） | 现扫 |
| 测试实际执行数 | 0 | **104**（`mvn-34-final-with-boot.txt` surefire 汇总；默认跑 104 含 9 skip） | 见 `test/regression-full.md` |

零命中登记：改造前 `@Test` 命中数为 0（骨架自带 main 源码 454 件无一为测试件），非扫描失败——`src/test/java` 目录当时不存在。

## 3. 版本基线（依赖树实测，未做任何 pom 修改）

`mvn -o dependency:tree`（日志 `logs\D62\mvn-18-dep-tree.txt`，BUILD SUCCESS）：

| 依赖 | 实测版本 | 备注 |
|---|---|---|
| `org.springframework.ai:spring-ai-*`（全部） | **1.1.8** | 与项目基线一致 |
| `io.modelcontextprotocol.sdk:mcp` | **0.18.3** | 经 `spring-ai-mcp:1.1.8` 传递 |
| `io.modelcontextprotocol.sdk:mcp-core` | **0.18.3** | `HttpServletStreamableServerTransportProvider` 所在件 |
| `io.modelcontextprotocol.sdk:mcp-json-jackson2` | **0.18.3** | 经 `spring-ai-client-chat` 传递 |
| `org.springaicommunity:mcp-annotations` | 0.9.0 | 经 `spring-ai-mcp-annotations` 传递 |
| `spring-webmvc` | 6.2.19 | Boot 3.5.16 体系内 |
| `tomcat-embed-core` | 10.1.55 | 同上 |
| `jackson-databind` | 2.21.4 | 同上 |
| JDK | 21.0.7（`JAVA_HOME=D:\SoftwareInstall\JDK\JDK21`） | 环境实测 |

MCP 侧 pom 声明现扫（`pom.xml`）：L177 `spring-ai-autoconfigure-mcp-server-common`、L181 `spring-ai-starter-mcp-client`；L167-170 注释记录 D-02 乙案（离线仓无 `starter-mcp-server-webmvc`，故 server 侧只引 autoconfig-common，传输由本代 SDK Servlet 面自注册）。**本轮零 pom 变更**（见 `git/head-before-after.md`）。

## 4. 真库基线

| 项 | 值 | 口径 |
|---|---|---|
| 服务器版本 | MySQL **9.7.0-commercial** | 本轮探针实测，见 `verify/db-probe.md` |
| `ai_db` 表数 | **55** | 同上（制定轮为沿用 D60 在册值，本代已改实测） |
| `two_auth_principal` | 存在，9 列 2 索引，0 行 | 同上 |
| `two-fixture-` 前缀表 | 0 | 同上 |

## 5. 无法确认项

- 骨架 456 件主源码（终扫值）的**逐件业务正确性**不在本轮范围（本轮只改 MCP 工具面），未做全量代码审查。
- `pom.xml` 未跑 `effective-pom`（父级 BOM 继承细节）；版本结论以上表依赖树实测为准。
