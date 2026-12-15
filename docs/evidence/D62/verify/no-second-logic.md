# 交付物支撑｜MCP 工具面"零第二套逻辑"核验（Z 族）

件：`src/test/java/com/zl/d62/mcp/McpSurfaceNoSecondLogicTest.java`（19154 B／386 行）｜族计 **18 臂**（11 声明位＋S21 参数化 6＋S24-b 参数化 2）
实跑：`logs/D62/mvn-25-full-final.txt`（99 全绿）→ 终版 `logs/D62/mvn-33/34`；扫描对象＝`src/main/java/com/zl/d62/mcp` **现扫 15 件**（13 前代件＋本代 2 件）

## 1. 逐臂台账

| 臂 | 判据 | 实测 | 锚点 |
| --- | --- | --- | --- |
| S21（×6 件） | 工具面 6 件逐件**零业务包 import**（`tool.adapter`／`tool.port`／`knowledge`／`prompt`／`equipment`／`service`／`conversation`／`rag`／`hybrid`／`dto`／`repository`／`dao`／`mapper` 共 13 条禁入包根） | `assertEquals(List.of(), hits)` 全绿 → **零命中** | 测试 L73-86（`FORBIDDEN_FRAGMENTS`） |
| S21-b | 工具面依赖全部落在**判定权威白名单**（12 项封闭：`ToolCatalog`／`ToolCatalogLoader`／`ToolDefinitionSpec`／`ToolExecutionResult`／`ToolInvokeService`／`ToolInvocationRequest`／`ToolRiskLevel`／`ToolStatus`／`ToolReasonCode`／`config.ToolProperties`／`access.AuthContext`／`access.AuthContextHolder`） | 越线清单为空；扩项须先登记 ADR | L58-70 |
| S22 | 资源面／prompt 面域依赖＝**封闭登记集 11 条**（逐条原文相等，新增违规必红） | `assertEquals(REGISTERED_DOMAIN_IMPORTS, actual.sorted())` 通过 | L89-100 |
| S23 | MCP 全包**零 SQL 字面量** | 零命中（数据访问只能经端口／服务层） | L110 正则 |
| S23-b | MCP 全包零 ORM／SQL 会话类型（`javax.persistence`／`jakarta.persistence`／`org.apache.ibatis`…） | 零命中 | L190 |
| S24 | 泛化工具 handler 内**零判定字面量**；`service.invoke(` 计数恰 **1**；`AuthContextHolder.clear()` 恰 **1** | 通过（多处即重复执行或旁路） | L211-214 |
| S24-b（×2 件） | handler 三段式齐备（`restoreFrom` → 委托 → `toCallToolResult` → `finally clear`），禁直连 `AuthContextHolder.set` | 两件均通过 | L217-223 |
| S25 | 领域与业务实现层（`tool/adapter`、`knowledge`、`equipment`、`rag`、`conversation`）**零反向依赖 MCP 包** | 零命中 | L236-247 |
| S25-d | 全仓对 `mcp` 包的反向依赖＝**封闭登记集**；扫描覆盖面 `> 100` 文件自证 | **实测仅 1 条装配边**：`DeepSeekAiChatService.java:9 → com.zl.d62.mcp.McpToolBundle` | L107-108／L269-271 |
| S25-b | MCP 协议类型不外溢进领域层（协议只活在 `mcp` 包与传输装配） | 零命中 | L278 |
| S25-c | 写面名（`create_ticket_draft`）在 MCP 工具面只出现在工厂封闭集与注释中 | 通过（禁散落硬编码） | L291 |
| coverageIsNonEmpty | 防"扫描静默空跑"：`mcp` 包件数断言 **15**、行数 `> 800`、工具面 6 件必须存在 | 通过（本代由 14→**15**，因新增 `McpErrorBodySanitizingServlet`） | L306-322 |

## 2. 唯一反向边的定性

```java
// DeepSeekAiChatService.java:9
import com.zl.d62.mcp.McpToolBundle;
```

方向语义：`DeepSeekAiChatService` 是**模型请求装配点**，需要知道"哪些工具从哪一面来"，属装配层职责；领域层（`tool`／`knowledge`／`equipment`／`adapter`）出现同类依赖即构成第二套接线。故本代**不删除**该边，而是把它钉进 `REGISTERED_REVERSE_EDGES` 封闭集——新增第二条即红。

## 3. 与需求"不在 MCP Server 中再写一套工单／知识逻辑"的对应关系

| 需求红线 | 结构保证（实测） |
| --- | --- |
| MCP 面不写工单逻辑 | 工具面 6 件对 `tool.adapter`／`tool.port`／`service` 等 13 包根零 import（S21） |
| MCP 面不写知识逻辑 | `knowledge`／`rag`／`hybrid` 零 import（S21）；资源面域耦合被钉进 11 条封闭集（S22） |
| 判定不在 MCP 面重复 | handler 内 `service.invoke(` 恰一处、零状态码字面量（S24）；`ToolStatus`／`ToolReasonCode` 字面量在工厂件内不出现 |
| 数据访问不经 MCP 面 | MCP 全包零 SQL 字面量／零 ORM 类型（S23／S23-b） |
| 领域不被协议反向塑形 | 领域层零反向依赖（S25／S25-b），全仓仅 1 条登记装配边（S25-d） |
| 新文件不得隐身 | `coverageIsNonEmpty` 计数守卫（14→15 变更与 §14 授权同批登记，禁为过测静默放宽） |

## 4. 未覆盖处（不掩盖）

- 静态扫描判"import 层面"，**不等于**运行时零旁路调用（如反射）。本代无反射调用 MCP 面的生产代码路径；反射仅出现在测试侧（`S34` 调真实私有装配点）。
- 资源面／prompt 面的**运行时**行为本 profile 未开（`app.mcp.exposure.*` 双键闸）→ 记 `NOT RUN`（`verify/not-run.md` N-D62-04），不在本件范围内宣称已核验。
