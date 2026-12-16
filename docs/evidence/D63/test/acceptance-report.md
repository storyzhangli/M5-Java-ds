# D63 MCP 阶段验收｜测试报告（交付物②）

- 代次：D63「MCP 阶段验收」（two 线 `M5-Java-ds`）｜模块 `D63/D63_MCP_PA`｜包根 `com.zl.d63`
- 验收日期：2026-12-16（Asia/Shanghai）
- 基线：git HEAD `298b14c D63 项目基础骨架`；本轮改动全部**未 commit、未 push**
- 版本实测（`mvn -o dependency:tree`，禁加 `-q`）：Spring AI **1.1.8**／MCP Java SDK **0.18.3**
  （`mcp`／`mcp-core`／`mcp-json-jackson2`）／`mcp-annotations` **0.9.0**／Spring Boot **3.5.16**
  ／`spring-webmvc` `spring-core` **6.2.19**／`tomcat-embed-core` **10.1.55**／Jackson **2.21.4**
  ／Reactor **3.7.19**／victools **4.38.0**／JDK 21.0.7 LTS／MySQL **9.7.0-commercial**

## 一、结论

| 判据 | 结果 | 证据 |
| --- | --- | --- |
| 全量含 boot（真容器真双开＋真库） | **PASS**：198 例／0 失败／0 错误／**0 skip** | `logs/D63/mvn-23-final-boot.txt`（180892B，BUILD SUCCESS） |
| 全量默认轮（boot 闸关闭，可复现交付态） | **PASS**：198 例／0 失败／0 错误／**31 skip** | `logs/D63/mvn-24-final-default.txt`（BUILD SUCCESS） |
| 守卫复跑（mvn-25 归一后／mvn-26 终稿后／mvn-27 末次回填后） | **PASS**：各 28 例／0 失败／0 错误／0 skip（冻结 13＋代次卫生 8＋身份表名 7） | `logs/D63/mvn-25-hygiene-recheck.txt`（BUILD SUCCESS） |
| 编译（含 enforcer `enforce-build-baseline`） | **PASS**：456 个 main 源文件，deprecation 恰 2 条 | `mvn-05-compile-fix2.txt` |
| 六类重跑（连接／发现／调用／断连／越权／原生回归） | **PASS**：逐族件 A–F | `test/A-connection.md` … `test/F-native-regression.md` |
| 冻结守卫＋身份表名权威＋代次卫生＋零第二套逻辑 | **PASS**：46 例（37 注解臂） | `test/G-freeze-guard.md` |
| 文档对账（声明↔实测） | **PASS**，附 5 条口径修正＋2 条新增事实 | `test/H-doc-reconcile.md` |
| 真库授权边界（DEC-02 跨代沿用） | **PASS**：前后对账全等，既有表零改动 | `verify/db-probe-before.txt`／`-after.txt` |
| 交付物①②③④＋ADR×2＋冻结件＋状态件 | **已落盘**（见 §五） | `docs/evidence/D63/**` |

**总体判定：D63 迭代功能已完成。** 关键问题 10 项中 7 项本轮闭合、3 项转为登记（详见 `verify/defects-triage.md`）。

## 二、执行口径（统计口径必须随数字给出）

| 口径 | 数值 | 说明 |
| --- | --- | --- |
| 测试类数 | 11 个 `*Test.java` | surefire 逐类计数合计恰 198；另有 2 个支撑类 `McpTestHarness.java`（47 行）与 `ToolSurfaceFixture.java`（337 行），均非 `*Test` 命名故不进跑批 |
| 测试注解数 | **146**（`@Test` 137 ＋ `@ParameterizedTest` 9） | 声明行现扫，不含参数展开 |
| 执行例数（invocation） | **198** | 146 注解 ＋ 9 枚参数化展开出的 52 次 |
| skip 构成 | 24（B/D 真容器类）＋7（C 写面类）＝31 | 全部来自 `@EnabledIfEnvironmentVariable(named="D63_BOOT_RUN")`，非假设失败 |
| mvn 轮次 | 27 轮（`mvn-01`…`mvn-27`） | 其中 7 轮为 FAIL 返工轮，全部留档未删；`mvn-25` 为证据面换行归一后的守卫复跑、`mvn-26` 为文档终稿后的守卫复跑（各 28 例／0F／0E／0skip） |
| 留痕帧件 | 54 件 `*.json` ＋ `_index.txt`（1213B） | 全部可被 JSON 解析器读取（G7 判据） |
| 本轮工作区 | porcelain 16 行＝11 个 M ＋ 5 个 `??` | `git diff --stat`：`377 insertions(+), 20 deletions(-)`；?? 含 `docs/proj_docs/D63/` |
| 本轮新增测试件 | 3 个 L2 守卫类 ＋ 1 个写面 boot 类 ＋ 8 个移植改造类 | 见 §四 |

