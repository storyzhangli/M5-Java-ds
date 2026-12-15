# D62 状态件（迭代台账 · 终版）

线／仓／模块：`AI-Learning-two-lp / M5-Java-ds / D62/D62_MCP_NATIVE`｜主题：**MCP 工具与原生工具对照**｜日期：2026-12-15
任务书：`docs/temp_docs/D62/D62-项目迭代任务书Prompt-MCP 工具与原生工具对照.md`（83788 B／416 行）｜裁决：**§14 全部走推荐**

## 一、结论（一句话）

D62 骨架相对 D61 只有机械改名、`@Test`=0，**任务书要求的迭代在接手时并未完成**；本轮完成实装＋自建 104 例全绿（0F／0E／0skip，含真容器真传输真库）＋两件交付物（架构对比表、可演示 MCP 调用流程）＋两枚 ADR＋全套证据。

## 二、交付清单（本代全部落盘件）

### 2.1 源码（4 件，唯一授权改动面）

| 件 | 性质 | 规模 |
| --- | --- | --- |
| `com/zl/d62/mcp/CatalogMcpToolSpecFactory.java` | 新增 | 11264 B／210 行 |
| `com/zl/d62/mcp/McpErrorBodySanitizingServlet.java` | 新增（DEF-D62-01 整改件） | 14984 B／379 行 |
| `com/zl/d62/mcp/McpServerTransportConfiguration.java` | 修改 | 7607 B／125 行（diff 24+/6−） |
| `com/zl/d62/mcp/EquipmentStatusMcpTool.java` | 修改（文案更正＋死码注释） | 8556 B／158 行（diff 15+/3−） |

main 侧合计 **39 insertions／9 deletions**；`src/main/java` 终态 **456 件**（骨架 454／D61 模块 454），`com.zl.d62.mcp` 包 **15 件**。

### 2.2 测试（8 件，104 例）

| 族 | 件 | 规模 | 执行 |
| --- | --- | --- | --- |
| 支撑 | `tool/ToolSurfaceFixture.java` | 12117 B／311 行 | 0（非测试类） |
| 支撑 | `mcp/McpTestHarness.java` | 2476 B／47 行 | 0（非测试类） |
| M | `mcp/McpSurfaceExpansionTest.java` | 15948 B／294 行 | 16 |
| N | `tool/callback/NativeToolCallingRegressionTest.java` | 22999 B／**424 行** | 23 |
| X | `mcp/ToolSurfaceParityTest.java` | 22656 B／409 行 | 23 |
| E | `mcp/ToolErrorSemanticsTest.java` | 15743 B／289 行 | 15 |
| Z | `mcp/McpSurfaceNoSecondLogicTest.java` | 19154 B／386 行 | 18 |
| B／D | `mcp/McpTransportCallFlowTest.java` | 29171 B／552 行 | 9 |
| — | **合计 8 件** | 注解 **87**（83 `@Test`＋4 `@ParameterizedTest`） | **104** |

### 2.3 交付物与证据

- 交付物①：`docs/evidence/D62/verify/architecture-comparison.md`（表 A 13 维＋表 B 7 枚＋拓扑）
- 交付物②：`docs/evidence/D62/demo/mcp-call-flow-demo.md` ＋ 真帧 11 件 `demo/frames/01…11` ＋ `_index.txt`（帧目录合计 12 件）
- ADR：`adr/ADR-D62-01_MCP工具暴露面与泛化工件形制.md`、`adr/ADR-D62-02_三面结果键集差异采治理值等价判据.md`
- 扫描：`scan/a1-baseline-scan.md`、`scan/a3-skeleton-diff.md`、`scan/a3-resources-diff-raw.txt`（23268 B）
- 测试：`test/{regression-full,native-regression,mcp-surface,surface-parity,error-semantics,boot-flow,write-tool-arm}.md`
- 核验：`verify/{adjudication,no-second-logic,config-matrix,hygiene,not-run,defects-registered,architecture-comparison,db-probe}.md` ＋ `verify/db-probe-raw.txt` ＋ `verify/def-d62-01-illegal-frame-leak-before-fix.json`（11549 B，sha256 前 16 `55C15CF152501AFB`）
- 启动：`startup/boot.md`｜Git：`git/{head-before-after.md,main-diff-raw.txt}`
- 技术文档：`docs/proj_docs/D62/D62-01_MCP工具与原生工具对照迭代全录.md`、`D62-02_MCP工具接入与三面对照实践指南.md`
- 证据件总数 **39**（md 23 含 ADR 2／json 12 含帧 11 与整改前原文 1／txt 4）；技术文档 **2** 件；日志 **35** 轮；临时件零删除

