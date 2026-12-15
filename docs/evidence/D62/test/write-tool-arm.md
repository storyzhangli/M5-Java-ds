# 写面臂（create_ticket_draft）—— MCP 不暴露 × 原生三闸拒 × 零库写

日期：2026-12-15｜关联：`ADR-D62-01`（`supports()` 结构不变量）、`verify/architecture-comparison.md` 表 B 末行

## 1. 在册声明（现扫，非记忆）

| 对象 | 实测值 | 位置 |
| --- | --- | --- |
| catalog 条目 | `create_ticket_draft`｜`riskLevel=R4_WRITE_SCOPED`｜`sideEffect=DB_WRITE`｜`timeoutMillis=3000` | `tool-catalog.json`（`C04↔F04` 全档解析） |
| policy | `writeToolsRegistered=1`（计数）、`writeAllowedTools=[create_ticket_draft]`、`ticketDraftWindowMillis=3600000` | 同上 |
| 原生挂载 | **在册 7 枚之一**（`S01-a mountsAllSeven`：`catalog.names()` 全集含写面） | `NativeToolCallingRegressionTest` |
| 写语义风险档口径 | "不注册、不装配、无端点；请求即 `TOOL_SIDE_EFFECT_FORBIDDEN`" | `ToolRiskLevel.java:25`（注释原文） |

## 2. 放行条件的真实形制（写面不是单点授权）

```java
// ToolProperties.java:46 / :54 —— 两个默认值本身就是 fail-closed
private boolean allowWrite = false;
private List<String> writeAllowedTools = List.of();

// ToolInvokeService.java:232 注释原文（判定口径）
//   allowWrite（配置） ∧ Java 权威白名单命中（catalog 单点） ∧ 风险级为 R4 ∧ 非 prod。
// ToolCatalog.java:123 / :153-158 —— 白名单越权名单即使闸关着也先无条件拒
// ToolProperties.java:150-155 —— allow-write=true 但名单为空 → TOOL_CONFIG_INVALID
```

三闸缺一即 `TOOL_SIDE_EFFECT_FORBIDDEN`（`ToolInvokeService.java:202/234/239`），且该码映射为 `status=DENIED`（`ToolInvokeService.java:659`）。本轮 boot profile **未开** `app.tool.allow-write`（默认 false）→ 写面在原生面亦不可放行。

## 3. 两面实测行为

| 面 | 请求 | 实测响应 | 证据 |
| --- | --- | --- | --- |
| MCP | `tools/call create_ticket_draft`（ADMIN＋合法会话＋在册 args） | HTTP 200 但协议层错：`{"jsonrpc":"2.0","id":"15","error":{"code":-32602,"message":"Unknown tool: invalid_tool_name","data":"Tool not found: create_ticket_draft"}}`——**根本不进 handler** | `demo/frames/09-write-tool-attempt.json`（208 B，S32） |
| MCP（发现面） | `tools/list` | 6 枚只读，写名不在册（`count=6 writeToolExposed=false`） | `03-tools-list.json`；`S26`、`S04-c` |
| 原生 HTTP／回调 | 写语义名（未注册态） | `status=DENIED`＋`reasonCode=TOOL_SIDE_EFFECT_FORBIDDEN` | `S01-m`／`S01-n`（N 族） |
| 原生装配期 | 若把 R3/R4 写入 `EXPOSED_TOOLS` | 装配期抛异常（`supports(ToolRiskLevel)` 只放行 R1/R2），非运行期拦截 | `CatalogMcpToolSpecFactory` Javadoc ③ ＋ `S04-c` |
| 静态面 | 写名在 MCP 工具面的出现位置 | 只在工厂封闭集与注释中，禁散落硬编码 | `S25-c`（Z 族） |

## 4. 零库写对账（执行前后实测，非推断）

| 项 | 值 | 来源 |
| --- | --- | --- |
| `ai_db` 表总数 | **55** | `verify/db-probe-raw.txt`（A12 真库探针，只 SELECT） |
| `two-fixture-` 前缀表 | **0**（建表未发生） | 同上 |
| `two_auth_principal` 行数 | **0**（boot 夹具建／清后终态） | 同上；`McpTransportCallFlowTest#purge` |
| 工单族表（`two_ticket`／`two_ticket_draft`／`two_ticket_approval`／`two_equipment`／`two_spare_part`／`two_maintenance_record`／`two_fault_code`）存在性 | **计数 0**（库内本就无这些表）→ 写面若被放行也无处可写，但本轮结论不依赖该事实 | 同上 |
| 台账写条目 | boot 臂每调用一条 `target/d62-boot-ledger.jsonl`，其中写面 **0 条** | `startup/boot.md` §5 |

## 5. 口径与边界

- **本轮不做写面正向落库臂**（D-07 甲／`N-D62-05`）：需建业务表＋授权 DDL，超出 DEC-02 锁定范围，登记为 `NOT RUN` 而非"已验证安全"。
- 结论只到"写面在 MCP 结构不可达、在原生面被三闸拒、且本代执行过程零库写"，**不等于**"写面已实现正确行为"（写面正向逻辑属 D63 之后的范围）。
- 探针重跑前提：`MYSQL_PASSWORD` 环境变量注入；本轮执行环境未注入 → 未新造数字，沿用 `mvn` 执行期间同库实测在册值。
