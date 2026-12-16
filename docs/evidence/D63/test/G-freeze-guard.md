# V5-G 族｜MCP v5 冻结基线与守卫（防交接后漂移）

- 取证时间：2026-12-16 16:24–16:25（`logs/D63/mvn-23-final-boot.txt`）；证据面换行归一后复跑 `logs/D63/mvn-25-hygiene-recheck.txt`、文档终稿后复跑 `logs/D63/mvn-26-doc-final-guard.txt`、末次回填后复跑 `logs/D63/mvn-27-docstate-final-guard.txt`（各 28 例／0F／0E／0skip）
- 载体：`McpV5FreezeGuardTest`（13 例）＋ `McpGenerationHygieneTest`（8 例）＋ `McpIdentityTableNameAuthorityTest`（7 例）＋ `McpSurfaceNoSecondLogicTest`（18 例＝12 注解臂＋参数化展开 6）
- 结论：**PASS**（本族 46 例全绿，口径＝surefire 逐类执行例 13＋8＋7＋18；对应注解臂 37；`mvn-16` 曾 28 例中 6 失败、`mvn-15` 4 失败，逐条修正后收敛）

## 1. 冻结清单本体

| 轴 | 实测值 | 口径 |
| --- | --- | --- |
| 冻结文件数 | **15** 件 | `src/main/java/com/zl/d63/mcp/*.java` 全量（`fileCount` 字段与数组长度现算一致） |
| 清单体积 | 4581B／168 行／`freeze/freeze-manifest.json`（原 4749B CRLF，A22 卫生归一为 LF 后复解析通过） | 由执行轮 PowerShell 现算生成（`generatedAt=2026-12-16T15:52:57+08:00`），禁手工填值 |
| 每件六轴 | 件名／bytes／lines／CR／BOM／sha256 全在册 | 15 件均 `cr=0`、`bom=false`（LF＋UTF-8 无 BOM） |
| 人读孪生件 | `freeze/freeze-manifest.md` | 本代新增，逐件表格＋守卫臂映射，供交接阅读 |

清单内本轮被改动的 4 件（改动后指纹已重算，旧 D62 值全部作废）：

| 件 | bytes | lines | sha256（前 16） | 本轮改动 |
| --- | --- | --- | --- | --- |
| `McpErrorBodySanitizingServlet.java` | 27824 | 666 | `9c47b0cf99192b2d` | DEC-07 甲：未声明能力面截击（第二职责） |
| `McpServerTransportConfiguration.java` | 8752 | 139 | `d445a2d2206251c5` | 三能力键注入＋注册自证日志＋javadoc 重写 |
| `EquipmentStatusMcpTool.java` | 8858 | 162 | `c704d36fc4341263` | DEC-13 乙：title 两处统一取契约值 |
| `DeepSeekAiChatService.java`（service 包，不在 MCP 清单内） | 25302 | 534 | — | DEC-10 乙：`dedupeByName` 同名去重 |

## 2. 冻结守卫臂（`McpV5FreezeGuardTest`）

| 臂 | 判据 | 实测 |
| --- | --- | --- |
| V5-G1 | 冻结清单逐件复算：件名集合、sha256、bytes、行数、CR、BOM **六轴全等** | PASS（复算值与清单全等，非"清单存在即通过"） |
| V5-G2 | 暴露集三源一致：工厂常量＝工厂产出＝目录只读集＝清单声明 | PASS |
| V5-G3 | `supports()` 只放行 R1／R2，其余一律拒（四值穷举，禁第 5 值静默通过） | PASS |
| V5-G4 | `ToolRiskLevel` 恰四值（扩值即破坏冻结，须先改判据） | PASS（现扫 4 枚） |
| V5-G5 | 稳定错误体单点定义；装配处注册唯一；泄漏标记集不为空 | PASS（`STABLE_ERROR_BODY` 一处、`LEAK_MARKERS` 11 项） |
| V5-G6 | Spring AI `ServerProtocol` 闭集＝`{SSE,STREAMABLE,STATELESS}`（无 STDIO） | PASS（javap 实测复证） |
| V5-G7 | `McpToolResultMapper` 零 `structuredContent`／零 `_meta` | PASS（Δ-D62-13 在 D63 仍成立） |
| V5-G8 | 工具面 11 件零数据访问／零业务包 import | PASS |
| V5-G9 | 四个 bean 名逐字在册（`d63McpServletTransport`／`d63McpServletRegistration`／`d63McpSyncClient`／`d63McpToolBundle`） | PASS |
| V5-G10 | 端点常量与身份上下文键各自单源 | PASS |

