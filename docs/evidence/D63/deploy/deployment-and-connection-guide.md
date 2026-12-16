# MCP v5 部署与连接说明（交付物④）

适用：`E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D63\D63_MCP_PA`（Spring Boot 3.5.16／Spring AI 1.1.8／MCP Java SDK 0.18.3）。
本文所有键名、端口、枚举值均为 2026-12-16 现读实码与实测帧，**未套用 Spring AI 2.x 文档**。

## 一、运行前置

| 项 | 值 | 来源 |
| --- | --- | --- |
| JDK | 21（本机 21.0.7） | `D:\SoftwareInstall\JDK\JDK21` |
| Maven | 3.9.16，**必须进模块目录执行**（仓根无 `pom.xml`） | `D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd` |
| 本地仓库 | `D:\SoftwareInstall\Apache\repository` | 离线 `-o` 可用 |
| 服务端口 | `server.port=9090`（写面测试上下文另占 9091） | `application.yml`／测试 profile |
| MCP 端点 | `POST /api/v1/mcp`（STREAMABLE 单端点） | `McpServerTransportConfiguration.MCP_ENDPOINT` |
| 数据库 | MySQL（`MYSQL_USER`／`MYSQL_PASSWORD` 经环境变量注入） | `application.yml` L16-17 注释 |
| Shell | 仅 PowerShell 7（本机无 Bash） | 环境实测 |

编码前置（跑批前必设，否则中文断言文本乱码）：

```powershell
# PowerShell 7
[Console]::OutputEncoding=[Text.Encoding]::UTF8
$env:MAVEN_OPTS='-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8'
```

## 二、传输形态（1.1.8 的真实装配路径）

| 事实 | 说明 |
| --- | --- |
| **没有** `spring-ai-starter-mcp-server-webmvc` | 依赖树实测无此件；server 侧只引 `spring-ai-autoconfigure-mcp-server-common` |
| 传输由 SDK 提供 | `HttpServletStreamableServerTransportProvider`（servlet 形态，非 WebFlux） |
| 由本代自注册 servlet | `McpServerTransportConfiguration` 产出 `d63McpServletTransport`／`d63McpServletRegistration`，urlPattern 与 `MCP_ENDPOINT` 同源 |
| `ServerProtocol` 枚举 | `SSE`／`STREAMABLE`／`STATELESS`——**没有 STDIO**，故 `spring.ai.mcp.server.stdio` 与 protocol 键是两回事 |
| STDIO 面 | 仅 `McpStdioServerMain`（55 行独立 main），不走 Boot 容器，`NOT RUN` |

```mermaid
graph TD
  A["spring.ai.mcp.server.* 键"] --> B["McpServerTransportConfiguration 手工装配"]
  B --> C["SDK HttpServletStreamableServerTransportProvider"]
  C --> D["截击包装 Servlet"]
  D --> E["容器 9090 /api/v1/mcp"]
```

## 三、基线态与开态

主 yml 基线（L43-70）为**双关**：`spring.ai.mcp.server.enabled=false`、`spring.ai.mcp.client.enabled=false`。
即：**默认部署不暴露 MCP 端点**（对未声明端点的 POST 返回 `-32601` 稳定体）。

开态最小覆盖集（三键 AND，`ToolCatalog`／装配件各自复核）：

```yaml
# 命令行或 profile 覆盖示例
spring.ai.mcp.server.enabled: true
app.tool.enabled: true
app.access.enabled: true
app.mcp.exposure.enabled: true        # 暴露面总闸
app.mcp.exposure.resources: false     # 资源面基线 OFF
app.mcp.exposure.prompts: false       # prompt 面基线 OFF
spring.ai.mcp.server.capabilities.resource: false   # 与上两键同向，供截击层判定
spring.ai.mcp.server.capabilities.prompt: false
spring.ai.mcp.server.capabilities.completion: false
```

能力面组合的后果矩阵（实测，V5-B/G 族 42 例）：

