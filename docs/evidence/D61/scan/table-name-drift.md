# D61 表名口径漂移现扫（A5）

> 统计口径：**源面**＝`E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D61` 下 `*.java,*.yml,*.sql,*.json,*.md,*.xml`，**剔除 `target\` 构建副本**（源面文件基数 **498** 件）。含构建副本时口径为 11 次／9 文件（`two_auth_principal` 15 次／9 文件），本件以源面为准并双列，避免"同一文件两份副本"虚增。
> 命令：`Get-ChildItem -Recurse -Include … | Where FullName -notmatch '\\target\\' | Select-String -SimpleMatch`（结果逐行见 §1，未手抄）
> 真库复证：`verify\db-probe.md`（`two_auth_principal` exists=**true**／rows=0／queryable=PASS；`d61_auth_principal` exists=**false**）

## 1. 现扫结果（逐行，含行号）

### `d61_auth_principal`：7 次／6 文件（真库不存在）

| 位置 | 性质 |
|---|---|
| `src\main\java\com\zl\d61\access\AuthPrincipal.java:9` | Javadoc/注释口径 |
| `src\main\java\com\zl\d61\access\AuthTokenHasher.java:9` | Javadoc/注释口径 |
| `src\main\resources\tool-catalog\permission-side-effect-matrix.json:234` | **在册权限副作用矩阵**（前代封闭契约文件） |
| `src\main\resources\tool-catalog\permission-side-effect-matrix.json:239` | 同上（同行并现 `two_auth_principal`，即**同文件自相矛盾**点） |
| `src\main\resources\application.yml:415` | 配置注释口径 |
| `src\test\java\com\zl\d61\mcp\McpErrorSurfaceTest.java:51` | **禁词断言**（属"错误输出不得外泄表名"的正向用法，非口径误用） |
| `src\test\resources\application-e2e.yml:4` | 注释称夹具表由 `temp_docs/D61/ddl` 先建后 INSERT——**该目录本代不存在**（见 §3） |

### `two_auth_principal`：10 次／7 文件（真库存在，rows=0）

| 位置 | 性质 |
|---|---|
| `src\main\java\com\zl\d61\access\PrincipalRepository.java:22` | **实际 SQL 使用点** |
| `src\main\java\com\zl\d61\tool\config\ToolBudgetPolicy.java:28` | 注释口径 |
| `src\main\resources\db\schema-two-auth-principal.sql:2/4/34/45` | 建表源（4 处） |
| `src\main\resources\tool-catalog\permission-side-effect-matrix.json:239` | 与上表同文件并存 |
| `src\test\java\com\zl\d61\access\AuthContextFilterRejectSplitTest.java:243` | 断言用（表名属禁词面） |
| `src\test\java\com\zl\d61\mcp\McpErrorSurfaceTest.java:51` | 禁词断言 |
| `src\test\java\com\zl\d61\mcp\McpIllegalFrameInjectionTest.java:199` | 禁词断言 |

### `d60_auth_principal`：1 次／1 文件（真库不存在）

| 位置 | 性质 |
|---|---|
| `src\main\resources\db\schema-two-auth-principal.sql:4` | **前代在册未列的新分裂点**：本代建表源文件内残留前代表名 |

## 2. 分类与影响

| 类别 | 命中 | 影响 | 是否需改 |
|---|---|---|---|
| A **实际 SQL 使用** | `PrincipalRepository.java:22`（`two_auth_principal`）1 处 | 运行期真实访问对象＝`two_auth_principal` ✓ 与真库一致，**功能无误** | 否 |
| B **文档/配置注释口径** | `AuthPrincipal.java:9`、`AuthTokenHasher.java:9`、`ToolBudgetPolicy.java:28`、`application.yml:415`、`application-e2e.yml:4` | 读者按 `d61_auth_principal` 写 SQL 会命中**不存在**对象（exists=false） | **D-06 甲：只登记不改** |
| C **封闭契约文件内并存** | `permission-side-effect-matrix.json:234/239/239` | 同文件两个表名并存，口径自相矛盾；该文件属 §3.2 **未授权改动面** | 只登记（D-12 甲 DEF-D61-06） |
| D **禁词断言（正向用法）** | 三个测试类共 3 处 | 无风险，属"错误输出不得含表名"的必要断言；扫描时勿误判为泄漏 | 否 |
| E **建表源内前代残留** | `schema-two-auth-principal.sql:4` | 与 B 类同源问题，前代在册未列 | 只登记 |

## 3. 附带发现

1. `application-e2e.yml:4` 声称夹具由 `docs\temp_docs\D61\ddl` 脚本建立——**该目录不存在**（DDL 属 §3.2 未授权，本代未建）。→ 已在 `verify\adjudication-pending.md` A-6 登记。
2. `target\classes\**` 与 `target\test-classes\**` 为构建副本，命中随源面变化，**不作为口径证据**（首次统计曾误含，已按双口径列明）。

## 4. 复扫命令

```powershell
$R = "E:\AI\project\AI-Learning-two-lp\M5-Java-ds"
$src = Get-ChildItem "$R\D61" -Recurse -File -Include *.java,*.yml,*.sql,*.json,*.md,*.xml |
       Where-Object { $_.FullName -notmatch '\\target\\' }
foreach ($n in 'd61_auth_principal','two_auth_principal','d60_auth_principal') {
  $h = $src | Select-String -Pattern $n -SimpleMatch
  "{0}: {1} 次 / {2} 文件" -f $n, ($h | Measure-Object).Count, ($h | Select-Object -Unique Path).Count
  $h | ForEach-Object { "  {0}:{1}" -f $_.Path.Replace("$R\D61\D61_MCP_FATT\",''), $_.LineNumber }
}
```
