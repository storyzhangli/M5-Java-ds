# MCP v5 架构图（交付物③）

> 四张图只用 `graph TD`，节点文本为英文半角双引号，无 HTML 标签、无换行标签。
> 全部锚点为 2026-12-16 现读实码行号；真帧佐证见 `demo/frames/`（54 件）。

## 图 1｜一次 MCP 工具调用的完整链路（v5 冻结形态）

```mermaid
graph TD
  C0["MCP Client d63McpSyncClient 测试侧真双开"] --> C1["Servlet 挂载 d63McpServletRegistration urlPattern 单源"]
  C1 --> C2["截击层 McpErrorBodySanitizingServlet 稳定错误体 与 未声明面拦截"]
  C2 --> C3["SDK 传输层 HttpServletStreamableServerTransportProvider 非 Boot MVC 路由"]
  C3 --> C4["McpSyncServer serverInfo d63-equipment-status-server 1.0.0"]
  C4 --> C5["桥接件 EquipmentStatusMcpTool handler 四步"]
  C5 --> C6["身份闸 d63.auth.context 由服务端 AuthContextFilter 写入"]
  C6 --> SVC["ToolInvokeService.invoke 三闸 未知字段 必填 上下文"]
  SVC --> CAT["ToolCatalog WRITE_ALLOWED_TOOLS 仅 create_ticket_draft"]
  CAT --> PB["ToolPortBeanConfig 路由表 7 枚名到端口"]
  PB --> P1["EquipmentStatusPort 只读"]
  PB --> P2["TicketDraftPort 写面"]
  P2 --> E1["ToolReasonCode 封闭枚举 未授权即 UNSUPPORTED"]
  P1 --> MP["McpToolResultMapper isError 与 content text"]
  E1 --> MP
  MP --> C0
```

要点：

1. **★ 截击层新增第二职责**：未声明能力面不再进 SDK，直接 `-32601 "method not found: capability not declared"`
   （实测 resources 7ms／prompts 5ms／completion 5ms，v4 为静默挂起到客户端 10s 超时）。
2. 业务语义判定的唯一落点是 `ToolInvokeService` 三道闸（L230-231 注释、L287 `TOOL_DENIED_SCOPE`、
   L657 状态映射、L905 reason 映射）；桥接件内 `ToolStatus`／`ToolReasonCode` 字面 **0 命中**
   → "避免在 MCP Server 中再写一套工单/知识逻辑"由结构性守卫保证（V5-G8 ＋ Z 族 18 例，12 臂）。
3. 身份只信服务端：`AuthContextFilter.java:143` 的 `equals ‖ startsWith` 两分支覆盖端点及别名
   （端点常量 L41 `/api/v1/mcp`）；client 自报 `userId`／`role` 被 schema 白名单拒
   （`frames/08-self-declared-identity.json`）。
4. 错误体在容器出口统一收口：`McpErrorBodySanitizingServlet.java:77` 的 `STABLE_ERROR_BODY`
   恰一处定义、`:212/:224` 出口与 `:358` 未声明写回共用，实测全仓 57 份应答零堆栈／零 SQL／零凭据。
5. 映射器零 `structuredContent`、零 `_meta`（`McpToolResultMapper.java:63-64` 构造仅
   `CallToolResult(List,Boolean)`）——属冻结面，不随版本推进。

## 图 2｜三面同源与同名去重（v5 新增结构）

```mermaid
graph TD
  J["tool-catalog.json 7 枚"] --> TC["ToolCatalog 不可变"]
  MX["permission-side-effect-matrix.json sideEffect 与 forbiddenFields"] --> TC
  SC["schema 目录 7 枚 *.schema.json"] --> TC
  TC --> F["CatalogMcpToolSpecFactory 风险档闸 L113"]
  TC --> N["CatalogBackedToolCallback 原生 ToolCallback"]
  F --> CS["6 枚 spec 写面装配期拒装 L105-106"]
  CS --> CRV["MCP server 面 tools/list 恒 6 枚"]
  N --> PROV["ToolCallbackProvider 原生 7 枚"]
  PROV --> DED["DeepSeekAiChatService dedupeByName L180 merged"]
  BUND["d63McpToolBundle 白名单 1 枚 L32"] --> DED
  DED --> MODEL["模型出向工具集 7 枚零重名"]
  TC --> CRV
  TC --> N
```

