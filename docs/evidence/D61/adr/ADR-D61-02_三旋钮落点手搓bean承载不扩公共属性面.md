# ADR-D61-02：三旋钮（连接超时／请求超时／初始化超时）落点——手搓 bean 承载，不扩公共属性面

> 决策日期：2026-12-14｜状态：已采纳｜授权依据：任务书 §8 甲案 **D-02（改 `McpClientBridgeConfiguration` 三旋钮）**＋ **D-08（零新增门控键）**＋ 用户"按这 12 项甲案默认直接开工"
> 实测锚点：`dependency\transport-surface.md`＋`test\timeout-three-rulers.md`＋`startup\autoconfig-fuse-recheck.md`＋`demo\fault-drill-rows.jsonl`（drill05）＋`logs\mvn-run-06b/11/19`

## 1. 背景与问题

D59/D60 的客户端链由 `McpClientBridgeConfiguration` 手搓 `McpSyncHttpClientRequestCustomizer`（注入 Bearer／`X-D60-*` 身份头）。本代要加三个超时旋钮：`connectTimeout`／`socketReadTimeout(requestTimeout)`／`initializationTimeout`。

可选落点有两种：**甲**——继续在手搓 bean 内装配（只改 bridge 一个类）；**乙**——把旋钮做成公共配置属性、交给 autoconfig 的 `SyncSpec`。乙要动的是被四代共用的属性面，甲只动本代 bridge。

## 2. 决策

1. **采甲**：三旋钮全部在 `McpClientBridgeConfiguration` 内装配——`connectTimeout` 落 transport builder，`requestTimeout`／`initializationTimeout` 落 `McpClient.SyncSpec`；配置键挂在本代既有前缀下，**不新增公共属性类**。
2. **D-08 零新增门控键成立**：旋钮缺省时走 SDK 默认，不引入 `if(enabled)` 之类新开关分支。
3. **autoconfig 面保持关闭**：`startup\autoconfig-fuse-recheck.md` 复核 fuse 语义——手搓 bean 在场时 autoconfig 不重复建链，两条路径不同时生效。

## 3. 决策理由（实测支撑）

| # | 实测事实 | 对决策的作用 |
|---|---|---|
| F1 | `McpClientCommonProperties` 的 getter 全集（反射现扫）＝`[getName, getRequestTimeout, getToolcallback, getType, getVersion, isEnabled, isInitialized, isRootChangeNotification]`——**无** `connectTimeout`、**无** `initializationTimeout` | 公共属性面根本不承载这两个旋钮；走乙方案必须先改公共属性类（跨代契约面），不是"配一下就行" |
| F2 | `McpClient.SyncSpec` 方法集（反射现扫）含 `requestTimeout(Duration)`／`initializationTimeout(Duration)`，但**无任何 transport 位**（transport 只在 `McpAsyncServer`／`McpClient` 的**静态工厂**形参里） | 即便把 request/initialization 交给 `SyncSpec`，`connectTimeout` 仍**只能**在 transport builder 上设 ⇒ 手搓 bean 无法回避 ⇒ 甲方案的增量最小 |
| F3 | streamable 客户端属性真身＝`…autoconfigure.properties.McpStreamableHttpClientProperties$ConnectionParameters`，为 `record` 且组件仅 `url`／`endpoint` | 印证"属性面不承载超时"，排除"其实有配置位我没找到"的可能 |
| F4 | 三把尺实测（`McpTimeoutThreeRulersTest` 10 例全绿）：尺1 无监听 **4ms**／`RuntimeException`；尺2 慢应答 **400ms**／`ReactiveException`；尺3 永不回帧 **608ms**（对照在册 8000ms 阻塞）；尺3＋4001 信封 **910ms**；层2 id 错配 **1506ms** | 三旋钮生效即可量：连接面 4ms 级、请求面 400ms 级、初始化面 608ms 级 ⇒ 甲方案落地后确实达成超时预算目标 |
| F5 | E2E 真 boot 内反射取值（drill05）：`connect=Optional[PT2S]`／`socketReadTimeout=1000`／`open=false`，且探针臂 drill04 在同 boot 内 `ALIVE/elapsedMillis=17` | 证明甲方案的旋钮在**真 Tomcat async** boot 内贯通，而非仅在裸 builder 上成立（跨代在册 Δ：D59 曾以 builder 单测代替 boot 内实测） |

