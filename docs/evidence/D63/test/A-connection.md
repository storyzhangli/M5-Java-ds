# V5-A 族｜连接（握手·会话·端点·别名）

- 取证时间：2026-12-16 16:24–16:25（`logs/D63/mvn-23-final-boot.txt`）
- 运行形态：真容器（`WebEnvironment.DEFINED_PORT`，`server.port=9090`）＋ 真双开（同 JVM 内 server servlet ＋ app 侧 `McpSyncClient`）＋ 真库（MySQL 9.7.0-commercial，`ai_db`）
- 传输：`STREAMABLE`；端点 `/api/v1/mcp`（`McpServerTransportConfiguration.MCP_ENDPOINT` 单源）
- 结论：**PASS**（本族 9 臂全绿，无 skip）

## 1. 臂清单与实测值

| 臂 | 类#方法 | 判据 | 实测结果 | 证据件 |
| --- | --- | --- | --- | --- |
| S36 | `McpTransportCallFlowTest#initializeFrameParity` | initialize 逐轴对账；`instructions` 按实帧钉缺席 | `protocolVersion=2025-06-18`；`serverInfo.name=d63-equipment-status-server`；`version=1.0.0`；`capabilities={logging:{},tools:{listChanged:true}}`；**无 resources／prompts／instructions 键** | `demo/frames/36-initialize-parity.json`（198B） |
| S37 | `#requestWithoutSessionIsRejected` | 有效凭据但无 `Mcp-Session-Id` 的请求帧不得被匿名服务 | `status=400` ＋ `{"jsonrpc":"2.0","id":null,"error":{"code":-32600,"message":"invalid request"}}` | `37-no-session.json` |
| S38 | `#invalidBearerRejected` | 无效 Bearer 必须在身份闸即拒且零泄漏 | `status=401` ＋ `-32001 "identity rejected: AUTH_INVALID"`；响应体零堆栈、零凭据回显 | `38-bad-token.json` |
| S39 | `#endpointIsSingleSourced` | 只有精确端点落 JSON-RPC 面；别名不落 MCP；别名仍受身份闸 | 在册端点 `200`＋JSON-RPC；`/api/v1/mcp/`、`/mcp`、`/api/v1/mcp2`、`/api/v1/mcpx/list` 应答均**非** JSON-RPC；`/api/v1/mcp/` ＋ 无效凭据 → `401` | `39-endpoint-*.json`（5 件） |
| S40 | `#sseSubscribeIsUntouched` | GET 订阅流不得被收敛层写成 JSON 体 | `STREAM_OPEN`（连接保持打开，无 JSON 帧写出、无截击体） | `40-get-sse.json` |
| S41 | `#appSideClientIsPresentAndObserved` | 同 JVM 真双开：app 侧 client bean 与 bundle 在册；未首用不握手 | `state=NEVER_CONNECTED handed=0 probed=0 alive=0 elapsedMillis=2 budgetMillis=3000 lastFailure=none`；`d63McpToolBundle` 非空 | `41-health-probe.json` |
| S26 | `#toolsListOverRealTransport` | 真传输发现面恰六枚只读 | 见 B 族（跨族复用同一帧 `03-tools-list.json`） | `03-tools-list.json` |
| S27 | `#mcpEndpointIsIdentityProtected` | 无 Bearer 被拒于传输层（401，非 200-DENIED） | `status=401`，未进 handler | `04-no-bearer-reject.json` |
| S55-前置 | `McpV5WriteFaceBootTest#setUp` | 第二容器（9091）可独立起服并握手 | `200` ＋ `Mcp-Session-Id` 头就位 | `55-initialize-write-face.json`（198B） |

## 2. 本轮新发现的连接面事实（进交付物④使用说明）

1. **协议版本双真值**。裸帧显式请求 `2025-06-18` → 回显 `2025-06-18`；而 MCP Java SDK 0.18.3 的
   `McpSchema.LATEST_PROTOCOL_VERSION`（javap 实测）＝ **`2025-11-25`**，SDK client 默认按该值发起，
   服务端同样回显（`44-protocol-negotiated.json`）。故"1.1.8 只支持 2025-06-18"是错的表述，
   正确表述是"本代基线取值为 2025-06-18，服务端另有更高协商值"。
2. **`instructions` 在册缺席**。`EquipmentStatusMcpTool.SERVER_INSTRUCTIONS` 常量在册但未接进
   initialize 结果——D62 真帧（198B）与本轮真帧（同 198B）双重印证，且该件 javadoc L57-58
   自证"声明未接线"。旧臂按常量断言其存在，属"信 javadoc 不信实码"的典型假绿源，
   已按 P2 改为钉缺席（Δ-D63-02）。
3. **状态码不能用于路由判别**。未映射路径由 `GlobalExceptionHandler.java:185-186` 以
   `Result` 信封兜底返回 **HTTP 200**（并记 ERROR 级 `category=UNKNOWN`），因此
   `/mcp` 等近似路径的 200 不代表 MCP 命中。可靠判据是"应答是否为 JSON-RPC 帧"。
   该行为登记 DEF-D63-03（整改需授权改全局异常处理器，本轮只取证）。
4. **尾斜杠不落 MCP servlet**。`/api/v1/mcp/` 由 Tomcat 交给 `DispatcherServlet` 的静态资源处理器，
   抛 `NoResourceFoundException: No static resource api/v1/mcp.`（日志锚 `mvn-18-boot2.txt` L195-196），
   但 `AuthContextFilter.java:143` 的 `startsWith(MCP_ENDPOINT_PATH + "/")` 使其仍过身份闸 → 无鉴权绕过。

## 3. 边界与未执行

- 跨机连接（TLS／反向代理下的 `Mcp-Session-Id` 透传）：`NOT RUN`——本机单进程双开取证，无网关链路。
- STDIO 传输：`NOT RUN`——`ServerProtocol` 枚举 javap 实测无 STDIO 常量（`{SSE,STREAMABLE,STATELESS}`），
  STDIO 面只有 `McpStdioServerMain.java`（3417B／55 行）独立 main，不在 Spring 装配路径内（沿用 D62 结论并复证）。
