# D59-A8｜手搓 streamable client 通道验证（API 实锚）

- 构件：HttpClientStreamableHttpTransport.builder(baseUrl).endpoint("/api/v1/mcp").jsonMapper(JacksonMcpJsonMapper) + McpClient.sync(transport).clientInfo().initializationTimeout(15s).requestTimeout(8s).build()
- 实测：initialize/listTools/callTool/ping/closeGracefully 全通过（s137-rootcause.md 帧序）→ **手搓形态可用**（组件级对照臂底本）。
- 身份通道双态实证：
  - httpRequestCustomizer 注 Bearer（token 经 env，无表态）→ 服务端到 PrincipalRepository → `AUTH_STORE_UNAVAILABLE` 4001 信封 → **注头生效**（否则应见 AUTH_REQUIRED）。
  - 不注头 → `AUTH_REQUIRED` 4001 信封。
- U04 结案（client 侧对「HTTP 200 + 非 JSON-RPC 信封」的异常形态，三段）：
  1. `io.modelcontextprotocol.spec.McpTransportException: Invalid SSE response. Status code: 200 Line: {"code":4001,...}`
  2. `java.lang.IllegalArgumentException: Cannot deserialize JSONRPCMessage: {"code":4001,...}`
  3. 终态 `java.lang.RuntimeException: Client failed to initialize by explicit API call`
- Δ-D59-7 实证成立：4001 不下沉 JSON-RPC 层，client 拿不到 -32xxx，只能按 transport 异常处理（S6 测试判据据此定形）。
