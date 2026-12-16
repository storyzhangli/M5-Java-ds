# D63 A4｜执行后补扫与口径对账（2026-12-16）

> 本件补做制定轮在册的未扫项（扫描件 C25 清单），并对执行中新出现的口径差异逐条现算。
> 所有数字均为 2026-12-16 由 PowerShell／javap 现扫所得，统计口径随值标注；不沿用 D62 在册值。

## 1. surefire 跑批模式实扫（未扫项①）

对模块 POM（`D63/D63_MCP_PA/pom.xml`）以 `includes`／`excludes` 两词现扫：**命中 0**。

```powershell
# 现扫命令（PowerShell 7，模块根目录执行）
Select-String -LiteralPath 'pom.xml' -Pattern 'includes','excludes' -SimpleMatch
```

| 项 | 实测 | 结论 |
| --- | --- | --- |
| `<includes>` 元素 | 不存在 | 走 Surefire 默认模式：`**/Test*.java`、`**/*Test.java`、`**/*Tests.java`、`**/*TestCase.java` |
| 测试件命名 | 11 个 `*Test.java` ＋ 1 个支撑类 `McpTestHarness.java` | 支撑类不被默认模式命中，符合"夹具不进跑批"设计；无静默漏测面 |

判定意义：本代测试集规模等于 `src/test/java` 下 `*Test.java` 类集。禁把"某类未出现在跑批日志"
解读为"该测试通过"。

## 2. classpath schema 枚数与 sha256（未扫项②＋计数口径修正）

`src/main/resources/tool-catalog/schema/` 现扫 **7 枚**（口径：目录内 `*.json` 文件数）：

| 文件 | 字节 | sha256 |
| --- | --- | --- |
| `create_ticket_draft.schema.json` | 3211 | `f7e5daf0685a3ba8…` |
| `get_device_status.schema.json` | 1764 | `d3f8a67b28da9c1a…` |
| `get_spare_part_stock.schema.json` | 1426 | `5bf1b8adc789b71c…` |
| `get_ticket_detail.schema.json` | 1767 | `a02f8d8dfee5ef11…` |
| `query_spare_part.schema.json` | 1817 | `81e80c7f1f6208c1…` |
| `query_ticket.schema.json` | 2070 | `15af176f41879df5…` |
| `search_fault_manual.schema.json` | 2418 | `1c5b0e47ad646f5f…` |

完整 64 位摘要见同目录 `schema-sha.txt`（现算落盘，非手工转录）。

**口径修正**：制定轮扫描件记该目录"6 枚"，现扫为 **7 枚**。差异定性＝制定轮只数了只读六枚工具的
schema，漏数写工具 `create_ticket_draft` 一枚。6 枚 MCP 面工具与 7 份 schema 并不矛盾：写工具不在
MCP 面暴露（`CatalogMcpToolSpecFactory.java:67`），但其 schema 必须在册供参数门（G1）使用。
按 §5 纪律不覆写前代扫描件正文，以本件为准。

classpath 原文与真传输对账：`McpTransportCallFlowTest#schemaParityOverRealTransport` 逐枚按
`getResourceAsStream("tool-catalog/schema/<name>.schema.json")` 取原文，与 `tools/list` 的
`inputSchema` 做 type／properties／required 三轴全等比较，留痕 6 件 `43-schema-sha-*.json`。
写工具不在 `tools/list` 内，故其 schema 无跨面对账臂（属设计，非漏测）。

## 3. `.class` 级 javap 实测（未扫项③）

```powershell
# 现扫命令（PowerShell 7；jar 取自本地仓 D:\SoftwareInstall\Apache\repository）
& "$env:JAVA_HOME\bin\javap.exe" -cp "<mcp-core-0.18.3.jar>" -constants io.modelcontextprotocol.spec.McpSchema
& "$env:JAVA_HOME\bin\javap.exe" -cp "<spring-ai-autoconfigure-mcp-server-common-1.1.8.jar>" `
    'org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties$ServerProtocol'