| resource | prompt | completion | 对应方法族行为 |
| --- | --- | --- | --- |
| false | false | false | `resources/*`、`prompts/*`、`completion/complete` → `-32601 "method not found: capability not declared"`，5–7ms |
| true（仅单面） | — | — | 该面进入 SDK 分发；其余面仍按上表拒绝 |
| — | — | — | `tools/*` 恒开（`capabilities.tool=true`） |

## 四、客户端连接参数

| 参数 | 值 | 备注 |
| --- | --- | --- |
| URL | `http://127.0.0.1:9090/api/v1/mcp` | 尾部加 `/` 或别名不构成绕过 |
| `Authorization` | `Bearer <token>` | 仅服务端消费其 sha256；无/错凭据 → `401` |
| `Accept` | `application/json, text/event-stream` | STREAMABLE 需要 |
| `Content-Type` | `application/json` | JSON-RPC 2.0 单帧 |
| `Mcp-Session-Id` | 由 `initialize` 响应头下发，后续请求回带 | 无会话号的非 initialize 请求 → `400 / -32600 "Missing session ID"` |
| `protocolVersion` | `2025-06-18` | 响应回显同值；若由 SDK 默认发起则为 `2025-11-25` |

握手最小帧（实测 `frames/01-initialize.json`，198B）：

```json
{"jsonrpc":"2.0","id":"1","method":"initialize",
 "params":{"protocolVersion":"2025-06-18","capabilities":{},
 "clientInfo":{"name":"d63-raw-probe","version":"1.0.0"}}}
```

响应要点（勿假设）：**结果中无 `instructions` 字段**——`serverInfo` 只有
`{name:"d63-equipment-status-server",version:"1.0.0"}`，`capabilities` 只有
`{logging:{},tools:{listChanged:true}}`（Δ-D63-02：前代说明件的 instructions 属"声明未接线"）。

带旧会话号 + 空 params 的 initialize 会被判 `-32600`，故重连必须发**无会话号**的裸 initialize
（`frames/35b-initialize-passthrough.json` vs `frames/36-initialize-parity.json` 对照）。

## 五、鉴权与身份轴

```mermaid
graph TD
  A["请求头 Bearer"] --> B["AuthContextFilter order 2"]
  B -->|"命中 two_auth_principal 且 enabled"| C["AuthContext 建立 + 属性下传"]
  B -->|"未知或禁用"| D["AUTH_FORBIDDEN -> 401 -32001"]
  C --> E["McpAuthContextBridge 抽取到 transportContext"]
  E --> F["handler restoreFrom -> service.invoke -> finally clear"]
```

三条纪律（越界即被拒，均有真帧）：

1. 模型／调用方**不能在 args 里自报身份**（`userId`／`role`／`tenantId`）：
   schema `additionalProperties=false` → `TOOL_ARGS_UNKNOWN_FIELD`（`frames/08-self-declared-identity.json` 双面同帧）。
2. 身份轴以服务端为准：`frames/53-identity-axis.json` 实测
   `{"actorUserIdAuthority":"server-side","tenantIdSha8":"d5e815fd","rows":1}`。
3. 越权与不存在的应答同型（防枚举）：详情引用非本人 → `TOOL_DENIED_SCOPE`
   （`frames/42b-detail-alien-owner.json`），与"不存在"同 text 同 `isError=true`。

## 六、运行期观测

| 观测点 | 位置／键 | 说明 |
| --- | --- | --- |
| 访问日志 | `logs/D63/D63-access.log`（本轮 876522B） | logback 已随代次改指 D63（DEC-04 乙） |
| 工具台账 | `docs/temp_docs/D63/tool-ledger.jsonl`、`tool-exec-record.jsonl` | profile 侧两键已改 D63（DEC-05 乙）；主 yml 的 rerank／exec-record 两键仍指 D61（DEF-D63-05） |
| 注册自证日志 | `d63_mcp_write_tool_excluded`、`d63_mcp_undeclared_method_intercepted` | 后者带 `method`／三能力键值 |
| 健康探针 | `McpClientHealthProbe.inspect(...)` 四态 | 实测枚举 `NEVER_CONNECTED`／`HANDED_BUT_DEAD`／`ALIVE`／`ABSENT`（**非**任务书写的 NOT_HANDSHAKED／HANDSHAKED，DEF-D63-01） |
| 路由判别 | **不可用状态码** | 未映射路径经 `GlobalExceptionHandler:185-186` 以 HTTP 200＋信封兜底（DEF-D63-03）；判据须看应答是否为 JSON-RPC 帧 |

