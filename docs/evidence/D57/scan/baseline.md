# D57 执行轮 · 基线现扫件（A1/A2 第三时点）

> 采集时点：2026-12-10（Asia/Shanghai），执行轮开工现扫，命令全部本窗口实跑。
> 定位法与判据：任务书 §9 A1/A2；死路 24（一切 git/pom 数字现扫现记）。
> 本件为第三时点（制定轮首扫 → 制定轮复扫 C40 → 本件），与前值逐项对账。

## 一、git 基线（现值）

| 项 | 实测值 | 与 C40 复扫值对账 |
|---|---|---|
| 分支/HEAD | master / `b9df0ee`「D57 项目基础骨架」2026-12-10 11:11:10 +0800 ZhangLi | 一致 |
| porcelain(-unormal) | **0 行** | 一致（执行轮开工前零脏区） |
| tracked 全仓 | 1549（D55 494 / D56 488 / D57 **479**） | 一致 |
| D57 工作区文件 | 480 | 一致 |
| 差集件 | `D57/D57_MCP_Tool_EEQ/docs/temp_docs/D57/tool-ledger.jsonl`（gitignore 命中，不入 others；others --exclude-standard=0） | 一致（Δ8 台账落点在册） |
| core.autocrlf | true | 一致 |
| .gitattributes | **不存在**（全仓） | 一致（L0 跨仓禁词防线在册：凡称本仓存在 .gitattributes 者为跨仓记忆污染） |

## 二、双 pom 对账（A2，blob 级）

| 件 | index blob | index 字节 | 工作区字节 | 判定 |
|---|---|---|---|---|
| `D57/pom.xml` | `b3dd9e38214e0417addf1433ed976eb6878bd187` | 9066 | 9066 | 一致 |
| `D57/D57_MCP_Tool_EEQ/pom.xml` | `46c65793d324e48cac633b617a1447db53bd8ee9` | 14319 | 14319 | 一致 |

本代如需改 pom（预期仅 surefire profile 桥或注释，主源码面零 pom 动作），改后 index 落后工作区属预期脏区，终报登记，禁 `git add`。

## 三、规模与交付目录

- D57 main java **442** / test java **0** / test resources 5 件（application-{draft,e2e,experiment,tool}.yml 等）→「从零建测」定性成立（Δ5）。
- `docs\proj_docs\D57`、`docs\evidence\D57`：本件采集时均不存在 → 执行轮 §10 目录由本窗口新建（九类子目录+文档目录已建）。
- `logs\D57`：原 1 件 `D57-access.log` 12126B mtime 2026-12-10 11:07:40，**未覆盖**；新增件按 `mvn-<动作>-<序号>.log`。
- 端口 9090 采集时零监听（无孤儿 Boot 进程占口）。

## 四、dependency:tree 前态（A3/A5）

`logs\D57\mvn-tree-before-01.log` 首跑 0 字节（`-q` 吞 dependency:tree 的 INFO 级树体——工具用法教训，登记）；
`logs\D57\mvn-tree-before-02.log`（20752B，exit=0）关键行：

```
org.ai.m5.qw:D57_MCP_Tool_EEQ:jar:1.0-SNAPSHOT
[INFO] |  |  +- org.apache.tomcat.embed:tomcat-embed-core:jar:10.1.55:compile
[INFO] +- org.springframework.ai:spring-ai-autoconfigure-mcp-server-common:jar:1.1.8:compile
[INFO] +- org.springframework.ai:spring-ai-starter-mcp-client:jar:1.1.8:compile
[INFO] |  +- org.springframework.ai:spring-ai-autoconfigure-mcp-client-httpclient:jar:1.1.8:compile
[INFO] |  +- org.springframework.ai:spring-ai-mcp:jar:1.1.8:compile
[INFO] |  |  \- io.modelcontextprotocol.sdk:mcp:jar:0.18.3:compile
[INFO] |  |     \- io.modelcontextprotocol.sdk:mcp-core:jar:0.18.3:compile
[INFO] |  \- org.springframework.ai:spring-ai-mcp-annotations:jar:1.1.8:compile
```

- **A5 答案**：servlet API 经 `tomcat-embed-core:10.1.55` 于 compile 面在位 → `jakarta.servlet-api` **无需显式补声明**，裁决一「零新增依赖」直接成立，§11 补件预案不启用。
- MCP 系 2 枚（starter-mcp-server 在位未用于依赖树？树中可见 server-common；starter-mcp-server 未在模块直接依赖行——以 F14/C32 构件矩阵为构件面证据，树面以本件为准：server 自动装配件在 compile 树，webmvc 系零出现）。

## 五、库面探测（U10 处置）

