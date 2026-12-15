# 交付物② 可演示的 MCP 调用流程（真容器 · 真传输 · 真帧留痕）

载体：`McpTransportCallFlowTest`（B／D 族，门控 `D62_BOOT_RUN=true`，实跑 `logs/D62/mvn-32-test-boot-s35.txt`，9 臂全绿）
帧目录：`docs/evidence/D62/demo/frames/`（11 帧＋`_index.txt`，全部为响应原文，无手写改写）
传输：SDK `io.modelcontextprotocol.sdk:mcp* 0.18.3` 的 `HttpServletStreamableServerTransportProvider` 自注册 servlet，`protocol: STREAMABLE`，端点 `/api/v1/mcp`（无 server-webmvc starter）。

## 1. 十条流程与对应帧

| 步 | 动作 | 请求要点 | 实测结果 | 帧件 |
| --- | --- | --- | --- | --- |
| 1 | 起容器 | `@ActiveProfiles({"tool","mcpclient"})`＋`server.port=9090`＋`app.ai.mode=mock` | 上下文就绪；日志 `d62_mcp_tool_specs_registered endpoint=/api/v1/mcp count=6 writeToolExposed=false` | 日志行（`mvn-32`） |
| 2 | 备身份 | 向 `two_auth_principal` 插 2 行合成夹具（8 列：`token_sha256,user_id,tenant_id,dept_id,device_scopes,role,enabled,expires_at`），三轴 id 全带 `two-fixture-` 前缀 | ADMIN 作用域含 `EQ-D62-BOOT`＋`EQ-D62-OTHER`；USER 仅 `EQ-D62-BOOT` | `test/boot-flow.md` |
| 3 | `initialize` | 头带 `Authorization: Bearer <two-fixture-tk-d62-admin>`，`protocolVersion=2025-06-18` | **200** ＋ 响应头 `Mcp-Session-Id`；`capabilities={logging:{},tools:{listChanged:true}}`；`serverInfo=d62-equipment-status-server/1.0.0` | `01-initialize.json` |
| 4 | `notifications/initialized` | 通知帧，带会话头 | **200／202 接受** | `02-initialized.json` |
| 5 | `tools/list` | 同会话 | **6 枚**只读工具，`annotations.title` 取契约值（含"设备状态检索"原文，Δ-D62-A） | `03-tools-list.json`（7161 B） |
| 6 | `tools/call` 正向（跨面同源） | `get_device_status{deviceId:EQ-D62-BOOT}`，ADMIN；同一 args 并投原生 HTTP `/api/v1/tools/invoke` | 两面治理值等值：MCP 6 键 `status=OK` ＋ items／totalCount 同值；HTTP `data` 11 键 | `06-crossface-admin-device-status.json` |
| 7 | `tools/call` 无身份 | 去掉 Bearer 直 POST | **401**＋`{"error":{"message":"identity rejected: AUTH_REQUIRED","code":-32001}}` | `04-no-bearer-reject.json` |
| 8 | `tools/call` 越权两面 | ① `USER`＋`query_ticket`；② `USER`＋`get_device_status{deviceId:EQ-D62-OTHER}` | 两面同码：① `TOOL_DENIED_ROLE`；② `TOOL_DENIED_SCOPE`；原生侧为 `code=4001`＋`msg="机器码: 枚举中文描述"`＋`data=null` | `05-*.json`、`07-scope-denial.json` |
| 9 | 越界与非法形制探针 | ① args 内自述 `userId/role`；② 硬调 `create_ticket_draft`；③ 非 JSON-RPC 垃圾帧；④ `resources/list`／`prompts/list` | ① `TOOL_ARGS_UNKNOWN_FIELD`（G1 单点拒）；② `-32602 Unknown tool: invalid_tool_name / Tool not found: create_ticket_draft`；③ 稳定帧 79 字符 `-32600 invalid request`（DEF-D62-01 整改后）；④ `-32601` 与无响应超时 | `08-*.json`、`09-*.json`、`10-*.json`、`11-*.json` |
| 10 | 台账对账 | 读 `target/d62-boot-ledger.jsonl` 与 `@AfterAll` 清理后查 `two_auth_principal` | 每臂一次调用一条台账；夹具终态 **0 行**、`two-fixture-` 残留表 **0** | `verify/db-probe.md` |

## 2. 演示时的读帧要点（三条即可讲清本代结论）

1. **`03-tools-list.json` vs `09-write-tool-attempt.json`**：MCP 面可见的是 6 枚只读工具，写面名在协议层即"不存在"——这不是运行期 if 拦截，而是 `supports(R1/R2)` 使写工具**装配期不可达**。
2. **`06` 与 `05` 并排看键集**：两面治理值（`status`／`reasonCode`／`items`／`totalCount`）逐轴等值，而 MCP 恒 6 键、HTTP `data` 恒 11 键且拒绝态 `data=null` → 等价判据只能取治理值三元组，不能取 JSON 全等（`ADR-D62-02`）。
3. **`04`、`08`、`11` 看边界**：身份只认传输层 Bearer（帧体自述身份必被 G1 拒）；未声明的 `resources`／`prompts` 能力面在本 profile 未开，故**不得凭"工具面已通"宣称 MCP 接入完成**（I10，见 `verify/not-run.md` N-D62-04）。

## 3. 复现命令

```powershell
# Shell: PowerShell（仓根无 pom.xml，必须进模块目录；-o 离线）
$env:JAVA_HOME='D:\SoftwareInstall\JDK\JDK21'
$env:MAVEN_OPTS='-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8'
[Console]::OutputEncoding=[Text.Encoding]::UTF8
Set-Location 'E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D62\D62_MCP_NATIVE'

# 门控不置则 B／D 族整族 skip（默认回归即为此形）
$env:D62_BOOT_RUN='true'
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o test '-Dtest=McpTransportCallFlowTest' `
  2>&1 | Tee-Object -LiteralPath '..\..\logs\D62\mvn-demo-boot.txt'

# 取帧原文
Get-ChildItem -LiteralPath '..\..\docs\evidence\D62\demo\frames' | Select-Object Name,Length
Get-Content -LiteralPath '..\..\docs\evidence\D62\demo\frames\06-crossface-admin-device-status.json' -Raw
```

前置条件（缺一即起不来，均为实测踩点）：

1. MySQL 可连（口令只经 `MYSQL_PASSWORD` 环境变量注入，不落盘）；表 `two_auth_principal` 在册（D60 建，实测 9 列／2 索引／本代终态 0 行）。
2. `spring.autoconfigure.exclude` 必须在测试侧补全两条——`application-mcpclient.yml:8` 的单值写法覆盖了主 yml 的列表值（DEF-D62-02），否则 `DeepSeekChatAutoConfiguration` 复活并抛 `API key must be set`。
3. 端口面用 `@Primary EquipmentQueryPort` 确定性桩，使两面读到同一份数据；`SimilarityRetrievalService`／`VectorReconciliationService`／`DocumentVectorIndexService` 三个 `@Primary` mock 仅为绕开向量链路外呼，不参与工具判定。
4. 帧目录以 surefire 工作目录（模块根）为基准：`Paths.get("..","..","docs","evidence","D62","demo","frames")`。
