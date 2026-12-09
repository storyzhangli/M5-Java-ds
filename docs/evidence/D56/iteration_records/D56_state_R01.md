# D56_state_R01｜人工审批与审计线外新仓 M5-Java-ds 第二代

定性：本地 MCP Server 最小实现收口（任务书 487 行契约 §0–§16 全读执行）。

- 基线锚：HEAD eaf7da1（本代零 git 写，未 commit 等验收）
- 主码：com.zl.d56.mcp{LocalStatusTool,McpStdioServerMain}（main 新增 2 件）+ 测试基座/族 8 件（test 下）
- pom 改动 3 处（starter 坐标乙案终态/子进程门控属性+surefire 桥/fontcache D-04 甲案），注释全带 D56-R01 留痕
- yml：spring.ai.mcp 11 键终值（含本代新发现 client 两键），每键注 F 号/实证来源
- 测试：7 类 57 例双口径基线（带 flag 57 绿 run11 / 默认 51 绿+6 skipped run10）
- 跨守卫：D55 McpBoundaryGuardTest 34 例绿，四段规程闭合，D55 区零漂移
- 冒烟：boot 10 次预算恰满；D-09 双态+守卫三臂+端点+conditions+jcmd 全部件化
- 证据：docs\evidence\D56 共 32+4 件（scan/dependency/demo/startup/test/verify/git/adr/iteration_records）
- 日志：logs\D56 共 13 件（run1-11+crossguard+startup 子件）
- temp_docs：全部保留未删（用户自决）
- 缺陷登记：E-D56-1..5（测试六类根因，见 surefire run3 行）+E-D56-6/7（帧件配对/substring 缺陷，run11 修复再生）+logback-stdout/EOF 双根因（run6/7）
- 待用户裁决：乙臂 HTTP/SSE 面三选（联网补件/降级接受/顺延 D57）
- NOT RUN：真实模型外呼、外部 mcp server 真连、U12、SSE 握手实连

