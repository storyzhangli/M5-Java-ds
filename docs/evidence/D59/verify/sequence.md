# D59 R01｜集成时序双轨（A19，D-10 甲：graph TD + 帧序清单；禁 sequenceDiagram）

## 轨一：装配与调用链（Typora 兼容 graph TD）

```mermaid
graph TD
  YML["主 yml（522 行锚）"] -->|"client.enabled=false 缺省"| GATE{"spring.ai.mcp.client.enabled?"}
  GATE -->|"false（默认态）"| OFF["桥接零装配：bundle/client 均不存在（S1）"]
  GATE -->|"true（profile/命令行开态）"| BRIDGE["McpClientBridgeConfiguration"]
  BRIDGE -->|"读 connections.local.url/endpoint + token 环境位"| TRANS["HttpClientStreamableHttpTransport（手搓，httpRequestCustomizer 注 Bearer）"]
  TRANS --> CLIENT["McpSyncClient（不即初始化，S146 fuse）"]
  CLIENT --> BUNDLE["D59McpToolBundle（白名单谓词恰 1 枚）"]
  BUNDLE -->|"第二可选 setter（required=false）"| SVC["DeepSeekAiChatService.mcpDeviceTools"]
  SVC -->|"buildModelOptions 唯一产地（catalog 前 + MCP 后）"| OPTS["DeepSeekChatOptions.toolCallbacks"]
  OPTS --> MODEL["ChatModel.call / ChatClient.options（模型环 NOT RUN 离线）"]
  BUNDLE -->|"ensureInitialized 首用惰性"| INIT["initialize 握手"]
  INIT -->|"HTTP POST /api/v1/mcp"| SERVLET["HttpServletStreamableServerTransportProvider"]
  SERVLET --> FILTER["AuthContextFilter（Bearer→SHA-256→PrincipalRepository）"]
  FILTER --> EXTRACTOR["McpAuthContextBridge.extract（ThreadLocal→transportContext）"]
  EXTRACTOR --> HANDLER["EquipmentStatusMcpTool.handle（restore→invoke→finally clear）"]
  HANDLER --> INVOKE["ToolInvokeService（G1→G3→G4→预算）"]
  INVOKE --> PORT["EquipmentQueryPort（会话事实/测试 stub）"]
  PORT --> MAPPER["McpToolResultMapper（OK/EMPTY isError=false；DENIED=true）"]
  MAPPER -->|"CallToolResult JSON 帧回传"| CLIENT
```

## 轨二：HTTP streamable 帧序清单（实测时序，boot 臂 bt 族 + P2 探针双证）

1. client→server `POST /api/v1/mcp` `initialize`（携 Bearer；Accept: application/json, text/event-stream）
2. server→client `200` + JSON-RPC response（protocolVersion 协商 **2025-11-25**、serverInfo=d59-equipment-status-server）+ 响应头 **Mcp-Session-Id**（S137 结案关键位）
3. client→server `POST`（携 Mcp-Session-Id 头）`notifications/initialized`
4. client→server `tools/list` → 响应 tools=[get_device_status]（服务端权威面恰 1 枚，R1-a）
5. client→server `tools/call{name:get_device_status, arguments:{deviceId}}`
6. server 内环：filter 建身份 → extractor 搬运 → restore → invoke（G1 参数校验→G3 身份/范围→G4→port）→ mapper 信封
7. server→client `CallToolResult`（isError=false + TextContent 6 键 JSON / isError=true + DENIED_*）
8. 断连：client `DELETE /api/v1/mcp`（closeGracefully）→ 会话终结

**失败臂形态（实测）**：无 Bearer→filter 短路 `200 + {code:4001 AUTH_REQUIRED}` 信封 → SDK `McpTransportException: Invalid SSE response` → `IllegalArgumentException: Cannot deserialize JSONRPCMessage` → `RuntimeException: Client failed to initialize by explicit API call`（Δ-D59-7 链，S6）。

## 容器切片与 boot 单列（D-10 甲口径）

- 纯容器/零容器切片：McpToolFilter/ToolsChanged/Timeout/Disconnect/Assembly/Leak/ChatContract（进程内管道基座，无 web 环境）
- boot 单列：McpClientBootTest（DEFINED_PORT 9090 全上下文，8 例）——与子进程族（McpStdioSubprocessTest，OS 进程）并列独立取证面