要点：

1. 工具集与 schema **只有一个权威源**：MCP 面（6）与原生面（7）同源派生，枚数差完全由风险档闸解释
   （`CatalogMcpToolSpecFactory.java:105-106` R3 拒装／`:111-115` R4↔DB_WRITE 成对／`:117-120` 写工具须命中白名单）。
2. **★** `dedupeByName` 仅在 provider 与 bundle 同时非空时生效；单源路径逐字原样
   （S34-a 双投→7 枚零重名；S34-a2 保序首次胜出；S34-b 零注入逐字等价；S34-c/d 单源态）。
3. **★** title 收口（DEC-13 乙）：MCP 面两处（`EquipmentStatusMcpTool.java:100-102` 的 spec.title 与
   `:111` 的 annotations.title）一律回落契约值，权威源为 `tool-catalog.json` 七处 title；
   实测帧 `03-tools-list.json` 六枚 title 与契约逐字全等
   （设备状态检索／备件库存详情／工单候选详情／备件查询／工单查询／故障手册检索）。
   原生面本身无 title 分量——`CatalogBackedToolCallback.java:117` 以
   `new DefaultToolDefinition(name, description, schema)` 三参数构造，故两面差异属**载体形制**
   而非值漂移，前代硬编码"设备状态查询"已从 MCP 面移除。
4. 三面形制差异（同一契约的不同载体）：

| 轴 | MCP 面 | 原生面 | HTTP 面 |
| --- | --- | --- | --- |
| 工具集 | 6 枚 | 7 枚 | 7 枚（调用面） |
| 入参 schema 载体 | JsonSchema 对象（SDK builder） | String 原文（`ToolDefinition.inputSchema()`） | JSON body |
| 出参形制 | `CallToolResult{content[].text, isError}` | 业务视图对象 | `Result{code,msg,data,traceId}` |
| 错误码位置 | 文本内 `code=TOOL_*` ＋ `isError` | 视图对象 `status`＋`reasonCode` | `msg="TOOL_*"`（恒 `code=4001`） |
| 鉴权入口 | Bearer→身份上下文 | 无 HTTP 层，上下文由调用方注入 | Bearer→同服务端 |
| 写面 | 装配期拒装 | 挂载可见、调用必拒 | `allow-write=false`→`UNSUPPORTED` |
| 权威锚点 | `McpToolResultMapper.java:60-62` | `ToolInvokeController.java:38-49` | `ToolInvokeController.java:62-67` |

## 图 3｜鉴权与信任边界（v5 冻结）

```mermaid
graph TD
  subgraph TRUSTED["服务端受信区"]
    ACF["AuthContextFilter order 2"] --> AR["AuthContextHolder 线程上下文 d63.auth.context"]
    AR --> SVCX["ToolInvokeService 判定 DENIED 三枚"]
    DB[("two_auth_principal DDL 权威 与 真库实测 0 行基线")] --> PR["PrincipalRepository JdbcTemplate 参数绑定"]
    PR --> ACF
    ACF --> DENY["未知身份 401 AUTH_REQUIRED 与 -32001"]
  end
  subgraph UNTRUSTED["调用方不可信区"]
    CL["MCP Client 或 HTTP 调用方"] --> BE["Bearer 令牌 仅消费哈希"]
    CL --> ARGS["args 夹带 userId role tenantId"]
    CL --> DEV["越权设备号"]
  end
  BE --> ACF
  ARGS --> REJ["白名单外字段 TOOL_ARGS_UNKNOWN_FIELD"]
  DEV --> SAME["与不存在同型 防枚举"]
  SVCX --> OUT["稳定信封 与 台账 仅 sha8 与 actorHash 零凭据"]
  DENY --> OUT
  REJ --> OUT
  SAME --> OUT
```

