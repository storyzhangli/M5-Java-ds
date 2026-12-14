# D61 故障配置矩阵（S18/S19 族）——键面／缺失／错配／装配双源

> 来源：`McpFaultConfigMatrixTest`（11 例）＋ `E2eFaultDrillIT` 装配臂 ＋ 类面探针臂；台账锚点标注于每行。
> 三态：本件全为**已执行**（PASS／FAIL→DEF）。`NOT RUN` 项见 `verify\not-run.md`。

## 1. 键面在册性（配置源本身）

| 锚点 | 判据 | 实测 |
|---|---|---|
| F99 | client 侧**仅**声明 streamable-http 连接块（未同时铺多传输） | `connect`／`initialization`／`openConnectionOnStartup` 三键在位（`application-mcpclient.yml`，1955 B／40 行，＋7/−0） |
| F100 | **主 `application.yml` 零动**：`client.enabled` 等五闸默认值不因本代改变（I7） | `mcp`／`client`／`server`／`toolcallback` 段在位；`git diff --name-only` 不含主 yml |
| F104 | 禁令复证：本代**不在同 JVM 开** `server.stdio`（§11 死路在册） | `stdio=true` 命中 **0**（词面复扫） |
| — | 零新增门控键（**D-08 甲**） | 三旋钮挂既有前缀，未新增 `if(enabled)` 类开关 |

## 2. 配置缺失与错配（负向面）

| 锚点 | 注入 | 期望 | 实测 | 判定 |
|---|---|---|---|---|
| F31 | **token 空**（环境变量未注入） | 装配不崩、出帧不带 `Authorization` | `frames=3 anyAuth=false` | PASS（缺失可观测，不静默伪造身份） |
| F32 | token 在册 | 出帧带 `Authorization`，帧件**只留有无不留值**（I10） | `anyAuth=true`／帧件零 token 原文 | PASS（脱敏落盘） |
| F33 | **endpoint 写错** | 握手失败**可判别**，不静默成空工具集 | `RuntimeException` | PASS（依实测新增 `expectedPath`＋路径不匹配即 404 的桩分支，否则该臂假通过） |
| F34 | **url 完全不可达** | `connected=false`／探针 `NEVER_CONNECTED`／`callbacks()` 行为如实 | `state=NEVER_CONNECTED handed=0 probed=0 alive=0 elapsedMillis=0 budgetMillis=3000 lastFailure=none` ＋ `RuntimeException` | **FAIL→DEF**（DEF-D61-01：`callbacks()` 不可用即抛，与在册表述不符，按实测改判） |
| F28 | 启动期服务端不可达 | 不阻塞容器刷新，且有界 | `elapsed=19ms failure=none` | PASS |
| F107 | 公共属性键面 | 是否可承载 per-connection 超时 | getters=`[getName, getRequestTimeout, getToolcallback, getType, getVersion, isEnabled, isInitialized, isRootChangeNotification]` → **无** | PASS（结论：三把尺只能经 builder 注入，ADR-D61-02） |
| F108 | autoconfig 路线 | `ConnectionParameters` 分量 | `components=[url, endpoint]` | PASS（autoconfig 路线证伪） |

## 3. 装配双源核验（S18／S19）

| 锚点 | 判据 | 实测 | 说明 |
|---|---|---|---|
| F30 | 微型上下文内 `enabled=true` 时**恰好 1 枚** client bean（无第二源） | `bean=d61McpSyncClient initialized=false` | 与 autoconfig 不重复建链；详见 `startup\autoconfig-fuse-recheck.md` |
| F98 | `openConnectionOnStartup` 是否真进构件 | `openConnectionOnStartup=true`／`resumableStreams=true`（后者为 SDK 默认） | 构件字段实测，非配置声明推定 |
| F103 | 官方扩展点覆盖面 | customizer 可调 `requestTimeout=true initializationTimeout=true`，**transport 位=false** | `McpSyncClientCustomizer` 只 1 法，拿不到 transport ⇒ 身份注头仍需手搓 bean |
| F102 | 类面可用性 | client 3 套／server 4 套传输均在既有依赖内可加载 | **无需新增依赖**（零 pom 达成） |
| F105 | 缺位面 | webmvc/webflux 系 **5 枚**传输类不在 classpath | 要"全实现"须先加依赖（授权外），ADR-D61-01 论据 |
| F109 | server builder 面 | streamable **8 法**／stateless **6 法**（stateless 无 `mcpEndpoint`） | 迁 STATELESS 须重设计端点与会话语义 |

## 4. 三旋钮生效值（boot 内，非 builder 单测）

| 锚点 | 项 | 实测 |
|---|---|---|
| F15（drill05） | 反射取构件内值 | `connect=Optional[PT2S]`／`socketReadTimeout=1000`／`open=false` |
| F95 | 尺1（无监听） | `RuntimeException` / **4ms** |
| F96 | 尺2（慢应答） | `ReactiveException` / **413ms** |
| F97 | 尺3×4001 信封 | `RuntimeException` / **911ms**（对照 D59 在册约 8s 阻塞） |
| F38 | 探活超预算 | `state=HANDED_BUT_DEAD / elapsedMillis=410 / budgetMillis=400 / lastFailure=budget_exceeded` |
| F36 | 头号结论 | 服务端进程消失后 `connected()` **仍报真**，探针同时判 `HANDED_BUT_DEAD`（`lastFailure=ReactiveException`） |

## 5. 微型上下文的两处返工（方法论留痕）

1. **根因**：裸 `AnnotationConfigApplicationContext` **不装** Boot 的 `ApplicationConversionService` ⇒ `@Value` 注入 `"2s"` 无法转 `Duration`（`no matching editors or conversion strategy found`）。**修复**：`contextWith()` 显式 `setConversionService(ApplicationConversionService.getSharedInstance())`。
2. **改判**：bundle 臂断言由"期望值"改为**实测值** `visibleToolNames() == [get_device_status]`；**不以断言迁就实现**，两者差异已入 `test\fault-test-report.md`。

## 6. 复跑

```powershell
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o -f `
  "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D61\D61_MCP_FATT\pom.xml" test `
  "-Dtest=McpFaultConfigMatrixTest" *> "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\evidence\D61\logs\mvn-run-22-config-matrix.log"
```
