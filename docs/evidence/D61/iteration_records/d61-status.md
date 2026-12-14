# D61 状态件｜迭代记录（append-only）

## 一、本轮范围

需求③：**MCP 故障与传输测试**（交付物＝MCP 故障测试报告＋传输决策记录）。
授权面＝用户原话 **「按这 12 项甲案默认直接开工」**（D-01…D-12 甲）：三处主源码（bridge 三旋钮／filter 拒绝分流／新增健康探针件）＋ 测试族 ＋ `docs\evidence\D61\**` ＋ `docs\proj_docs\D61\**` ＋ 跨代回归只读跑测。
硬边界（全程为真）：**零 DDL、零 `git add/commit/push/stash/checkout`、零真实模型外呼、零联网（`mvn -o`）、零 `docs\temp_docs\D61\**` 删除、证据件只追加不复写**；零触碰 `ToolRegistrationGuard`／`tool-catalog\**`／三封闭枚举／`McpToolResultMapper`／`ToolInvokeService`／`McpToolBundle.callbacks()` 异常语义／servlet 错误体输出面。
预算条款（用户原话）：「优先保证项目迭代完成与质量，不以 token 预算、mvn 轮次、冒烟测试次数，打断项目迭代的完成质量」。

## 二、动作完成度（A1–A22）

| 动作 | 状态 | 证据件 |
|---|---|---|
| A1 基线复测（HEAD/porcelain/tracked/规模） | PASS（`master`／`f719383`／tracked 3648／`ls-files D61/*`=492；porcelain 终态 6 行） | `scan\baseline.md` |
| A2 骨架语义差异全量定性 | PASS（v3 定版：485 vs 484 归一路径｜IDENTICAL=465｜LAYOUT=0｜COMMENT_ONLY=1｜IMPORT_ONLY=16｜**SEMANTIC=2**，且 2 件均在授权面内） | `scan\skeleton-vs-d60.md` |
| A3 E-D61 复核（`initialized` 单臂） | PASS（`isInitialized()` 存在、`default=true`；启动期不可达不阻塞刷新 `elapsed=19ms`）→ **只"提请"线级复核**（D-11 甲） | `dependency\initialized-probe.md`＋`startup\autoconfig-fuse-recheck.md` |
| A4 真连一次凭据库 | PASS（`two_auth_principal` exists=**true**／rows=**0**／queryable=PASS 9 列；`d61_auth_principal` exists=**false**；`tablesInSchema=55`；口令不回显不落盘） | `verify\db-probe.md` |
| A5 表名口径矛盾取证 | PASS（`d61_auth_principal` **7 次／6 文件** vs `two_auth_principal` **10 次／7 文件**；`schema-…sql:4` 残留 `d60_auth_principal` 1 次；`application-e2e.yml:4` 指向不存在的 `temp_docs/D61/ddl`） | `scan\table-name-drift.md` |
| A6 健康三态判定件（D-01 甲自研件） | PASS（`McpClientHealthProbe` 184 行；`McpHealthThreeStatesTest` **12 例**全绿） | `startup\health-three-states.md` |
| A7 `connected()` 语义证伪臂 | PASS（服务端进程消失后 `connected()` **仍报真**，探针判 `HANDED_BUT_DEAD/elapsedMillis=3/lastFailure=ReactiveException`） | `test\health-vs-liveness.md` |
| A8 三把尺分立实测 | PASS（尺1 **4ms**／尺2 **413ms**／尺3 **608ms**（在册 8000ms 已消除）／尺3×4001 **911ms**／层2 id 错配 **1509ms**） | `test\timeout-three-rulers.md` |
| A9 桥接件三旋钮改动留痕 | PASS（`+26/−5`；前态 blob `d19036e…`→后态 SHA256 `7435F40E…C96C0`；10191 B／176 行） | `git\predecessor-diff.md` |
| A10 断连重连矩阵＋`resumableStreams` | PASS（11 例；`resumableStreams=true` 构件内实测） | `test\reconnect-matrix.md` |
| A11 服务重启桩臂 | PASS（DELETE→200 后同号 **404**；伪造会话号 404；非 UTF-8 400 有界；通知帧 202/0 字节） | `test\server-restart.md` |
| A12 真进程重启臂＋进程残留 | 真进程臂 **NOT RUN**（F10）／残留终判 **PASS**（本代归属 java 进程 **0**、9090 跑前后 LISTEN 0/0；扫描时点在跑的 6 枚 java 均属 one 线或用户 Nacos，**未触碰**） | `startup\process-restart.md`＋`verify\process-scan.md` |
| A13 非法协议消息裸投四臂 | PASS（层1 非 JSON→400 且 nextPing=200；缺 `jsonrpc`→**200 被执行回 id=3**；未知 method→SSE `-32601`；200KB→200／`respBytes=100` 零回显；Host/Origin→421/403 先于解析） | `test\illegal-frames.md`＋`demo\frame-1…4*.txt` |
| A14 JSON 映射层反证臂 | PASS（截断 JSON／error 对象/id 错配均抛，不洗成成功；`JacksonMcpJsonMapper` 现扫） | `test\json-mapper-fault.md` |
| A15 错误输出三源取证 | PASS（工具结果层 6 行＋服务端面＋client 面；全量禁词与堆栈行**命中 0**；400 体**含堆栈**→DEF-D61-02） | `verify\error-output-matrix.md` |
| A16 stdio 面重建与 EOF/退出 | PASS（自建 harness；15 例；版本面 `[2024-11-05]`；单条不可解析行含**空行**→死流 DEF-D61-03；`closeGracefully` void/void） | `test\stdio-eof-exit.md` |
| A17 关闭链路取证 | PASS（`destroyMethod` 真调；`closeGracefully()` 首调/重复**均 true**→返回值不可判首次；线程臂 `appLingering=0 / jdkAdded=39`） | `startup\shutdown-chain.md` |
| A18 传输备选探针臂＋ADR×3 | PASS（client 3 套／server 4 套在册；webmvc/webflux **5 枚 ClassNotFound**；`SyncSpec` 无 transport 位；ADR 三件成文） | `verify\transport-decision-record.md`＋`adr\ADR-D61-01/02/03*.md` |
| A19 配置缺失矩阵（含 `initialized` 交叉格） | PASS（空 token→`frames=3 anyAuth=false`；endpoint 写错→可判别 `RuntimeException`；url 不可达→`NEVER_CONNECTED`＋`callbacks()` 抛；主 yml 五闸零动；stdio 同 JVM 禁令词面命中 0） | `verify\config-matrix.md` |
| A20 守卫三值＋converter 开态反证 | 守卫三值 **PASS**（源面 L69/L149-151/L213＋运行期 F13 `1/1/1`／F30 单源／F66 惰性补握手／F70 `callbacks=1`）；**开态反证 NOT RUN**（未授权） | `startup\guard-three-arms.md` |
| A21 跨代回归（I14 四段） | PASS（D57 **55**／D58 **92**／D59 **60**／D60 **112**，全 exit 0，`FileChangesAfterRun=0`）；Δ：D60 现扫 112 ≠ 前代在册 114 | `test\cross-gen-restore.md` |
| A22 故障报告＋归档＋状态件＋双文档 | 报告 PASS（**185→现算件**，§6.5 九列）；状态件＝本件；双文档＝`docs\proj_docs\D61\D61-01_*.md`／`D61-02_*.md` | `test\fault-test-report.md`＋`logs\**`＋本件 |

