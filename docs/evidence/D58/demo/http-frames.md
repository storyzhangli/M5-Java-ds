# D58-R01｜boot HTTP 面帧件（开启态八连摘要）

- 原始全量帧：`../startup/boot-enabled-probe.txt`（裸 POST 400×8 形态，缺 Accept 头）与 `../startup/boot-enabled-streamable-probe.txt`（握手形态）。本文只录定稿要点；子进程臂帧面以 surefire + 门控双口径为权威（FRAMES 常量在测）。

## 1. initialize（HTTP 200，真 JSON-RPC）

```json
{"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2025-06-18",
 "capabilities":{"logging":{},"prompts":{"listChanged":true},
  "resources":{"subscribe":false,"listChanged":true},"tools":{"listChanged":true}},
 "serverInfo":{"name":"d58-equipment-status-server","version":"1.0.0"}}}
```

- 响应头含 `Mcp-Session-Id`（签发成功实证）。
- capability 三面值以 **autoconfig 缺省映射**为准（subscribe=false 与 harness `builder.resources(true,false)` 面差异并存，不互洗——E-D58 教训边界重申）。

## 2. session 级后续请求（404 形态，S137 在册）

tools/list、resources/list、prompts/list、resources/read（正+负）、prompts/get（正+负）携 `Mcp-Session-Id` 后全部 HTTP 400/404 携 provider 堆栈（`HttpServletStreamableServerTransportProvider.doPost:482`=会话表未命中）。**判定**：三面端到端功能语义以 stdio/管道双轨（92 例）为权威；HTTP 会话链根因修复挂 D59 服务面议题（疑 D57 自注册 servlet 与 autoconfig 双 provider 实例并存）。

## 3. 默认态（run-16）

四法 POST 全 `HTTP 200 {"code":5000,"msg":"系统繁忙，请稍后重试","data":null}` + 应用日志 `NoResourceFoundException: No static resource api/v1/mcp`——关态无 MCP servlet 在册（I12 闸语义正臂实证，Δ-I5）。

## 4. 装配日志（run-17）

`McpServerAutoConfiguration - Registered resources: 3 / resource templates: 1 / Registered prompts: 1`；`Enable tools/resources/templates/prompts capabilities, notification: true`。
