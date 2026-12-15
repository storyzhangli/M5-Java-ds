# ADR-D62-01 MCP 工具暴露面与泛化工件形制

日期：2026-12-15｜状态：**已采纳（执行轮实测后复证）**｜关联裁决：D-01 乙、D-02 甲、D-03 甲、D-04 甲、D-05 甲

## 1. 背景

`D61/D61_MCP_FATT` 的 MCP server 面只有 **1 枚** `SyncToolSpecification`，由 `EquipmentStatusMcpTool.java` 以硬编码方式装配（工具名／描述／schema／handler 全部写死在件内），注册口为 `McpServerTransportConfiguration` 内 `List.of(单枚)`。

本代需求是把 **MCP 接入主业务工具集**，且**不得在 MCP Server 内再写一套工单／知识逻辑**（I2／I6 红线）。因此必须回答三问：server 面暴露哪些工具、这些工具的规格从哪里来、执行时走哪条链。

矛盾点扫描（`scan/a1-baseline-scan.md`、`scan/a3-skeleton-diff.md`）：

- 主业务工具集（catalog 面）在册 **7 枚**，其中 `create_ticket_draft` 为写语义（`R4_WRITE_SCOPED`／`DB_WRITE`）；
- D61 在册 MCP 暴露 **1 枚**；D60 的 client 白名单 **1 枚**；三者数量互不相等；
- 若沿用"一枚枚硬编码"，六枚工具的规格会在 catalog、MCP 工厂、client 白名单三处各存一份副本 → 改契约忘改副本即出现"schema 已改、server 描述仍写死旧文案"类缺陷（D61 轮 DEF-D61-04 同类）。

## 2. 备选方案

| 方案 | 内容 | 评估 |
| --- | --- | --- |
| **甲** | server 面逐枚硬编码 6 个 spec 件 | 规格三处副本，与 I2／I6 冲突；D61 缺陷可复现路径；否 |
| **乙（采纳）** | 新建泛化工件 `CatalogMcpToolSpecFactory`，规格全部从 `ToolCatalog` 契约取，handler 只做"恢复身份 → 调 `ToolExecutionPipeline` → 映射结果"三段 | 零业务逻辑、零字面量；装配期即可判定暴露集；否→是 |
| **丙** | MCP server 再调原生 HTTP 端点（`localhost:9090/api/v1/tools/...`） | 身份／trace 需跨进程重投，多一跳且绕开管线内闸；否 |
| **丁** | 只改 client 白名单不动 server 暴露面 | 交付物②"可演示 MCP 调用流程"无载体；否 |

传输承载另有三案（D-02）：**甲（采纳）**＝沿用 SDK `HttpServletStreamableServerTransportProvider` 自注册 servlet，依赖树实扫**无** `spring-ai-starter-mcp-server-webmvc`；乙＝补 webmvc starter（触零 pom 变更红线）；丙＝换 stdio。

## 3. 决策与实现约束

采纳乙＋D-02 甲，本代实装形制（`src/main/java/com/zl/d62/mcp/CatalogMcpToolSpecFactory.java`，11264 B／210 行）：

1. **`EXPOSED_TOOLS` 封闭只读常量集（6 枚，实扫 `demo/frames/03-tools-list.json`）**：`get_device_status`／`get_spare_part_stock`／`get_ticket_detail`／`query_spare_part`／`query_ticket`／`search_fault_manual`；写面 `create_ticket_draft`（catalog 实测 `R4_WRITE_SCOPED`／`DB_WRITE`）**不在集内**，且 `supports(ToolRiskLevel)` **只放行 R1／R2 两档**，把风险档判定由"运行期闸"提升为"**装配期结构不变量**"——R3／R4 进入暴露集即在装配期抛异常，不是靠调用时的 if 拦截。
2. **逐字段取契约**：`name`／`description`／`inputSchema` 全部来自 `ToolCatalog` 条目；schema 原文与 classpath 内 `schema/*.json` 做 **sha256 对账**（防"两处 schema 漂移"，X22 实测三值同摘要）。
3. **handler 三段式且件内零状态**：严格 `restoreFrom → invoke → toCallToolResult`，`finally` 内 `clear`；件内不保存任何可变字段、不含业务码字面量（Z 族静态扫描守卫"新文件必须被看见"：`coverageIsNonEmpty` 断言 `mcp` 包件数 **15**，新增件未登记即红）。
4. **不新增第二执行链**（Z 族 4 道守卫）：工厂→`ToolInvokeService`／`ToolExecutionPipeline` 为**唯一依赖边**；`grep` 实测工厂对 `Ticket*`／`Knowledge*`／`FaultCode*`／`Equipment*`／`Mapper`／`Repository`／`JdbcTemplate`／`DataSource` 的领域直连 = **0 命中**（零命中如实记录）。
5. **结果映射零加工**：只用 `McpToolResultMapper.toCallToolResult(ToolExecutionResult)` 单一公开静态方法，本代不改写、不补字段（该映射器**不产出** `structuredContent`／`_meta`，见 ADR-D62-02 与 Δ-D62-13）。