## 三、mvn 轮次台账（35 轮，与 `logs/D62/` 文件集合一一对应）

| 轮 | 文件（bytes） | 目的 | 结果 |
| --- | --- | --- | --- |
| 01 | `mvn-01-compile.txt`（0 B） | 首轮编译（未设输出编码） | **FAIL 无效**：日志空写，重跑为 02 |
| 02 | `mvn-02-compile.txt`（3229） | main 编译 | PASS |
| 03 | `mvn-03-testcompile.txt`（4907） | 首版测试编译 | **FAIL**（`ToolExecutionResult` 组件数与 `message` 位误设） |
| 04 | `mvn-04-testcompile.txt`（2598） | 修正后 test-compile | PASS |
| 05 | `mvn-05-test-mnx.txt`（20666） | M／N／X 首轮 | **FAIL 6 例**（`annotations.title` 失真、null exchange 反向清 ThreadLocal、端口计数跨例累计、未注册名语义码、空 args 优先级） |
| 06 | `mvn-06-test-mnx.txt`（15316） | 逐臂修正复跑 | 部分转 PASS |
| 07 | `mvn-07-test-all.txt`（8358） | 全量（Z 族未接） | PASS 子集 |
| 08 | `mvn-08-test-all.txt`（36849） | Z 族静态扫首轮 | **FAIL**（域依赖登记集与实测不符 → 取实测原文入册） |
| 09 | `mvn-09-test-zez.txt`（17388） | 反向依赖扫描 | PASS（唯一边 `DeepSeekAiChatService.java:9`） |
| 10 | `mvn-10-test-zez.txt`（12900） | Z 族收口 | PASS |
| 11 | `mvn-11-testcompile.txt`（3355） | 结构调整后编译 | PASS |
| 12 | `mvn-12-test-full.txt`（22392） | 六族（boot 未含） | **98 全绿** |
| 13 | `mvn-13-test-boot.txt`（156690） | boot 首跑 | **FAIL**：上下文启动失败（profile 单值 `exclude` 覆盖，DEF-D62-02 定位） |
| 14 | `mvn-14-test-boot.txt`（12054） | 自写 yml 解析取连接串 | **FAIL**（`jdbc:` 被切坏 → 改 `@Autowired DataSource`） |
| 15 | `mvn-15-test-boot.txt`（34337） | boot 三跑 | **FAIL 4 例**（`readOnlyHint` 断言反、`query_ticket` 多传 `status`、S30/S31 `data=null` NPE） |
| 16 | `mvn-16-test-boot.txt`（29323） | 分流取值重写后 | **boot 7/7 PASS** |
| 17 | `mvn-17-full-run.txt`（47987） | 全量含 boot | PASS |
| 18 | `mvn-18-dep-tree.txt`（20748） | 依赖树（禁 `-q`） | PASS → Spring AI 1.1.8／MCP SDK 0.18.3／`mcp-annotations` 0.9.0 |
| 19 | `mvn-19-test-boot-s33.txt`（33195） | S33 非法帧首跑 | **假绿**（判据用 `"\tat "`）→ 判据作废 |
| 20 | `mvn-20-test-boot-s33b.txt`（35205） | 改实码标记 | **诚实 FAIL**：400 体 11480 字符含堆栈 → **DEF-D62-01 立项** |
| 21 | `mvn-21-test-boot-fix.txt`（6263） | 整改件编译 | **FAIL**（servlet 包装签名） |
| 22 | `mvn-22-test-boot-fix.txt`（32767） | 整改后复跑 | **boot 8/8 PASS**，400 体 **79 字符** |
| 23 | `mvn-23-full-final.txt`（51793） | 全量 | **FAIL**：Z 族 `coverageIsNonEmpty` 14 vs 现扫 15（守卫正确拦截新增件未登记） |
| 24 | `mvn-24-full-default.txt`（23389） | 默认跑 | PASS |
| 25 | `mvn-25-full-final.txt`（50794） | 计数改 15 后全量 | **99 全绿** |
| 26 | `mvn-26-full-default.txt`（21449） | 默认跑复核 | PASS |
| 27 | `mvn-27-test-n-s34.txt`（11493） | S34 同名双投四臂 | **N 23/23 PASS**（合并 8／唯一 7／2 体／不抛） |
| 28 | `mvn-28-final-with-boot.txt`（51077） | 终版全量（S35 前） | **103／0F／0E／0skip PASS** |
| 29 | `mvn-29-final-default.txt`（22652） | 终版默认（S35 前） | 103／0／0／**8 skip** PASS |
| 30 | `mvn-30-test-boot-s35.txt`（5551） | 新增 S35 编译 | **FAIL**（`brief(String)` 早先编辑中被删） |
| 31 | `mvn-31-test-boot-s35.txt`（34447） | S35 首跑 | **FAIL**：`resources/list` 请求 `HttpTimeout`（服务端对未声明能力不回的初步观察） |
| 32 | `mvn-32-test-boot-s35.txt`（32769） | S35 改探针式（catch 超时＋留痕） | **9/9 PASS** → `resources/list -32601`／`prompts/list TIMEOUT` → **DEF-D62-07 登记** |
| 33 | `mvn-33-final-default.txt`（22652） | **终版默认全量** | **104／0F／0E／9skip**，`BUILD SUCCESS` |
| 34 | `mvn-34-final-with-boot.txt`（52650） | **终版含 boot 全量** | **104／0F／0E／0skip**，`BUILD SUCCESS` |
| 35 | `mvn-35-final-recheck.txt`（53591） | 修 B／D 族帧索引 LF 根因后**终版复跑** | **104／0F／0E／0skip**，`BUILD SUCCESS`；帧目录 12 件 CR 全 0 |

