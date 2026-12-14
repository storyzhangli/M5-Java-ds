# D61 缺陷登记（DEF-D61-01…06）——本代只登记不改，逐项列待授权动作

> 口径：AGENTS §1.3 三态——本代对以下六项**已执行实测**（非推测），故记 `FAIL→DEF`；**未修改生产代码**（授权面外），修复动作全部列为待授权。
> 证据：`demo\fault-drill-rows.jsonl`（109 行，run-19 合并轮现算）、`demo\frame-1…4*.txt`（脱敏帧件）、`test\fault-test-report.md`

## 一览表

| 编号 | 现象（实测） | 台账锚点 | 触发条件 | 影响面 | 本代处置 | 修复所需授权 |
|---|---|---|---|---|---|---|
| **DEF-D61-01** | `McpToolBundle.callbacks()` 在服务端不可用时**抛** `java.lang.RuntimeException: Client failed to initialize listing tools`，而非返回空集或标记不可用 | F34（url 无监听）／F68（服务不可用首用） | MCP Server 未启动／地址不可达／初始化握手失败 | AI 主链：`DeepSeekAiChatService` L116／L434 取工具面时会被异常打断（同异常亦出现在关闭后再调用臂 F74） | 只登记；断言按实测改写为"抛异常"，不粉饰为空集 | 改 `McpToolBundle.callbacks()` 异常语义＝任务书 §3.2 **明确未授权**（封闭契约面） |
| **DEF-D61-02** | servlet/streamable HTTP 错误响应体（400）**含完整堆栈与请求原文回显**；boot 真 Tomcat 端到端复现 | F56（层1 错误体卫生）／F17（drill07 非法帧端到端 `status=400 / leakStack=true`） | 投递非 JSON 体／不可解析帧触发容器 400 | 信息外泄面：错误体可读即回显服务端源码路径与请求内容；与 `AuthContextFilter` 拒绝体卫生（不含堆栈／不含盘符）形成不一致 | 只登记；已产出脱敏帧件 `frame-1-servlet-illegal.txt`（原文外泄形态已脱敏后落盘） | 包装 transport 或在 filter 侧改写错误体＝触及 **servlet 错误体输出面**（未授权） |
| **DEF-D61-03** | stdio 管道面**单条**不可解析行即使入站循环终结（后续帧无应答、写入抛 `Read end dead`）；**空行同样触发**；HTTP 面同场景不死（400 后会话可用） | F91（非 JSON 行）／F82（空行） | 握手成功后向 stdin 投一条不可解析行或空行 | stdio 传输无会话级恢复能力：一条坏帧＝整条管道终结，必须重启服务进程 | 只登记；判据明确写为"任何不可解析行，**含空行**" | 改 SDK `StdioServerTransportProvider` 入站循环容错＝外部构件，本代不改依赖不改 SDK |
| **DEF-D61-04** | 三处关闭形态不一致：① 客户端 `closeGracefully()` 首调与重复调**均返回 true**（返回值不可判定是否首次）；② stdio 服务面 `closeGracefully()` 返回 **void**、可重复；③ shutdown hook 走的是 **`close()`** 而非 graceful | F71（客户端 true/true）／F92（stdio void/void）／F75（hook 用 close） | 应用正常停止／重复关闭／容器回收 | 关闭语义不可依赖返回值做幂等判定；hook 路径与 bean 路径行为不同，故障演练结论需分列 | 只登记；`startup\shutdown-chain.md` 三分列记录 | 统一为 graceful＝改 shutdown hook（触及既有装配，未授权） |
| **DEF-D61-05** | **缺 `jsonrpc` 字段**的帧被执行并返回应答（HTTP 面 `status=200 且回 id=3`；stdio 面回帧含 `d61_local_status`）＝协议宽容度，非拒收 | F44（HTTP 层1）／F78（stdio 管道） | 投递缺 `jsonrpc` 成员的合法 method 帧 | 严格 JSON-RPC 2.0 校验并不存在；禁写成"已拒收"。若上游依赖该校验作守卫则是空守卫 | 只登记为**协议宽容度事实**（本代未加守卫，PASS 不洗白为合规） | 如需严格校验须自建守卫＝新增协议守卫（未授权，登记建议） |
| **DEF-D61-06** | 表名口径分裂：文档/配置在册 `d61_auth_principal`（7 次／6 文件，含 `permission-side-effect-matrix.json` 2 次）与实库对象 `two_auth_principal`（10 次／7 文件）并存；`schema-two-auth-principal.sql` 内残留 `d60_auth_principal` 1 次（前代在册未列的新分裂点） | A5 现扫（`scan\table-name-drift.md`）＋ A4 真连库探针（`verify\db-probe.md`） | 阅读在册文档 vs 连真库查表 | 误表风险：按 `d61_auth_principal` 写 SQL 会命中不存在对象（实测 exists=false） | 只落档（**D-12 甲＋D-06 甲**：注释与文档口径不改写，仅登记） | 统一表名口径＝改既有文档/配置（未授权，提请后代裁决） |

## 关联但未立为 DEF 的两项

1. **E-D61 线级结论复核（D-11 甲）**：F29 实测 `McpClientCommonProperties.isInitialized()` 默认 **true**——字节码面在册结论**复证成立**，故不立缺陷，仅"提请"线级复核（本代不擅改线级判据）。
2. **JVM 退出延迟（观察项，非缺陷）**：run-12／run-14／run-19 出现 `Surefire is going to kill self fork JVM. The exit has elapsed 30 seconds after System.exit(0).`；run-13（仅 stdio 类）**无**该现象 → 归因为 boot 测试上下文缓存的非守护线程；**具体线程未逐个抓栈，无法确认**，故不升格为 DEF，登记于 `verify\not-run.md` §3。

## 复扫方法（可重复执行，PowerShell 7）

```powershell
# 1) 台账非 PASS 行全列（现算，不手抄）
$rows = [IO.File]::ReadAllLines("E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\evidence\D61\demo\fault-drill-rows.jsonl") |
        Where-Object { $_.Trim() } | ForEach-Object { $_ | ConvertFrom-Json }
$rows | Where-Object { $_.verdict -notmatch 'PASS' } |
        Select-Object caseId, testMethod, transport, observed, recoveryCost | Format-List
# 2) 表名口径现扫
Select-String -Path "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D61\**\*" -Pattern 'd61_auth_principal','two_auth_principal','d60_auth_principal'
```
