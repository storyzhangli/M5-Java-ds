# 缺陷与偏差台账（DEF／Δ-D63）

- 登记日期：2026-12-16｜纪律：本轮**不擅改**任何未授权对象；授权外问题只登记不定罪为已修。
- 分档：A＝阻断（不得进里程碑）｜B＝在册缺陷（里程碑须列"未闭合"）｜C＝口径偏差（文档对账项）｜D＝挂账待授权

## A 档（阻断）

**零项。** `mvn-23` 全量 198／0F／0E／0skip，`mvn-24` 默认轮 198／0F／31skip，两轮 BUILD SUCCESS。

## B 档｜在册缺陷

| 编号 | 现象 | 根因（实测） | 影响 | v5 是否阻塞 | 处置 |
| --- | --- | --- | --- | --- | --- |
| **DEF-D63-01** | `McpClientHealthProbe.State` 实际四枚为 `NEVER_CONNECTED`／`HANDED_BUT_DEAD`／`ALIVE`／`ABSENT`，任务书 F14 写作"NOT_HANDSHAKED／HANDSHAKED" | 制定轮按 javadoc 语义转述，未逐字读枚举体（`McpClientHealthProbe.java:41-50`） | 文档误差，不影响行为 | 否 | 已按实码钉判据（D 族 S47）；文档统一用实值 |
| **DEF-D63-03** | 未映射路径（含 `/api/v1/mcp/` 尾斜杠、`/api/v1/mcp2`）返回 **HTTP 200**＋Result 信封，掩盖 404 | `GlobalExceptionHandler.java:185-186` 以 `@ExceptionHandler(Exception.class)` 兜底，日志锚 `NoResourceFoundException: No static resource api/v1/mcp.`（`mvn-18-boot2.txt` L195-196，traceId `0372e6654fd6488e9b4ff7f642a8d806`） | 运维不能用状态码判路由是否命中；外部探活脚本易误判"端点存在" | 否（有替代判据） | 判据改为"应答是否 JSON-RPC 帧"；整改需改全局异常语义→**待授权**（v6 P1） |
| **DEF-D63-04** | `permission-side-effect-matrix.json:234/:239` 两处仍写异代表名 `d63_auth_principal` | 制定轮 F18 记 6 处／5 件；DEC-03 甲 授权面为"4 处改、matrix 2 处仅登记" | 照 matrix 建表得零消费空表（与 Q02 同源风险） | 否（守卫已锁真实消费点） | 已登记并由 `McpIdentityTableNameAuthorityTest` H3 臂锁死命中面（扩散即红） |
| **DEF-D63-05** | 代次残留 16 处／5 类：主 yml 5 键（`D61_SYNC_RETRY_ENABLED` L227、`D61_FAULT_INJECTION_*` L232-234、`rerank.ledger-path` L439、`exec-record-path` L505）、`tool-catalog.json:4/16`、pom L258/259/267、surefire 键名、`static\*.html` 4 件 | DEC-05 乙 授权面只覆盖 tool profile 两枚账本键；其余属 L1 未授权 | 跨代追溯时易把 D61 落点当 D63；无功能影响（对应面本轮未开） | 否 | 打包为一条待授权项交 v6；G1 臂锁死"命中面不扩散" |

## C 档｜口径偏差（已回填，不改前代正文）

