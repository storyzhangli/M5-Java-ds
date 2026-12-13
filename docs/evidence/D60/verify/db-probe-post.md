# D60｜DEC-01 建表执行与库面前后对账

授权：DEC-01（建 `two_auth_principal` 一张 ＋ 改代码 1 行表名）；DEC-02（范围锁死：仅新建那一张表 ＋ `two-fixture-` 前缀合成数据 ＋ 当代清理，明确不碰任何既有表）。

## 一、环境实查

| 项 | 实测值 | 取证方式 |
| --- | --- | --- |
| MySQL | `9.7.0-commercial` | `SELECT VERSION()` |
| schema | `ai_db` | 连接串 |
| `application-local.yml` | **不存在** | 目录实查（F26 复证） |
| `MYSQL_PASSWORD` | 宿主环境**已设**（探针报 `password.source=env`） | 只报来源不报值 |
| `MYSQL_URL`／`MYSQL_USER` | 未设 → 取 `application.yml` 冒号后本机开发默认值 | 同上 |
| 表数（建表前） | **54** | `information_schema` 计数 |

取证纪律沿用本线在册口径：env 优先、缺失用 yml 冒号后默认值；凭据只在探针进程内解析，不经命令行，故不可能落入转录或本证据件。

## 二、为何 DDL 落 `src/main/resources/db/` 不会污染启动

探针实测 `application.yml` 对 `spring.sql.init`／`schema-locations`／`platform:`／`mode: always` **四项零命中** ⇒ Spring Boot 启动**不会自动执行** `db\*.sql`。故 DDL 文件入 `src\main\resources\db\` 仅作受控留痕与人工执行入口，零 boot 副作用。

## 三、建表件安全边界（文件头逐条自证）

`D60/D60_MCP_IAATB/src/main/resources/db/schema-two-auth-principal.sql`：

1. 仅 `CREATE TABLE IF NOT EXISTS`，**无** `DROP`／`ALTER`／`TRUNCATE`／`INSERT`；
2. 表名匹配 `^two_[a-z0-9_]+$`，**不含代际号**（对齐 D-08 甲案命名方向，且 `ToolBudgetPolicy.java:28` 早已按 `two_auth_principal` 写注释）；
3. collation 显式对齐既有表 `utf8mb4_0900_ai_ci`，防 1267 混排错误；
4. **合成数据一律不落 SQL 文件**——否则 token 的 SHA-256 会写进 `src`，与 DEC-03 定稿的"零凭据摘要"自相矛盾。夹具由测试运行时现插、现清。

## 四、执行与对账（DEC-05 乙案"落盘＋前后对账"）

执行件 `docs/temp_docs/D60/db/D60DbApply.java`（JDK 21 单文件源码模式 ＋ 本地仓 `mysql-connector-j-9.7.0`）。

首跑在列/索引查询处崩溃（误用 `Statement` 携带 `?` 占位符），但**崩前已记录 delta=1**；按"证据只追加"把首跑输出归档为 `apply-run1-created.txt`（1215 B）后复跑，复跑全量输出存 `apply-raw.txt`，不覆盖关键对账值。

| 项 | PRE | POST | 结论 |
| --- | --- | --- | --- |
| 表数 | 54 | **55** | delta=1，只多一张 |
| `two_auth_principal` 存在性 | 不存在 | 存在 | 建成 |
| 列数 | — | **9** | 形制见 §五 |
| 索引 | — | **2**（`PRIMARY(token_sha256)`＋`idx_two_auth_principal_user(user_id)`） | 形制见 §五 |
| `one_auth_principal` | 8 行 | 8 行 | same |
| `d39`／`d40`／`d41` | 5／4／4 | 5／4／4 | same |
| `d42` | 0 | 0 | same |
| `d43`／`d44` | 5／5 | 5／5 | same |
| `two_ticket_draft` | 0 | 0 | same |
| `two_spare_part_stock` | 0 | 0 | same |
| 探针终判 | — | `RESULT=CLEAN` | 九表分毫未动 |

测试跑完后的独立复核（`D60DbLeft.java`）：`two-fixture-` 残留 **0 行**、`two_auth_principal.total-rows=0`、表数仍 **55**。新表保留属 DEC-01 获批产物，不计残留。

## 五、新表形制（`SHOW CREATE` 归一）

| 列 | 类型 | 约束 |
| --- | --- | --- |
| `token_sha256` | `char(64)` | NOT NULL，主键 |
| `user_id` | `varchar(64)` | NOT NULL，二级索引 |
| `tenant_id` | `varchar(64)` | NOT NULL |
| `dept_id` | `varchar(64)` | NULL |
| `device_scopes` | `json` | NULL |
| `role` | `enum('USER','ADMIN')` | NOT NULL DEFAULT `USER` |
| `enabled` | `tinyint(1)` | NOT NULL DEFAULT 1 |
| `expires_at` | `datetime` | NULL |
| `created_at` | `datetime` | NOT NULL DEFAULT `CURRENT_TIMESTAMP` |

`ENGINE=InnoDB`／`CHARSET=utf8mb4`／`COLLATE=utf8mb4_0900_ai_ci`；建表后当前 **0 行**。

## 六、表名切换（DEC-01 的"改代码 1 行"）

`src/main/java/com/zl/d60/access/PrincipalRepository.java:22` 唯一锚点替换 `d60_auth_principal` → `two_auth_principal`：

- 切换前全仓引用普查：功能引用**仅此一处**；其余 6 处为注释／yml／matrix 资源（列 DEC-15 待点头，本轮**未顺手同步**）。
- 字节数 2780 → 2780（等长替换）；CR=0；无 BOM；SHA256 前缀 `dab5b59730d4` → `99f2b146b8bd`。
- 三件既有主源码指纹不变：`McpBearerContext` 3886 B `f4d92bd90cbe`／`AuthContextFilter` 4961 B `b4a4382f5c32`／`McpClientBridgeConfiguration` 8264 B `aec4b4986536`。

## 七、终账修正

本代原口径"**零 DDL**"（`d60-status.md` L5/L58/L111）在 DEC-01 授权后**不再成立**，终账改为：**DDL 1 次（获批，`CREATE TABLE IF NOT EXISTS`）＋ 获批 INSERT/DELETE 均在 `two-fixture-` 前缀合成数据范围内，已归零**。git 写 0、pom 改 0 不变。