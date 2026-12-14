# D61 传输决策记录（交付物 2）

> 决策主体：ADR-D61-01（传输选型收敛）＋ ADR-D61-02（三旋钮落点）＋ ADR-D61-03（健康探针）。本件是**面向复用**的决策摘要与复扫方法，不重复 ADR 全文。
> 授权依据：用户"按这 12 项甲案默认直接开工"（D-01／D-02／D-05／D-09／D-10 甲）。

## 1. 决策结论（三条）

| # | 结论 | 关键实测 | 状态 |
|---|---|---|---|
| C1 | **主链只走 streamable HTTP（servlet 栈）**；不接线 SSE 客户端链与 stdio 客户端链 | 桩面＋真 Tomcat 面共 109 行覆盖 7 个故障维度；webmvc/webflux 5 枚类 **ClassNotFound**（F106 类面探针） | 已采纳 |
| C2 | **stdio 仅建最小故障 harness 取证，不进生产链** | `McpStdioPipeFaultTest` 15 例（含空行死流、EOF、`closeGracefully` 可重复） | 已采纳（D-09 甲） |
| C3 | **超时三旋钮落手搓 bean ＋ `SyncSpec`，不扩公共属性面** | `SyncSpec` 有 `requestTimeout/initializationTimeout` **无 transport 位**；`ConnectionParameters` record 仅 `url/endpoint` | 已采纳（D-02 甲） |

## 2. 传输面对照（本代现扫，非记忆）

| 维度 | streamable HTTP（servlet） | SSE（http client） | stdio | webmvc／webflux 服务端面 |
|---|---|---|---|---|
| 是否在产链 | **是** | 否（本代不接） | 否（仅 harness） | **构件缺位** |
| 注头能力 | `customizeRequest`／`httpRequestCustomizer` | **同样具备**（`httpRequestCustomizer`／`asyncHttpRequestCustomizer`／`customizeClient`／`customizeRequest`） | 不适用 | 不适用 |
| 超时位 | builder 侧可设 connect；`SyncSpec` 侧 request/initialization | 同 builder 模式 | 客户端 `close()` 为同步 `waitFor()` **无超时形参** | — |
| 协议版本声明 | servlet 面 **4 版并存**（`…Provider`／`-Version0_10`／`-Version0_14`／`-Version1_0`） | — | **仅 1 版**（`2024-11-05`，F84） | — |
| 坏帧存活语义 | 400 后**会话存活**（F42 nextPing=200） | — | **单条坏帧即死流**，空行同（F91/F82，DEF-D61-03） | — |
| 会话终止 | DELETE→200，同号再发 **404**（F55） | — | 无会话概念（进程即流） | — |
| 关闭语义 | `closeGracefully()` 首调/重复**均 true**（F71） | — | `closeGracefully()` **void**、可重复（F92） | — |
| 进程模型 | 同 JVM 内 async servlet（真 Tomcat 已验） | 同 JVM | **独立子进程**（单参会劫持本 JVM `System.in/out`） | — |

## 3. 撤销的论据（诚实记录）

- ~~"SSE 传输面缺授权注头位，故必须手搓 bean"~~ → **已证伪**（F106：SSE builder 有四个注头位）。
- 替换为成立差集：① `SyncSpec` 无 transport 位；② `ConnectionParameters` 仅 `url/endpoint`；③ stdio 客户端 `close()` 无超时；④ 版本族规模差（4 vs 1）；⑤ 坏帧存活语义差。
- 死路清单同步更新：原"死路 55（SSE 无注头位）"作废，改为"死路：以属性面/builder 单测代替 boot 内实测判定超时生效"。

## 4. 复扫方法（后代一键复证）

```powershell
# J1 构件内类面（webmvc/webflux 是否仍缺位）——须用 JDK21 javap
& 'D:\SoftwareInstall\JDK\JDK21\bin\jar.exe' -tf 'D:\SoftwareInstall\Apache\repository\io\modelcontextprotocol\sdk\mcp-servlet\0.18.3\mcp-servlet-0.18.3.jar' |
  Select-String -Pattern 'TransportProvider'
& 'D:\SoftwareInstall\JDK\JDK21\bin\javap.exe' -classpath <jar> io.modelcontextprotocol.server.transport.<Class>

# J2 属性面 getter（是否新增超时位）＋ SyncSpec 方法集（是否新增 transport 位）
#   现成件：docs\temp_docs\D61\scan-02-javap-transport.ps1 ／ javap-transport-surface.txt

# J3 三把尺＋真 Tomcat 取值（须带门控）
$env:D61_EVIDENCE_DIR = "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\evidence\D61\demo"
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o -f `
  "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D61\D61_MCP_FATT\pom.xml" test `
  "-Dtest=McpTransportSurfaceProbeTest,McpTimeoutThreeRulersTest,E2eFaultDrillIT" "-Dd61.e2e.drill=true" `
  *> "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\evidence\D61\logs\mvn-run-21-transport-recheck.log"
```

## 5. 已知边界

1. 桩面（JDK `HttpServer`）与真 Tomcat async 语义不同：帧永不回时桩侧同步派发不超时（run-04 实测 6000ms 无超时），真面 910ms 落 4001 信封 ⇒ **凡涉 async／挂起语义以 E2E 真 boot 行为准**。
2. 四版本 servlet 类仅证"并存可加载"，未做逐一互操作矩阵（ADR-D61-01 R2）。
3. stdio 无生产链结论 ⇒ 本记录**不构成**"项目已支持 stdio 传输"的表述。
4. 所有毫秒数为本机观测（同机同负载可复现，跨环境仅可作量级参照）。
