# D56 安全边界矩阵（泄漏面×防线×证据）

| # | 泄漏/风险面 | 防线（层级） | 实测证据 | 状态 |
|---|---|---|---|---|
| 1 | 内环 catalog 7 工具经 mcp 外泄 | 关断键 tool-callback-converter=false（I1 运行态闸）+ 白名单 handler 只注册 d56_local_status | demo\tools-list.jsonl 恰 1 枚；10 帧件 grep 零响应侧出现 | 闭合 |
| 2 | server.enabled=true 误开致服务面出现 | webmvc 两构件离线缺位（物理闸）+ stdio=false + protocol 枚举无 STDIO | startup\endpoints.txt 开态仍信封；McpServerAutoConfiguration 仅 stdioServerTransport 一 transport bean | 闭合（缺位态） |
| 3 | client 自动接入第二 provider | ToolRegistrationGuard L254 硬拒（启动期炸） | startup\guard-reject.txt exit=1 逐字 | 闭合 |
| 4 | 同 JVM stdio 接管标准流污染测试/进程 | 键位 stdio=false + 甲-2 子进程隔离 + 门控 flag | dependency\converter-condition.txt + u11-stdio-conflict.txt（对照实证 stdout 混流形态） | 闭合 |
| 5 | client annotation-scanner 不受 client.enabled 闸（残留 bean） | yml 显式 client.annotation-scanner.enabled=false（本代新发现新增键） | startup\conditions-dualstate.txt matched→Did not match 翻转 + WARN 计数 2→0 | 本代闭合（新发现） |
| 6 | logback INFO 写 stdout 污染 JSON-RPC 帧 | McpStdioServerMain 首行按 ILoggerFactory 类型 detach root appenders | logs\D56\startup\subprocess-stderr.log + run6→run7 帧首行=纯 result 帧实录 | 闭合 |
| 7 | 错误信息外显堆栈/路径/敏感值 | handler validateArgs 稳定词脱敏；SDK -32602 固定文案 | demo\illegal-args.jsonl 三臂 + unknown-tool.jsonl | 闭合 |
| 8 | 真子进程命令行含敏感值 | classpath 为本地仓 jar 路径集；无口令注入点（AI_MODE 由 env，进程继承） | startup\subprocess-commandline.txt 全文复核（无 password/key 字样——收口 grep 复扫） | 闭合 |
| 9 | 端口残留 | 全臂随脚本 Stop-Process + exit 复核 | startup\process-cleanup.txt listening_count=0 leftover=0 | 闭合 |