轮次统计口径：**35 轮**（与 `logs/D62/` 现扫文件数一致）。其中异常轮 12 轮＝无效空写 1 轮（01，未设输出编码）＋假绿作废 1 轮（19，判据用 `"\tat "`）＋真实 FAIL 10 轮（03、05、08、13、14、15、21、23、30、31）；全部转化为断言修正、缺陷立项或登记，无一项被改写成通过。最终三轮（33／34／35）为权威值。

## 四、Git 与授权边界

| 项 | 值 |
| --- | --- |
| HEAD | `ee55359 D62 项目基础骨架`（起始＝终态，零 commit／零 push） |
| porcelain 终态 | 7 条，全部授权对象：`M`×2 ＋ `??`（工厂、servlet、`src/test/java/`、`docs/evidence/D62/`、`logs/`） |
| 未授权变更 | **0**（pom／两个 application yml／logback／catalog／matrix／schema／`ToolInvokeService`／`McpToolBundle`／资源面注册件 全 0 变更） |
| DB 授权（DEC-02 沿用） | 仅 `two_auth_principal` ＋ `two-fixture-` 前缀合成数据 ＋ 当代清理；实测终态 0 行、0 残留表 |
| 卫生 | 终扫 57 件全 UTF-8 无 BOM／CR=0（含帧目录 12 件）；5 件 raw 的 CR 归一为 LF（留哈希账，见 `verify/hygiene.md`）；凭据扫描终扫 **0 命中**（首扫 1 处为文档内赋值写法，已改写消除）；跨线禁词 **0**（`d60/d61` 命中 12 行均为同线前代引用）；进程终判 java=1（用户 nacos），无 9090 残留 |

## 五、待用户裁决（三项，非阻塞）

1. **Δ-D62-A**：MCP 面 `annotations.title` 取契约值"设备状态检索"（D61 母版硬编码为"设备状态查询"）。接受现状，还是反向改契约／改前代件？（后者属另轮 L1 授权）
2. **DEF-D62-02**：`application-mcpclient.yml:8` 单值 `exclude` 覆盖主 yml 列表——是否授权改为列表追加形制（本轮只测试侧绕过）。
3. **Δ-D62-R1**：B／D 族配额（任务书建议 B≥10／D≥6）本代合并为 9 臂，是否需要回填拆分臂数。

附加建议项：**N-D62-09**——仓 `core.autocrlf=true` 且无 `.gitattributes`，后续任何 git 写会把本代 LF 件翻成 CRLF，是否授权新增 `.gitattributes`。

## 六、下一轮（D63）入口事实

- 已具备：契约驱动的 MCP 工具面（6 枚只读）＋ 治理值等价判据 ＋ 错误体收敛层 ＋ 11 张真帧基线。
- 未做且需授权：写面正向落库（建表 DDL）、资源／prompt 面开态核验（`app.mcp.exposure.*` 双键闸）、真实模型外呼（`app.ai.mode` 真值＋凭据注入）、同名双投的上游行为。
- 复用提示：D62 的 `EXPOSED_TOOLS` 加一个名字即可扩面；新代次务必先跑 `git diff --no-index` 式语义对账再定"是否有新增功能"。
