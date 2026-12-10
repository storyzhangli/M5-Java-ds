# D57 台账与执行记录落点登记（F18 歧义处置）

- 统一落点：docs\evidence\D57\（九类子目录，D56 范式）；日志唯一落 logs\D57\。
- logs\D57 原 1 件（D57-startup-01.log 12126B mtime 11:07 时点态）未覆盖：本轮新增件全部 mvn-*/boot-* 前缀，原文件名不重叠（§10 条款）。
- 台账单源：ToolCallLedger 运行期落点沿前代 app.tool.ledger-path 键值（主 yml 在册位），本代零改键——MCP 面调用经 ToolInvokeService 委托链自然入账，无第二台账路径。
- 本窗口临时件：docs\temp_docs\D57\（任务书两件 + probe/boot 子目录）全保留未删（用户明令）。
