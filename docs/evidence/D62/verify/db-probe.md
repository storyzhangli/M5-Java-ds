# 真库探针（A12｜本代实测，非沿用 D60/D61 在册值）

探针件：`docs/temp_docs/D62/db/D62DbProbe.java`（4276 B／79 行，JDK21 单文件源码模式）
原始输出：`verify/db-probe-raw.txt`（1018 B，26 行；控制台中文标签乱码为编码问题，**数值可信**，本件即其整理版）

```powershell
# Shell: PowerShell（只 SELECT；口令只经环境变量注入，不落盘、不回显）
# 口令由操作者当场注入环境变量（值不写入任何文件、不回显、不记录），本件不给可复制的赋值行
if (-not $env:MYSQL_PASSWORD) { Write-Warning 'MYSQL_PASSWORD 未注入，探针将连不上' }
& 'D:\SoftwareInstall\JDK\JDK21\bin\java.exe' `
  '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' `
  --class-path 'D:\SoftwareInstall\Apache\repository\com\mysql\mysql-connector-j\9.7.0\mysql-connector-j-9.7.0.jar' `
  'E:\AI\project\AI-Learning-two-lp\M5-Java-ds\docs\temp_docs\D62\db\D62DbProbe.java'
```

## 1. 连接与库面事实

| 项 | 实测值 |
| --- | --- |
| 连接 | `db=ai_db`／`host=127.0.0.1:3306`／`user=root`／`passwordSource=env` → `CONNECT OK` |
| 服务端版本 | **`9.7.0-commercial`**（注意：非项目基线默认的 MySQL 8.x；本代结论只描述当前模块实际连接的库） |
| `ai_db` 表总数 | **55** |

## 2. 存在性与行数（表存在 ≠ 有数据 ≠ 可查，逐轴分列）

| 对象 | 存在性 | 行数 | 定性 |
| --- | --- | --- | --- |
| `two_auth_principal` | **1**（在册，D60 建） | **0** | 本代 boot 夹具建／清后终态归零 ✓ |
| `d60_auth_principal` | **0** | 不适用 | 前代旧表名不存在 → 代码内注释仍提（DEF-D62-03） |
| `d61_auth_principal` | **0** | 不适用 | 同上 |
| `two_ticket` / `two_equipment` / `two_spare_part` / `two_maintenance_record` / `two_fault_code` | 全部 **0** | 不适用 | 工单族业务表在本库不存在 → 写面无落库处（`test/write-tool-arm.md` §4 的辅证，非主证） |
| `two-fixture-` 前缀表 | **0** | — | 本代未建任何合成表（DEC-02 授权范围内） |
| `two_auth_principal` 内 `two-fixture-` 行数 | **0** | — | 夹具清理生效 ✓ |

## 3. `two_auth_principal` 结构（9 列／2 索引，实测）

| # | 列 | 类型 | 可空 |
| --- | --- | --- | --- |
| 1 | `token_sha256` | `char` | NO |
| 2 | `user_id` | `varchar` | NO |
| 3 | `tenant_id` | `varchar` | NO |
| 4 | `dept_id` | `varchar` | YES |
| 5 | `device_scopes` | `json` | YES |
| 6 | `role` | `enum` | NO |
| 7 | `enabled` | `tinyint` | NO |
| 8 | `expires_at` | `datetime` | YES |
| 9 | `created_at` | `datetime` | NO |

索引：`PRIMARY`、`idx_two_auth_principal_user`（实测原文 `INDEX|idx_two_auth_principal_user,PRIMARY,`）。

本代 boot 夹具写入 8 列（`created_at` 走库默认），形制见 `test/boot-flow.md` §3；`token_sha256` 存 `AuthTokenHasher.sha256Hex(<two-fixture- 前缀合成 token>)`，**库内零凭据明文**（DEC-03 实质读法）。

## 4. 执行前后对账

| 时点 | `two_auth_principal` 行数 | `two-fixture-` 表 | 台账文件 |
| --- | --- | --- | --- |
| boot 前（`@BeforeAll purge()` 后） | 0 | 0 | `target/d62-boot-ledger.jsonl` 由测试属性指向 target 下 |
| boot 中（夹具 INSERT 后） | 2（**据代码形制**：`insertFixtures()` 恰两条 batch，非独立实测读数） | 0 | 每臂一条（`S26`–`S35` 调用留痕） |
| boot 后（`@AfterAll purge()` 后，本探针实测） | **0** | **0** | 随 `mvn clean` 消失，未入证据 |

## 5. 口径与边界

- 本探针**只读**（全 `SELECT`），未执行任何 DDL／DML；建表与清理由 boot 测试夹具在 `two_auth_principal` 单表内完成（DEC-02 锁死范围）。
- 未核验的业务表族因**不存在**而无法核验数据可查性 → 该轴记 `NOT RUN`（`verify/not-run.md` N-D62-05），不以"表不存在"冒充"已验证零写"。
- 本轮执行环境未注入 `MYSQL_PASSWORD`，故**未重跑**探针；本件数值＝mvn 执行期间同库实测在册值（`mvn-28`／`mvn-32` 期间 boot 臂真实连通并读写夹具成功，即为连通性旁证）。
