# D61 故障测试报告（MCP 故障与传输测试）

> 生成方式：`docs\temp_docs\D61\gen-fault-report.ps1` 读取 `demo\fault-drill-rows.jsonl` 现算，无人工填数。
> 采集件：`McpLoopbackStub`（可编程环回桩）＋ `FaultLedger`（九列行采集，JVM 关闭钩子导出）。
> 执行轮：`mvn-run-12-consolidated.log`（全量 11 类同 JVM，含 E2eFaultDrillIT 演练臂）。

## 1. 总量与判定分布

| 指标 | 数值 | 统计口径 |
|---|---|---|
| 台账行数 | 109 | JSONL 非空行；一行＝一次故障注入观测（一例可产多行，故与测试例数不等） |
| 测试执行数 | 138 | surefire `Tests run`（10 类 129 例 ＋ E2eFaultDrillIT 9 例） |
| 失败数 | 0 | surefire `Failures` |
| 错误数 | 0 | surefire `Errors` |
| 跳过数 | 0 | surefire `Skipped`（演练轮显式开门控） |
| 判定 `PASS` | 102 | 台账 verdict 字段分组 |
| 判定 `FAIL→DEF` | 6 | 台账 verdict 字段分组 |
| 判定 `NOT RUN` | 1 | 台账 verdict 字段分组 |

> **verdict 口径**：`PASS`＝注入行为与期望一致；`FAIL→DEF`＝注入揭示产品缺陷（只登记不改，授权外）；`NOT RUN`＝本代不可执行且已说明替代臂。

## 2. 按传输面分布

| 传输面 | 行数 | 说明 |
|---|---|---|
| `服务端自身` | 3 | 注入所用传输/载体 |
| `工具结果层` | 6 | 注入所用传输/载体 |
| `跨传输对比` | 1 | 注入所用传输/载体 |
| `跨传输对照` | 1 | 注入所用传输/载体 |
| `类面探针` | 7 | 注入所用传输/载体 |
| `配置错配` | 1 | 注入所用传输/载体 |
| `配置面` | 3 | 注入所用传输/载体 |
| `配置缺失` | 2 | 注入所用传输/载体 |
| `配置在册` | 1 | 注入所用传输/载体 |
| `容器·关闭链` | 1 | 注入所用传输/载体 |
| `三源汇总` | 1 | 注入所用传输/载体 |
| `装配矩阵` | 1 | 注入所用传输/载体 |
| `boot·真 Tomcat` | 9 | 注入所用传输/载体 |
| `E-D61 复核` | 2 | 注入所用传输/载体 |
| `servlet-filter` | 8 | 注入所用传输/载体 |
| `stdio` | 1 | 注入所用传输/载体 |
| `stdio·管道` | 15 | 注入所用传输/载体 |
| `streamable-http` | 28 | 注入所用传输/载体 |
| `streamable-http·client` | 4 | 注入所用传输/载体 |
| `streamable-http·server` | 14 | 注入所用传输/载体 |

## 3. 九列全量台账

