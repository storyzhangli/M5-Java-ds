# D61 进程与端口残留终判（A12 之可交付部分）

> 方法：**只读枚举**（`Get-NetTCPConnection -State Listen` ＋ `Get-CimInstance Win32_Process`），逐件读取**完整命令行**归属，**未按进程名判定、未杀任何进程**（AGENTS §2.5 与 §3.2 授权边界）。
> 时点：2026-12-14（run-19 合并轮完成之后）。

## 1. 端口面

| 端口 | 用途 | LISTEN 数 | 判定 |
|---|---|---|---|
| 9090 | 本代 E2E 演练／桩服务 | **0**（演练前 0／演练后 0） | 无残留监听 |
| 8080 | 常规 boot 测试 | **0** | 无残留 |
| 8999／18080 | 故障注入桩常用位 | **0／0** | 无残留 |
| 7848／8848／8888／9848／9849 | 被 PID 8556 持有 | 5 | 属**用户既有 Nacos standalone**（`-Dnacos.standalone=true`），**非本代起、未触碰** |

## 2. 进程面（扫描时点 `java.exe` 共 6 枚，逐一归属）

| PID | 命令行归属（现读片段） | 是否本代（two-lp） | 处置 |
|---|---|---|---|
| 8556 | `…java.exe -Dnacos.standalone=true -Dnacos.deployment.mode="merged" …` | 否（用户既有服务） | **不触碰** |
| 15036 | `…plexus-classworlds… -o -B -f D61\pom.xml -pl D61_MCP_FATT test`，工作目录 `E:\AI\project\**AI-Learning-one**\M5-Java` | 否（**one 线**，另一窗口） | **不触碰** |
| 21224 | `java -javaagent:…mockito-core-5.17.0.jar … surefire…_jvmRun1`（父进程 `cmd.exe` PID 30360，起于 12:40:33） | 否——时间与 PID 15036（12:40:09）吻合，为 **one 线 mvn 的 surefire fork** | **不触碰** |
| 14460 | `java -cp E:\AI\project\**AI-Learning-one**\M5-Java\docs\temp_docs\D61\killprobe-classes D61KillProbe child`（起于 11:16:29） | 否（**one 线**探针子进程） | **不触碰** |
| 28856 | `java -Dfile.encoding=UTF-8 -cp E:\AI\project\**AI-Learning-one**\M5-Java\docs\temp_do…` | 否（one 线） | **不触碰** |
| 29204 | `java.exe -cp E:\AI\project\**AI-Learning-one**\M5-Java\D61\D61_MCP_FATT\target\test-classes …` | 否（one 线测试 JVM） | **不触碰** |

**归属命令（本代，two-lp）的 java 进程数＝0**（过滤 `CommandLine -match 'AI-Learning-two-lp'`）；跨代回归脚本（`cross-gen-regress.ps1`）残留进程数＝**0**（后台任务已 completed）。

## 3. 终判

1. **本代零残留**：run-19 及各分轮结束后，无 two-lp 路径的 java 进程、无本代端口监听。surefire 出现过的 `kill self fork JVM`（退出延迟 30s）为**正常回收**（ForkExitHandler 主动终止），非泄漏。
2. **同名不同线风险登记**：本机同时存在 **one 线 D61**（`AI-Learning-one\M5-Java\D61\D61_MCP_FATT`）与 **two-lp 线 D61**（本代），模块名完全相同 ⇒ 依 AGENTS §0.4「禁止把一线的表前缀、HEAD、端口、类名、枚举、遗留事项和测试数字带入另一线」，本代所有证据件路径一律以 `AI-Learning-two-lp` 为前缀书写，引用他线数字须显式标注。**本件所列 one 线进程不属于本代，不构成本代残留证据。**
3. **零清理动作**：本轮**未**杀任何进程、未改任何服务状态；如需清理 one 线残留，须由该线窗口自行按其规则处理。

## 4. 复扫

```powershell
9090,8080,8999,18080 | ForEach-Object { "listen $_ = " + @(Get-NetTCPConnection -State Listen -LocalPort $_ -EA SilentlyContinue).Count }
$all = @(Get-CimInstance Win32_Process -Filter "Name='java.exe'")
"java 进程数=$($all.Count)  本线(two-lp)数=" + @($all | Where-Object { $_.CommandLine -match 'AI-Learning-two-lp' }).Count
$all | ForEach-Object { "PID=$($_.ProcessId) :: " + $_.CommandLine.Substring(0,[Math]::Min(140,$_.CommandLine.Length)) }
```