## 七、故障速查

| 现象 | 真因 | 处置 |
| --- | --- | --- |
| POST `/api/v1/mcp` 返回 `-32601` | server 侧基线关态 | 按 §三 开态覆盖 |
| `401 identity rejected: AUTH_*` | 凭据未入 `two_auth_principal` 或 `enabled≠1` | 核对身份表；测试夹具令牌为 `two-fixture-` 前缀 |
| `400 Missing session ID` | 未带 `Mcp-Session-Id` 或用了旧会话号发 initialize | 先裸 initialize 取新会话号 |
| `resources/list` 挂起（10s） | 未部署截击层（即 D62 形态） | 升级到本轮 servlet（`9c47b0cf99192b2d…` 指纹） |
| `-32602 Unknown tool: create_ticket_draft` | 写面按设计不暴露 | 走 HTTP `/api/v1/tools/invoke` 且需 `allow-write=true` |
| 跑批 boot 类被 skip（31 skip） | 未设 `D63_BOOT_RUN=true` | 见 §八 |
| `MYSQL_PASSWORD` 为空导致连不上库 | 未从用户级环境变量取 | `$env:MYSQL_PASSWORD=[Environment]::GetEnvironmentVariable('MYSQL_PASSWORD','User')` |

## 八、验收复现命令

```powershell
# PowerShell 7；仓根无 pom，必须进模块目录
Set-Location 'E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D63\D63_MCP_PA'
[Console]::OutputEncoding=[Text.Encoding]::UTF8
$env:MAVEN_OPTS='-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8'
$mvn='D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd'

# 1) 默认轮（可复现交付态，boot 类 skip 31）
& $mvn -o test 2>&1 | Tee-Object -FilePath '..\..\logs\D63\verify-default.txt'

# 2) 全量轮（真容器 9090+9091 + 真库，198 例 0 skip）
$env:D63_BOOT_RUN='true'
$env:MYSQL_PASSWORD=[Environment]::GetEnvironmentVariable('MYSQL_PASSWORD','User')
& $mvn -o test 2>&1 | Tee-Object -FilePath '..\..\logs\D63\verify-boot.txt'
Remove-Item Env:D63_BOOT_RUN
```

跑批前自检：9090／9091 空闲；写库臂会自建并归零 `two-fixture-` 前缀草稿行（前后对账见
`verify/db-probe-*.txt`）。跑批后：`git status --porcelain` 只应出现授权改动集。

## 九、依赖与已知代次残留（部署前须知）

| 项 | 状态 |
| --- | --- |
| Spring AI 全系 1.1.8／`mcp-annotations` 0.9.0／Jackson 2.21.4／Reactor 3.7.19 | 现测 |
| **无** `spring-ai-starter-mcp-server-webmvc` | 现测（勿按 2.x 指南补该件） |
| surefire 桥接键名仍为 `D61_E2E_RUN`／`D61_E2E_DRILL`／`mcp.subprocess.run` | DEF-D63-05（未授权改；命令行 `-Dd63.*` 经 `systemPropertyVariables` 映射后传入 fork JVM） |
| `pdfbox.fontcache` 指 `docs/temp_docs/D61/pdfbox-cache` | DEF-D63-05 |
| `tool-catalog.json` 的 `"module":"D61/D61_MCP_RPTB"`、`"ledgerFile":"docs/temp_docs/D61/tool-ledger.jsonl"` | DEF-D63-05 |
| 主 yml `D61_SYNC_RETRY_ENABLED`／`D61_FAULT_INJECTION_*`／rerank 与 exec-record 落点 | DEF-D63-05 |