四条硬边界（各有真帧）：

1. **凭据不落明文**：只消费 sha256（`PrincipalRepository.java:20-22` `WHERE token_sha256 = ?`）；
   台账键为 `actorHash` 与 `tenant_id` sha8（`frames/53-identity-axis.json`：
   `{"actorUserIdAuthority":"server-side","tenantIdSha8":"d5e815fd","rows":1}`）；
   全仓零 64 位十六进制字面量（H5 臂）。文件完整性哈希（`Get-FileHash`）按 DEC-03 实质读法豁免。
2. **模型不可自证身份**：`additionalProperties=false` ＋ matrix 禁字段，两面同码
   （`08-self-declared-identity.json` 同帧双面；`52-self-reported-identity.json`：
   `{"code":4001,"msg":"TOOL_ARGS_UNKNOWN_FIELD: 白名单外字段（schema additionalProperties=false）","data":null}`）。
3. **写面三闸串联**：`ToolCatalog.WRITE_ALLOWED_TOOLS`（L44）∩ `app.tool.allow-write=true` ∩
   sideEffect 非 NONE；配置自相矛盾时装配期抛 `TOOL_CATALOG_REJECTED`（`ToolCatalog.java:157-167`，
   异常文本位 `:229-358`）。
4. 越权与不存在的**同型映射**：`ToolInvokeService.java:657`＋`SessionDerivedTicketAdapter.java:138-139/:162`
   → MCP 面同 text 同 isError（`frames/42b-detail-alien-owner.json`），HTTP 面同为
   `TOOL_DENIED_SCOPE`＋候选数 0。

## 图 4｜写面正向路径（DEC-09 乙 新增，9091 真双开第二上下文）

```mermaid
graph TD
  A["MCP client 原生面 ToolSpecification"] --> B["tools/call create_ticket_draft 在 MCP 面 -32602 Unknown tool 零暴露"]
  A --> C["HTTP POST /api/v1/tools/invoke 需 allow-write 与白名单双真"]
  C --> D["ToolInvokeService 三闸全通"]
  D --> E["TicketDraftPort 写 two_ticket_draft"]
  E --> F["draftId 生成 DR- 加 摘要前 32 位"]
  F --> G["同键重放命中既有 reused=true 行数保持 1"]
  G --> H["测试清理删除 行数归零"]
```

实测值（`frames/49/50/51/52/53/55-*` ＋ 真库探针）：首投 43ms、重放 4ms 且 `reused=true`、
`draftId=DR-edde1b480eacadd662966ccc254c71df`（35 字符＝`DR-`＋摘要前 32）、
`faultWindowBucket=499281`、台账 24 行零凭据、库行数 0→1→0、MCP 面
`-32602 "Unknown tool: invalid_tool_name"`（附 `Tool not found: create_ticket_draft`）。
写面放行是**四条件合取**：`app.tool.allow-write` ∧ 配置白名单 `app.tool.write-allowed-tools`
（主 yml L469 默认 `[]`，绑定件 `ToolProperties.java:54`）∧ **Java 权威白名单**
`ToolCatalog.WRITE_ALLOWED_TOOLS`（`ToolCatalog.java:44`，配置不得扩权）∧ 非 prod。
越出 Java 集或含审批动词即启动期 `TOOL_CONFIG_INVALID`（`ToolProperties.java:123-157`）。

## 组件冻结清单

15 件 × 六轴指纹（件名／bytes／lines／CR／BOM／sha256）见 `freeze/freeze-manifest.json`（4581B／168 行）
与人读孪生件 `freeze/freeze-manifest.md`。本轮改动的 4 件：
`McpErrorBodySanitizingServlet`（27824B／666 行）、`McpServerTransportConfiguration`（8752B／139 行）、
`EquipmentStatusMcpTool`（8858B／162 行）、`DeepSeekAiChatService`（50 处增行，service 包）。
