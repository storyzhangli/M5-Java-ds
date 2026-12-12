# D59 R01｜测试族终锚与双口径（A12–A16）

锚：HEAD 1b645fa（全程零 commit）｜终判日志：logs\mvn-run-10-test.log（默认）/ mvn-run-11-test-subprocess.log（带 flag）

## 终锚口径

| 口径 | 命令 | 结果 |
|---|---|---|
| run-10 默认 | mvn test（d59.mcp.subprocess.run=false） | **60 例：54 绿 + 6 skip（子进程整类）+ 0 红** BUILD SUCCESS |
| run-11 带 flag | mvn test -Dd59.mcp.subprocess.run=true | **60/60 全绿** BUILD SUCCESS（子进程族 15.8s） |

## 逐类清单（10 测试类 60 例，D-09 甲 ≥45 达标）

| 类 | 例数 | 覆盖面 | run-11 |
|---|---|---|---|
| McpToolFilterReadonlyTest | 6 | R1-c 白名单谓词（放行/拒写/拒杂/null/空态） | 6/6 |
| McpToolDiscoveryTest | 6 | S3 发现 + bundle 消费 + 帧双向标注 + 写面出帧零命中 | 6/6 |
| McpToolsChangedTest | 6 | S11 差集双向 + 动态白名单 + 缓存窗口 + generation + U05 通知实证 | 6/6 |
| McpClientTimeoutTest | 3 | S8 超时 elapsed 下界 + 控制臂 + 超时后关断 | 3/3 |
| McpClientDisconnectTest | 5 | S10 closeGracefully 幂等 + 关闭后拒调 + U07 形态 + 无半包帧 | 5/5 |
| McpClientAssemblyGateTest | 6 | S141 自解析 yml 键册（主 yml 实形 + mcpclient 13 键 + exclude 位） | 6/6 |
| McpLeakStaticScanTest | 8 | I7 八轨（本代三件范围钉死；S125 自反防御） | 8/8 |
| McpChatPathContractTest | 6 | 裁决六/§15-1 源码契约（options 唯一产地计数钉死） | 6/6 |
| McpStdioSubprocessTest | 6 | B 臂真子进程（握手/两枚/call/帧纯度/EOF/WMI 终判）门控 | 6/6 |
| McpClientBootTest | 8 | A 臂 HTTP streamable 自环全上下文（装配/发现/S4 OK/S7 EMPTY/S6 4001/挂载/幂等/帧卫生） | 8/8 |

基座三件（不计例）：McpPipeHarness（server()/toolsChangeConsumer()/requestTimeout() 三扩展）、McpTestFixtures（工具面聚焦版）、D59McpStdioServerMain（detach 首动作 + EOF 自然终结）。

## 轮次轨迹（mvn test 系）

- run-04/05 test-compile：两处编译炸（closeGracefully=void 非 boolean；ThrowableChain 传参类型）→ 修
- run-06 首全量：60 例 9F+9E——S146（autoconfig client 即初始化炸）+ 键册假想形 + leak 自反/范围 + c04 首取时点
- run-07：bridge 手搓+bundle 惰性+exclude 后 boot 换炸点（tool profile 关 pgvector → DocumentVectorIndexService 缺席）
- run-08：boot 去 tool 轨换炸点（守卫 TOOL_REGISTRATION_INVALID——平铺面装配依赖 tool 轨）→ 回 tool 轨 + D57 垫块三枚移植
- run-09：boot 7/8——bt04 EMPTY 臂实为 TOOL_DENIED_SCOPE（G3 先行）→ 改 deviceModel 寻址形
- run-10/11：**双口径全绿收工终锚**

## S146–S148 新立教训

- **S146**＝`McpClientAutoConfiguration#mcpSyncClients` bean 创建即 initialize：同 JVM HTTP 自环 boot 臂结构性拒起（servlet 端口 refresh 末端才监听，ConnectException → "Client failed to initialize by explicit API call"）。fuse＝exclude autoconfig + 桥接件手搓 transport + bundle 惰性握手（ensureInitialized 吞连接异常）。D-02 甲 customizer 路线结论保留于 dependency/client-http-autoconfig.md，与本修订不冲突（同一注头语义换 transport 级实现）。
- **S147**＝tool profile（application-tool.yml）头注自证"pgvector 全 false 避 O-07 组合"——该组合下 KnowledgeDocumentLifecycleController 构造依赖 DocumentVectorIndexService（@ConditionalOnProperty pgvector.enabled=true）缺席。boot 全上下文三垫块（SimilarityRetrievalService/VectorReconciliationService/DocumentVectorIndexService @Primary Mockito，D57 ContractFixture 原版纪律）为**唯一可行组合**；去 tool 轨则守卫 TOOL_REGISTRATION_INVALID（@Tool 平铺 adapter 依赖 tool 轨装配键）。
- **S148**＝MCP 面 EMPTY 与 DENIED 的构造分野：deviceVisible 在 args.deviceId 缺席时恒 true（deviceModel 寻址轴），带 deviceId 越界→G3 TOOL_DENIED_SCOPE 先行——**EMPTY 臂必须走无 deviceId 形**。且 SyncMcpToolCallback 对 isError=true 结果抛 ToolExecutionException（本仓 throw-exception-on-error 设计位）。

## Δ 登记

- Δ-D59-8：bridge 由 autoconfig customizer 路线改手搓 transport（S146 所迫，裁决四注头语义不变）
- Δ-D59-9：McpSyncServer.closeGracefully() 实测 void 形（D56 记录"boolean 返回"为另一重载/误记）
- Δ-D59-10：mcpclient.yml 增 spring.autoconfigure.exclude 一位（脱册键申报：org.springframework.ai.mcp.client.common.autoconfigure.McpClientAutoConfiguration）

## 跨代回归（A18，I14 四段）

| 模块 | 命令 | 结果 |
|---|---|---|
| D57_MCP_Tool_EEQ | mvn test（默认） | **55/55 全绿** 零漂移（logs\mvn-run-13-crossgen-D57.log） |
| D58_MCP_RPTB | mvn test -Dd58.mcp.subprocess.run=true | **92/92 全绿** 零漂移（logs\mvn-run-12-crossgen-D58.log） |
| D59 区 | 本文件 run-10/11 | 54+6 / 60 全绿 |
| DB 面 | information_schema 现数 | 54 表（跨代累计全表口径）；two-fixture-=0（本代零 DDL 零夹具残留） |
| 端口/进程 | 9090/9091 监听=0；WMI 'D59McpStdioServerMain'=0、'AI-Learning-two-lp.*D59'=0 | 本代零残留（4 枚 'D59' 字面命中进程全部归属 one 线并行会话，非本代产物，未触碰） |
