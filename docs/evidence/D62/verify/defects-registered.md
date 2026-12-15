# 缺陷与差异登记台账（本代权威汇总）

编号规则：`DEF-D62-nn`＝缺陷；`Δ-D62-n`＝任务书制定轮在册差异；`Δ-D62-A/R1/13`＝执行轮新出。状态只允许 `已整改`／`在册（未整改）`／`已登记定性`／`待用户裁决`。

## 1. 缺陷（DEF）

| 编号 | 内容 | 实测证据 | 处置与状态 |
| --- | --- | --- | --- |
| **DEF-D62-01** | 非法帧（HTTP 400）响应体泄漏整棵 `Throwable`：11480 字符，含 SDK 类名／文件名／行号／解析器原文，键集 `cause,stackTrace,message,suppressed,localizedMessage,jsonRpcError`（＝D61 `DEF-D61-02` 在 D62 复现） | 整改前原文 `verify/def-d62-01-illegal-frame-leak-before-fix.json`（11549 B，sha256 前 16 `55C15CF152501AFB`）；`mvn-20` 诚实 **FAIL**（首跑用 `"\tat "` 判据曾**假绿**，已改实码标记） | **已整改**：新增 `McpErrorBodySanitizingServlet`（缓冲 64KB 上限／SSE 直通逃逸／仅 ≥400 未提交且命中泄漏标记才改写为 79 字符稳定帧），servlet 注册对象改为包装件（provider bean 不变）。复证 `mvn-32` S33 绿＋留痕 `d62_mcp_error_body_sanitized status=400 rawLen=11916` |
| **DEF-D62-02** | `application-mcpclient.yml:8` 以**单值**写 `spring.autoconfigure.exclude`，语义为整体替换 → 覆盖主 `application.yml:14` 的列表，`DeepSeekChatAutoConfiguration` 复活并抛 `API key must be set` | mvn-13→16 上下文启动失败排障实录；`startup/boot.md` §6 | **在册（未整改）**：D-11 甲不改既有配置文件；测试侧 `@TestPropertySource` 补全两条排除绕过。**是否授权整改 → 待用户裁决** |
| **DEF-D62-03** | 表名口径三代并存：`application.yml:415` 注释 `d62_auth_principal`（随包名机械改名漂移）＋ matrix 内 `d62_table_extract`／`d62_auth_principal` 字样，与线级新规"身份表统一 `two_auth_principal`"不一致 | `scan/a3-skeleton-diff.md` §2；真库实测唯一实体＝`two_auth_principal`（9 列／2 索引／0 行），`d60_`／`d61_auth_principal` 存在性 **0**（`verify/db-probe.md`） | **已登记定性**（D-12／D-15 甲：只登记）：代码内表名 0 变更；改注释属 L1 |
| **DEF-D62-04** | catalog／matrix 代次残留：`tool-catalog.json:4` `module` 仍 `D61/D61_MCP_RPTB`、`ledgerFile` 仍 `docs/temp_docs/D61/tool-ledger.jsonl`、matrix 内 `evidenceAnchor` 仍指 `docs/evidence/D61/**`；`catalogVersion` 仍 v7（`catalogId` 已改 `d62-tool-catalog`） | `scan/a3-skeleton-diff.md` L22-25；`C04↔F04`、`C08/C09↔F17/F19` | **已登记定性**（D-10 甲＋丙并行）：契约面 0 变更；本代 boot 用测试属性覆盖台账路径；Δ-D62-9 同源 |
| **DEF-D62-05** | 资源面自带权限判定（`McpResourceRegistrationConfiguration` L178 `visible(...)` 不走 G3）＝**现存的"第二套"样本**，与需求"避免再写一套"直接冲突 | `C14↔F11`；Z 族 `S22` 将其域依赖钉为 11 条封闭登记集 | **已登记定性**（D-05 甲：只定性不整改），件 0 变更；新增违规即红 |
| **DEF-D62-06** | 同名双投**装配层无去重**：`get_device_status` 同时来自原生 callback 与 MCP bundle 时，合并结果 **8 枚、唯一名 7、同一名称 2 个实现体、不抛** | `S34`（N 族，反射真实私有装配点 `DeepSeekAiChatService#buildModelOptions(String)`）；`logs/D62/mvn-27-test-n-s34.txt` N 23/23 | **在册（未整改）**（D-06 甲：只实测＋登记，不改 `DeepSeekAiChatService`）；上游模型侧行为 `NOT RUN`（N-D62-01） |
| **DEF-D62-07** | 未声明能力面的请求行为**不对称**：`resources/list` → 标准 `-32601 Method not found`；`prompts/list` → **服务端不回应**，只能靠客户端 10 s 超时兜底 | `S35`＋`demo/frames/11-resources-and-prompts.json`（236 B） | **已登记定性**：根因＝本 profile 未开 `app.mcp.exposure.enabled` ＋ `.resources`／`.prompts`（`McpResourceRegistrationConfiguration.java:47-51`／`McpPromptRegistrationConfiguration.java:46-50`）；定性为"条件面未开＋SDK 路由不对称"，不据此判定业务缺陷，亦不宣称资源面已核验 |