## 3. 身份表名权威守卫（`McpIdentityTableNameAuthorityTest`，DEC-03 实质读法）

| 臂 | 判据 | 实测 |
| --- | --- | --- |
| H1 | 唯一真实消费点 SQL 字面量必须读 `two_auth_principal`（只认代码，注释不算） | PASS（`access/PrincipalRepository.java:20-22`） |
| H2 | DDL 与消费点列形一致：9 列、PK 为 `token_sha256`、`role` 封闭二值枚举 | PASS（与真库 information_schema 回读一致） |
| H3 | 异名命中面锁死在册件（现扫 2 处／1 件，扩散即红） | PASS（matrix 内 2 处失真已登记，未授权改） |
| H4 | 权威表名每处命中都可定性（注释／SQL／配置／字符串字面／叙述文本） | PASS（本轮 4 处注释已改正为 `two_auth_principal`） |
| H5 | 全树零 64 位十六进制字面量（DEC-03 判据"零凭据明文／零凭据摘要"；完整性哈希豁免） | PASS |
| H6 | e2e profile 引用的 DDL 路径真实存在 | PASS（`application-e2e.yml:4` 已更正为 `src/main/resources/db/schema-two-auth-principal.sql`，单行替换（该件现值 1241B／28 行）） |
| H7 | 身份键名带代次前缀且无前代残留（`d63.auth.context` 单源） | PASS |

## 4. 代次卫生守卫（`McpGenerationHygieneTest`，8 例）

| 臂 | 判据 | 实测 |
| --- | --- | --- |
| G1 | main 树 `D61` 残留逐件落在白名单内（异代扩散即红，命中数现算） | PASS |
| G2 | 测试树零跨代耦合代码位（前代包名／日志键／bean 名） | PASS |
| G3 | 本代新建与改动件一律 LF＋UTF-8 无 BOM | PASS（含两件 boot 类与 `.gitattributes`） |
| G4 | `.gitattributes` 采分类型声明且不写 `* text=auto` | PASS（DEC-12 乙 取舍留痕：避免历史件全量重规范化） |
| G5 | 账本与日志落点已随代次收口 | PASS（tool profile 两键指 D63；logback 指 D63） |
| G6 | 应用名已按 DEC-11 甲改为 `D63_SpringAI` | PASS |
| G7 | 帧留痕目录逐件 LF／无 BOM／**可解析** | PASS（`mvn-21`／`mvn-22` 两轮 FAIL 后修：见 §5） |
| G8 | 前代模块零删除自证（D62 测试树 8 件仍在） | PASS |

## 5. G7 的两轮返工（真实过程，不粉饰）

1. `mvn-21`：`frameArtifactsAreCleanIfPresent` FAIL，列出 **14 件**"非合法 JSON"——
   boot 族把 SSE 头（`id:`／`event:`／`data:`）与纯文本探针（`status=200 body=…`）裸落 `.json`。
   修法是**改生产者**而非放松判据：`record()` 统一走 `asJsonArtifact()`／`wrap()` 包壳
   （JSON 原样规范化；SSE 保 `raw` ＋ 解析末个 `data:` 载荷为 `dataPayload`；纯文本进 `raw`）。
2. `mvn-22`：仍 1 件 FAIL——陈旧文件 `39-endpoint-trailing-slash.json` 是旧命名产物，
   改名后不再被覆盖。处置：**隔离而非删除**，移入
   `docs/temp_docs/D63/frames-superseded/mvn22_39-endpoint-trailing-slash.json`（遵用户"临时件不自动删除"）。
3. `mvn-23`／`mvn-24`：198 例两轮全绿，帧目录 54 件全部可被 JSON 解析器读取。

## 6. "冻结"的可执行含义（进 ADR-D63-01）

冻结不是文档承诺，而是**每次跑批都重算的复算判据**：任何人改 `com.zl.d63.mcp` 下 15 件
（哪怕只加一行注释）都会让 V5-G1 立刻红；想改必须先更新清单并在 ADR 说明理由。
这样"交接后无人知道改动过"的路径被结构性堵住，而不是靠评审记忆。
