# D61 A3｜`spring.ai.mcp.client.initialized` 键位探针（E-D61 前提复核·依赖面）

- 依据：任务书 F29／Δ-D61-6／§9 A3／§15 验收 17。
- 手段：`javap` 实物（离线，禁 `-q`）＋ 反射位探（测试件 `McpFaultConfigMatrixTest#eD61InitializedSlotStillExists`）＋ 本仓装配事实。

## 1. 构件与类面（实物）

| 项 | 实测 |
|---|---|
| 构件 | `org.springframework.ai:spring-ai-autoconfigure-mcp-client-common:1.1.8` |
| 消费点 | `McpClientAutoConfiguration#mcpSyncClients(...)` 字节码两处 `invokevirtual McpClientCommonProperties.isInitialized()Z` → 条件 `initialize()`（javap `-c` 实证） |
| 键位 | `McpClientCommonProperties.isInitialized()` 存在；反射取字段默认值＝**true**（`private boolean initialized = true` 形态） |
| 本仓现值 | 主 `application.yml` 在册 `spring.ai.mcp.client.enabled=false`（L63）；**profile 未显式写 `initialized`** ⇒ 生效值为构件默认 **true** |

## 2. 装配事实：本仓走的是桥接件，不是 autoconfig

- 线级规则 §5.9（E-D61 长期结论，2026-12-13 D60 实测）：本 profile 以 `spring.autoconfigure.exclude` 排除 MCP client 自动装配，
  客户端由 `McpClientBridgeConfiguration#d61McpSyncClient` 手搓 ⇒ **`initialized` 与 `toolcallback.enabled` 两键在本仓运行期不参与决策**。
- 本代复核只准回答「键位是否仍在构件里被读」（是，见 §1）与「桥接件路径是否有同类风险」（见 `startup\autoconfig-fuse-recheck.md`）。

## 3. 判词

| 命题 | 判定 | 证据 |
|---|---|---|
| `initialized` 键在 1.1.8 构件中被真实消费 | **PASS** | javap 两处调用点 |
| 本仓运行期受该键影响 | **不成立**（该键只作用于被排除的 autoconfig） | 线级 §5.9 ＋ profile `exclude` 现值 |
| 「`initialized=false` 可让 autoconfig 路线不在启动期握手」 | **NOT RUN**（本代未在同一上下文启用 autoconfig；启用即与桥接件双源并存，属 §15 验收 15 的授权外面） | `verify\not-run.md` N-2 |

> 结论用途：为「换 autoconfig 路线是否可免手搓」提供判据——键位虽在，但本仓排除 autoconfig 的现状使该键**不可当作现成开关使用**；
> 若要改用 autoconfig，须先解决与桥接件的双源并存（两处 `McpSyncClient`）与身份注头缺位（见 `adr\ADR-D61-03_…`）。
