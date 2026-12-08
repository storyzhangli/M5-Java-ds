# D55 R1-b 证据件①　Starter 侧核验

迭代号：D55　日期：2026-12-08　对应任务书 §15 第 3 条（Starter / SDK / 传输三项各独立留证）

## 核验命题

「Spring AI 1.1.8 是否存在 MCP 的 starter？本仓是否装载？离线条件下能否装载？」

## 结论（逐条定级）

| # | 命题 | 结论 | 等级 | 出处 |
|---|---|---|---|---|
| 1 | 1.1.8 存在 MCP client starter 这一构件族 | 存在（文档轨内有 client / server starter，且含 stdio / SSE / Streamable HTTP 三种传输形态的后置装配） | C | 1.1.8 参考文档与类页（URL 见 D55-01 §9 表，两条路径均在 `docs.spring.io` 1.1.x 轨） |
| 2 | 本仓是否装载任何 spring-ai 的 MCP starter | **未装载** | A＋B | 依赖树 240 行内 `org.springframework.ai:` 行含 `mcp` 者 **0**（`docs/temp_docs/D55/dep-tree-before.log` 与 `-after.log` 两份一致）；两级 `pom.xml` 内 `spring-ai-starter-mcp`／`spring-ai-mcp` 命中 **0** |
| 3 | 本地仓是否有该构件可解析 | **无** | A | `docs/evidence/D55/dependency/repo-inventory.txt` §1：`org/springframework/ai` 下 23 个构件目录，名称含 `mcp` 者 **0**；版本目录全部唯一为 `1.1.8` |
| 4 | 离线能否新增 | **不能**，`mvn -o` 下解析必失败 | A（由 #3 直接推得；本轮未做失败实验，故此项标注为推论） | 同 #3 |
| 5 | 装配件在本仓能否被加载 | **不能** | A | `McpBoundaryGuardTest#tM3_mcpAutoConfigurationsAreNotLoadable`：4 枚类名反射探测全部 `ClassNotFoundException` |

## 「依赖即启用」风险的准确表述（本轮翻案点）

任务书 §4 裁决二的表述是「只加 starter 就会击穿守卫」。实测两事实使其必须改写：

1. **加 starter 不会击穿守卫，而是会被守卫炸掉**：
   `ToolRegistrationGuard#verifyMount:247-257` 的 provider 白名单按
   `ClassUtils.getUserClass(...).getSimpleName()` 与桥接件简名**相等**判定，不匹配即抛
   `TOOL_MOUNT_INVALID: 容器内存在非桥接 provider` —— 即默认拒绝已在位（T-M4② 用
   `SyncMcpToolCallbackProvider` 简名做入参，实测必抛）。
2. **真正的风险在自动装配的 `matchIfMissing=true`**：1.1.8 的
   `@ConditionalOnProperty(prefix="spring.ai.mcp.client", name="enabled",
   havingValue="true", matchIfMissing=true)` 意味着**不写 `enabled: false` 就算启用**，
   而其类条件 `@ConditionalOnClass(McpSchema)` 在本仓**已满足**（见证据件②）。

因此风险链条是：`加 starter → 装配件进 classpath → 类条件早已满足 →
无 enabled:false 即自动装配 → 造出 MCP provider → 撞守卫 → 启动失败`。
终点是「启动炸」而非「静默接管」，这对运维是好事（fail-fast），
但也说明**接入前必须先动守卫**（否则接入即无法启动），与任务书的方向一致、机理不同。

## 未执行项（不得计入 PASS）

| 项 | 状态 | 原因 |
|---|---|---|
| 实际装载 starter 后观察装配行为 | **NOT RUN** | 离线本地仓 0 件（#3）；且属接入动作，超出本轮 D-01甲 授权范围 |
| `spring.ai.mcp.client.enabled=false` 显式关闭的实测 | **NOT RUN** | 装配件不在路，键位无消费方，实测无意义 |