## 三、六类测试逐族摘要

| 族 | 臂数 | 核心实测值 | 件 |
| --- | --- | --- | --- |
| A 连接 | 9 | initialize 帧 198B（`protocolVersion=2025-06-18`、`serverInfo=d63-equipment-status-server/1.0.0`、`capabilities={logging,tools}`、**无 instructions**）；无会话 400／`-32600`；无效凭据 401／`-32001`；别名 401 | `test/A-connection.md` |
| B 发现 | 52（含 42 例矩阵） | `tools/list` 恒 6 枚且 title 已取契约值"设备状态检索"；未声明三面 `-32601` **5–7ms**（DEF-D62-07 挂起闭合）；schema 三轴全等×6 | `test/B-discovery.md` |
| C 调用 | 13 | 只读五枚正向 `isError=false`；`get_ticket_detail` 同主 `EMPTY`／异主 `DENIED`；写面 `DR-edde1b480eacadd662966ccc254c71df` 真落库，重放同 id＋`reused=true` | `test/C-invocation.md` |
| D 断连 | 4 | 关闭后调用 **6ms** 抛 `RuntimeException`（不悬挂 3s）；`closeGracefully` 幂等；重连恢复 6 枚 | `test/D-disconnect.md` |
| E 越权 | 19 | 三面同码矩阵（`TOOL_DENIED_CONTEXT/ROLE/SCOPE`、`TOOL_ARGS_UNKNOWN_FIELD`、`TOOL_TIMEOUT`）；零堆栈零凭据回显；库面身份轴＝服务端 AuthContext | `test/E-privilege.md` |
| F 原生回归 | 25 | 挂载 7 枚；双投去重后 7 枚零重名（DEC-10 乙）；单源/零注入路径逐字零差异 | `test/F-native-regression.md` |
| G 冻结守卫 | 40 | 15 件六轴复算全等；bean 名四枚在册；`State` 四枚实码口径 | `test/G-freeze-guard.md` |
| H 文档对账 | — | 5 条口径修正＋2 条新增事实＋4 条残留申报 | `test/H-doc-reconcile.md` |

## 四、L1 授权改动与新增测试件

改动（全部经回读校验：CR=0、无 BOM、UTF-8）：

1. `src/main/resources/logback-spring.xml` — 访问日志 `<file>` 与 `<fileNamePattern>` 两行由 `${LOG_HOME}/D61/D61-access.log` 改指 `${LOG_HOME}/D63/D63-access.log`（DEC-04 乙；该件现值 2022B／44 行）
2. `src/test/resources/application-tool.yml` — 两枚账本键 D61→D63（DEC-05 乙）
3. `src/main/resources/application.yml` — 应用名→`D63_SpringAI`（DEC-11 甲）＋ L415 注释表名（DEC-03）
4. `src/main/java/com/zl/d63/access/AuthPrincipal.java`／`AuthTokenHasher.java` — 注释表名各 1 处
5. `src/test/resources/application-e2e.yml` — 注释表名＋DDL 路径更正（该件现值 1241B／28 行，改动为单行）
6. `src/test/resources/application-mcpclient.yml` — `spring.autoconfigure.exclude` 标量→列表并同列两枚（DEF-D62-02 真修复，1955B/39 行→2277B/43 行）（DEC-02 甲）
7. `src/main/java/com/zl/d63/mcp/McpErrorBodySanitizingServlet.java` — 未声明能力面截击（DEC-07 甲，27824B/666 行）
8. `src/main/java/com/zl/d63/mcp/McpServerTransportConfiguration.java` — 三能力键注入＋注册自证（8752B/139 行）
9. `src/main/java/com/zl/d63/mcp/EquipmentStatusMcpTool.java` — title 统一取契约值（DEC-13 乙，8858B/162 行）
10. `src/main/java/com/zl/d63/service/DeepSeekAiChatService.java` — 同名去重（DEC-10 乙，25302B/534 行）
11. `.gitattributes`（仓根新增，819B/24 行，分类型声明）（DEC-12 乙）

