# 冻结清单（人读孪生件）

- 机器可读件：`freeze/freeze-manifest.json`（4581B，UTF-8 无 BOM／LF，168 行）
- 生成方式：D63 执行轮 PowerShell 现算（`Get-FileHash`＋行数读取），**禁手工填值**
- 生成时间：2026-12-16T15:52:57+08:00｜作用域：`D63/D63_MCP_PA` 包根 `com.zl.d63.mcp`
- 复算守卫：`McpV5FreezeGuardTest#frozenManifestMatchesSources`（V5-G1，六轴全等）

## 一、15 件六轴指纹

| # | 件名 | bytes | 行数 | CR | BOM | sha256（前 16） | 本轮 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `CatalogMcpToolSpecFactory.java` | 11235 | 210 | 0 | false | `0473a8aee9ac4160` | 只钉判据 |
| 2 | `EquipmentStatusMcpTool.java` | 8858 | 162 | 0 | false | `c704d36fc4341263` | **改动**（title 取契约值） |
| 3 | `LocalStatusTool.java` | 8085 | 159 | 0 | false | `5059a9c7ad437de7` | 未动 |
| 4 | `McpAuthContextBridge.java` | 4606 | 89 | 0 | false | `19e915dda3f48b51` | 未动 |
| 5 | `McpClientBridgeConfiguration.java` | 9864 | 173 | 0 | false | `f068ba9c6c6d6acc` | 未动 |
| 6 | `McpClientHealthProbe.java` | 8779 | 184 | 0 | false | `0ba4d7ba7dbfce49` | 未动 |
| 7 | `McpErrorBodySanitizingServlet.java` | 27824 | 666 | 0 | false | `9c47b0cf99192b2d` | **改动**（未声明面截击） |
| 8 | `McpPromptArgumentPolicy.java` | 3767 | 84 | 0 | false | `d2fb1cc29cd2917d` | 未动 |
| 9 | `McpPromptRegistrationConfiguration.java` | 7152 | 127 | 0 | false | `107d62321161c8b3` | 未动 |
| 10 | `McpResourceBoundary.java` | 5942 | 116 | 0 | false | `c6ae268e9e87e4c4` | 未动 |
| 11 | `McpResourceRegistrationConfiguration.java` | 12608 | 236 | 0 | false | `2a6c82291506ce37` | 未动 |
| 12 | `McpServerTransportConfiguration.java` | 8752 | 139 | 0 | false | `d445a2d2206251c5` | **改动**（能力键注入＋自证） |
| 13 | `McpStdioServerMain.java` | 3417 | 55 | 0 | false | `6408c2eff3577222` | 未动（独立 main） |
| 14 | `McpToolBundle.java` | 5006 | 121 | 0 | false | `4300f5e59a21e2a1` | 未动 |
| 15 | `McpToolResultMapper.java` | 5238 | 106 | 0 | false | `3099567cfd22925e` | 未动 |

件外但同轮改动（不在 MCP 包内，另计）：`service/DeepSeekAiChatService.java` 25302B／534 行（同名去重）。

## 二、协议块

| 键 | 值 |
| --- | --- |
| `endpoint` | `/api/v1/mcp` |
| `protocolVersion` | `2025-06-18`（显式请求值；SDK 默认另见 §五） |
| `serverName`／`serverVersion` | `d63-equipment-status-server`／`1.0.0` |
| `transport` | `STREAMABLE` |
| `sdkServerProtocolEnum` | `["SSE","STREAMABLE","STATELESS"]`（**无 STDIO**，javap 实测） |
| `mcpJavaSdk`／`springAi`／`springBoot` | 0.18.3／1.1.8／3.5.16 |

## 三、暴露集（6 枚，序定）

`search_fault_manual`、`get_device_status`、`query_ticket`、`get_ticket_detail`、`query_spare_part`、`get_spare_part_stock`

`create_ticket_draft`（R4_WRITE_SCOPED／DB_WRITE）**不在**此集，理由见 ADR-D63-01。

## 四、能力键（server 侧声明值）

`resource=false`、`prompt=false`、`completion=false`、`tool=true`
—— 前三枚同时是 `McpErrorBodySanitizingServlet` 的截击判据注入值。

## 五、七枚闸门键

`spring.ai.mcp.server.enabled`、`app.tool.enabled`、`app.access.enabled`、
`spring.ai.mcp.client.enabled`、`app.mcp.exposure.enabled`、`app.mcp.exposure.resources`、
`app.mcp.exposure.prompts`

## 六、协议版本双真值（本轮新事实）

| 观测路径 | 协商结果 | 证据 |
| --- | --- | --- |
| SDK 默认请求（不带 protocolVersion 的 client 握手） | **2025-11-25** | `McpSchema.LATEST_PROTOCOL_VERSION`（javap mcp-core-0.18.3）＋ `frames/44-protocol-negotiated.json` |
| 裸帧显式请求 `2025-06-18` | 回显 **2025-06-18** | `frames/36-initialize-parity.json`（198B） |

判据落点：`McpTransportCallFlowTest#protocolNegotiationParity`（S44）钉的是
"协商值＝本次默认请求值 ∧ 落在册版本集"，不是钉死单值——否则 SDK 升级即假红。

## 七、变更流程

1. 改任一件 → V5-G1 立刻 FAIL（六轴复算不等）。
2. 合法变更须同步：更新 json 清单（重跑现算脚本）＋ 在 ADR-D63-01 追加一行"轴/旧值/新值/理由"。
3. 禁止只改 `.md` 不改 `.json`：`.md` 由 `.json` 转录，冲突时以 `.json` 与守卫复算为准。
