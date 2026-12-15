# 交付物① MCP 工具面与原生工具面架构对比表

主题：**MCP 工具与原生工具对照**｜模块：`D62/D62_MCP_NATIVE`（包根 `com.zl.d62`）｜日期：2026-12-15

口径声明：本表**每一格**指回扫描件锚点（`C##↔F##`，见 `docs/temp_docs/D62/D62-taskbook-scan-facts.md`）或本代测试类方法（`类#方法`，见 `docs/temp_docs/D62/case-index.txt`）。实测值为真链路输出，不取 javadoc 自述（P2 口径）。

## 0. 一句话结论

**声明、判定、身份三条权威在原生面，MCP 面只是同一权威的第二种"传输外形"**：本代把 MCP 暴露面由 1 枚硬编码改为 6 枚契约驱动（`count=6 writeToolExposed=false`，`logs/D62/mvn-32-test-boot-s35.txt`），并证明同一请求在两面得到**同一治理值**（`S09-a/b/c`、`S16`、`S17-b/c`、`S28`）；差异全部落在**键集与文案轴**，非判定轴（`ADR-D62-02`）。

## 1. 表 A：维度对照（13 维）

| # | 维度 | 原生 Tool Calling 面 | MCP 工具面 | 锚点 |
| --- | --- | --- | --- | --- |
| 1 | 声明产地 | `tool-catalog.json`（19967 B，`catalogVersion=v7`，7 枚）＋逐枚 `schema/*.json` 原文字节 | **同一 catalog**：工厂逐字段取 `ToolDefinitionSpec` ＋ schema 原文 sha256 对账，零自造 | `C04↔F04`；`CatalogMcpToolSpecFactory`；`S22`（域耦合封闭集）、schema 三值同摘要 |
| 2 | 注册入口 | `ToolRegistrationGuard` 收集 callback bean → `DeepSeekAiChatService#buildModelOptions(String)` 合并投模型 | `McpServerTransportConfiguration#d62EquipmentToolSpecs` 返回 `List<SyncToolSpecification>`（Spring AI 1.1.8 自动配置收集口） | `C13↔F08`；`S34`（反射真实装配点）；日志 `tool_model_facing_mount` |
| 3 | 装配闸 | `app.tool.enabled`／`app.tool.model-facing`（默认 false，L520）／`allow-write`（L467）／`writeAllowedTools` | `spring.ai.mcp.server.enabled`＋`protocol: STREAMABLE`（L47）＋`endpoint=/api/v1/mcp`＋工厂 `supports(R1/R2)` | `C05↔F15`；`S04-c`；`S01-a` |
| 4 | 身份来源 | HTTP `Authorization` → `two_auth_principal.token_sha256` → `AuthContextHolder` ThreadLocal | 同一表同一校验，经 `McpAuthContextBridge`（`CTX_KEY="d62.mcp.auth.context"`）在 handler 内 `restoreFrom` | boot 臂 `insertFixtures()`（8 列 INSERT）；`Δ-D62-7`；`S15`（两面身份不同轴） |
| 5 | 判定路径 | `ToolInvokeService` G1–G4 单点 | **同一条链**，无第二判定 | `C18↔F09`；`S24`（handler 零判定字面量）；`S21/S21-b`（工具面零业务 import） |
| 6 | 结果键集 | 回调即拒 7 键（＋`attemptCount`）／放行 10–12 键；HTTP `data` 恒 **11 键且无 `message`** | 恒 **6 键**：`toolName,status,reasonCode,message,items,totalCount` | `C12↔F24`；`S08-a/b/c`、`S12`；帧 `06`、`05` |
| 7 | 错误位 | 拒绝态 `data=null`＋`code=4001`＋`msg` | 错误仍在 `result.content[0].text` 的 6 键内＋帧级 `isError=true`；协议层另用 `-32602/-32601/-32600/-32001` | `ToolInvokeController.java:37-68`；帧 `05`、`09`、`10`、`11`、`04` |
| 8 | `message` 文案源 | 枚举中文描述（`"机器码: 描述"`） | `McpToolResultMapper.stableMessage` 按 **status 单轴**取固定 **7 词**（`ToolExecutionResult` 9 组件无 `message`） | `S11`（不等值，设计如此）、`S10`（三枚 DENIED 合流） |
| 9 | 可观测键 | `elapsedMillis/timeoutMillis/traceId/budgetUsed/budgetLimit/perTurn`（HTTP 独有）；`attemptCount`（回调独有） | 全无；跨面关联只能靠 `traceId` 日志轴与台账 | `C12↔F24`；`S08-b`；ACCESS_LOG 帧 |
| 10 | 重试口径 | `policy.retryPolicy=NONE`，且 notes 原文注"声明未接线（F15/N3，禁当已实现）" | 同值同结论（同一 catalog） | `C04↔F04`；`S14`（预算拒绝不被吞码） |
| 11 | 模型可见性 | 默认不可见（`model-facing:false` → `providerCount=0` 实测）；同名双投**装配层不去重** | 模型不直读 MCP；client 白名单 **1 枚** → "server 可见 6 ＞ client 可挂 1" | 日志 `modelFacing=false providerCount=0`；`S34`（合并 8／唯一 7／2 体）；`C11↔F07/F12` |
| 12 | 资源／prompt 面 | knowledge 文档面走既有 HTTP 端点与权限判定 | **本 profile 未开** `app.mcp.exposure.enabled`＋`.resources/.prompts` → `capabilities` 仅 `logging`＋`tools`；`resources/list` 得 `-32601`，`prompts/list` **无响应**（客户端超时兜底） | `C14↔F11`；`McpResourceRegistrationConfiguration.java:47-51`；`S35`、帧 `11`；`N-D62-04` |
| 13 | 越界样本 | 未注册名 → `DENIED/TOOL_UNKNOWN`；写语义名（三闸关）→ `TOOL_SIDE_EFFECT_FORBIDDEN` | 写名硬调 → 协议层 `-32602 Unknown tool: invalid_tool_name`／`Tool not found: create_ticket_draft` | `S01-m/n`；帧 `09`；`S25-c`（写名不散落） |

