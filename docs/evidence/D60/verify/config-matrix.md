# D60 A14｜S17 配置组合矩阵

口径：**K3-static 装配级真实执行**（起真实判定体，不起容器）。执行件 `McpConfigGateMatrixTest`（8 例全 PASS）。

## 已实测格（7 格 ≥ §15-8 的 6 格下限）

| 格 | 组合 | 能否启动 | 能否调用 | 拒绝形态 | 实测依据 |
|---|---|---|---|---|---|
| C1 | `enforce-admin=true` ∧ `access.enabled=false`（guard 未装配） | **启动炸** | — | `IllegalStateException`，消息同时点出两键因果 | 真实调用 `afterSingletonsInstantiated()` |
| C2 | `enforce-admin=true` ∧ guard 在场 | 可启动 | 可调用 | 检查通过不抛 | 同上 |
| C3 | 默认键态（全 false） | 可启动 | 工具装配缺席 | — | `AccessProperties.isEnabled()=false` 实测 |
| C4 | 受保护路径集合 | — | — | — | `urlPatterns` 含 `/api/v1/*`；order=`HIGHEST+100`；name=`authContextFilter`（读注册产物，非读注解） |
| C5 | 写面默认 | — | 全拒 | 写准入集 `= {}` | 真实 `ToolCatalog` |
| C6 | 目录非空性（防 C5 成空集假象） | — | — | `names().size() > 1` | 同上 |
| C7 | 白名单与目录解耦 | — | 仅 1 枚进模型面 | 遍历全名逐一断言 | 同上 |

## 未执行格（NOT RUN，不计入上表）

| 格 | 缺项 |
|---|---|
| `server.enabled ∧ tool.enabled` 四组合的**真实 `tools/list` 帧** | 需 boot |
| `access.enabled=false ∧ client 开` 的 transport 异常类型与阻塞耗时（S3） | 需 boot |
| `D60_MCP_CLIENT_TOKEN` 空/非空的**容器态**行为 | 需 boot（环回态已由 M46 覆盖同语义） |

## 两处必须记录的实物纠正（禁按注释推定）

1. **启动炸的位置**：不在 `com.zl.d60.access` 包，而在 `knowledge\sync\SyncAdminBoundaryConfiguration`（L20/L24-31）。且炸点在 `SmartInitializingSingleton` 回调体内——正因如此本件能在**不起容器**的情况下真实触发它，而不是阅读 `@ConditionalOnProperty` 后推定结论。
2. **`enforce-admin` 无 Properties 绑定**：反射实测 `AccessProperties` 仅 2 字段（`enabled`／`protectedPathPatterns`），不含 `enforceAdmin`。即该键只被 `@ConditionalOnProperty` 消费，不参与配置类绑定（F16 在册，本代复证）。

## Servlet 与 Ant 语义冲突（本代新发现，重要）

`AccessConfiguration:47` 注释称 `toServletPatterns` 的语义是"容器语义即**一级**前缀通配"。实测：

- 该方法只做 `antPatterns.clone()`，**不改写**（透传）；
- 键值经 `FilterRegistrationBean.addUrlPatterns()` 进入 **Servlet 路径映射**，按规约 `/*` 结尾者为**最长前缀匹配，覆盖任意深度**；
- 对照：同一字符串交给 Spring `AntPathMatcher` 则**只匹配单段**（`/api/v1/tools/invoke` 不匹配）。

结论：**注释把保护面说窄了**（实际更宽，安全方向无虞，但会误导后来者以为深层路径未受保护）。按项目规则以实测＋规约为准，登记为文档缺陷；容器级真实命中留 NOT RUN。
