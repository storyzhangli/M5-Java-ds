# D59-A6｜S137 根因结案：探针用法错（服务面无缺陷）

## 实测序列（boot-run-04：server enabled + tool enabled + access off，9091）

真 SDK 客户端（手搓 HttpClientStreamableHttpTransport，docs\temp_docs\D59\ProbeD59Client.java）单会话链：

```
out| initialize   → in| 200 result{serverInfo=d59-equipment-status-server, protocol=2025-11-25}
out| (session 头自动回传) notifications + tools/list → in| 200 [get_device_status]
out| tools/call(get_device_status) → in| 200 isError=true DENIED/TOOL_DENIED_CONTEXT（无身份 fail-closed 正确态）
out| ping         → in| 200 {}
out| closeGracefully → CLOSED
```

## 判定（§15-5 二选一）

- **「探针用法错」成立**：D58 手工 HTTP 探针（boot-enabled-streamable-probe.txt）在 initialize 后**未回传 `Mcp-Session-Id` 请求头**，doPost 查会话表 miss → 404。会话表本身单点正常（A4 已证 autoconfig 无第二实例，bean 单例）。
- 「服务面缺陷」不成立——无需任何修复 diff。S137 结案，E-D60 登记（推翻 D58 state「疑双 provider」与「会话链挂 D59 服务面」表述）。
- 协议版本注：真客户端协商到 **2025-11-25**（D58 手工帧声明 2025-06-18 亦被接受——server 兼容多版本在册）。
