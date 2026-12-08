# D55-R02 取证件：本地仓可解析性、更正影响面、告警归零

迭代轮次：D55-R02（缺陷收口轮）　日期：2026-12-08
目的：为 P3／P4／P5／P6 四项处置提供「改动前先测、改动后复核」的双向证据。所有数字本代现算。

## 1. 离线仓内 enforcer 可用性（P3 前置取证）

| 构件 | 在场版本 | jar 数 | 结论 |
|---|---|---|---|
| `org.apache.maven.plugins:maven-enforcer-plugin` | 1.2 / 3.0.0-M1 / 3.0.0-M3 / 3.2.1 / **3.3.0** | 各 1 | **3.3.0 为在场最高正式版**（非社区最新 3.5.0，离线不可得） |
| `org.apache.maven.enforcer:enforcer-api` | 1.2 / 3.0.0-M1 / 3.0.0-M3 / 3.2.1 / **3.3.0** | 各 1 | 与插件同版齐备 |
| `org.apache.maven.enforcer:enforcer-rules` | 1.2 / 3.0.0-M1 / 3.0.0-M3 / 3.2.1 / **3.3.0** | 各 1 | 规则实现齐备 |

判定：**选 3.3.0 是被离线仓约束决定的，不是任选**。版本值提为父 pom 属性
`maven-enforcer-plugin.version`，以守父 pom L40「禁散落硬编码版本」红线。
辅助件（版本核对用）：`versions-maven-plugin` **不在场**，`maven-dependency-plugin` 在场最高 3.8.1，
`maven-surefire-plugin` 在场最高 3.5.6。

## 2. catalog `module` 字段的影响面扫描（P6 前置取证）

扫描范围：`D55/D55_MCP_PAVB/src` 全量 java 457 件 + 资源件（json/yml/xml/sql）。

| 扫描项 | 命中 | 定位 |
|---|---|---|
| java 中读取 `module` 字段（`path("module")` / `get("module")` / `["module"]`） | **1** | `ToolContractConsistencyTest.java:151`（即 C-8 自身） |
| 其中主源码（`src/main`）读取点 | **0** | 无任何运行期代码消费该字段 |
| 资源件内 `WODAIK` 残留（更正后） | **0** | — |
| java 内 `WODAIK` 残留（更正后） | **2** | `ToolContractConsistencyTest.java:152`（历史留注）、`:157`（防回流断言） |

结论：`module` 是**纯申报性元数据**，更正为零行为影响改动；唯一连带是前代 C-8 断言，
其消息原文即「待用户拍板是否授权修」，本代据裁决同步升级为一致性断言。

## 3. 连接器改动的依赖面与告警归零（P4 前后对照）

| 项 | R01（改前） | R02（改后） |
|---|---|---|
| 声明坐标 | `mysql:mysql-connector-java:8.0.33`（显式版本） | `com.mysql:mysql-connector-j`（**无版本**） |
| 树内实际解析 | `com.mysql:mysql-connector-j:jar:8.0.33:compile`（经 relocation 转发） | `com.mysql:mysql-connector-j:jar:9.7.0:compile`（`dep-tree-r02.log` L93） |
| 与 Boot BOM `mysql.version=9.7.0` 的关系 | **被显式版本覆盖，凭空低 5 个 minor** | 一致，交 BOM 治理 |
| relocation WARNING 条数 | **2** | **0**（`dep-tree-r02.log` 内 `WARNING` 命中 0） |
| 旧坐标 jar 在场性 | `mysql/mysql-connector-java/8.0.33` 目录 **jar=0**（只有 pom） | 不再引用 |
| 新坐标 jar 在场性 | `com/mysql/mysql-connector-j/9.7.0` **jar=1** | 直接命中，无需 relocation |

离线可解析性由 `mvn -o dependency:tree` 实跑证明（exit=0，267 行）；运行期可用性由真库臂证明：
`A10 真库超时副作用取证` 8 例、`A10/A11/A15 真库三臂` 6 例在 R02 全量跑中**全部通过**，
即驱动 9.7.0 与本机 MySQL 9.7 / `ai_db` 实际连通无误。

