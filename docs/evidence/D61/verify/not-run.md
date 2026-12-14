# D61 未执行项与阻塞项（NOT RUN / BLOCKED）——不得描述为通过

> 口径：AGENTS §1.3／§4.2——`NOT RUN` 不是完成状态；因环境、权限或外部依赖无法执行时，标记阻塞、影响与替代证据，交由用户决定是否豁免。
> 台账实数：**109 行 = 102 PASS ＋ 6 FAIL→DEF ＋ 1 NOT RUN**（run-19 合并轮现算，脚本 `docs\temp_docs\D61\gen-fault-report.ps1`）

## 1. 台账内正式 NOT RUN（1 行）

| 锚点 | 项 | 为何未执行 | 影响 | 替代证据 | 恢复代价 |
|---|---|---|---|---|---|
| **F10（drill09）** | 真服务端**进程级重启**臂（boot 内） | E2E 演练与 Spring Server 同 JVM 同进程，boot 测试内无法 kill 并重启自身宿主进程；`-Dd61.e2e.drill=true` 门控下的跨进程臂（子进程 server）本轮未开启 | "服务重启后客户端恢复路径"缺**真进程**级证据 | ① 组件级等价臂已实跑：DELETE 会话→200 后同号再发 **404**（`test\server-restart.md`）；② 桩服务内**同端口重建**（JDK `HttpServer` 停后重建，重连矩阵 11 例）；③ 服务端 `closeGracefully` 后 transport 拒新会话（F76） | 整进程重启，或启用子进程 server 臂（需另起一轮 mvn） |

## 2. 授权面外、本代明确不执行（4 项，状态一律 NOT RUN）

| 项 | 状态 | 原因（授权/规则依据） | 替代证据与结论边界 |
|---|---|---|---|
| A20：`tool-callback-converter` **开态反证** | NOT RUN | 不在本代授权面（§3.2 未列）；开启会触及工具注册链，与 D-08"零新增门控键"取向冲突 | 已以**关态**取证：`startup\autoconfig-fuse-recheck.md` 复核 fuse 语义成立。**不得**据此断言开态行为 |
| A12：真进程重启臂 | 见 §1 F10 | 采 **D-05 甲**（JDK `HttpServer` 桩模拟重启）交付，真进程臂属可选加强 | 桩侧结论已标 transport 字段；真 Tomcat 侧另有 9 行 E2E 佐证 |
| M48：会话号跨身份／跨重启复用 | NOT RUN | 前代遗留，本代任务书未授权该实验面（需跨身份矩阵＋真重启） | 已取相邻证据：非法帧 400 后 nextPing=200（会话存活）；DELETE 后同号 404（会话失效）。**身份维度未测** |
| 真模型外呼（端到端 AI 对话经 MCP 调用） | 禁止 | §3.2 明确未授权真实模型调用；全程零联网 | E2E 只到"真 boot ＋ 真 Tomcat async ＋ 本地 MCP 面"，模型侧以既有桩／反射取值替代 |

## 3. 观察项（非缺陷、未定论，禁写成已归因）

1. **fork JVM 退出延迟 30s**：run-12／run-14／run-19 出现，run-13（仅 stdio 类）不出现 → 归因**指向** boot 上下文缓存的非守护线程；**未逐个抓栈，无法确认**具体线程名与持有者。影响：CI 单轮耗时＋约 30s，不影响测试结论（结果在 kill 前已全部输出，`Tests run: 138, Failures: 0, Errors: 0, Skipped: 0` 已打印）。
2. **JDK HttpClient 线程增长**：反复建销臂实测 `appLingering=0 / jdkAdded=39`（F72）——每枚 client 携 `java.net.http` selector/executor 线程。**既不判为应用泄漏**（应用自有 `d61-*` 线程零残留）**也不判为已回收**（JDK 侧增长为观察量）。
3. **`getDatabaseProductVersion()` 读数 9.7.0**：与 MySQL 驱动版本同值（服务端实际为 8.x 系），存疑不作结论，详见 `verify\db-probe.md` §4。

## 4. 复算与复跑

```powershell
# 台账三态现算
$rows = [IO.File]::ReadAllLines("E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\evidence\D61\demo\fault-drill-rows.jsonl") |
        Where-Object { $_.Trim() } | ForEach-Object { $_ | ConvertFrom-Json }
$rows.Group-Object verdict | Select-Object Name, Count
# 复跑（须带门控；台账由测试自身按 D61_EVIDENCE_DIR 落盘）
$env:D61_EVIDENCE_DIR = "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\evidence\D61\demo"
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o -f `
  "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D61\D61_MCP_FATT\pom.xml" test `
  "-Dtest=McpTimeoutThreeRulersTest,McpHealthThreeStatesTest,McpReconnectAndRestartTest,McpIllegalFrameInjectionTest,McpErrorSurfaceTest,AuthContextFilterRejectSplitTest,McpStdioPipeFaultTest,McpShutdownChainTest,McpTransportSurfaceProbeTest,McpFaultConfigMatrixTest,E2eFaultDrillIT" `
  "-Dd61.e2e.drill=true" "-DfailIfNoSpecifiedTests=false" *> "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\evidence\D61\logs\mvn-run-20-consolidated.log"
```