装配自证（`logs/D62/mvn-32-test-boot-s35.txt` 起容器行）：

```
c.z.d.m.McpServerTransportConfiguration - d62_mcp_tool_specs_registered endpoint=/api/v1/mcp count=6 writeToolExposed=false
```

## 4. 后果

**正向**

- 暴露面与主业务工具集同源，加一枚只读工具只需改 catalog 契约＋工厂常量，无第二处规格；
- server 面 6 枚全部为只读，写面在结构上不可达（S32 实测写名硬调 → `-32602 Unknown tool: invalid_tool_name / Tool not found: create_ticket_draft`，帧 `demo/frames/09-write-tool-attempt.json`）；
- 回归原生 Tool Calling 未被破坏（N 族 23 臂全绿，含 S34 同名双投臂）。

**负向与已知偏差（必须随本决策一并接受）**

- **Δ-D62-A**：`title` 改取契约后，MCP 面 `annotations.title` 由 D61 母版硬编码的"设备状态查询"变为契约值"设备状态检索"。已用 `assertNotEquals` 锁死该失真不再静默扩散（M 族 S04 系臂）；是否反向修改契约文案属另轮授权，本轮未决。
- **server 6 枚 / client 白名单 1 枚的不对称**保留（D-05 甲）：白名单由 `application-mcpclient.yml` 控制，本代不改配置面，故"能发现"多于"能挂载"。该差异写入 `verify/config-matrix.md`，防止后续误读为缺陷。
- 工厂产物是 `SyncToolSpecification`（Spring AI 自动配置的收集口为 `List<SyncToolSpecification>`），因此**不能**改用 `@McpTool` 注解形制混投，否则两条装配路径并存会重新引入副本问题。

**依赖与传输实测结论（版本敏感，禁照抄 2.x 指南）**

- `mvn -o dependency:tree`（`logs/D62/mvn-18-dep-tree.txt`，BUILD SUCCESS，禁加 `-q`）：Spring AI 全系 **1.1.8**；MCP Java SDK **`io.modelcontextprotocol.sdk:mcp / mcp-core / mcp-json-jackson2 = 0.18.3`**；`org.springaicommunity:mcp-annotations 0.9.0`；`spring-webmvc 6.2.19`、`tomcat-embed-core 10.1.55`、`jackson-databind 2.21.4`。
- pom 现扫 L177 `spring-ai-autoconfigure-mcp-server-common`、L181 `spring-ai-starter-mcp-client`，**无 server-webmvc starter** → 传输由 SDK 自带 servlet 承载，本代零 pom 变更。
- 协议版本握手实测（`demo/frames/01-initialize.json`）：`protocolVersion = "2025-06-18"`，`capabilities = {logging:{}, tools:{listChanged:true}}`，`serverInfo = d62-equipment-status-server/1.0.0`。

## 5. 复证命令

```powershell
# Shell: PowerShell（仓根无 pom.xml，mvn 必须进模块目录）
$env:JAVA_HOME='D:\SoftwareInstall\JDK\JDK21'
Set-Location 'E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D62\D62_MCP_NATIVE'
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o dependency:tree
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o test '-Dtest=McpSurfaceExpansionTest'
[Console]::OutputEncoding=[Text.Encoding]::UTF8
Select-String -LiteralPath 'E:\AI\project\AI-Learning-two-lp\M5-Java-ds\logs\D62\mvn-32-test-boot-s35.txt' `
  -Pattern 'd62_mcp_tool_specs_registered'
```