```

| 实测对象 | 结果 | 影响 |
| --- | --- | --- |
| `McpSchema.LATEST_PROTOCOL_VERSION` | **`2025-11-25`**（mcp-core 0.18.3） | SDK client 默认按此值发起握手，服务端回显同值 → 协议版本存在**双真值**（§4） |
| `ServerProtocol` 枚举 | `{SSE, STREAMABLE, STATELESS}` | **无 STDIO 常量**；而 `McpStdioServerMain.java`（3417B／55 行）在册 → STDIO 只能由 SDK 侧独立 main 承载，不经 Spring AI 配置键选择（D62 结论本轮 javap 复证） |

## 4. 协议版本双真值（本轮新增事实，进交付物④使用说明）

| 场景 | 客户端请求版本 | 服务端协商结果 | 证据件 |
| --- | --- | --- | --- |
| 裸帧显式请求 | `2025-06-18` | `2025-06-18` | `demo/frames/36-initialize-parity.json` |
| SDK client 默认 | `2025-11-25`（LATEST） | `2025-11-25` | `demo/frames/44-protocol-negotiated.json` |

结论：**"在册协议版本 2025-06-18"只在客户端显式请求时成立**，它是本代基线取值，不是服务端唯一支持集。
使用说明须写明此点，否则照 Spring AI 2.x 指南配置或直接依赖 SDK 默认值会得出不同观测值。

## 5. 枚举枚数复扫（未扫项④）

修正后的统一口径：**枚举常量声明行现扫，且必须允许末位常量无尾分隔符**
（`^\s+([A-Z][A-Z0-9_]{1,})\s*(\(|,|;|$)`）。

| 枚举 | 枚数 | 常量集 |
| --- | --- | --- |
| `ToolStatus` | **7** | OK／EMPTY／ARGS_INVALID／DENIED／UNSUPPORTED／TIMEOUT／ERROR |
| `ToolReasonCode` | **12** | TOOL_OK／TOOL_EMPTY／TOOL_ARGS_INVALID／TOOL_ARGS_UNKNOWN_FIELD／TOOL_UNKNOWN／TOOL_DENIED_CONTEXT／TOOL_DENIED_SCOPE／TOOL_DENIED_ROLE／TOOL_SIDE_EFFECT_FORBIDDEN／TOOL_DATA_UNAVAILABLE／TOOL_TIMEOUT／TOOL_UPSTREAM_ERROR |
| `ToolRiskLevel` | **4** | R1_READONLY_STATIC／R2_READONLY_SCOPED／R3_WRITE_FORBIDDEN／R4_WRITE_SCOPED |
| `ToolSideEffect` | **4** | NONE／AUDIT_ONLY／REMOTE_READ／DB_WRITE |

三条计数陷阱（均已实测踩到，进实践指南排坑表）：

1. **末位常量无分隔符**：`ToolStatus.ERROR` 与 `ToolRiskLevel.R4_WRITE_SCOPED` 后无逗号，
   若正则只认 `[({,;]` 会漏计（首轮得 6／3，均为假数）。
2. **短名常量**：`OK` 仅两字符，`[A-Z][A-Z0-9_]{2,}` 会漏计它（得 6 而非 7）。
3. **构造器同名**：`ToolReasonCode` 的构造器声明行会被宽松正则误计为常量（得 13 而非 12）。

D62 在册 12／7 与本轮现扫一致；本轮为实测复证，非引用。

## 6. 真库前后对账（未扫项⑤）

| 指标 | 前态（16:02:52） | 后态（16:26:49） | 判定 |
| --- | --- | --- | --- |
| `ai_db` 表数 | 55 | 55 | 零新增表 PASS |
| `two-fixture-` 前缀表 | 0 | 0 | 未以合成前缀建表 PASS |
| `two_auth_principal` 行数 | 0 | 0 | 身份夹具当代清理 PASS |
| `two_ticket_draft` 行数 | 0 | 0 | 写面正向臂落库后归零 PASS |
| `two_spare_part_stock` 行数 | 0 | 0 | 本轮未写 PASS |
| 异代同名表（one／d39／d40／d41／d42／d43／d44） | 8／5／4／4／0／5／5 | 8／5／4／4／0／5／5 | **既有表零改动** PASS |
| `two_auth_principal` 列数 | 9 | 9 | 与 DDL 逐列对齐 PASS |

- 原始输出：`verify/db-probe-before.txt`（795B）、`verify/db-probe-after.txt`。
- 探针件：`docs/temp_docs/D63/db/D63DbProbe.java`（5621B／110 行；只 SELECT／SHOW，零 DDL 零 DML；
  口令仅经 `MYSQL_PASSWORD` 注入，未落任何证据件）。
- MySQL 版本 `9.7.0-commercial`（前态后态同值）。
- "在册"与"可查"分列：身份表既存在（`twoAuthPrincipalExists=true`）又可回读列形（9 列，
  `role` 为 `enum('USER','ADMIN')`）。

## 7. 改后 D61 代次残留复扫（授权范围外，只登记不整改）

复扫命令口径：`Select-String -Path src/main -Pattern 'D61|d61' -Recurse`，排除 `target/`。

| 位置 | 残留内容 | 本轮授权 |
| --- | --- | --- |
| `application.yml` L227 | 环境变量名 `D61_SYNC_RETRY_ENABLED` | 否（仅登记） |
| `application.yml` L232-234 | `D61_FAULT_INJECTION_*` 三键 | 否 |
| `application.yml` L439 | `rerank.ledger-path: docs/temp_docs/D61/rerank-ledger.jsonl` | 否 |
| 主 yml L505 | `exec-record-path` 同型 D61 落点 | 否 |
| `tool-catalog.json` | `"module":"D61/D61_MCP_RPTB"`、`"ledgerFile":"docs/temp_docs/D61/tool-ledger.jsonl"` | 否 |
| `permission-side-effect-matrix.json` | 6 处 D61 字样（含 2 处表名失真） | 否 |
| `pom.xml` | surefire `pdfbox.fontcache` 指向 `docs/temp_docs/D61/pdfbox-cache` | 否（改 POM 需逐项授权） |
| surefire 系统属性键名 | `D61_E2E_RUN`／`D61_E2E_DRILL`（命令行 `-Dd63.*` 不进 fork JVM） | 否 |
| `static/` 4 个 html | D61 文案 | 否 |

已消除（本轮授权内，逐处回读）：logback 访问日志路径 4 处、主 yml L10 与 L415、
tool profile 两枚账本键、e2e profile 注释表名与 DDL 路径、
`AuthPrincipal.java:7`／`AuthTokenHasher.java:9` 注释表名。

`d62` 字样在 main 全树 **0 处**（现扫）；`d63` 字样 1972 处／459 件（骨架继承量级，未随本轮改动变化）。
磁盘遗留 3 件前代 jsonl（未跟踪、`.gitignore` L82 排除、**按用户指令未删除**）：
`D63/D63_MCP_PA/docs/temp_docs/D61/tool-exec-record.jsonl` 39802B、
`D62/tool-exec-record.jsonl` 17630B、`D62/tool-ledger.jsonl` 25599B，合计 83031B。

## 8. 测试规模现算（口径分列）

| 口径 | 数值 | 说明 |
| --- | --- | --- |
| 测试类数 | 11 个 `*Test.java` | `Get-ChildItem src/test/java -Recurse -Filter *Test.java` |
| 支撑类数 | 1 个（`McpTestHarness.java`） | 非 `*Test` 命名，不进跑批 |
| 测试注解数 | **146**（`@Test` 137 ＋ `@ParameterizedTest` 9） | 声明行现扫，不含参数展开 |
| boot 轮执行数 | **198**（0 失败／0 错误／0 skip） | `logs/D63/mvn-23-final-boot.txt` |
| 默认轮执行数 | **198**（0 失败／0 错误／**31 skip**） | `logs/D63/mvn-24-final-default.txt` |
| skip 构成 | 24（B／D 真容器类）＋ 7（C 写面类）＝ **31，恰等** | 全部来自 `@EnabledIfEnvironmentVariable(named="D63_BOOT_RUN")` |
| 留痕帧件数 | 54 件 `*.json` ＋ `_index.txt` | `docs/evidence/D63/demo/frames/` |

- 198 执行数 vs 146 注解数的差额 52 来自 9 枚 `@ParameterizedTest` 的参数展开（口径：执行计数＝ invocation 数）。
- 默认轮 skip 恰等于两枚 boot 类的方法数之和，说明非 boot 族内**无残留 assumption skip**
  （制定轮曾出现 11 skip，本轮框架臂收口后归零）。
- DEC-14 甲门槛（≥61 臂／≥110 例）：实测 198 例／146 注解臂，超额达标。
