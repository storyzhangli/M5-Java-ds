# D56 §15 验收清单（17 项逐项·件级定位）

1. PASS HEAD=eaf7da1（git rev-parse 实测）；main java=440（scan/baseline.md 现算）；本代 @Test=57（run11 实测，非沿用值）；porcelain 收尾复测见 git/porcelain-final.txt。
2. PASS R1-a 四步帧件：demo\initialize.jsonl / tools-list.jsonl / call-tool.jsonl / unknown-tool.jsonl（+shutdown-jia1、roundtrip-jia1/jia2-all 全序），请求响应 id 配对逐帧核对过（run11 再生）。
3. PASS tools/list result.tools 恰 1 枚 d56_local_status；annotations 含 readOnlyHint/destructiveHint/idempotentHint=true/false/true 与 §6 实测字段名逐字一致（tools-list.jsonl 帧内）。
4. PASS 泄漏探针：全部 10 件帧文件 grep 目录 7 工具名=仅负例请求行出现（create_ticket_draft 为主动探针 payload），响应侧 tools 数组零出现；callTool(create_ticket_draft) → -32602 "Tool not found"（unknown-tool.jsonl L3）。
5. PASS A6 实测件 dependency\converter-condition.txt mtime=17:51:27 早于 pom.xml 最后变更 mtime=18:13:15（顺序判据成立）；文档键位全部标注'实测（javap 条件类常量池）'。
6. PASS 三端点+对照端点四路探测逐条留结果与信封体（startup\endpoints.txt）；HTTP 码口径修正登记（骨架 advice 全 200 信封→判据改"信封+NoResourceFound 栈行"）；protocol=STREAMABLE 合法非 stdio（§7 yml 注释+run3 Binder 实证）。
7. PASS 守卫三臂：provider 唯一（toolOn 臂 tool_model_facing_mount providerCount=0 逐字，startup\mount-log-line.txt）；model-facing=false 空集（同件）；第二 provider 被炸（startup\guard-reject.txt 炸因逐字 L254 文案+exit=1）。
8. PASS R2-3/R2-4 错误形态取自 U2 实测（-32602 协议层非 isError，unknown-tool.jsonl 头注记）；illegal-args.jsonl 三臂 isError=true 返回体为稳定词（unknown_argument/invalid_view/invalid_include_counters），零堆栈零绝对路径。
9. PASS 关闭三语义分别留证（demo\shutdown-jia1.jsonl：closeGracefully 返回、close 后 isInitialized=false、再调 RuntimeException 形态）；子进程退出复核=startup\subprocess-exit.jsonl（CommandLine 全文匹配+exitCode=0）；无端口残留=startup\process-cleanup.txt（listening_count=0）。
10. PASS（含偏差申报）tree-before/after 两份在位；新增坐标实 2 枚=spring-ai-starter-mcp-client（甲案）+spring-ai-autoconfigure-mcp-server-common（乙案替代缺位的 starter-mcp-server-webmvc，DIR_ABSENT 实测于 dependency\starter-evidence.md P2 追记）；缺位 7 枚零引用；SDK 未提升；无散落 version；toolcallback.enabled=false 与 pom 同工作区批次。
11. PASS（含偏差申报）键位全部可回溯本地实物：server 9 键+client 在册键=server-common 24 键/client 13 键 metadata 实测册；例外 2 键（client.annotation-scanner.enabled、client.toolcallback.enabled 的关断实证）中前者不在任何 jar metadata——以 spring-ai-mcp-conditions 字节码+debug conditions 报告为证（startup\conditions-dualstate.txt），非网页抄录，等级=实测。
12. PASS A15 四段：test\cross-guard-run.md（跑前 porcelain 清单/跑后 SHA 空集声明/还原 NO-OP/还原后 diff=0）+ D55 守卫 34 例全绿实测日志 logs\D56\mvn-crossguard-A15.log。
13. PASS 测试族 57 例（≥40，D-08 乙）正负成对；类名无 D56 前缀（McpXxxTest）；12 件套全部文件头注记（I8）；台账 test\surefire-summary.md。
14. PASS Δ1–Δ6 全部写入 docs\proj_docs\D56\D56-01_…md §8（Δ7–Δ14 本代新增同表在册）。
15. PASS F23=D-04 甲案（pom fontcache 参数改 D56 实存路径，注释留痕 D56-R01）；temp_docs 全部保留未删；logs\D56 含 run1-11+A15 共 13 日志件。
16. NOT RUN 显式清单：真实模型外呼（AI_MODE=mock 全程）；mcp client 真连外部 server（本代无外部 server）；U12（starter webmvc 联网补齐后 HTTP 面服务验证——被离线缺位阻塞，见 D-02 乙臂三选）；enabled=true 态乙臂 SSE 握手实连（同被缺位阻塞）。
17. PASS 甲-2 四件：startup\subprocess-commandline.txt（30830B 含绝对路径 java.exe 逐字）+ demo\roundtrip-jia2-all.jsonl（四步帧 dir 标注）+ subprocess-exit.jsonl + process-cleanup.txt；裁决七三禁令零违反（同 JVM stdio=true 未跑测——U11 为独立 JVM 探针非测试进程，u11-stdio-conflict.txt 自证）。