## 三、mvn 轮次终账（19 轮，逐轮从日志现算）

| # | 用途 | 结果（日志原文提取） |
|---|---|---|
| 01 | compile 基线 | BUILD SUCCESS，ERROR 行 0 |
| 02 | 主源码改动后 compile | **BUILD FAILURE**（ERROR 14 行，`NullNode` 类型不符） |
| 03 | 修后 compile | BUILD SUCCESS |
| 04 | 三把尺首跑 | **Tests run 10／F 0／E 3**（`expectedPath` 缺失致臂失真＋Duration 转换） |
| 05 | 故障批 1 | **Tests run 33／F 1／E 2** |
| 06 | 故障批 2 | **Tests run 64／F 9／E 0**（微型 context 两臂＋bundle 断言口径） |
| 07 | `dependency:build-classpath` | BUILD SUCCESS（harness classpath） |
| 08 | 全量首跑 | **Tests run 127／F 5／E 4**（合 9 处，逐条改判为取证结论） |
| 09 | 全量复跑 | **BUILD FAILURE**（COMPILATION ERROR：`StdioServerTransportProvider` 无 `builder()`） |
| 10 | 全量 | **Tests run 129／F 0／E 0／S 0**，BUILD SUCCESS |
| 11 | E2E drill | **Tests run 9／F 0／E 0／S 0**（17.09s→19.9s），BUILD SUCCESS |
| 12 | 11 类＋drill 合并 | **Tests run 138／F 0／E 0／S 0**，BUILD SUCCESS；出现 `Surefire is going to kill self fork JVM…30 s` |
| 13 | 仅 stdio 类 | **Tests run 15／F 0／E 0／S 0**，**无** kill-self-fork（归因反证臂） |
| 14 | drill 单独复跑 | **Tests run 9／F 0／E 0／S 0**，kill-self-fork 再现 |
| 15 | 跨代 D57 | **Tests run 55／F 0／E 0／S 0**，exit 0，前代树改动 0 |
| 16 | 跨代 D58 | **Tests run 92／F 0／E 0／S 6**，exit 0，改动 0 |
| 17 | 跨代 D59 | **Tests run 60／F 0／E 0／S 6**，exit 0，改动 0 |
| 18 | 跨代 D60 | **Tests run 112／F 0／E 0／S 25**，exit 0，改动 0 |
| 19 | **终版合并（卫生改造后）** | **Tests run 138／F 0／E 0／S 0，BUILD SUCCESS**；台账 109 行重生成 |

口径：`Tests run` 取每轮最后一条套件汇总行；失败轮次另取 `[ERROR] Tests run:` 行；`S`=Skipped（门控臂）。

## 四、关键返工（全部留痕，禁写成一次通过）