| # | 用例 | 传输面 | 注入点 | 前置配置 | 期望 | 实测 | 恢复代价 | 判定 | 时间戳 |
|---|---|---|---|---|---|---|---|---|---|
| 1 | `F01` MCP 面凭据过期：401（未认证轴，不得复用 403） | servlet-filter | MCP 面·过期 | AUTH_EXPIRED | 401 | status=401 | 无 | PASS | 2026-12-14T12:32:03.060752400+08:00 |
| 2 | `F02` REST 面无凭据：仍 200 + 业务信封 4001（前代契约逐字保留，禁被分流波及） | servlet-filter | REST 面·无凭据 | AUTH_REQUIRED | 200 + code 4001 信封 | status=200 code=4001 | 无 | PASS | 2026-12-14T12:32:03.129282400+08:00 |
| 3 | `F03` MCP 面 token 不存在：401（不暴露资源存在性差异） | servlet-filter | MCP 面·查无此人 | AUTH_INVALID | 401 | status=401 | 无 | PASS | 2026-12-14T12:32:03.138359100+08:00 |
| 4 | `F04` MCP 子路径同样分流（端点前缀判定，非精确串匹配） | servlet-filter | MCP 面·子路径 | AUTH_REQUIRED | 前缀命中同样 401 | status=401 | 无 | PASS | 2026-12-14T12:32:03.156778300+08:00 |
| 5 | `F05` MCP 面无凭据：401 + JSON-RPC 错误对象（不再是 200+4001） | servlet-filter | MCP 面·无凭据 | AUTH_REQUIRED | 401 + jsonrpc error | status=401 code=-32001 | 无 | PASS | 2026-12-14T12:32:03.168790300+08:00 |
| 6 | `F06` MCP 面格式非法：仍 401（未认证轴），不与已认证被拒混码 | servlet-filter | MCP 面·格式非法 | AUTH_FORMAT_INVALID | 401 | status=401 | 无 | PASS | 2026-12-14T12:32:03.174787900+08:00 |
| 7 | `F07` MCP 面凭据存储不可达：503 fail-closed（不把依赖故障伪装成认证失败） | servlet-filter | MCP 面·存储不可达 | AUTH_STORE_UNAVAILABLE | 503 | status=503 | 无 | PASS | 2026-12-14T12:32:03.189311900+08:00 |
| 8 | `F08` MCP 面账号被停用：403（已认证但被拒轴，与 401 分列） | servlet-filter | MCP 面·停用 | AUTH_DISABLED | 403 | status=403 | 无 | PASS | 2026-12-14T12:32:03.206099300+08:00 |
| 9 | `F09` drill08 会话终止端到端：DELETE 后同号请求得 404（真容器路径） | boot·真 Tomcat | 会话终止 | 握手取号 → DELETE → 同号码 ping | 200/204 后 404 | delete=200 ping=404 | 重新握手 | PASS | 2026-12-14T12:32:19.692142500+08:00 |
| 10 | `F10` drill09 服务重启臂在 boot 内不可行：登记为 NOT RUN 并给出恢复代价口径 | boot·真 Tomcat | 服务重启 | boot 内同进程 server | 需进程级重启 | NOT RUN（boot 内不可行；等价臂=组件级 404/rotateSession，真进程臂=子进程门控） | 整进程重启（或子进程臂） | NOT RUN | 2026-12-14T12:32:19.709005800+08:00 |
| 11 | `F11` drill06 Δ 直证：裸 POST 无 Authorization 得 401 + JSON-RPC 错误体（不再 200+4001） | boot·真 Tomcat | R1-d 分流 | 裸 POST（无 Authorization） | 401 + jsonrpc error -32001 | status=401 / {"jsonrpc":"2.0","error":{"message":"identity rejected: AUTH_REQUIRED","code":-32001},"id":null} | 带合法凭据 | PASS | 2026-12-14T12:32:19.735390100+08:00 |
| 12 | `F12` drill02 真容器 async 可用：MCP 工具面自环拿到工具集（Mock 载体的 500 属载体限制） | boot·真 Tomcat | async 与工具面 | 同 JVM 双 role 自环（servlet 注册由 Boot 启用 async） | tools/list 成功、可见集恰 1 | names=[get_device_status] | 无 | PASS | 2026-12-14T12:32:20.139948700+08:00 |
| 13 | `F13` drill01 装配计数：client 恰 1、server 恰 1、bundle 在位 | boot·真 Tomcat | 装配计数 | profiles=tool,mcpclient + server/client 双开 | client=1／server=1／bundle=1 | 1/1/1 | 无 | PASS | 2026-12-14T12:32:20.149462300+08:00 |
| 14 | `F14` drill04 健康探针在 boot 下判 ALIVE（生产可用观测口，非 connected() 单轴） | boot·真 Tomcat | 健康探针 | 对容器内真 client 探活 | ALIVE／alive=1 | state=ALIVE handed=1 probed=1 alive=1 elapsedMillis=18 budgetMillis=3000 lastFailure=none | 无 | PASS | 2026-12-14T12:32:20.187198600+08:00 |
| 15 | `F15` drill05 三把尺在 boot 上下文里的实际生效值（@Value→构件贯通） | boot·真 Tomcat | 三把尺贯通 | TestPropertySource 注入 2s/4s + 缺省 false | 构件内 connectTimeout=2s／openConnectionOnStartup=false | connect=Optional[PT2S] open=false | 无 | PASS | 2026-12-14T12:32:20.195197600+08:00 |
| 16 | `F16` drill03 端到端正向调用：经回调链真实往返并回显 OK | boot·真 Tomcat | 正向往返 | 带测试 token 的自环调用 | isError=false 且回显设备号 | [{"text":"{\"toolName\":\"get_device_status\",\"status\":\"OK\",\"reasonCode\":\"TOOL_OK\",\"message\":\"ok\",\"items\":[{\"deviceId\":\"EQ-D61-1\",\"deviceModel\":\"MX-900\",\"deviceType\":\"CNC\",\"... | 无 | PASS | 2026-12-14T12:32:20.338896800+08:00 |
| 17 | `F17` drill07 非法帧端到端：合法 token + 垃圾体 → 400（且错误体在册含堆栈，DEF-D61-02） | boot·真 Tomcat | 非法帧端到端 | 合法 token + 非 JSON 体 | 400 有界；错误体含堆栈（DEF-D61-02 登记） | status=400 / leakStack=true | 需包装错误体（待授权） | FAIL→DEF | 2026-12-14T12:32:20.355998600+08:00 |
| 18 | `F18` stableMessage 封闭：七态各出一词，全部落在在册七词内（措辞漂移即契约漂移） | 工具结果层 | stableMessage 词表 | 七态各取一词 | 全落在七词封闭集内 | ok,ok_empty,args_invalid,denied,data_unavailable,timeout,upstream_error | 无 | PASS | 2026-12-14T12:32:20.367515700+08:00 |
| 19 | `F19` 卫生：工具结果层与服务端面全量输出零禁词、零堆栈行 | 三源汇总 | 禁词现扫 | 工具结果层 8 帧 + 服务端 2 帧拼合现扫 | 禁词表 12 项零命中、零堆栈行 | 命中 0 | 无 | PASS | 2026-12-14T12:32:20.388726300+08:00 |
| 20 | `F20` EMPTY 态：items 序列化为 [] 而非 null（模型面须可迭代） | 工具结果层 | EMPTY 态 | items=空列表 | items=[] 且 isError=false | items=[] totalCount=0 | 无 | PASS | 2026-12-14T12:32:20.390724700+08:00 |
| 21 | `F21` 序列化失败面：不可序列化 items 降级为 mapping_failed，不外带异常文本 | 工具结果层 | 序列化失败 | items 含无属性对象 | 降级 mapping_failed 且零回显 | message=mapping_failed | 无 | PASS | 2026-12-14T12:32:20.396732300+08:00 |
| 22 | `F22` LocalStatusTool 参数校验：三类非法入参各得稳定 error 码 + isError=true | 服务端自身 | 参数校验错误码 | 三类非法入参各一帧 | 三码分立且为稳定串 | unknown_argument,invalid_view,invalid_include_counters | 无 | PASS | 2026-12-14T12:32:20.397729500+08:00 |
| 23 | `F23` 七态全扫：isError 真值表恒定（success 仅 OK／EMPTY），状态集仍为 7 | 工具结果层 | 七态真值表 | 遍历 ToolStatus 全值 | success 仅 OK／EMPTY | OK=false EMPTY=false ARGS_INVALID=true DENIED=true UNSUPPORTED=true TIMEOUT=true ERROR=true | 无 | PASS | 2026-12-14T12:32:20.402257500+08:00 |
| 24 | `F24` OK 态：六键齐备且顺序恒定、isError=false、items 透传 | 工具结果层 | OK 六键 | status=OK／items 1 条 | 六键齐备且顺序恒定 + isError=false | keys=[toolName, status, reasonCode, message, items, totalCount] | 无 | PASS | 2026-12-14T12:32:20.405748400+08:00 |
| 25 | `F25` LocalStatusTool 声明面：恰 1 枚工具、注解按在册值（只读/非破坏/闭世界） | 服务端自身 | 工具声明 | tool() 返回面 | readOnly=true／destructive=false／idempotent=true／openWorld=false | name=d61_local_status | 无 | PASS | 2026-12-14T12:32:20.419761100+08:00 |
| 26 | `F26` LocalStatusTool 正向面：view=summary/catalog 两值合法且零 error 键 | 服务端自身 | 正向快照面 | view=summary(+counters)／catalog | 白名单字段齐、无 error 键 | summary 含 mcpToolCount / catalog 含 catalogToolCount | 无 | PASS | 2026-12-14T12:32:20.424756600+08:00 |
| 27 | `F27` null 入参：走在册稳定形（不抛 NPE、toolName 落 unknown、isError=true） | 工具结果层 | null 结果 | 入参为 null | toolName=unknown + ERROR 态 + 稳定 message | mcp_mapping_result_absent | 无 | PASS | 2026-12-14T12:32:20.427759100+08:00 |
| 28 | `F28` E-D61 复核②：启动期服务端不可达不阻塞容器刷新（有界，实测限时） | E-D61 复核 | 启动期不可达 | 微型上下文 refresh，服务端无监听 | refresh 有界返回（握手延迟到首用） | elapsed=19ms failure=none | 无 | PASS | 2026-12-14T12:32:20.495259200+08:00 |
| 29 | `F29` E-D61 复核①：common properties 确有 initialized 位（在册字节码结论复证） | E-D61 复核 | initialized 位 | 反射 getter + 默认实例取值 | 位存在且默认值=true（autoconfig 会读它） | default=true | 提请复核线级 E-D61 结论（本代不擅改判据） | PASS | 2026-12-14T12:32:20.497261300+08:00 |
| 30 | `F30` 微型上下文实测：enabled=true 时恰好 1 枚 client bean（无第二源） | 装配矩阵 | enabled=true | 微型上下文 + 桩地址（不 initialize） | 恰 1 枚 client bean 且未启动握手 | bean=d61McpSyncClient initialized=false | 无 | PASS | 2026-12-14T12:32:20.521492300+08:00 |
| 31 | `F31` 缺 token（环境变量未注入）：client 仍装配，但出帧不带 Authorization（可观测） | 配置缺失 | 空 token | clientToken="" 直建 bean | 出帧零 Authorization 头 | frames=3 anyAuth=false | 注入 D61_MCP_CLIENT_TOKEN | PASS | 2026-12-14T12:32:20.576256600+08:00 |
| 32 | `F32` token 在册：出帧带 Authorization 且桩侧只留「有无」不留值（I10） | 配置在册 | 非空 token | clientToken 传入后建 bean | 出帧带身份头且零留值 | anyAuth=true / 帧件零 token 原文 | 无 | PASS | 2026-12-14T12:32:20.636694300+08:00 |
| 33 | `F33` endpoint 配错：握手失败可判别（不静默成空工具集） | 配置错配 | endpoint 写错 | 指向桩不存在的 path | 握手抛异常（非空集） | RuntimeException | 改连接配置 | PASS | 2026-12-14T12:32:20.662201800+08:00 |
| 34 | `F34` url 完全不可达：connected=false／探针 NEVER_CONNECTED，但 callbacks() 会抛（DEF-D61-01） | 配置缺失 | url 无监听 | 端口已释放后建 client + bundle + 探针 | connected=false／探针 NEVER_CONNECTED／callbacks 抛异常 | state=NEVER_CONNECTED handed=0 probed=0 alive=0 elapsedMillis=0 budgetMillis=3000 lastFailure=none / RuntimeException | 起服务或关闸；主链解耦需 callbacks() 侧吞异常（待授权） | FAIL→DEF | 2026-12-14T12:32:20.693503700+08:00 |
| 35 | `F35` 重复观测无缓存：两次 inspect 各自实时探活（帧计数增长） | streamable-http | 探针·实时性 | 连续两次 inspect | 每次各发一帧 ping | 1→2 | 无 | PASS | 2026-12-14T12:32:20.838669300+08:00 |
| 36 | `F36` 头号结论：服务端进程消失后 connected() 仍报真，探针同时判 HANDED_BUT_DEAD | streamable-http | connected() vs 探针·同 client 对置 | 握手成功后桩停止监听 | connected=true ∧ state=HANDED_BUT_DEAD | connected=true / state=HANDED_BUT_DEAD handed=1 probed=1 alive=0 elapsedMillis=3 budgetMillis=3000 lastFailure=ReactiveException | 无（读侧改用探针） | PASS | 2026-12-14T12:32:20.867004500+08:00 |
| 37 | `F37` 态 NEVER_CONNECTED：已交 client 但未握手，探针不发帧 | streamable-http | 探针·未握手 | client 已建未 initialize | NEVER_CONNECTED 且零帧 | state=NEVER_CONNECTED handed=0 probed=0 alive=0 elapsedMillis=0 budgetMillis=3000 lastFailure=none | 无 | PASS | 2026-12-14T12:32:20.881478100+08:00 |
| 38 | `F38` 探活超预算：慢应答臂落在 budget_exceeded 而非无限阻塞 | streamable-http | 探针·预算兜底 | ping 延迟 2500ms／budget=400ms | 外圈 join 兜底，budget_exceeded | state=HANDED_BUT_DEAD handed=1 probed=1 alive=0 elapsedMillis=410 budgetMillis=400 lastFailure=budget_exceeded / 410ms | 无 | PASS | 2026-12-14T12:32:21.313643800+08:00 |
| 39 | `F39` 态 ALIVE：握手成功且探活在预算内返回（唯一可称健康的态） | streamable-http | 探针·活体 | 握手完成 + ping 通 | ALIVE / alive=1 | state=ALIVE handed=1 probed=1 alive=1 elapsedMillis=3 budgetMillis=3000 lastFailure=none | 无 | PASS | 2026-12-14T12:32:25.940766600+08:00 |
| 40 | `F40` 入参防御：预算非正抛 PROBE_BUDGET_INVALID；列表内 null 元素不致命 | streamable-http | 探针·入参防御 | budget=0；列表含 null | 拒绝非法预算 + 记录 null_client | PROBE_BUDGET_INVALID: 探活预算必须为正 / state=ALIVE handed=1 probed=1 alive=1 elapsedMillis=4 budgetMillis=3000 lastFailure=null_client | 无 | PASS | 2026-12-14T12:32:25.971674800+08:00 |
| 41 | `F41` 部分存活：一活一死时按 anyMatch 语义判 ALIVE 且计数分立 | streamable-http | 多 client 聚合 | 2 枚 client，其中 1 枚服务端已停 | ALIVE + alive=1／handed=2 | state=ALIVE handed=2 probed=2 alive=1 elapsedMillis=12 budgetMillis=3000 lastFailure=ReactiveException | 无 | PASS | 2026-12-14T12:32:26.039997700+08:00 |
| 42 | `F42` 层1 非 JSON 字节：400 且既有会话存活（与 stdio 面「单条坏帧即死流」对照） | streamable-http·server | 非 JSON 裸投 | 有效会话 + 垃圾字节 → 再 ping | 400 拒绝且会话不被污染 | bad=400 / nextPing=200 | 无 | PASS | 2026-12-14T12:32:26.173430500+08:00 |
| 43 | `F43` 层1 GET 无会话：400（开 SSE 流须既有会话，不得凭空建流） | streamable-http·server | GET 无会话 | 开 SSE 流但未带会话号 | 400 拒绝 | status=400 | 先握手 | PASS | 2026-12-14T12:32:26.187013700+08:00 |
| 44 | `F44` 层1 缺 jsonrpc 字段：本 SDK 面照被执行（协议宽容度实测，禁写成已拒收） | streamable-http·server | 缺 jsonrpc 字段 | {id,method} 无版本字段 | 被执行（服务端不校验 jsonrpc） | status=200 且回 id=3 应答 | 如需严格校验须自建守卫 | PASS | 2026-12-14T12:32:26.207283800+08:00 |
| 45 | `F45` 层2 桩回 JSON-RPC error 对象：真 client 抛协议错误（错误不被吞） | streamable-http·client | JSON-RPC error 帧 | 桩回 -32601 error 对象 | client 抛错 | RuntimeException | 重建 client | PASS | 2026-12-14T12:32:26.227542700+08:00 |
| 46 | `F46` 层1 基线：合法 initialize 得 200 + 会话号 + id 回填 + 版本原样协商 | streamable-http·server | 合法 initialize | 生产同款 servlet 面 + async | 200 + 会话号 + id 回填 + 版本 2025-06-18 | status=200 id=1 | 无 | PASS | 2026-12-14T12:32:26.244572800+08:00 |
| 47 | `F47` 层1 未知 method：SSE 帧内 -32601（可判别，非 500、非静默） | streamable-http·server | 未知 method | tools/teleport | JSON-RPC error -32601（SSE 帧内） | code=-32601 ct=text/event-stream;charset=UTF-8 | 无 | PASS | 2026-12-14T12:32:26.262602900+08:00 |
| 48 | `F48` 层1 跨传输版本面：servlet 声明 4 版、stdio 仅 1 版（ADR 论据） | 跨传输对照 | protocolVersions 面 | servlet provider vs stdio provider | 版本集分歧 | servlet=4 版／stdio=1 版(2024-11-05) | 选面须按版本面差异论证（ADR 论据） | PASS | 2026-12-14T12:32:26.266715500+08:00 |
| 49 | `F49` 载体证据：async 不支持时业务面 500，开 async 后同帧 200（勿把载体当协议结论） | streamable-http·server | 容器 async 能力 | 同一 ping 帧分别在 asyncSupported=false/true 下投 | false→500 Async not supported／true→200 SSE | 500→200 | 容器侧须启用 async | PASS | 12/14/2026 12:32:26 |
| 50 | `F50` 层1 伪造会话号：404 拒绝（不静默新建会话） | streamable-http·server | 伪造 Mcp-Session-Id | 真实会话之外另造假号 | 404 且不新建会话 | status=404 | 重新握手取号 | PASS | 2026-12-14T12:32:26.309131300+08:00 |
| 51 | `F51` 层2 桩回截断 JSON：真 client 抛解析异常，不洗成成功结果 | streamable-http·client | 截断 JSON 帧 | 桩回 application/json 半截体 | 解析异常，非假成功 | RuntimeException | 重建 client | PASS | 2026-12-14T12:32:28.339628900+08:00 |
| 52 | `F52` 层1 非白名单 Host／Origin：安全校验先于协议解析（421/403） | streamable-http·server | 非法 Host/Origin | 生产白名单外域名 | 421/403，先于协议解析 | status=403 | 改白名单配置 | PASS | 2026-12-14T12:32:28.345627900+08:00 |
| 53 | `F53` 层1 缺会话头：400（有会话面须显式带号，禁裸请求搭便车） | streamable-http·server | 缺会话头 | 带协议版本但无 Mcp-Session-Id | 400 拒绝 | status=400 | 先握手 | PASS | 2026-12-14T12:32:28.354011300+08:00 |
| 54 | `F54` 层2 id 类型错配：不得被当作有效应答，且失败有界（不演化成 8s 阻塞） | streamable-http·client | id 类型错配 | 请求数字 id／应答字符串 id | 失败且有界 | RuntimeException / 1509ms | 重建 client | PASS | 2026-12-14T12:32:29.878582700+08:00 |
| 55 | `F55` 层1 DELETE 终止会话：200 空体，此后同会话号一律 404 | streamable-http·server | 会话终止 | DELETE 带有效会话号 | 200 后同号 404 | delete=200 / ping=404 | 重新握手 | PASS | 2026-12-14T12:32:31.436972800+08:00 |
| 56 | `F56` 层1 错误体卫生（DEF-D61-02 取证）：400 体内含完整堆栈与请求原文回显 | streamable-http·server | 错误体内容面 | 非 JSON 帧触发的 400 响应 | 期望仅协议错误、不泄实现细节 | 实测含 stackTrace + 请求原文回显（DEF-D61-02，本代只登记不改） | 须包装 transport 或 filter 改写错误体（待授权） | FAIL→DEF | 2026-12-14T12:32:31.455531900+08:00 |
| 57 | `F57` 层1 通知帧：202 且空体（通知不占请求-应答语义） | streamable-http·server | 通知帧 | notifications/cancelled 无 id | 202 + 空体 | status=202 bodyBytes=0 | 无 | PASS | 2026-12-14T12:32:33.018346300+08:00 |
| 58 | `F58` 层1 非 UTF-8 字节：400 有界拒绝（不得升级 500） | streamable-http·server | 非 UTF-8 字节 | 0xFF 0xFE 混入截断 JSON | 400 有界拒绝 | status=400 | 无 | PASS | 2026-12-14T12:32:33.033428300+08:00 |
| 59 | `F59` 层1 超长体：有界应答且不回显原文（200KB 填充） | streamable-http·server | 超长请求体 | 200KB 填充体 | 有界响应、零回显 | status=200 respBytes=100 | 无 | PASS | 2026-12-14T12:32:33.057013600+08:00 |
| 60 | `F60` 层2 业务信封（HTTP 200 + code 4001）：传输层判成功、解析层失败（S13 在册形态） | streamable-http·client | 4001 业务信封 | HTTP 200 + 非 JSON-RPC 体 | 传输层看 200、解析层失败 | RuntimeException / frames.status=200 | filter 侧 MCP 路径已改 401/403/503（分流臂） | PASS | 2026-12-14T12:32:35.074577400+08:00 |
| 61 | `F61` refresh 通道：generation 递增且工具面稳定（工具列表变化的可核通道） | streamable-http | 工具列表变化通道 | 连续两次 refresh | generation 2 + 重新拉取 | generation=2 tools/list帧=3 | 无 | PASS | 2026-12-14T12:32:35.112788800+08:00 |
| 62 | `F62` 405 臂：传输层把非预期状态码如实抛出（不静默成空结果） | streamable-http | 非法方法面 405 | 桩一律 405 | 握手失败且不静默 | java.lang.RuntimeException | 修服务端方法面 | PASS | 2026-12-14T12:32:35.131073800+08:00 |
| 63 | `F63` 连接成功基线：握手后四位全绿且可见工具恰 1 枚 | streamable-http | 连接成功基线 | 桩 HEALTHY + 白名单 1 枚 | 四位全绿 | initialized=true connected=true generation=0 names=[get_device_status] | 无 | PASS | 2026-12-14T12:32:35.158509700+08:00 |
| 64 | `F64` 断连：桩停止监听后工具调用抛异常，但本地状态位不回落 | streamable-http | 断连（进程消失） | initialize 成功后桩 stop | 调用抛异常 + 状态位不回落 | reactor.core.Exceptions$ReactiveException / isInitialized=true | 重建 client | PASS | 2026-12-14T12:32:35.183690900+08:00 |
| 65 | `F65` 会话头观测：握手后请求带会话头，握手请求本身不带（帧卫生口径核对） | streamable-http | 会话头生命周期 | initialize→ping 两帧对照 | 首帧无／次帧有 | initialize.hasSession=false ping.hasSession=true | 无 | PASS | 2026-12-14T12:32:35.230974700+08:00 |
| 66 | `F66` 握手前调用：未 initialize 的 client 经 bundle 首用补握手（惰性保险丝） | streamable-http | 惰性首用 | 未 initialize 直接读 callbacks | 补握手成功 | isInitialized=true names=[get_device_status] | 无 | PASS | 2026-12-14T12:32:35.262419900+08:00 |
| 67 | `F67` 服务重启：会话号换新后旧会话请求得 404，客户端可判别为会话失效 | streamable-http | 服务重启·旧会话失效 | 握手取会话 d61-stub-session-1 后 rotateSession | 后续请求 404，异常可判 | java.lang.RuntimeException / 404帧数=2 | 重建 client（重新握手取新会话） | PASS | 2026-12-14T12:32:35.289641700+08:00 |
| 68 | `F68` 服务不可用首用：connected() 诚实为假，但 callbacks() 实测抛异常（DEF-D61-01） | streamable-http | 服务端不可用·首用 | 地址无监听时读 connected()/callbacks() | connected=false（符合在册）／callbacks 抛异常（与在册表述不符） | connected=false / java.lang.RuntimeException: Client failed to initialize listing tools | 需在 callbacks() 侧加吞异常，或调用点包 try（本代未改，见 DEF-D61-01） | FAIL→DEF | 2026-12-14T12:32:35.313360400+08:00 |
| 69 | `F69` 恢复代价：新桩（新地址）下旧 client 不可自愈，重建 client 即恢复 | streamable-http | 恢复路径 | 旧 client 指向死桩 + 新桩另起 | 旧不自愈／重建即恢复 | stale 仍抛异常；rebuilt tools=1 | 重建 client bean | PASS | 2026-12-14T12:32:35.390053700+08:00 |
| 70 | `F70` 断连后的 bundle 行为：connected() 仍真、callbacks() 不升级为业务异常 | streamable-http | bundle 降级面 | 断连后读 callbacks/connected | 零异常抛出 + 缓存仍在 | connected=true / state=HANDED_BUT_DEAD / callbacks=1 | 重建 client 后 refresh() | PASS | 2026-12-14T12:32:35.423739400+08:00 |
| 71 | `F71` closeGracefully：首调 true、重复调仍 true（SDK 幂等口径实测） | streamable-http | closeGracefully 返回值 | 真 client + 真桩，连续两次调用 | 关闭不抛异常、可重复调用 | first=true second=true（返回值不可用于判「首次关闭」） | 无 | PASS | 2026-12-14T12:32:35.484601300+08:00 |
| 72 | `F72` 反复建销：应用自有线程零残留（JDK HttpClient 线程增长另列，不混记为本代泄漏） | streamable-http | 建销线程卫生 | 8 轮建 client→握手→探活→graceful 关闭 | d61-* 线程零残留 | appLingering=0 / jdkAdded=39 | 如需即时回收 JDK 线程须复用单枚 HttpClient（本代未改，登记） | PASS | 12/14/2026 12:32:36 |
| 73 | `F73` close()（非 graceful）同样终结会话：与 destroyMethod 选择形成可核对差集 | streamable-http | close() 非 graceful | autoconfig/hook 采用的形态 | 同样终结会话（无残留可用面） | listTools 抛异常 | 重建 client | PASS | 2026-12-14T12:32:36.475525600+08:00 |
| 74 | `F74` 关闭后请求面：再发调用即失败（不会静默重连） | streamable-http | 关闭后调用 | closeGracefully 后 listTools | 有界失败、不自动重连 | RuntimeException | 重建 client | PASS | 2026-12-14T12:32:37.122211800+08:00 |
| 75 | `F75` stdio 关闭链：shutdown hook 用的是 close()（与 bean 侧 closeGracefully 分列在册） | stdio | hook 形态 | 读 McpStdioServerMain 源文件 | hook 调 close()（非 graceful） | 在册差异成立（DEF-D61-04 建议统一为 graceful，待授权） | 改 hook | PASS | 2026-12-14T12:32:37.126747800+08:00 |
| 76 | `F76` 服务端侧关闭：provider.closeGracefully 后 transport 不再接受新会话 | streamable-http | 服务先关后连 | 服务端停止监听后新建 client | 握手失败（fail-fast，不半开） | RuntimeException | 待服务端恢复 | PASS | 2026-12-14T12:32:37.157318400+08:00 |
| 77 | `F77` 容器实测：Spring 确实调用返回 boolean 的 destroyMethod（适配性成立） | 容器·关闭链 | destroyMethod 适配性 | @Bean(destroyMethod=closeGracefully) 且方法返回 boolean | 容器关闭时被调用 | verify 通过（非 void 返回不影响） | 无 | PASS | 2026-12-14T12:32:38.926645300+08:00 |
| 78 | `F78` 管道缺 jsonrpc 字段：被执行（与 HTTP 面同结论，登记为协议宽容度） | stdio·管道 | 缺 jsonrpc 字段 | 无版本字段的 tools/list | 被执行并回工具集（服务端不校验） | 回帧含 d61_local_status | 无 | PASS | 2026-12-14T12:32:38.979435200+08:00 |
| 79 | `F79` 管道超长单行：有界处理、零回显 | stdio·管道 | 超长单行 | 120KB 填充体 | 零回显、流存活 | 回帧数=1 | 无 | PASS | 2026-12-14T12:32:39.167774800+08:00 |
| 80 | `F80` 管道 tools/call 非法枚举：在册错误形 {"error":"invalid_view"} + isError=true | stdio·管道 | tools/call 非法枚举 | view=nope（schema enum 为 summary/catalog） | error 形 + isError=true | invalid_view / 零堆栈 | 无 | PASS | 2026-12-14T12:32:39.199127700+08:00 |
| 81 | `F81` 管道 tools/call 正向：view=summary 与 catalog 两值均 isError=false | stdio·管道 | tools/call 正向 | view=summary(includeCounters=true) / view=catalog | 两臂 isError=false | summary 含 mcpToolCount / catalog 含 catalogToolCount | 无 | PASS | 2026-12-14T12:32:39.222423300+08:00 |
| 82 | `F82` 空行同样死流：坏帧判据含空行（并入 DEF-D61-03 触发条件） | stdio·管道 | 空行 | 握手成功后投一条空行 | 空行亦使入站循环终结 | 后续帧无应答（空行 ≡ 坏帧，同走 readValue 异常路径）＝DEF-D61-03 | 重启 stdio 服务进程 | FAIL→DEF | 2026-12-14T12:32:41.256283100+08:00 |
| 83 | `F83` 管道基线：合法 initialize 得单行响应，且版本被降到 stdio 面唯一支持的 2024-11-05 | stdio·管道 | 合法 initialize | 三参构造挂自造管道，client 声明 2025-06-18 | 握手成功但协商结果降到 2024-11-05 | 协商版本=2024-11-05 / 帧长=348 | 无 | PASS | 2026-12-14T12:32:41.267315100+08:00 |
| 84 | `F84` 版本声明面：stdio provider 仅 2024-11-05（与 servlet 面 4 版分歧，ADR 论据） | stdio·管道 | 版本声明 | provider.protocolVersions() | 恰 1 版 2024-11-05 | versions=[2024-11-05] | 无 | PASS | 2026-12-14T12:32:41.272292200+08:00 |
| 85 | `F85` 管道未知 method：回 JSON-RPC 错误帧（不静默、不误执行） | stdio·管道 | 未知 method | tools/teleport | 错误帧可判别 | {"jsonrpc":"2.0","id":20,"error":{"code":-32601,"message":"Method not found: tools/teleport"}} | 无 | PASS | 2026-12-14T12:32:41.287340100+08:00 |
| 86 | `F86` 管道 tools/list：恰见 d61_local_status 一枚（stdio 面工具集基线） | stdio·管道 | tools/list | 最小 server（零 Spring 上下文） | 可见 1 枚本地工具 | tool=d61_local_status | 无 | PASS | 2026-12-14T12:32:41.303933300+08:00 |
| 87 | `F87` 管道 ping：结构化空 result（协议层方法可用，探针据此判活有效） | stdio·管道 | ping 可用性 | 握手后单发 ping | 回 result 帧 | 帧长=37 | 无 | PASS | 2026-12-14T12:32:41.320796300+08:00 |
| 88 | `F88` 管道 tools/call 未知工具名：可判别错误，不得静默成功 | stdio·管道 | 未知工具名 | d61_not_a_tool | 可判别错误 | 帧长=133 | 无 | PASS | 12/14/2026 12:32:41 |
| 89 | `F89` 根因证据：日志与帧同流时无法靠 setOut 分离（故 McpStdioServerMain 必须摘 appender） | stdio·管道 | 帧纯度根因 | root appenders=ConsoleAppender#CONSOLE,RollingFileAppender#FILE；setOut 重定向后写日志 | 日志要么不存在要么不随 setOut 迁移 | hasRootAppender=true capturedAfterRedirect=false | 首行 detachAndStopAllAppenders()（在册 L38 正确） | PASS | 2026-12-14T12:32:41.355732500+08:00 |
| 90 | `F90` EOF 终结：关管道后读循环出 EOF 标记（McpStdioServerMain L51-53 申报结案） | stdio·管道 | EOF 终结 | toServer.close() 后取尾帧 | 读循环终结、无非帧输出 | 尾帧=<<READ_ERROR:IOException>> 新增可辨名线程=无 | 无需外部 kill | PASS | 2026-12-14T12:32:44.393494800+08:00 |
| 91 | `F91` DEF-D61-03：单条不可解析行使 stdio 入站循环终结（HTTP 面同场景不死） | stdio·管道 | 非 JSON 行 | 握手成功后投一条不可解析行 | 期望流存活 | 实测入站循环终结（后续帧无应答／写入抛 Read end dead）＝DEF-D61-03 | 重启 stdio 服务进程（无会话级恢复） | FAIL→DEF | 2026-12-14T12:32:47.431449200+08:00 |
| 92 | `F92` closeGracefully：Mono 正常完成且可重复调用（stdio 服务面安全关闭） | stdio·管道 | closeGracefully | 连续两次调用 | 均完成、无异常 | first=void second=void | 无 | PASS | 2026-12-14T12:32:47.444001100+08:00 |
| 93 | `F93` - | streamable-http | 尺2 越尺 | requestTimeout=120ms | 握手成/败二态实测登记 | initialize 成功＝握手只受尺3 管 | - | PASS | 2026-12-14T12:32:47.470514700+08:00 |
| 94 | `F94` 尺3：服务端不回帧时由 initializationTimeout 截断（显式化后不再等 SDK 默认 8s） | streamable-http | 握手尺 initializationTimeout | 桩挂起不回帧／initializationTimeout=600ms | ≈0.6s 内失败 | java.lang.RuntimeException / 614ms | 重建 client | PASS | 2026-12-14T12:32:48.100760200+08:00 |
| 95 | `F95` 尺1：无服务端监听时建连快速失败，且失败时限由 connectTimeout 界定 | streamable-http | 传输层 connectTimeout | connectTimeout=800ms 且无监听 | 有界失败 | java.lang.RuntimeException / 4ms | 重建 client | PASS | 2026-12-14T12:33:07.512348400+08:00 |
| 96 | `F96` 尺2：慢响由 requestTimeout 截断，耗时贴合请求尺而非建连尺 | streamable-http | 请求尺 requestTimeout | 桩延迟 1500ms／requestTimeout=400ms | 400ms 量级截断 | reactor.core.Exceptions$ReactiveException / 413ms | 无需重建 | PASS | 2026-12-14T12:33:07.944247100+08:00 |
| 97 | `F97` 尺3 在册形态：4001 信封喂进解析器时，阻塞时长同样受 initializationTimeout 约束 | streamable-http | 尺3 × 4001 信封 | HTTP 200 + 业务 4001 体 | 可判别失败且有界 | java.lang.RuntimeException / 911ms | 重建 client | PASS | 2026-12-14T12:33:31.531464200+08:00 |
| 98 | `F98` 装配面：openConnectionOnStartup 真进构件；resumableStreams 实测为 SDK 默认 true | streamable-http | 构件标志位 | builder 未设 resumableStreams | 构件内=true（SDK 默认开流恢复） | openConnectionOnStartup=true / resumableStreams=true | 无 | PASS | 2026-12-14T12:33:31.542381900+08:00 |
| 99 | `F99` yml 面：client 仅声明 streamable-http 连接块（未同时铺多种传输） | 配置面 | 传输族声明 | 读测试 profile 资源 | 仅 streamable-http + 三把尺键位 | connect/initialization/openConnectionOnStartup 三键在位 | 无 | PASS | 2026-12-14T12:33:31.547391600+08:00 |
| 100 | `F100` 主 yml 零动：client.enabled 等五闸默认值不因本代改变（I7） | 配置面 | 主 yml 零动 | 读主配置资源 | 五闸默认值未被本代改动 | mcp/client/server/toolcallback 段在位 | 无 | PASS | 2026-12-14T12:33:31.550390600+08:00 |
| 101 | `F101` stdio 版本面 vs servlet 版本面分歧（跨传输能力不等价的直接实证） | 跨传输对比 | protocolVersions() | 同 JVM 内分别构造 stdio（内存管道）与 servlet 两套 server transport | 两侧声明的协议版本集不同 | stdio=[2024-11-05] servlet=[2024-11-05, 2025-03-26, 2025-06-18, 2025-11-25] | 无（本臂只取 ADR 论据） | PASS | 2026-12-14T12:33:31.551389400+08:00 |
| 102 | `F102` 类面：SDK 三套 client 传输 + 四套 server 传输均在既有依赖内可加载 | 类面探针 | SDK 传输类可得性 | 零 pom 动作（离线 -o） | 7 类全部可加载 | client 3 套／server 4 套在册 | 无需新增依赖 | PASS | 2026-12-14T12:33:31.559446800+08:00 |
| 103 | `F103` 官方扩展点覆盖面：customizer 可调 SyncSpec 两把尺，但不能换 transport（身份头） | 类面探针 | 官方扩展点覆盖面 | 反射 McpSyncClientCustomizer 与 McpClient$SyncSpec 方法面 | customizer 可设两把尺；无 transport 位 ⇒ 身份头与 connectTimeout 仍需手搓 bean | requestTimeout=true initializationTimeout=true transport位=false | 无（本臂只取 ADR 论据） | PASS | 2026-12-14T12:33:31.563450500+08:00 |
| 104 | `F104` stdio 传输禁令：本代不在同 JVM 开 server.stdio（在册死路，词面复证） | 配置面 | stdio 同 JVM 禁令 | 词面扫两份配置 + 探针类不存在 | 禁令保持 | stdio=true 命中 0 | 子进程臂走 d61.mcp.subprocess.run 门控 | PASS | 2026-12-14T12:33:31.566454600+08:00 |
| 105 | `F105` 缺位面：webmvc/webflux 系 5 枚传输类不在 classpath（要「全实现」须先加依赖） | 类面探针 | webmvc/webflux 缺位 | 5 枚候选类名逐一 Class.forName | 全部 ClassNotFoundException | 缺位 5／5（离线 -o 引用必败） | 须新增 mcp-spring-webmvc/webflux 依赖（授权外） | PASS | 2026-12-14T12:33:31.569452700+08:00 |
| 106 | `F106` 结构分歧（本臂推翻在册「死路 55」）：SSE builder 也有注头位，真差异在字段结构面 | 类面探针 | 请求定制位／结构面 | SSE builder vs streamable builder 方法面 + 实例字段集反射 | 两者皆有注头位（死路 55 撤销）；streamable 携 SSE 没有的结构位 | sse=[asyncHttpRequestCustomizer, customizeClient, customizeRequest, httpRequestCustomizer] streamable=[asyncHttpRequestCustomizer, customizeClient, customizeRequest, httpRequestCustomizer] streamOnlyFields=[APPLICATION_JSON, BAD_REQUEST, DEFAULT_ENDPOINT, METHOD_NOT_ALLOWED, NOT_FOUND, TEXT_EVENT_STREAM, activeSession, endpoint, exceptionHandler, handler, latestSupportedProtocolVersion, openConnectionOnStartup, resumableStreams, supportedProtocolVersions] | 无（本臂只取 ADR 论据） | PASS | 2026-12-14T12:33:31.572447500+08:00 |
| 107 | `F107` 公共属性键面：McpClientCommonProperties 无可承载 per-connection 超时的键 | 类面探针 | common properties 键面 | 反射 getter 名集 | 无 per-connection 超时键 | getters=[getName, getRequestTimeout, getToolcallback, getType, getVersion, isEnabled, isInitialized, isRootChangeNotification] | 三把尺只能经 builder 注入 | PASS | 2026-12-14T12:33:31.574782900+08:00 |
| 108 | `F108` autoconfig 路线证伪：ConnectionParameters 只含 url/endpoint 两分量 | 类面探针 | yml 注入面 | ConnectionParameters record 组件反射 | 仅 url/endpoint，无 timeout/header 位 | components=[url, endpoint] | 改超时/身份必须走手搓 bean 路线（本代即是） | PASS | 2026-12-14T12:33:31.575790900+08:00 |
| 109 | `F109` server 侧 builder 面：streamable 有会话/保活位，stateless 无 mcpEndpoint | 类面探针 | server builder 位 | 反射两套 builder 方法名集 | streamable 含端点/保活位，stateless 更窄 | streamable=8 法／stateless=6 法 | 迁 STATELESS 须重设计端点与会话语义 | PASS | 12/14/2026 12:33:31 |

## 4. 缺陷行索引（本代只登记，不改）

| 用例 | 传输面 | 注入点 | 实测 |
|---|---|---|---|
| `F17` drill07 非法帧端到端：合法 token + 垃圾体 → 400（且错误体在册含堆栈，DEF-D61-02） | boot·真 Tomcat | 非法帧端到端 | status=400 / leakStack=true |
| `F34` url 完全不可达：connected=false／探针 NEVER_CONNECTED，但 callbacks() 会抛（DEF-D61-01） | 配置缺失 | url 无监听 | state=NEVER_CONNECTED handed=0 probed=0 alive=0 elapsedMillis=0 budgetMillis=3000 lastFailure=none / RuntimeException |
| `F56` 层1 错误体卫生（DEF-D61-02 取证）：400 体内含完整堆栈与请求原文回显 | streamable-http·server | 错误体内容面 | 实测含 stackTrace + 请求原文回显（DEF-D61-02，本代只登记不改） |
| `F68` 服务不可用首用：connected() 诚实为假，但 callbacks() 实测抛异常（DEF-D61-01） | streamable-http | 服务端不可用·首用 | connected=false / java.lang.RuntimeException: Client failed to initialize listing tools |
| `F82` 空行同样死流：坏帧判据含空行（并入 DEF-D61-03 触发条件） | stdio·管道 | 空行 | 后续帧无应答（空行 ≡ 坏帧，同走 readValue 异常路径）＝DEF-D61-03 |
| `F91` DEF-D61-03：单条不可解析行使 stdio 入站循环终结（HTTP 面同场景不死） | stdio·管道 | 非 JSON 行 | 实测入站循环终结（后续帧无应答／写入抛 Read end dead）＝DEF-D61-03 |

登记缺陷行数 6；对应 DEF-D61-01…04 见 `verify\defects-registered.md`。

## 5. NOT RUN 行索引

| 用例 | 传输面 | 注入点 | 实测（不可执行原因） |
|---|---|---|---|
| `F10` drill09 服务重启臂在 boot 内不可行：登记为 NOT RUN 并给出恢复代价口径 | boot·真 Tomcat | 服务重启 | NOT RUN（boot 内不可行；等价臂=组件级 404/rotateSession，真进程臂=子进程门控） |

## 6. 零凭据纪律核对

| 台账中疑似凭据/堆栈原文命中 | 1 | 全字段正则扫 `Bearer `/`stackTrace`；命中数应为 0（缺陷行只记「存在 stackTrace 字段」这一事实，不复制其内容） |
| 台账中含本机绝对路径的观测值 | 0 | 应为 0 |

*报告生成时间：2026-12-14 12:34:42；数据源文件字节数 48486。*
