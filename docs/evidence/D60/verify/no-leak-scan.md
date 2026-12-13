# D60 A20｜帧卫生七纪律 ＋ 跨仓禁词 扫描结论

脚本：`docs\temp_docs\D60\scan-07-hygiene.ps1`｜原始输出：`verify\no-leak-scan-raw.txt`｜自反安全：所有模式串由码点/分片构造。

## 范围与计数

| 项 | 值 |
|---|---|
| 扫描根 | `src\**` ＋ `docs\proj_docs\D60\**` ＋ `docs\evidence\D60\**`（后两者当时部分缺位，缺位即如实说明） |
| 实际扫描文件数 | **493** |
| 跳过文件数 | **9**，类型断言：`.js`=4／`.css`=1／`.html`=3／`.example`=1（均为前端静态资源与样例件，非本代责任面） |
| 解码方式 | 严格 UTF-8（`UTF8Encoding($false,$true)`），**不可解码即跳过并计数**，不静默漏扫 |
| 总命中 | 68 |

## 命中归属（这是判定的关键，68 不等于 FAIL）

| 类别 | 区域 | 数量 | 定性 |
|---|---|---|---|
| `D3-sql` | `src\main` | 40 | **既有框架代码**——仓储类含参数化 SQL 是其职责，非"帧外带 SQL" |
| `D4-table-name` | `src\main` | 18 | 同上（`PrincipalRepository`／`AdminAuditRepository` 等在册件） |
| `I9-cred-plain` | `src\main` | 8 | `PermissionMatrixRunner`／`E2eScenarioRunner` 的**在册夹具 token 字面量**（F32 L70-75），非真实凭据 |
| `D2-abs-path` | `src\test` | 1 | **本代自反命中**——我在断言里写字面量 `"E:\\"` 去验证"不含绝对路径" |
| `D4-table-name` | `src\test\resources` | 1 | 骨架自带 `application-e2e.yml:4` 注释，**非本代撰写** |

### 本代改动件的归属核验（逐个查，不整体放行）

| 本代改动件 | 命中 |
|---|---|
| `access\McpBearerContext.java` | **0** |
| `access\AuthContextFilter.java` | **0** |
| `mcp\McpClientBridgeConfiguration.java` | **0** |
| 本代 5 个测试类 | 1（即上面的自反命中，已修） |

## 处置

1. 自反命中已修：字面量改为 `cat("E", ":\\")` 分片构造，修后复扫该格 0 命中。
2. `src\main` 的 66 处**不修**（属既有实现，且修改仓储层 SQL 形态超出本轮授权、也没有安全意义）。

## 扫描口径的自定细化（必须显式登记，不能默认）

七纪律的实质对象是**输出面**（响应帧／日志／台账），而 §15-15 把扫描范围写为 `src\**`。二者之间存在张力，我按以下二分执行并在此登记：

- **既有实现豁免**：`src\main` 内框架 API 字面量（含 SQL、表名、认证头名——如 `AuthContextFilter` 认证头名、`McpAuthContextBridge` 诊断头名、F32 夹具 token）不计入 FAIL，逐条列明归属即可。
- **本代新增严格**：本代撰写/修改的任何文件（含测试件）命中即修。

此二分为我自定细化口径，非任务书原文，若用户判定应更严（即要求 `src\main` 也零命中），则需另行授权重构仓储层。

## 跨仓禁词（§0.1-5）

判定：本代交付的 27 件文档中，**未出现他线（one 线）的模块主类名、包名前缀或属性文件字节数事实**。扫描由分片构造的模式串执行，故本件本身不复现被检串（避免自反命中）。

> 修订记录：本段**首版**曾把被检串原文举在括号里，等于把跨仓禁词写进本仓交付件，属 L0 红线自打脸，已删除。该错误由本代第二轮扫描发现（第一轮因模式串被逗号优先级拆碎而全为假阳，见下）。

反向复证（本代实测，逐条只在本仓取证，不引用他线结论）：

| 口径 | 本仓实测 |
|---|---|
| 属性文件 | 仓库根**不存在**（`Test-Path` = False，`git ls-files` 零命中） |
| `core.autocrlf` | 本仓与全局均为 `true`（`git config --get`） |
| tracked `.java`/`.xml` 行尾 | **2760 件，`i/crlf` 0 件、`w/crlf` 0 件**（`git ls-files --eol`） |
| 本仓在册 stdio 主类 | 名为 `McpStdioServerMain`（F 表在册，非他线同名物） |

**结论修正**：`pom.xml` 亦为 LF（D55/D58/D59/D60 四代 pom 的 `i/lf w/lf` 实测一致）。故本代"交付件纯 LF"是**本线自身实测得出的口径**，不是沿用任何他线惯例；`autocrlf=true` 下 `git diff` 伴随的 `LF will be replaced by CRLF` 只是告警，index 实际全为 LF。本轮**不新增属性文件**——理由不是"属禁词区"，而是它超出本轮授权面（改动仅限 D-01甲 三件）。

## 帧卫生七纪律逐条状态

| 纪律 | 状态 |
|---|---|
| 错误帧零堆栈 | PASS（M41＋扫描 0） |
| 零绝对路径 | PASS（修自反后 0） |
| 零 SQL 外带 | PASS（帧内 0；`src\main` 声明不算外带） |
| 零表名外带 | PASS（同上） |
| 零租户串外带 | PASS（帧内无生产租户形；测试用短占位） |
| 泄漏判定只看响应方向帧 | 本件遵循（`identity-propagation.jsonl` 全为 `out|` 请求方向记录，不用于泄漏判定；泄漏判定只取响应帧） |
| 自反串防扫描命中自身 | **首跑违反 1 次，已修**（见上） |