1. **9 处失败改判为取证结论**（run-08→run-10）：`expectedPath`＋404 桩臂（防假通过）、`unreachableUrl` 臂改断言 `callbacks()` 抛（DEF-D61-01 第二处实证）、微型 context 显式 `setConversionService(ApplicationConversionService.getSharedInstance())`（裸 `AnnotationConfigApplicationContext` 不装 Boot 转换服务）、bundle 断言改实测 `visibleToolNames()=[get_device_status]`、`closeGracefully` 返回值不可判首次、线程臂拆"应用自有零残留＋JDK 侧观察量"、stdio 空行并入死流判据、版本面改三参构造（单参劫持 `System.in/out`）。
2. **撤销在册死路 55**：javap 证明 SSE builder 有四个注头位 → 论据删除，改挂结构字段差（`SyncSpec` 无 transport 位／`ConnectionParameters` 仅 `url,endpoint`）＋新增 `McpSyncClientCustomizer` 覆盖面臂。
3. **A2 复核三轮迭代**：v1 按下标比对（行错位、虚报 26 件，作废）→ v2 `git diff --no-index -U0`（未识别注释与同包 import，误判 17 件）→ **v3 补 `IMPORT_ONLY`＋`#` 分类**（定版 SEMANTIC=2）。前代"0 语义差异"结论复证成立，同时指出前代分类不严。
4. **卫生自纠**：测试源码自身写盘符字面量（正是死路清单警告项）→ 改分片构造并扩 E／D／C 三根，并把 `assertFalse(a && b)` 弱断言拆为分立断言；**改造后已复跑 run-19 全绿**，台账与报告同步重算（`fault-drill-rows.jsonl` 48486 B／109 行；`fault-test-report.md` 39631 B）。
5. **行数口径 Δ 归因**：`ToolRegistrationGuard` 现扫 21454 B／`ReadAllLines`=**387** 行 vs 任务书 388 行 → 字节一致，差 1 源于 `Split(LF)` 计末空元素（文件以 LF 结尾），属**统计口径差异**，非内容差异。
6. **换行归一化登记**：`git diff` 对三件被改文件输出 `LF will be replaced by CRLF` 警告——工作区本体纯 LF（合规），警告源自该仓 checkout 侧配置，**未新增/修改 `.gitattributes`**（授权外），已追加至 `git\predecessor-diff.md` §B。

## 五、终态计数（可引用）

| 项 | 数值（统计口径） |
|---|---|
| 全量测试 | **138 例／F 0／E 0／S 0**（run-19 同 JVM 合并：11 类 129 ＋ E2eFaultDrillIT 9） |
| 台账 | **109 行**＝**102 PASS ＋ 6 FAIL→DEF ＋ 1 NOT RUN**（JSONL，run-19） |
| 测试类 | **12 件**（11 Test/IT ＋ 1 支撑族内含 3 支撑件：`McpLoopbackStub`／`FaultLedger`／`FaultLedgerBridge`）→ 共 **14 件** 于 `src\test\java`（11 执行类＋3 支撑件） |
| `@Test` | **138**（注解命中计数，与"Tests run"同值系每 `@Test` 单次执行，无参数化） |
| 测试源码 | **4101 行**（run-19 卫生改造终态现算；改造前快照 4097 行，见 `scan\baseline.md` 追加段） |
| 主源码 | 改 3 件（bridge/filter/yml）＋新增 1 件（探针）；四件均 UTF-8 无 BOM＋纯 LF |
| 证据件 | `logs` **19 轮**；`demo` 台账 2 件＋帧件 4 件；`scan` 3 件；`git` 1 件（含追加段）；`dependency` 2 件；`startup` 5 件；`test` 8 件；`verify` 6 件；`adr` 3 件；`iteration_records` 1 件 |
| mvn 轮次 | **19**（含 4 轮跨代、2 轮 drill 单独、1 轮 classpath） |

## 六、本轮新增/修改（终态，含 run-19 后）

- `src\test\java\com\zl\d61\access\AuthContextFilterRejectSplitTest.java`：`WIN_ROOT` 分片构造（L44）＋哨兵改拼装（L237）＋断言改常量引用（L242）。
- `src\test\java\com\zl\d61\mcp\McpErrorSurfaceTest.java`：`DRIVE_E` 常量＋禁词面扩三盘符根（L47/L52）。
- `src\test\java\com\zl\d61\mcp\McpHealthThreeStatesTest.java`：`DRIVE_ROOTS` 常量（L37）＋弱 `&&` 断言拆为分立断言（L249）。
- 三件复跑结果并入 run-19（138 全绿），台账/报告已重算；前代树改动仍为 **0**。

## 七、指针

- 缺陷登记（DEF-D61-01…06）→ `verify\defects-registered.md`
- NOT RUN／BLOCKED → `verify\not-run.md`
- 待裁决与提请 → `verify\adjudication-pending.md`
- 交付物①（故障测试报告，§6.5 九列）→ `test\fault-test-report.md`
- 交付物②（传输决策记录）→ `verify\transport-decision-record.md`
- ADR×3 → `adr\ADR-D61-01/02/03*.md`
