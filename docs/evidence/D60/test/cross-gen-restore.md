# D60 A19｜跨代回归（I14 四段）

执行方式：逐模块 `mvn -o test` 全量跑；命令在同模块目录下直接执行（非 `-pl` 聚合），Maven 3.9.16／JDK 21／离线 `-o`。

## 1. 现读基数（本代自己扫的，非引用前代在册数字）

| 代 | 模块 | main java | test java |
|---|---|---|---|
| D57 | `D57_MCP_Tool_EEQ` | 446 | 6 |
| D58 | `D58_MCP_RPTB` | 450 | 15 |
| D59 | `D59_MCP_CI` | 452 | 13 |
| D60 | `D60_MCP_IAATB` | 452＋1（本代新增 `McpBearerContext`） | 5（本代新建，基线为 0） |

## 2. 结果分列

| 代 | Tests run | Failures | Errors | Skipped | 构建 |
|---|---|---|---|---|---|
| D57 | **55** | 0 | 0 | 0 | BUILD SUCCESS |
| D58 | **92** | 0 | 0 | **6** | BUILD SUCCESS |
| D59 | **60** | 0 | 0 | **6** | BUILD SUCCESS |

D58 的 6 枚 skipped 为「真子进程臂（stdio 三面端到端＋零残留）」——**该事实与 §5 S18 在本代仍不可执行互相印证**：stdio 面至少自 D58 起就以跳过态存在，不是 D60 新引入的退化。

D59 在册基数 60 例，本次实测同为 60 例／0 失败，与在册一致（引用时须标"前代在册"，本处为**本代实测**）。

## 3. 前代树改动复验

```
porcelain-before = 5
porcelain-after  = 5
```

且前后**为同一集合**（逐条比对）：

```
 M D60/.../access/AuthContextFilter.java
 M D60/.../mcp/McpClientBridgeConfiguration.java
?? D60/.../access/McpBearerContext.java
?? D60/.../src/test/java/
?? docs/evidence/D60/
```

**结论：跑完三代测试后，前代树（D57/D58/D59）改动数 = 0**，本代授权面改动数不变。三代测试均未产生改写前代证据、时间戳或夹具的副作用（`target\` 与 `logs\` 均在 `.gitignore` 内，不构成树改动）。

## 4. 差异与判定

| 判定 | 说明 |
|---|---|
| 无回归 | 三代 207 例全通过（55＋92＋60），零失败零错误 |
| 未污染 | 前代工作区零改动 |
| 已知遗留 | D58/D59 各 6 枚 stdio 臂 skipped，属**前代在册状态**，本代未修也未扩大 |

## 口径声明

本节数字为**跨代回归口径**，与 D60 本代 87 例（四种口径）**分列**，禁合并为"本代 294 例通过"这类洗数表述。