## 4. enforcer 闸门的双向验证（P3 生效性证据）

规则阈值写成属性（`enforce.java.range` / `enforce.maven.range`）是**为了能做负向验证**：
不改 pom 即可用 `-D` 覆盖，从而证明闸门会拒绝而非 merely 记录。

| 臂 | 命令 | 结果 | 证据件 |
|---|---|---|---|
| 正向 | `mvn -o -f D55/pom.xml validate` | exit=0；两模块均执行 `enforcer:3.3.0:enforce`；`Rule 0: RequireJavaVersion passed`、`Rule 1: RequireMavenVersion passed`；`BUILD SUCCESS` | `docs/temp_docs/D55/r02-enforcer-positive.log` |
| 负向 | `mvn -o -f D55/pom.xml validate -Denforce.java.range=[99,)` | **exit=1**；`Rule 0: ...RequireJavaVersion failed with message:`；`BUILD FAILURE` | `docs/temp_docs/D55/r02-enforcer-negative.log` |

关键设计取舍（已在父 pom 注释内成文）：**刻意不加** `requireUpperBoundDeps` 与 `dependencyConvergence`。
理由是本仓 compile 树内存在传递依赖版本上抬与收敛差异（见 `dependency/transitive-risk.md`），
叠加收敛规则会把可接受现状直接判死，且该诉求不属于本轮「MCP 协议与版本边界」需求条目——
按相关性闸门，无关即禁。

## 5. 台账出库的无损验证（P5 证据）

| 项 | 出库前 | 出库后 |
|---|---|---|
| `git ls-files` 计数 | 495 | **494**（−1） |
| 台账是否跟踪 | 是（1 条） | 否（0 条） |
| 磁盘字节 | 6616 | **6616（未变）** |
| 磁盘 SHA256 | `c0e16b7024575fb47b0d6eeef5182863fac55bc5706e23f58a15857fbd49fb08` | 同一值（脚本内断言 `True`） |
| `git check-ignore -v` | — | 命中 `.gitignore:82:D*/D*/docs/temp_docs/` |

即：`git rm --cached` 只改索引、不动工作树；此前登记的字节差 11 B（=行数，`core.autocrlf` 归一化）
随出库自然消解，F21 卫生债在本代闭合而非继续累积。

## 6. 更正后的契约指纹（只追加，不改原登记）

| 件 | R01 登记 | R02 实测 | 变化 |
|---|---|---|---|
| `tool-catalog.json` | 19965 B / `018124a5d3481ee3b9644298029341f00e654566e7c56f27b7ac4f37802b498a` | 19967 B / `274e51e2debc895cd29e74993fab2f7d18fa1c139afdd0ca13b447010ef3081d` | **变**（+2 B，仅 `module` 字段值） |
| `permission-side-effect-matrix.json` | 32036 B / `9b796878...7886c7b8b` | 同 | 未变 |
| schema 七件 | 见 `scan/baseline.md` | 七件字节与 SHA 前 16 位**逐件一致** | 未变 |

schema 未变的意义：`MountSetGuardTest` 的 T-D-3（每枚 schema 磁盘摘要 == `catalog.schemaSha256`）
不受本次更正影响，实测 R02 全量 42 例该类全绿可交叉印证。

## 7. 本代新登记的缺陷

| 编号 | 内容 | 处置 |
|---|---|---|
| DEF-05 | `ModelFaceDbAcceptanceTest.java:625` 往运行报告里写 `"module": "D55_ToolCalling_SA"`，是**上一代模块名**残留（与 catalog 的 `D55_WODAIK` 不同源、不同件） | 仅登记未修：该值是测试自写报告字段，不被任何断言消费，修改将牵连前代件且与本轮需求无关（相关性闸门） |
| DEF-06 | 父 pom properties L24 属性名拼写错误 `<opanai.java.verison>`（应为 `openai.java.version`） | 仅登记未修：全仓无引用点，改名属重命名类动作（L1），且不在本轮需求条目内 |
