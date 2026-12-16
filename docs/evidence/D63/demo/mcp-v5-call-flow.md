# MCP 调用流程演示 v5（可复现）

- 载体：`McpTransportCallFlowTest`（B/D 族，24 例，真容器 9090 ＋ 真双开第二客户端）
  ＋ `McpV5WriteFaceBootTest`（C 族写面，7 例，9091）
- 留痕：`demo/frames/`（54 件 JSON＋`_index.txt` 1213B）；每件形态
  `{recordName,raw,dataPayload}`，SSE 帧保留原始 `raw` 并解析末个 `data:` 进 `dataPayload`
- 前置：`$env:D63_BOOT_RUN='true'` ＋ 用户级 `MYSQL_PASSWORD`；`app.ai.mode=mock` 由 surefire 注入

## 一、十步流程与对应帧件

| 步 | 动作 | 帧件 | 实测应答 |
| --- | --- | --- | --- |
| 1 | 容器启动，基线关态自检 | （启动日志） | `spring.ai.mcp.server.enabled=false` → 端点返回 `-32601` 稳定体 |
| 2 | `initialize`（无会话号，protocolVersion 2025-06-18） | `01-initialize.json`（198B） | 结果含 `protocolVersion`／`capabilities{logging,tools}`／`serverInfo{d63-equipment-status-server,1.0.0}`；**无 instructions** |
| 3 | 重复 initialize 一致性 | `36-initialize-parity.json`（198B） | 与步 2 逐字同构（幂等） |
| 4 | `notifications/initialized` | `02-initialized.json`（63B） | `202`，无响应体 |
| 5 | 带旧会话号＋空 params 的 initialize | `35b-initialize-passthrough.json`（319B） | 透传后被判 `-32600`（故握手必须裸帧） |
| 6 | `tools/list` | `03-tools-list.json`（7161B） | 6 枚；`get_device_status` 的 title="设备状态检索"（DEC-13 乙 生效证据） |
| 7 | 未声明面探测 | `11-undeclared-resources_list.json`／`-prompts_list.json`／`-completion_complete.json` | 三面 `200`＋`-32601 "method not found: capability not declared"`，耗时 7／5／5ms |
| 8 | 只读调用（五枚） | `42-call-*.json` | `isError=false`；`search_fault_manual` 返回体最大（1359B，含 items 白名单视图） |
| 9 | 越权与自证身份 | `07-scope-denial.json`／`08-self-declared-identity.json`／`42b-detail-alien-owner.json` | `TOOL_DENIED_SCOPE`／`TOOL_ARGS_UNKNOWN_FIELD`，同型防枚举 |
| 10 | `tools/notif... close` → 关闭后调用 → 重连 | `44-close.json`（68B）／`45-call-after-close.json`（162B）／`46-reconnect.json`（91B）／`47-health-states.json`（480B） | 关闭后调用 **6ms** 抛 `RuntimeException`（不挂 3s 预算）；重连恢复 6 枚；探针四态可观测 |

## 二、写面（9091 第二上下文，DEC-09 乙）

| 步 | 动作 | 帧件 | 实测 |
| --- | --- | --- | --- |
| W1 | 开 `allow-write=true`＋白名单含 `create_ticket_draft` 的上下文 | `55-initialize-write-face.json` | 握手正常，同 198B 形态 |
| W2 | MCP 面 `tools/list` | `51-mcp-list-under-write-gates.json`（187B） | 仍 **6 枚**——写面在 MCP 面零暴露，与闸门开关无关（装配期拒装） |
| W3 | MCP 面按名调用写工具 | `51-mcp-write-attempt.json`（140B）／`09-write-tool-attempt.json`（434B） | `-32602 "Unknown tool: invalid_tool_name"`，`data:"Tool not found: create_ticket_draft"` |
| W4 | HTTP 面 `/api/v1/tools/invoke` 首投 | `49-write-first.json`（462B） | `draftId=DR-edde1b480eacadd662966ccc254c71df`、`faultWindowBucket=499281`、`elapsedMillis=43`、库行数 0→1 |
| W5 | 同键重放 | `50-write-replay.json`（520B） | `reused=true`、`elapsedMillis=4`、同一 `draftId`、行数仍 1 |
| W6 | 台账与身份轴 | `53-ledger-tail.json`（68B）／`53-identity-axis.json`（73B） | 台账 24 行零凭据零 bearer；`actorUserIdAuthority="server-side"`、`tenantIdSha8=d5e815fd` |
| W7 | 当代清理 | `55-cleanup.json`（22B） | `{"before":1,"after":0}`；真库探针复核归零 |

## 三、一图看全

```mermaid
graph TD
  A["client POST /api/v1/mcp (Bearer)"] --> B{"initialize?"}
  B -->|"是(无会话号)"| C["结果: protocolVersion 2025-06-18 + capabilities{logging,tools} + serverInfo"]
  B -->|"否"| D{"方法已声明?"}
  D -->|"tools/*"| E["风险档闸后 6 枚只读工具"]
  D -->|"resources/* prompts/* completion"| F["-32601 capability not declared (5-7ms)"]
  E --> G["ToolInvokeService 三道闸"]
  G -->|"身份缺失/越权/自报字段"| H["isError=true + 稳定错误体"]
  G -->|"合法"| I["items 白名单视图 + totalCount"]
  C --> J["响应头下发 Mcp-Session-Id"]
  J --> K["close 后再调用 -> 客户端 6ms 抛异常"]
  K --> L["裸 initialize 重连 -> 恢复 6 枚"]
```

## 四、手工复演（可选，零代码）

```powershell
# PowerShell 7：最小握手 + 发现两步，观察帧与响应头
$base='http://127.0.0.1:9090/api/v1/mcp'
$init='{"jsonrpc":"2.0","id":"1","method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"probe","version":"1.0.0"}}}'
$r = Invoke-WebRequest -Uri $base -Method Post -ContentType 'application/json' `
     -Headers @{ 'Accept'='application/json, text/event-stream'; 'Authorization'="Bearer $env:D63_PROBE_TOKEN" } -Body $init
$sid = $r.Headers['Mcp-Session-Id']
$list='{"jsonrpc":"2.0","id":"2","method":"tools/list","params":{}}'
Invoke-WebRequest -Uri $base -Method Post -ContentType 'application/json' `
  -Headers @{ 'Accept'='application/json, text/event-stream'; 'Authorization'="Bearer $env:D63_PROBE_TOKEN"; 'Mcp-Session-Id'=$sid } -Body $list
```

> 令牌不入库不入证据；`$env:D63_PROBE_TOKEN` 由使用者自备。未开态时两步都会得到
> `-32601` 稳定体，这是**预期**行为，不是故障。