| 编号 | 前代／任务书口径 | 本轮实测 | 处置 |
| --- | --- | --- | --- |
| **Δ-D63-02** | 说明件称 server `instructions` 会外显 | `frames/01-initialize.json`（198B）结果无 `instructions` 键；D62 `demo/frames/01-initialize.json` 同形（对照锚） | 按 P2 纪律改判据为"钉缺席"；S44/S33 相应臂同步 |
| **Δ-D63-03** | 协议版本"仅 2025-06-18 单值" | SDK 默认协商得 **2025-11-25**（`McpSchema.LATEST_PROTOCOL_VERSION`，javap mcp-core-0.18.3）；裸帧请求 2025-06-18 则回显 2025-06-18 | 判据改为"协商值＝本次默认请求值 ∧ 落在册版本集"，避免 SDK 升级假红 |
| **Δ-D63-04** | 任务书 F04 记 `tool-catalog/schema/` 为 6 枚 | 现扫 **7 枚**（漏计 `create_ticket_draft.schema.json`） | `scan/a4` §2 修正并列 7 枚 sha；不改 F 表原文 |
| **Δ-D63-05** | F04 记 main resources 31 件内含"`tool-catalog\` 3 枚＋`schema\` 6 枚" | 实为 `tool-catalog\` 根 2 枚（catalog＋matrix）＋ `schema\` 7 枚 | 同上，以 a4 为准 |
| **Δ-D63-06** | 原生面 `inputSchema` 与 MCP 面同为对象 | 原生面是 **String 原文**（`DefaultToolDefinition(name,description,schema)` 三参数），MCP 面是解析后的 JsonSchema | 记入架构对比表"形制差"行，非缺陷 |

## D 档｜挂账待授权

| 编号 | 事项 | 需授权内容 |
| --- | --- | --- |
| **N-D63-01** | 资源／prompt 面开态端到端 | 改主 yml `capabilities.{resource,prompt,completion}` 与 `app.mcp.exposure.{resources,prompts}` 为 true 并跑真帧 |
| **N-D63-02** | 未映射路径 404 语义整改 | 改 `GlobalExceptionHandler`（影响全局异常语义与前端契约） |
| **N-D63-03** | `get_ticket_detail` 真数据正向臂 | 向会话历史面写合成行（DEC-02 跨代边界仅一张表） |
| **N-D63-04** | 代次残留 16 处 | catalog／matrix／pom／主 yml／static 的逐项替换清单 |
| **N-D63-05** | `.gitattributes` 生效后的行尾归一 | 首次 checkout 前确认是否接受历史件行尾被规范化（当前 porcelain 15 行未含 mass modified） |
| **N-D63-06** | 代码入库 | 本轮**零 commit／零 push**（AGENTS §2 默认禁止），需用户明确授权 |

## 已闭合的前代缺陷（本轮销账）

| 编号 | 前代状态 | 本轮结果 |
| --- | --- | --- |
| DEF-D62-07 | `prompts/list` 等未声明面 10s 静默挂起 | 已闭合：5／7／5ms 确定性 `-32601`（DEC-07 甲） |
| DEF-D62-06 | 同名双投无去重 | 已闭合：合并后 7 枚零重名（DEC-10 乙） |
| DEF-D62-02 | profile 标量 exclude 整体替换主 yml 列表 | 已闭合：列表化并同列两枚（DEC-02 甲） |
| Δ-D62-A | MCP `annotations.title` 与契约值不一致 | 已闭合：两处取契约值（DEC-13 乙） |
| DEF-D62-01 | 非法帧整棵 Throwable 泄漏 | 保持收敛：批量帧 `400/-32600`、非法 id 帧 `10-illegal-frame.json`，全仓 57 份应答零堆栈 |
| Δ-D62-13 | 映射器无 `structuredContent`／`_meta` | 仍成立（**冻结面**，非缺陷；V5-G7 锁死） |

## 过程性质量事件（本轮自造，已闭合）

| 编号 | 事件 | 根因（可复现写法） | 影响面 | 处置与验证 |
| --- | --- | --- | --- | --- |
| **PE-D63-01** | 批量替换脚本把 4 件证据件的半角逗号替成 `@`，修复脚本又触发全局单字符替换（`` ` ``→`v`／`f`→`o`／`S`→`C`／`O`→`U`／`G`→`[`／`(`→`[`／`p`→`r`／竖线→空格），表格与代码引用大面积损毁 | ① `@(',@("a","b")')` 使 `$q[0]/$q[1]` 退化为字符；② `@( @('a','b') @('c','d') )` 内层数组间漏逗号被**扁平化**，`$p[0]/$p[1]` 又退化为单字符；③ `$t.Contains($q[0])` 在 `$q` 为字符串时按**字符**匹配，静默"命中"后做错替换 | `architecture/mcp-v5-architecture.md`／`milestone/mcp-v5-milestone.md`／
`verify/not-run.md`／`verify/adjudication.md` 四件；未触及源码、测试与真帧证据 | 判定不可靠逆 → **整件重写**
（architecture 9469B／milestone 6165B／not-run 5832B／adjudication 7085B，本窗口末次回填后现值）；
全仓受损指纹复扫＝**零残留**；四件 CR=0／BOM=0／表格竖线与 mermaid（无 HTML 标签）复原；
脚本 `at-scan.ps1`／`at-repair.ps1` 按用户指令**保留作反例** |
| **PE-D63-02** | "四处偏差回填"中三处判定本身判错（称 yml 无 `capabilities.*` 键、`write-allowed-tools` 是假键、未声明面 3／1／1 枚） | 按**点号全名**字面搜 YAML，而 yml 是嵌套缩进树 → **假阴性**；枚数结论取自记忆未按 `:98-105` 现读 | 仅文档表述层（同 4 件＋hygiene／status／D63-01／D63-02／B 件） | 已按实盘逐件回正，并在 `verify/hygiene.md` §六
第 1-3 条留**二次更正**痕迹（不删错误原文叙述，避免掩盖冲突）；测试判据未受影响，故全量结论不变 |

**纪律回写**：批量文本替换必须（1）用 `foreach` 显式两元素数组并在替换前**打印命中次数**；
（2）`$old`／`$new` 一律 `[string]` 强转后再 `.Contains`／`.Replace`；（3）行号与枚数只允许现读，
不进跨窗口记忆。