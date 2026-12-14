# D61 真连库探针（A4）——表存在／有数据／可查询三态分列

> 执行件：`docs\temp_docs\D61\D61DbProbe2.java`（复跑法见该文件头注释：先设 `D61_PROBE_{URL,USER,PASS}` 再 `java` 单文件执行）
> 原始输出：`docs\temp_docs\D61\db-probe-out.txt`（逐字引于 §2）
> 驱动：`D:\SoftwareInstall\Apache\repository\com\mysql\mysql-connector-j\9.7.0\mysql-connector-j-9.7.0.jar`；JDK `D:\SoftwareInstall\JDK\JDK21\bin\java.exe`（21.0.7）
> 授权边界：**只读**（`INFORMATION_SCHEMA` ＋ `SELECT` 计数），**零 DDL、零写入、零数据清理**；口令由探针脚本从 `application.yml` 现读 `${ENV:default}` 后注入环境变量，**不回显、不落盘**（本件不含任何凭据原文）。

## 1. 目的

任务书 §3.1 第 4 项（权限上下文）与前代在册表名口径需要**实库复证**：本代不凭文档断言"表存在"或"数据可查"（AGENTS §1.2／§1.4 三态分列）。

## 2. 原始输出（逐字）

```
PROBE_START
db=ai_db
connect=PASS serverVersion=9.7.0
table=two_auth_principal exists=true rows=0
table=d61_auth_principal exists=false n/a
table=d60_auth_principal exists=false n/a
queryable=PASS columns=token_sha256,user_id,tenant_id,dept_id,device_scopes,role,enabled,expires_at,created_at,
sampleRowPresent=false
tablesInSchema=55
PROBE_END
```

## 3. 结论（三态分列，禁混记）

| 对象 | 存在 | 有数据 | 可查询 | 判定 |
|---|---|---|---|---|
| `two_auth_principal` | **true** | **rows=0** | **PASS**（列结构 9 列取回） | 表在、结构可用、**无数据**；`sampleRowPresent=false` |
| `d61_auth_principal` | **false** | n/a（不存在，未计数） | n/a | 在册文档/配置使用的这个名字**在真库不存在** |
| `d60_auth_principal` | **false** | n/a | n/a | 前代名同样不存在 |
| schema 对象总数 | — | — | — | `tablesInSchema=55`（`INFORMATION_SCHEMA.TABLES` 现算，库 `ai_db`） |

9 列实测清单：`token_sha256, user_id, tenant_id, dept_id, device_scopes, role, enabled, expires_at, created_at`——与 `src\main\resources\db\schema-two-auth-principal.sql` 的建表定义可对齐（该件为 `two_auth_principal` 的建表源）。

**"建表成功不等于数据可查"在本代的体现**：`two_auth_principal` 存在且可查，但 **rows=0** ⇒ 任何依赖该表的权限正向用例必须在测试内自建合成数据（可识别前缀），不得假定真库有主体行。本代故障演练即采**桩 token**（`d61-*` 可识别前缀）而非真库行。

## 4. 存疑项（不作结论）

- `getDatabaseProductVersion()` 读数为 **9.7.0**，与所用**驱动版本**（`mysql-connector-j-9.7.0`）完全同值。该读数可能是服务端真实版本，也可能是驱动上报口径；本代**未以其他方式复证**（如 `SELECT VERSION()` 对账）→ 标注**存疑**，不写成"服务端为 MySQL 9.7.0"。

## 5. 与在册口径的冲突（登记，不改）

`d61_auth_principal` 在源面出现 **7 次／6 文件**（含 `application.yml:415`、`permission-side-effect-matrix.json:234/239`、`application-e2e.yml:4`）而真库不存在 → 详见 `scan\table-name-drift.md`，处置依 **D-06 甲＋D-12 甲：只登记不改**（改表名/DDL 属未授权）。

## 6. 复跑

```powershell
# 凭据来自 application.yml 的 ${ENV:default} 现读；口令不回显
$yml = Get-Content "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D61\D61_MCP_FATT\src\main\resources\application.yml" -Raw
# 按 D61DbProbe2.java 头注释解析 datasource url/username/password 后：
$env:D61_PROBE_URL='jdbc:mysql://<host>:<port>/ai_db?useSSL=false&serverTimezone=Asia/Shanghai'
$env:D61_PROBE_USER='<从 yml 现读>'
$env:D61_PROBE_PASS='<从 yml 现读>'
& 'D:\SoftwareInstall\JDK\JDK21\bin\java.exe' -cp 'D:\SoftwareInstall\Apache\repository\com\mysql\mysql-connector-j\9.7.0\mysql-connector-j-9.7.0.jar' `
  "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\temp_docs\D61\D61DbProbe2.java" *> "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\temp_docs\D61\db-probe-out.txt"
```