测试件：移植自 D62 母版并改为 D63 行为口径 8 件 ＋ 本轮新增 4 件
（`McpV5FreezeGuardTest`、`McpIdentityTableNameAuthorityTest`、`McpGenerationHygieneTest`、
`McpV5WriteFaceBootTest`）。测试树总计 12 件。

## 五、交付物清单

| # | 交付物 | 路径（相对 `docs/evidence/D63`） | 体积 |
| --- | --- | --- | --- |
| ① | MCP v5 里程碑 | `milestone/mcp-v5-milestone.md` | 本轮 |
| ② | 测试报告 | `test/acceptance-report.md` ＋ `test/A…H.md`（八族族证）＋ `verify/hygiene.md` | 本件 |
| ③ | 架构图 | `architecture/mcp-v5-architecture.md` | 本轮 |
| ④ | 使用说明 | `deploy/deployment-and-connection-guide.md` | 本轮 |
| — | 冻结基线 | `freeze/freeze-manifest.json`（4581B）＋`.md` | 在册 |
| — | ADR | `adr/ADR-D63-01_…md`、`adr/ADR-D63-02_…md` | 本轮 |
| — | 演示流程与真帧 | `demo/mcp-v5-call-flow.md` ＋ `demo/frames/*.json`（54 件） | 在册 |
| — | 补扫与对账 | `scan/a4-post-execution-rescan.md`、`scan/schema-sha.txt` | 本轮 |
| — | 裁决登记／缺陷分诊／未执行申报／边界 | `verify/adjudication.md`、`verify/defects-triage.md`、`verify/not-run.md` | 本轮 |
| — | boot 实测记录／git 快照 | `startup/boot.md`、`git/status-snapshot.txt`（含 A22 终态复录）、`git/diff-numstat.txt` | 本轮 |
| — | 状态件／卫生终扫件 | `iteration_records/d63-status.md`、`verify/hygiene.md` | 本轮（证据合计 **84 件／181600B**；proj_docs 2 件／25249B） |
| — | 技术文档两件 | `docs/proj_docs/D63/D63-01_*.md`、`D63-02_*.md` | 本轮 |

## 六、真实失败与返工（不以"最终绿"掩盖过程）

| 轮次 | 结果 | 问题 | 处置 |
| --- | --- | --- | --- |
| `mvn-03`／`mvn-04` | 编译 FAIL | ① 同方法内重复声明 `String body`；② `jakarta.servlet.ReadListener` 无 `onAllDataReadCompleted()` | 现读接口实物后重写包装件；`mvn-05` PASS |
| `mvn-06`／`mvn-10` | test-compile FAIL | 移植后断言引用前代符号 | 改为 D63 口径；`mvn-11` PASS |
| `mvn-09` | 150 例 5 失败 | 初版断言按 D62 语义写 | 按实码逐条修正；`mvn-12` 0 失败 |
| `mvn-13`／`mvn-15` | 守卫类 6／4 失败 | 表名定性豁免缺失、`count()` 是正则口径而传字面量 | 补豁免分支＋`Pattern.quote`；`mvn-16` 绿 |
| `mvn-17` | boot 23 例 4F／2E | 帧目录未建父级、`instructions` 假设为存在、初始化帧带旧会话号、`/api/v1/mcp/` 状态码判据、协议版本写死单值 | 五处按实测改判据；见 A/B/C/D 族件 |
| `mvn-18` | 24 例 1F | 别名路径 200 真因是全局兜底掩盖 404（`NoResourceFoundException`） | 判据改"是否 JSON-RPC 帧"，登记 DEF-D63-03 |
| `mvn-21`／`mvn-22` | 198 例各 1F | 留痕件非合法 JSON（14 件→1 件陈旧） | 改生产者包壳逻辑＋隔离陈旧件（未删除）；`mvn-23` 绿 |

## 七、已知边界（详见 `verify/not-run.md`）

1. 资源／prompt 面**开态**端到端：`NOT RUN`（授权面为"纳入验收判据"，非改基线声明值）。
2. `get_ticket_detail` 真数据正向臂（非空详情）：`NOT RUN`（需向历史面写合成数据，超出 DEC-02 一张表边界）。
3. 真模型工具选择行为：`NOT RUN`（surefire 强制 `app.ai.mode=mock`，本轮零密钥）。
4. STDIO 传输面：`NOT RUN`（`ServerProtocol` 枚举 javap 实测无 STDIO，不属 Spring 装配路径）。
5. 服务端主动销毁会话／网络中断退避：`NOT RUN`。
6. catalog／matrix／POM／surefire 键名的 D61 残留：未授权改，登记 DEF-D63-04／05。