## 4. 不做的备选方案及理由

| 备选 | 不做的理由 |
|---|---|
| B1（乙案）扩 `McpClientCommonProperties`／新增 `D61McpClientProperties` 公共属性类 | 触碰四代共用的属性契约面：AGENTS §2.1 与 §6.3 禁止擅自改变公共契约；且 F2 显示即使扩了属性类，`connectTimeout` 仍需手搓 bean 装配 → 乙案是"多改一处公共面，却仍不省甲案的改动" |
| B2 交给 autoconfig 建链、只删手搓 bean | 身份注入是 D59/D60 已冻结的既有机制（`X-D60-*`＋Bearer）；F2 的 `SyncSpec` 无 transport 位 ⇒ 删手搓 bean 后**无注头入口**（`connectionParameters` 只吃 `url/endpoint`），等于回退前代授权面（§3.2 未授权） |
| B3 用 `McpSyncClientCustomizer` 替代手搓 bean | 实测该接口**只有 1 个方法**且入参为 `SyncSpec`：可设 `requestTimeout/initializationTimeout`，**同样拿不到 transport** ⇒ 与 B2 同样无法承载 `connectTimeout`；本代已把该接口纳入覆盖面（`McpTransportSurfaceProbeTest` 臂）以固化结论，但不改接线主体 |
| B4 把三旋钮做成运行时可热调 | 客户端为单例 bean、transport 参数在构造期定；热调需重建链，与 `ToolRegistrationGuard`／bundle 单例语义冲突，且属未授权改动 |

## 5. 偏差申报

1. **原拟论据撤销**：本 ADR 初稿（run-06 前）拟以"SSE 传输表缺授权注头位，故须手搓 bean"作主论据；run-06b javap 实测证伪（SSE builder 有 `httpRequestCustomizer/asyncHttpRequestCustomizer/customizeClient/customizeRequest`）→ 论据**删除**，改用 F2＋F3 的**结构字段差**（无 transport 位／`ConnectionParameters` 仅 `url/endpoint`）。
2. **覆盖面补强**：因该证伪，新增 `McpSyncClientCustomizer` 臂与 `ConnectionParameters` 组件臂两枚实测，使结论在"有注头位但无 transport 位"的准确形态上成立（未列入原在册臂清单，属本代增量）。
3. **口径修正**：任务书 §7 基线表把 `requestTimeout` 写作"客户端请求超时"，实测其在 streamable 面上表现为 transport 的 `socketReadTimeout`（drill05 反射值）⇒ 本代文档统一表述为"读超时（requestTimeout 语义）"。

## 6. 遗留风险

| 风险 | 实测边界 | 处置 |
|---|---|---|
| R1 手搓 bean 与未来 autoconfig 演进脱钩 | 若 SDK 后续在 `ConnectionParameters` 增加超时组件，本代手搓面需回改 | 已在 `startup\autoconfig-fuse-recheck.md` 留下复核方法（反射 getter 集），后代一键复扫即可判定 |
| R2 超时值为本机实测 | 4ms/400ms/608ms/910ms/1506ms 均为本机 JDK HttpServer 桩＋本机 Tomcat 的观测值，跨机网络与负载会变 | 文档中以"量级/判据"表述并附原始 JSONL 行，不写成绝对 SLA |
| R3 `initializationTimeout` 与 `requestTimeout` 竞态未穷尽 | 层2（id 错配）实测 1506ms 落在两旋钮之间，具体由哪一旋钮终结未逐臂定论 | 登记 `verify\adjudication-pending.md`；已保证"有界、不无限挂起"这一硬结论 |
| R4 零门控键＝无紧急关闭位 | D-08 甲不新增开关，若现场需临时回退 autoconfig 链，只能改代码 | 在 §配置基线表标注回退路径与影响文件 |
