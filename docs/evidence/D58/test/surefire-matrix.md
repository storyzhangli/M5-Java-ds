# D58-R01｜surefire 逐类矩阵（双口径）

- 口径：本代 `D58_MCP_RPTB` 全量 + 跨代回归；数字为 surefire XML 现读，非估算。
- 终锚轮：**run-12**（带 `-Dd58.mcp.subprocess.run=true`，92/92 全绿）；默认口径复核 **run-13**（92 执行位=86 绿+6 skip）。

| # | 类 | 表望 | 实得 | F | E | S | 口径 |
|---|----|-----|-----|---|---|---|------|
| 1 | McpResourceBoundaryTest | 14 | 14 | 0 | 0 | 0 | run-10/12/13 |
| 2 | McpPromptArgumentGuardTest | 8 | 8 | 0 | 0 | 0 | 同上 |
| 3 | CatalogContractConsistencyTest | 6 | 6 | 0 | 0 | 0 | 同上 |
| 4 | McpExposureLeakStaticAuditTest | 8 | 8 | 0 | 0 | 0 | 同上 |
| 5 | McpResourceDiscoveryTest | 6 | 6 | 0 | 0 | 0 | 同上 |
| 6 | McpResourceReadTest | 8 | 8 | 0 | 0 | 0 | 同上 |
| 7 | McpResourcePermissionTest | 9 | 9 | 0 | 0 | 0 | 同上 |
| 8 | McpPromptDiscoveryTest | 6 | 6 | 0 | 0 | 0 | 同上 |
| 9 | McpPromptRenderTest | 7 | 7 | 0 | 0 | 0 | 同上 |
| 10 | McpToolBoundaryRegressionTest | 6 | 6 | 0 | 0 | 0 | 同上 |
| 11 | McpExposureAssemblyTest | 8 | 8 | 0 | 0 | 0 | 同上 |
| 12 | McpSubprocessRoundTripTest | 6 | 6 | 0 | 0 | 0/6 | run-12 绿 / run-13 全 skip（门控） |
| — | **合计** | **92** | **92** | **0** | **0** | — | 表望 92=86+6 精确命中 |

## 跨代回归（A14）

| 模块 | 轮 | 总数 | F | E | S | 备注 |
|------|----|------|---|---|---|------|
| D56_MIOLMS | run-14 | 57 | 0 | 0 | 6 | 与 D56 在册 51G+6S 口径吻合 |
| D57_MCP_Tool_EEQ | run-15 | 55 | 0 | 0 | 0 | 现场=5 测试类 55 例；R01 记忆"66/66"为跨包合计口径，以现扫为准登记 |

## 修复轮留痕（本代测试族 mvn 序列）

run-03 引号编译炸 → run-04 L74 定位 → run-05 五件批修（匿名子类/参数序/伪 import/@Bean/重载）→ run-06 PipedInputStream checked IO → run-07 首跑 86 中 7F → run-08 3F → run-09 1F → run-10 **86 全绿** → run-11 子进程 s06 CLIXML 噪声 → run-12 **92 全绿** → run-13 默认门控复核 → run-14/15 跨代 → run-16/17 boot → run-18 tree（-q 吞输出废轮）→ run-19 tree 成。
