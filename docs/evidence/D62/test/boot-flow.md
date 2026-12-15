# B／D 族｜真容器真传输启动与流程臂（boot-flow）

件：`src/test/java/com/zl/d62/mcp/McpTransportCallFlowTest.java`（终版 29171 B／**552 行**）
实跑：`logs/D62/mvn-32-test-boot-s35.txt` 单类 9 臂全绿；终版全量 `logs/D62/mvn-34-final-with-boot.txt` → `Tests run: 104, F 0, E 0, Skipped: 0`（本族 9 臂／34.19 s）
门控：`@EnabledIfEnvironmentVariable(named="D62_BOOT_RUN", matches="true")`——不置该变量则整族 skip（默认回归即 9 skip，终版见 `logs/D62/mvn-33-final-default.txt`（104／9 skip））。

## 1. 逐臂台账（9 臂）

| 臂 | @DisplayName | 判据要点 | 结果 | 帧／证据 |
| --- | --- | --- | --- | --- |
| S26 | 真传输 `tools/list` 恰外显 6 枚只读工具，写面不可见 | 枚数＝6 且名单等于 `EXPOSED_TOOLS`；`create_ticket_draft` 不在册 | **PASS** | `demo/frames/03-tools-list.json` |
| S27 | 无 Bearer 的 MCP 帧被身份闸拒于**传输层** | HTTP **401**（非 200＋业务 DENIED）＋`-32001 AUTH_REQUIRED`；不进 handler | **PASS** | `04-no-bearer-reject.json`（100 B） |
| S28 | 同一身份同一请求（USER＋`query_ticket`）两面同码 | MCP `status=DENIED/TOOL_DENIED_ROLE` ＝ 原生 `code=4001, msg="TOOL_DENIED_ROLE: …"` | **PASS** | `05-crossface-user-query-ticket.json` |
| S29 | 管理员正向：键集差与共有键等值 | HTTP `data` 恒 11 键 vs MCP 恒 6 键；共有键（`toolName/status/reasonCode/items/totalCount`）等值 | **PASS** | `06-crossface-admin-device-status.json` |
| S30 | 越权设备轴（USER 读非本人 scope） | 两面同落 `TOOL_DENIED_SCOPE`（与"不存在"同型，KP4 无双标） | **PASS** | `07-scope-denial.json` |
| S31 | 帧内自证身份字段无效 | args 带 `userId/role` → 两面同落 `TOOL_ARGS_UNKNOWN_FIELD`（服务端身份唯一） | **PASS** | `08-self-declared-identity.json` |
| S32 | 写面名硬调 MCP | 协议层 `-32602 / Tool not found: create_ticket_draft`；**零库写**（对账见 `write-tool-arm.md`） | **PASS** | `09-write-tool-attempt.json` |
| S33 | 非法帧错误体取证（I9 必做） | 4xx ＋ 恰等于 `McpErrorBodySanitizingServlet.STABLE_ERROR_BODY`（**79 字符**）；无堆栈／类名／行号 | **PASS**（整改后） | `10-illegal-frame.json`；整改前 `verify/def-d62-01-…json`（11549 B） |
| S35 | 资源面／prompt 面暴露事实（I10） | `resources/list` → `-32601`；`prompts/list` → 无响应，10 s 客户端超时 | **PASS**（定性为在册未开面） | `11-resources-and-prompts.json` |

注：`S34`（同名双投四臂）落在 **N 族** `NativeToolCallingRegressionTest`——它只需真实装配点 `DeepSeekAiChatService#buildModelOptions(String)`，起容器反而引入凭据与外呼噪声。B／D 族合并计数 **9 臂**（任务书原建议 B≥10／D≥6 为配额口径，非硬门禁；差异记 Δ-D62-R1）。

## 2. 启动侧实测事实（排坑用）

1. **profile 覆盖陷阱**：`application-mcpclient.yml:8` 用**单值**写法声明 `spring.autoconfigure.exclude`，语义是**整体替换**主 `application.yml:14` 的列表 → DeepSeek 自动配置复活并抛 `API key must be set`。本轮按 D-11 甲**不改既有配置文件**，在 `@TestPropertySource` 一次补全两条排除（登记 DEF-D62-02）。
2. **数据源复用**：不自写 yml 解析取连接串（曾把 `jdbc:` 切坏）——直接 `@Autowired DataSource` 复用容器凭据路径，零凭据落地。
3. **`@Primary` 替身仅四处**：`EquipmentQueryPort`（确定性桩，使两面同数据）＋ `SimilarityRetrievalService`／`VectorReconciliationService`／`DocumentVectorIndexService`（避开向量外呼）。工具判定链无替身，全部真跑。
4. **HTTP 拒绝态第三种形制**（本代新测）：原生面 OK／EMPTY → `data` 恒 11 键且**无 `message`**；拒绝 → `data=null`＋`code=4001`＋`msg="机器码: 枚举中文描述"`。测试侧以 `NativeCall` record 分流取值，禁止直接断言 `data` 字段存在。
5. **台账路径代次残留**：`application-tool.yml` 的 `ledger-path` 仍指 D61 目录，本代在测试属性显式改写为 `target/d62-boot-ledger.jsonl`（登记于残留清单 `C08/C09↔F17/F19`）。
6. **端口占用**：`DEFINED_PORT=9090`，跑前实测本机监听仅 nacos（8848/7848/8849/9848/8888），无冲突；本代跑毕无残留监听（`verify/hygiene.md`）。

## 3. 夹具 SQL 形制（原文摘录）

```java
String sql = "INSERT INTO two_auth_principal (token_sha256, user_id, tenant_id, dept_id,"
        + " device_scopes, role, enabled, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
// token_sha256 = AuthTokenHasher.sha256Hex(<two-fixture- 前缀明文夹具 token>)
// user_id / tenant_id / dept_id 全部带 two-fixture- 前缀；enabled=1；expires_at=NULL
// 清理：DELETE FROM two_auth_principal WHERE user_id LIKE 'two-fixture-%'（@BeforeAll 与 @AfterAll 各一次）
```

授权边界（DEC-02 跨代沿用）：仅 `two_auth_principal` 一张表 ＋ `two-fixture-` 前缀合成数据 ＋ 当代清理；不碰任何既有业务表。实测终态见 `verify/db-probe.md`。
