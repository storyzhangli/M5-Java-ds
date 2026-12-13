# D60 A16｜M 系列执行台账（逐类列例数与四码）

矩阵内容见 `verify\mcp-permission-matrix.md`（54 行，§6.1 列形）。本件只记**执行台账**：谁跑的、多少例、什么口径、四码分布。

## 逐类台账

| 执行件 | 例数 | 口径 | PASS | FAIL | NOT RUN | BLOCKED | 耗时 |
|---|---|---|---|---|---|---|---|
| `McpIdentityCarrierTest` | 21 | K1-stub（载体＋过滤器） | 21 | 0 | 0 | 0 | 1.771 s |
| `McpClientIdentityFrameTest` | 10 | **K2-loopback**（真 HTTP 环回） | 10 | 0 | 0 | 0 | 9.946 s |
| `McpModelIdentityInjectionTest` | 31 | K1-stub（真权威 G1–G4＋真 v7） | 31 | 0 | 0 | 0 | 0.319 s |
| `McpWhitelistAndFrameShapeTest` | 17 | K3-static（谓词／映射） | 17 | 0 | 0 | 0 | 0.086 s |
| `McpConfigGateMatrixTest` | 8 | K3-static（装配级） | 8 | 0 | 0 | 0 | 0.272 s |
| **合计（本代）** | **87** | 四口径分列 | **87** | **0** | 0 | 0 | — |
| 真库端到端认证（M53） | — | K4-realdb | 0 | 0 | 0 | **1 格** | 表不存在，未授权建表 |
| 容器态 MCP 全链（M54） | — | K5-boot | 0 | 0 | **1 格** | 0 | 未起容器 |
| stdio 子进程（S18/M48 等） | — | K6-subprocess | 0 | 0 | **多格** | 0 | 基座三件未入骨架（F04） |

命令（可复跑）：

```powershell
# Shell: PowerShell 7
$env:JAVA_HOME='D:\SoftwareInstall\JDK\JDK21'
$env:MAVEN_OPTS='-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8'
$env:D60_EVIDENCE_DIR='<仓>\docs\evidence\D60\demo'
Set-Location '<仓>\D60\D60_MCP_IAATB'
& '<mvn 3.9.16>\bin\mvn.cmd' -o test
```

全量跑日志：`docs\evidence\D60\logs\`（逐轮 append，轮次终账见状态件）。

## 禁照抄声明（死路 48）

M 系列的**实测码全部来自本代执行**。D59 在册的 60 例／P01–P10 数字在本代仅作两用途：① 跨代回归基数（见 `cross-gen-restore.md`，已标"前代在册"）；② `PermissionMatrixRunner` 的**机制**复用（record 形态、四态 `E2eVerdict`、探针三接口），其 P01–P10 的数值结论**未进入** M 系列任何一格。

## §6.1 列形合规性自检

| 列 | 是否使用在册列名 | 取值来源是否合规 |
|---|---|---|
| 用例号 | 是 | `M01–M54` 新位，未占用 `P01–P10` |
| 主体 | 是 | `AuthContext` 四轴组合＋六枚夹具 token 语义 |
| 轴 | 是 | G1／G2／G3（CONTEXT／SCOPE／ROLE）／G4 |
| 面 | 是 | 四类在册面 ＋ 装配面（新增需说明：装配面是 S17 的实测载体，非自创业务面） |
| 期望码 | 是 | 全部取自 `ToolReasonCode` 12 码封闭集 |
| 实测码 | 是 | 帧原文／断言实得值逐字 |
| leakage | 是 | 三源中二源实测，第三源未以 false 冒充 |
| 结论 | 是 | 四码严格分离，含 BLOCKED 与 NOT RUN 各格 |

未自创列 ✓（`K1–K6` 口径代号是本件顶部的说明性标签，不入矩阵列）。
---

## 修订 R1：本轮新增两族行（追加）

| 维度 | 是 | 族 | 格数 | 结果 | 口径 |
| --- | --- | --- | --- | --- | --- |
| 真库端到端认证（M53） | 是 | **K4-realdb** | **1 格** | **PASS 15/15** | 真库 `two_auth_principal` ＋ `two-fixture-` 合成行，跑后归零 |
| 容器态 MCP 全链（M54） | 是 | **K5-boot-realdb** | **1 格** | **PASS 10/10** | 9090 真起容器，`PrincipalRepository` 未桩（与 D59 S147 关键差异） |

上文原表中两行的 0 格／未执行状态按"证据只追加"保留。总账由"五族 87 例"更新为**七族 112 例**（87 ＋ 15 ＋ 10；口径 `@Test` 数）。两族为环境变量门控，无门控时不执行（disabled），不计入 skipped。
