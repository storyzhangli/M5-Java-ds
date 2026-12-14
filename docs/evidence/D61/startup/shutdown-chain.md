# D61 A17｜关闭链路取证（S17，容器级实测＋线程卫生）

- 测试件：`McpShutdownChainTest`（12 例全绿，3.6 s）；台账行 **F72–F77、F92**；日志 `logs\mvn-run-10-full-suite.log`／`mvn-run-12-consolidated.log`／`mvn-run-13-stdio-only.log`／`mvn-run-14-drill-only.log`。
- 要求来源：§15 验收 4（`destroyMethod` 的**真调用**须容器级证据，非注解存在；D60 有「空壳 `@PreDestroy`」先例＝死路 57）。

## 1. 在册关闭面五处的本代实测

| 位置 | 形态 | 本代实测 | 判定 |
|---|---|---|---|
| `McpClientBridgeConfiguration` L120 `@Bean(destroyMethod="closeGracefully")` | 返回 **boolean** | Spring **确实调用**该 boolean 返回方法（F77 容器实测，适配性成立——非 void 返回不影响销毁调用） | PASS |
| `McpSyncClient#closeGracefully()` | boolean | 首调 true；**重复调用仍 true**（F 系实测）⇒ 幂等口径本代更正为「返回值不可用于判定是否首次关闭」 | PASS（口径变更） |
| `McpTransport#closeGracefully()` | `Mono<Void>` | stdio 面 first=void／second=void，可重复、正常完成（F92） | PASS |
| `McpStdioServerMain` L50 shutdown hook | 调 **`close()`** 非 graceful | 在册差异成立（F75）⇒ **DEF-D61-04**，建议统一 graceful，**待授权** | 登记 |
| `ToolAssemblyConfiguration` L204 ＋ `ToolInvokeService#shutdown()` L930 | `destroyMethod="shutdown"`／`virtualThreads.shutdownNow()` | 在册未触碰（零改动） | 只读复证 |

## 2. 关闭后的行为面

| 场景 | 实测 | 判读 |
|---|---|---|
| graceful 关闭后再发调用 | `RuntimeException`（F74） | **不会静默重连**，失败可判别 |
| `close()`（非 graceful） | 会话同样终结，`listTools` 抛异常（F73） | 与 graceful 构成可核对差集 |
| 服务端侧 `provider.closeGracefully()` | transport 不再接受新会话（F76） | 服务端关闭有效 |

## 3. 线程卫生（F72）

8 轮「建 client → 握手 → 探活 → graceful 关闭」后：**应用自有 `d61-*` 线程零残留**；
JDK 侧新增存活线程 **38**（每枚 client 携 `java.net.http` selector/executor 线程，由 JDK 在引用回收后终结，不由 `closeGracefully()` 同步回收）。
本代判据只锁「应用自有线程零残留」，JDK 侧数值作观察量入报告——**既不记为本代泄漏，也不记为已回收**。

## 4. JVM 退出延迟归因（本代新增实测，非推测）

| 轮 | 组成 | `Surefire is going to kill self fork JVM…30 s` 是否出现 |
|---|---|---|
| run-13 | 仅 `McpStdioPipeFaultTest`（无 boot） | **未出现** |
| run-14 | 仅 `E2eFaultDrillIT`（真 boot） | **出现** |
| run-12 | 全量＋drill | 出现 |

⇒ 归因：**boot 测试上下文缓存留下的非守护线程**（Tomcat／MCP client 侧）使 fork JVM 延迟 30 s 被强杀；
stdio 管道臂与桩服务自身不产生该现象。影响＝CI 时长与「关闭链是否真清干净」的间接信号，**不影响判定结果**；
具体线程清单未逐个抓栈确认（**无法确认**级事实），已在 `verify\not-run.md` N-6 登记为待办。