## 2. 表 B：逐枚工具对照（catalog 7 枚全量）

| 工具 | 风险档／sideEffect | 原生挂载 | MCP 暴露 | client 白名单 | 两面实测 status／reasonCode | 键集差 | 差异定性 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `get_device_status` | R2_READONLY_SCOPED／NONE | 是 | **是** | **是（唯一 1 枚）** | 正向 OK／越权 `TOOL_DENIED_SCOPE` 两面同码 | MCP 6 vs HTTP 11 | 形制差（在册，非缺陷） |
| `query_ticket` | R2_READONLY_SCOPED／NONE | 是 | 是 | 否 | `USER` 身份两面同落 `TOOL_DENIED_ROLE`（`S17-b`、`S28`、帧 `05`） | 同上 | 形制差 |
| `get_ticket_detail` | R2_READONLY_SCOPED／NONE | 是 | 是 | 否 | 正向 OK 两面逐轴等值（`S16`） | 同上 | 形制差 |
| `query_spare_part` | R1_READONLY_STATIC／NONE | 是 | 是 | 否 | 正向 OK 等值（`S16`）；空 args → `TOOL_ARGS_UNKNOWN_FIELD`（必填优先于白名单外字段，实测） | 同上 | 形制差 |
| `get_spare_part_stock` | R2_READONLY_SCOPED／NONE | 是 | 是 | 否 | 正向 OK 等值（`S07-b` 每枚正向臂可达＋`S16`） | 同上 | 形制差 |
| `search_fault_manual` | R1_READONLY_STATIC／NONE | 是 | 是 | 否 | 正向 OK 等值（`S16`） | 同上 | 形制差 |
| `create_ticket_draft` | **R4_WRITE_SCOPED／DB_WRITE** | 是（计入 7 枚在册） | **否**（装配期结构不可达） | 否 | 原生：三闸关 → `TOOL_SIDE_EFFECT_FORBIDDEN`；MCP：`-32602 Tool not found`（帧 `09`） | 不适用 | **有意的暴露面不对称**，由 `supports()` 只放行 R1/R2 保证（`S04-c`、`S25-c`） |

## 3. 三面拓扑（本代实测）

```
              ┌──────────── tool-catalog.json (v7, 7 枚) + schema/*.json ────────────┐
              │                      唯一声明产地（C04↔F04）                          │
              └───────────────┬───────────────────────────────┬──────────────────────┘
                              │                               │ 逐字段取＋sha256 对账
                     ToolRegistrationGuard          CatalogMcpToolSpecFactory（新增）
                              │                               │ supports(R1/R2) → 6 枚
        DeepSeekAiChatService#buildModelOptions      List<SyncToolSpecification>
                              │                               │
                   模型可见（默认 false）                HttpServletStreamableServerTransportProvider
                                                          （自注册 servlet，无 webmvc starter）
                              │                               │
   /api/v1/tools/invoke（ToolInvokeController）        /api/v1/mcp（STREAMABLE＋SSE）
                              └───────────┬───────────────────┘
                                    ToolInvokeService G1–G4（唯一判定权威，C18↔F09）
                                          │
                       AuthContextHolder / McpAuthContextBridge ← two_auth_principal
```

## 4. 本表暴露的在册差异与缺陷索引

| 编号 | 内容 | 状态 |
| --- | --- | --- |
| Δ-D62-A | MCP `title` 由母版"设备状态查询"变契约值"设备状态检索" | 已用 `assertNotEquals` 锁死；是否反向改契约**待用户裁决** |
| Δ-D62-13 | MCP 面无 `structuredContent`／`_meta`（SDK 0.18.3 ＋ 映射器实现） | 在册差异；**禁止**照抄 Spring AI 2.x 指南 |
| DEF-D62-01 | 400 错误体泄漏整棵 Throwable（11480 字符） | **已整改**，`mvn-32` 复证 79 字符 |
| DEF-D62-02 | `application-mcpclient.yml:8` 单值 `exclude` 覆盖主 yml 列表 | 在册；本轮测试侧绕过，**整改待授权** |
| DEF-D62-06 | 同名双投装配层无去重（8 枚／唯一 7） | 在册；上游报错面 `NOT RUN`（`N-D62-01`） |
| DEF-D62-07 | `prompts/list` 无响应（`resources/list` 有 `-32601`） | 在册"条件面未开"＋SDK 路由不对称 |
| 代次残留 | `module=D61/D61_MCP_RPTB`、`ledgerFile=.../D61/tool-ledger.jsonl`、catalog 两处 D61 字样、yml L227/L232 `${D61_*}` | 实测仍在（`C04↔F04`、`C05↔F15`、`C08/C09↔F17/F19`）；本代只改写测试侧 `app.tool.ledger-path` |