- `D:\SoftwareInstall\MySQL\MySQL Server 8.4\bin\mysql.exe` 路径不存在（D57-02 指南他线路径，登记失效）。
- 实机服务：`MySQL970` Running，客户端 `E:\SoftwareInstall\CyberSecurity\Mysql\mysql-commercial-9.7.0-winx64\bin\mysql.exe`。
- CLI `root` 空密码连 127.0.0.1:3306 → **ERROR 1045 (using password: NO)** → ai_db 凭据面在本机 CLI 口径不可达；`logs\D57\D57-access.log` 的 Hikari 起停不构成连接成功铁证。
- 处置：D-05 甲（真库正向臂）判 **BLOCKED-实测**（1045 为实连证据）；正向臂按 D-05 乙 fixture（@Primary 替换 `EquipmentQueryPort`/`PrincipalRepository` 数据面，机制面零绕过）。启动冒烟态的 DB 可达性以 tool profile 启动臂再复核（若 DataSource 初始化失败将如实登记）。

## 六、A4 javap 签名复核（执行窗口复现，非制定轮转引）

| 类 | 关键实测（`javap -cp mcp-core-0.18.3.jar`） |
|---|---|
| `HttpServletStreamableServerTransportProvider` | `extends jakarta.servlet.http.HttpServlet implements McpStreamableServerTransportProvider`；`builder()`；`closeGracefully()/destroy()/responseError()` |
| 其 `Builder` | `jsonMapper(McpJsonMapper)`、`mcpEndpoint(String)`、`disallowDelete(boolean)`、**`contextExtractor(McpTransportContextExtractor<HttpServletRequest>)`**、`keepAliveInterval(Duration)`、`securityValidator(ServerTransportSecurityValidator)`、`build()` |
| `McpServer` | `sync(McpStreamableServerTransportProvider)` → `StreamableSyncSpecification` |
| `SyncSpecification` | `serverInfo(String,String)`、`instructions(String)`、`tool(Tool, BiFunction<McpSyncServerExchange,Map,CallToolResult>)`、`tools(SyncToolSpecification...)`、`strictToolNameValidation(boolean)`、`requestTimeout(Duration)`、`capabilities(...)`、`build()` |
| `McpSchema$Tool$Builder` | `inputSchema(McpJsonMapper,String)`（原文串重载）与 `inputSchema(JsonSchema)`、`annotations(ToolAnnotations)` |
| `McpSchema$ToolAnnotations` | 6 参 ctor（String,Boolean×5） |
| `McpSchema$CallToolResult` | `(List<Content>,Boolean)` 等 4 ctor；`content()/isError()/structuredContent()` |
| `McpSchema$TextContent` | `(String)` 单参 ctor 在位 |
| `McpSyncServerExchange` | `transportContext():McpTransportContext` |
| `McpTransportContext` | `KEY/EMPTY/create(Map<String,Object>)/get(String)` |
| `McpTransportContextExtractor<T>` | `McpTransportContext extract(T)` 单方法接口 |
| `DefaultServerTransportSecurityValidator$Builder` | `allowedOrigin(s)/allowedHost(s)/build()` |
| `ServletRegistrationBean`（spring-boot-3.5.16） | `ctor(T, String...)`、`setUrlMappings/addUrlMappings/setLoadOnStartup` |

实物补充（本窗口读码）：`AuthContextHolder.restore(null)`=remove（L34-40）；`AuthContext` 5 组件 record（userId,tenantId,deptId,deviceScopes,role）；`ToolInvokeService.buildContext` L883-892 仅读 ThreadLocal（**U3 答案：请求对象无内嵌上下文分支，bridge 只需 restore**）；`mapAuthDeniedCode` L897-906（ROLE 仅 query_ticket 通道→设备工具 DENIED_ROLE 实调不可达，登记）；L655-661 码→态映射表在册；`HistorySessionEquipmentFactReader` L37-39 history 缺席=DataUnavailable（KP4）；`ToolProperties` L21 default 3000（第三处 3000 之家）。

## 七、主 yml 键位现复（第三时点）

L43-75 MCP 键块逐键行号与 F07/C13 一致：enabled false(L45)/stdio false(L46)/protocol STREAMABLE(L47)/name `d57-local-status-server`(L48)/version 1.0.0(L49)/type SYNC(L50)/request-timeout 3s(L51)/annotation-scanner.enabled false(L52-53)/tool-callback-converter false(L56)；client 五键+connections {}(L74-75)；L6 port 9090；L415 app.access.enabled false；L456 app.tool.enabled false；L511 model-facing false。server.name 双锁位 = yml L48 + `LocalStatusTool.java:32`（引用位 `McpStdioServerMain.java:44`、L89 出参）。
