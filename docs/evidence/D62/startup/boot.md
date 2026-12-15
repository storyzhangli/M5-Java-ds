# 启动与运行口径（startup／boot）

对象：`D62/D62_MCP_NATIVE`（Spring Boot ＋ Spring AI **1.1.8** ＋ MCP Java SDK **0.18.3**）｜本代零 pom 变更（`C06↔F14`，依赖树 `logs/D62/mvn-18-dep-tree.txt`）

## 1. 环境前置（全部实测）

| 项 | 值 | 备注 |
| --- | --- | --- |
| JDK | `D:\SoftwareInstall\JDK\JDK21`（`JAVA_HOME`） | 仓内无统一版本结论，以本模块 POM 与实跑为准 |
| Maven | `D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd`，一律 `-o`（离线） | **仓根无 `pom.xml`**（`C01↔F01`）→ 必须进模块目录，否则 reactor 找不到工程 |
| 本地仓 | `D:\SoftwareInstall\Apache\repository` | 依赖树禁加 `-q`（否则 `[INFO]` 行全丢，无法核版本） |
| Shell | 仅 PowerShell 7；Bash 工具在本机不可用 | `&&`／`||` 可用（PS7） |
| 编码 | 跑 mvn 前置 `[Console]::OutputEncoding=UTF8` ＋ `MAVEN_OPTS=-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8` | 否则中文断言文案在日志里乱码 |

## 2. 默认回归（不起容器）

```powershell
# Shell: PowerShell
$env:JAVA_HOME='D:\SoftwareInstall\JDK\JDK21'
$env:MAVEN_OPTS='-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8'
[Console]::OutputEncoding=[Text.Encoding]::UTF8
Set-Location 'E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D62\D62_MCP_NATIVE'
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o test `
  2>&1 | Tee-Object -LiteralPath '..\..\logs\D62\mvn-33-final-default.txt'
```

实测（`logs/D62/mvn-33-final-default.txt`）：**`Tests run: 104, Failures: 0, Errors: 0, Skipped: 9`／`BUILD SUCCESS`／exit=0**（`mvn-29` 的 103／8 为 S35 加入前快照，保留不删）。

## 3. 含容器回归（B／D 族）

```powershell
# Shell: PowerShell（门控变量，不置则整族 skip）
$env:D62_BOOT_RUN='true'
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o test `
  2>&1 | Tee-Object -LiteralPath '..\..\logs\D62\mvn-34-final-with-boot.txt'
```

实测（`logs/D62/mvn-34-final-with-boot.txt`）：**`Tests run: 104, Failures: 0, Errors: 0, Skipped: 0`／`BUILD SUCCESS`／exit=0**（含 boot；`mvn-28` 的 103 为 S35 前快照）。

## 4. boot 上下文实际生效配置（`@TestPropertySource` ＋ profile 原文）

| 键 | 值 | 来源／原因 |
| --- | --- | --- |
| profile | `{"tool","mcpclient"}` | `McpTransportCallFlowTest:69` |
| `server.port` | `9090`（`DEFINED_PORT`） | 同上 L71；跑前实测本机监听仅 nacos，无冲突 |
| `spring.ai.mcp.server.enabled` | `true` | 同上 L72 |
| `app.tool.enabled`／`app.access.enabled` | `true`／`true` | 同上 L73-74 |
| `app.ai.mode` | `mock` | 同上 L75（零真实模型外呼，凭据不入日志） |
| `spring.autoconfigure.exclude` | 补全两条：`DeepSeekChatAutoConfiguration`、`McpClientAutoConfiguration` | 同上 L80-82——绕过 DEF-D62-02（profile 单值覆盖主 yml 列表） |
| `app.tool.ledger-path` | `target/d62-boot-ledger.jsonl` | 同上 L84——在册 `application-tool.yml` 值仍指 D61 目录（Δ 残留） |
| `server.servlet` 侧 MCP 端点 | `/api/v1/mcp`，`protocol: STREAMABLE`（`application.yml:47`） | 自注册 servlet（无 webmvc starter） |
| 默认 fail-closed 键 | `app.tool.allow-write=${APP_TOOL_ALLOW_WRITE:false}`（L467）／`model-facing=${APP_TOOL_MODEL_FACING:false}`（L520）／`enabled: ${...:false}` | `C05↔F15`；本代只读不改 |

## 5. 运行副作用与清理（实测）

1. 容器与 surefire 工作目录＝模块根；帧落 `Paths.get("..","..","docs","evidence","D62","demo","frames")`。
2. DB 副作用只限 `two_auth_principal` 的 `two-fixture-%` 行；`@BeforeAll`／`@AfterAll` 各 `purge()` 一次，终态 **0 行**（`verify/db-probe.md`）。
3. 台账写 `target/` 下，随 `mvn clean` 自然消失；`docs/temp_docs/D62/` 与 `logs/D62/` **零删除**（用户明令：临时件不自删）。
4. 进程终判（WMI，`ProcessHandle.info().commandLine()` 在 Windows 恒空）：本代无残留监听；`pid 31232/3664` 属 **one 线** 同名 D62 目录运行，非本任务产物，未清理（`verify/hygiene.md`）。

## 6. 已知启动阻塞与绕法（按踩坑顺序）

| 症状 | 根因 | 本轮处置 |
| --- | --- | --- |
| `API key must be set` 致上下文启动失败 | `application-mcpclient.yml:8` 单值 `exclude` **整体替换**主 yml 列表 | 测试侧补全两条排除；登记 DEF-D62-02（改配置文件未授权） |
| 自写 yml 解析取连接串失败 | 正则把 `jdbc:mysql://…` 切坏 | 改 `@Autowired DataSource` 复用容器凭据（不落明文） |
| `-Dtest=XxxTest` 无匹配报错 | surefire 严格模式 | 附 `-DfailIfNoSpecifiedTests=false` |
| 命令行 `-D` 新键在测试里读不到 | 未进 fork JVM（surefire 有 `systemPropertyVariables` 白名单） | 走在册键；`D62_BOOT_RUN` 用**环境变量**门控 |
| 夹具计数跨例累计 | 静态共享端口计数 | 断言改 delta 式；预算窗口 16 次／60 s（`ToolBudgetPolicy.java:41-51`） |
