# D60 A4｜真库一次连接取证

方式：`mysql` CLI **不在 PATH**（`mysql`／`mysqlsh` 均无），改用 JDK 21 单文件源码模式（`java Xxx.java`）经本地仓 `mysql-connector-j-9.7.0` 直连。探针件：`docs\temp_docs\D60\db\D60DbProbe.java`、`D60DbProbe2.java`（**只 SELECT，不打印口令，不建表**）。

数据源取值口径：仅 `application.yml` 冒号后默认值与环境变量 `MYSQL_PASSWORD`；口令未写入任何文件。

## 实测结果

| 项 | 值 |
|---|---|
| 服务器版本 | **MySQL 9.7.0-commercial** |
| 库 | `ai_db` |
| `information_schema` 表数 | **54** |
| `two-fixture-` 前缀表 | 0 |
| 3306 监听 | 有 |

存在性逐项：

| 表 | 存在 |
|---|---|
| `d60_auth_principal` | **NO**（F13 真库口径成立） |
| `d59_auth_principal` | NO |
| `two_auth_principal` | NO |
| `d60_admin_audit` | **NO** |
| `two_spare_part_stock` | YES |
| `two_ticket_draft` | YES |
| `two_ticket_approval` | YES |
| `two_knowledge_document` | **NO** |

## 两个必须上报的发现

### 1. `ai_db` 是跨线共用库（任务书 D-05 假设被推翻）

库内已存在 **`d39`–`d44_auth_principal` 六枚同构历史表**（各 5 行）＋ **`one_auth_principal`**（8 行）。表名前缀分布：`one`=6、`d41..d44`=5、`sys`=5、`two`=5、`d40`=3、`knowledge`=3、`chat`=2、`document`=2、`prompt`=2、`vector`=2、`d39`=1、`idempotency`=1、`order`=1、`t`=1。

**后果**：D-05 乙案（建表）的爆炸半径远大于任务书假设——这不是本线独占库，任何误删/重命名的影响跨线。是否仍授权建表已单列进 `adjudication-pending.md`。

### 2. 凭据表命名存在在册冲突

`access\PrincipalRepository.java` 的 SQL 读 `FROM d60_auth_principal`（L33，8 列），而 `permission-side-effect-matrix.json` L239 逐字写着：

> 库存身份表命名迁移 d60_auth_principal→two_auth_principal（D-18 冻结：建 two_ 表代码读不到、建 d60_ 表违新规——单列 的 A8 授权项）

即**代码读的表名与在册命名裁决直接冲突**，且两条路都堵：建 `two_` 表代码读不到，建 `d60_` 表违新规。本代不建表、不改代码，交用户裁。

## 同构表结构（ASCII 部分，可入件）

```
token_sha256 char(64) PRIMARY KEY,
user_id varchar(64), tenant_id varchar(64), dept_id varchar(64),
device_scopes json,
role enum('USER','ADMIN') DEFAULT 'USER',
enabled tinyint(1) DEFAULT 1,
expires_at datetime NULL,
created_at datetime DEFAULT CURRENT_TIMESTAMP,
KEY idx_<gen>_principal_user(user_id)
```

`one_auth_principal` 差异：`device_scopes text`、`role varchar(16)`、`enabled tinyint DEFAULT 0`、collate `utf8mb4_0900_ai_ci`。

> **取证限制**：`SHOW CREATE TABLE` 经 `java.exe` 标准输出回传的中文注释是 **GBK 乱码**。故本件只采用 ASCII 结构部分，**禁把注释原文写入 UTF-8 证据件**（会污染编码并制造假事实）。

## 本步结论

`d60_auth_principal` 不存在 → 真库端到端认证臂 **BLOCKED**（非 FAIL、非 PASS）。本代身份测试一律走替身仓储（K1-stub），并在四码纪律下与真库臂严格分列。
