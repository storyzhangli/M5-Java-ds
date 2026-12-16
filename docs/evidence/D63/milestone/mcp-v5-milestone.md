# MCP v5 里程碑（交付物①）

- 指派日期：2026-12-16｜代次：D63「MCP 阶段验收」｜仓／模块：`AI-Learning-two-lp\M5-Java-ds\D63\D63_MCP_PA`
- **回溯指派声明（DEC-01 甲）**：现扫 `docs/proj_docs` 对 `MCP\s*v\d`／`v5`／`v\d 里程碑`
  **零命中**，"里程碑"字样仅出现在前代 temp 且指 Spring AI `1.1.0-M1` 的文档分级。
  故 v1–v4 **不是历史在册序列**，而是本代按代次链**回溯指派**的读法：
  v1＝D55（协议与版本边界）／v2＝D56／v3＝D57–D58／v4＝D59–D62／**v5＝D63（阶段验收）**。
  引用本里程碑时须同时说明该回溯性质，禁止把它当作既有编号的续号。

## 一、v5 的状态判定

**v5 已达成"核心路径冻结＋六类验收全绿"，但资源／prompt 面仍处关态。**

| 轴 | v4（D59–D62 终态） | v5（D63 实测） | 变化性质 |
| --- | --- | --- | --- |
| MCP 面工具集 | 6 枚只读（`create_ticket_draft` 装配期拒装） | 同 6 枚 | 不变（冻结面） |
| 未声明能力面行为 | 静默挂起到客户端 10s 超时（DEF-D62-07） | `-32601 "method not found: capability not declared"`，5–7ms | **缺陷闭合** |
| server capabilities 声明 | 主 yml `L57-61` 显式在册 `{resource:false, prompt:false, tool:true, completion:false}`（嵌套写法，非点号全名） | 同值，且三键注入 servlet 作截击判据 | 语义加固 |
| 原生面同名双投 | 未去重（Δ-D62 遗留） | 合并后 7 枚零重名，保序首次胜出 | **缺陷闭合**（DEC-10 乙） |
| 两面 title | MCP 侧硬编码"设备状态查询"，HTTP 侧契约"设备状态检索" | 两面统一取契约值（六枚逐字全等） | **Δ-D62-A 反向收口**（DEC-13 乙） |
| 写面 | 只证"被拒" | 正向臂开态：真库落草稿＋同键重放幂等＋MCP 面零暴露 | **覆盖升级**（DEC-09 乙） |
| 测试规模 | D62：104 例（`com.zl.d62`） | **D63：146 注解臂／198 执行例**（`com.zl.d63`，含真双开真库） | 跨代不可互推 |
| 冻结基线 | 无清单，靠文档描述 | `freeze-manifest.json` 15 件×六轴，每次跑批复算 | **新增机制** |
| 部署标识 | 应用名沿用前代 | `D63_SpringAI` | 代次收口（DEC-11 甲） |
| client 排除键 | profile 单值覆盖主 yml 列表（DEF-D62-02） | 列表化并同列两枚，测试侧兜底撤除 | **缺陷闭合** |

## 二、v5 的三条"已钉死"不变量（改动即红）

1. **工具面唯一逻辑单点**：`EquipmentStatusMcpTool` handler 恰
   `restoreFrom → service.invoke → toCallToolResult → finally clear`（L123/127/129/131），
   文件内 `ToolStatus`／`ToolReasonCode` 字面 0 命中 → MCP 面不写第二套判定（V5-G8／Z 族 18 例，12 臂）。
2. **写面在 MCP 面不可见**：风险档闸在装配期生效，非运行期判断（`CatalogMcpToolSpecFactory.java:105-106`
   ＋ `McpServerTransportConfiguration.java` 能力键注入；`ToolCatalog.java:44` 白名单恰一处）。
3. **端点与身份键单源**：`AuthContextFilter.java:41` 的 `MCP_ENDPOINT_PATH="/api/v1/mcp"` 与
   servlet urlMapping／provider `mcpEndpoint` 同源；`d63.auth.context` 单源
   （`McpAuthContextBridge.java:35`；V5-G10／S39 臂）。

## 三、协议与传输面（1.1.8 的真实形态，禁套 2.x 指南）

| 事实 | 实测依据 |
| --- | --- |
| server 侧**没有** `spring-ai-starter-mcp-server-webmvc` 依赖 | `mvn-02-dep-tree.txt`；只有 `spring-ai-autoconfigure-mcp-server-common:1.1.8` |
| 传输由 SDK `HttpServletStreamableServerTransportProvider` ＋ 自注册 servlet 承载 | `McpServerTransportConfiguration.java`（139 行） |
| `ServerProtocol` 枚举＝`{SSE,STREAMABLE,STATELESS}`，**无 STDIO** | javap 实测（`scan/a4` §3）；STDIO 仅 `McpStdioServerMain.java`（3417B／55 行）独立 main |
| MCP Java SDK **0.18.3**，`mcp-annotations` 0.9.0，Jackson 2.21.4，Reactor 3.7.19 | 依赖树现扫 |
| 协议版本双真值：显式请求 `2025-06-18` 回显同值；SDK 默认 `2025-11-25` 亦被回显 | `frames/01-initialize.json`、`frames/36-initialize-parity.json`、`frames/44-protocol-negotiated.json`；`McpSchema.LATEST_PROTOCOL_VERSION` javap |
| 握手响应**无** `instructions` 字段 | 198B 真帧逐键核对（跨代对照锚 `docs/evidence/D62/demo/frames/01-initialize.json` 同形） |

## 四、v5 未包含（明确划界，防误读为已完成）

- 资源／prompt 面的**开态端到端**（注册件在册，但主 yml `L58/L59/L61` 三枚声明值为 `false`，
  且 `app.mcp.exposure.{resources,prompts}`（L457-458）亦 `false`；本轮只验关态拒绝与封闭登记集。
  开态只需把上述现成键置真（profile 覆盖即可），无需新增键名）。
- `structuredContent`／`_meta` 出向映射（`McpToolResultMapper` 零命中，Δ-D62-13 在 v5 仍成立，属冻结面）。
- 跨机部署（TLS／网关下 `Mcp-Session-Id` 透传）、真模型工具选择、审批 CAS 闭环。
- 未映射路径的 404 语义整改（DEF-D63-03，需授权改 `GlobalExceptionHandler`）。

## 五、下一里程碑（v6）建议入口

| 优先级 | 事项 | 前置 |
| --- | --- | --- |
| P0 | 资源／prompt 面开态验收（新增 profile 显式置真三键，端到端取证） | 用户授权新增 profile 或改声明值 |
| P1 | 未映射路径改判 404／501 语义（含 `NoResourceFoundException` 专项 handler） | 授权改 `GlobalExceptionHandler` |
| P1 | 身份表历史正向臂（写会话历史合成行，解锁 `get_ticket_detail` 非空详情） | 授权扩表范围 |
| P2 | 代次残留收口（catalog／matrix／POM／surefire 键名的 D61 字样） | 逐项授权（DEF-D63-04／05） |
| P2 | `.gitattributes` 生效后的 checkout 行尾对账 | 无 |

## 六、验收签署口径

本里程碑的"达成"仅指：上述冻结面在 `mvn-23`（198 例／0 失败）与 `mvn-24`（198 例／31 skip）
两轮实测下成立，`mvn-25`（28 例守卫复跑）证明证据面换行归一未破坏复算，且改动全部未 commit——
**代码入库与 commit 需用户另行授权**（AGENTS §2 默认禁止）。