## 2. 差异（Δ）与本轮结论

| 编号 | 内容 | 本代处置 |
| --- | --- | --- |
| Δ-D62-1 | 同名前代件字节已变（`McpClientBridgeConfiguration` 8252/155 → 9971/174；`mcp` 包 12 → 13 件） | 以现扫为权威；**本代 mcp 包终态 15 件**（＋工厂＋错误体收敛件），Z 族 `coverageIsNonEmpty` 已按 15 断言 |
| Δ-D62-2 | 测试族整体剥离（骨架 `@Test`=0、`src/test/java` 不存在） | **本代自建 8 件**（6 测试类＋`McpTestHarness`＋`ToolSurfaceFixture`）；任何"复用 D61 138 例"表述即假绿 |
| Δ-D62-3 | 表名口径计数（`d62_auth_principal` 6 次／5 件等） | 归入 DEF-D62-03 |
| Δ-D62-4 | 扩面即文案失真：`EquipmentStatusMcpTool.SERVER_INSTRUCTIONS` 原文 `"exactly one read-only catalog tool (get_device_status)"` 与 7 枚契约冲突 | **已整改**（D-08 甲）：该常量更正为六枚只读文案；件保留为形制参照（main diff 15+/3−） |
| Δ-D62-5 | pom 点名件不存在（`E2eRoundIT`／`E2eFaultDrillIT`／`McpSubprocessRoundTripTest`） | 只登记（`verify/config-matrix.md` §1） |
| Δ-D62-6 | 守卫注释计数陈旧（注释"9 处 @Tool／6 名"→ 实测 10 处／7 名／3 对） | 文档以实测为准并标注注释失真（P2：不信 javadoc） |
| Δ-D62-7 | 门控代次错配（pom `d62.e2e.*` vs surefire 键 `D61_E2E_RUN`／yml `${D61_*}`／`McpAuthContextBridge.CTX_KEY="d62.mcp.auth.context"` 与桥接键名不同轴） | 本代测试改走环境变量门控 `D62_BOOT_RUN`；只登记 |
| Δ-D62-8 | `logback-spring.xml` 含 `D61` 字样 2 处，会把日志写进 `logs\D61\`（与用户指定 `logs\D62` 冲突） | D-09 乙：以 `APP_LOG_HOME` 覆盖，零改前代件（`logs/D62/**` 实测落点正确） |
| Δ-D62-9 | catalog 元数据代次残留（＝DEF-D62-04 同源），且 D61 notes 声称的"T6 断言防复发"随测试剥离在 D62 不存在 | 只登记；丙并行把残留钉进 Z 族登记集 |
| Δ-D62-10 | 三面结果键集互异（设计事实） | 进 `verify/architecture-comparison.md` 表 A 第 6/9 行；判据采治理值等价（`ADR-D62-02`） |
| Δ-D62-11 | 资源面自带权限判定（＝DEF-D62-05 同源） | 同上 |
| Δ-D62-12 | 骨架带入前代 `docs\` 树 | 扫描范围排除该树；只读禁改 |
| **Δ-D62-A**（执行轮新出） | 泛化后 MCP `annotations.title` 由母版硬编码"设备状态查询"变契约值"设备状态检索"（唯一逐组件差异） | `assertNotEquals` 锁死，**不静默扩散**；反向改契约或改前代件 → **待用户裁决** |
| **Δ-D62-R1**（执行轮新出） | B／D 族配额（任务书建议 B≥10／D≥6）本代合并为 **9 臂**（S26–S33＋S35） | 只登记，**待用户裁决**是否回填拆分臂数 |
| **Δ-D62-13**（执行轮新出） | MCP 面无 `structuredContent`／`_meta`（SDK 0.18.3 ＋ 本代映射器实现） | 在册差异；明确禁止把 Spring AI 2.x 指南口径复制进 1.1.8 交付件 |

## 3. 数字一致性核对（写本件时现扫）

| 指标 | 现扫值 | 曾登记值（需更正处） |
| --- | --- | --- |
| `src/main/java` 件数 | **456** | `scan/a1-baseline-scan.md` 写 455（新增 servlet 之前的快照）→ 已回填 |
| `com/zl/d62/mcp` 包件数 | **15** | 同件写 14 → 已回填（Z 族断言值一致） |
| `src/test/java` 件数 | **8** | — |
| `NativeToolCallingRegressionTest` | **424 行／22999 B** | `test/native-regression.md` 曾写估计值"339→约 430 行" → 已回填实测 |
| main 侧 diff | **39 insertions／9 deletions** | 曾登记 28/7（整改前）→ 以 `git/head-before-after.md` 现扫为准 |
