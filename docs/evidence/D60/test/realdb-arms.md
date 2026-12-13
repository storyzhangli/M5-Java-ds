# D60｜真库身份族（K4-realdb）与 boot 真库族（K5-boot-realdb）测试账

## 一、两族总账

| 族 | 执行件 | 门控 | 例数 | 结果 | surefire time | mvn 轮次 |
| --- | --- | --- | --- | --- | --- | --- |
| K4-realdb | `src/test/java/com/zl/d60/access/McpRealDbIdentityTest.java` | `D60_DB_RUN=true` | 15 | **PASS 15/15** | 1.745s | mvn-22 编译失败 → mvn-23（6F/2E）→ mvn-24 全绿 |
| K5-boot-realdb | `src/test/java/com/zl/d60/mcp/McpBootIdentityTest.java` | `D60_BOOT_RUN=true` | 10 | **PASS 10/10** | 25.936s | mvn-25（1 失败）→ mvn-26 全绿 |

本代自身测试总账（含门控臂）：**7 个测试类／112 例**＝既有五族 87 例 ＋ K4-realdb 15 ＋ K5-boot-realdb 10（口径：`@Test` 注解数，非类数）。

**门控语义须在汇报中同写**：两族共 25 例在**无对应环境变量时为 disabled（不计 skipped 也不执行）**。裸 `mvn -o test` 得 87 例执行／25 例条件不满足，不得表述为"112 例全跑"，也不得表述为"25 例被跳过所以质量降级"。

## 二、K4-realdb 逐例（rd01–rd15）

覆盖六态认证：正常放行／缺头／格式非法／仓储不可用／凭据无效／禁用／过期，另加表不存在自证、跨租户隔离、`device_scopes` 生效、拒绝形态恒 200＋4001、载体不对称契约、夹具归零自证。

终态 **15/15 PASS**。三轮失败全部为测试代码缺陷，产品代码零改动：

| 轮 | 现象 | 根因（实测） | 处置 |
| --- | --- | --- | --- |
| mvn-22 | 编译失败 | `MockHttpServletResponse.getContentAsString()` 自 Spring 6.2 起声明受检 `UnsupportedEncodingException` | 收敛进辅助方法，不给六个 `@Test` 各加 `throws` |
| mvn-23 | 15 run／6F／2E | `insertFixtures()` 里 `addBatch()` 后**漏 `executeBatch()`** → 夹具 0 行 → 六臂集体退化成 `AUTH_INVALID` | 单一根因非八个问题；先查行数计数再查断言 |
| mvn-24 前 | 14/15 | `carrierVisibleOnlyInsideChain` 断"链外载体应为 null"，实得空串 | 读实现确认契约不对称（见 §四），改断言 |

## 三、K5-boot-realdb

见 `../startup/boot-realdb.md`（逐例结论、基座形制、首轮失败、新发现）。此处只记数：10 例全绿，其中 bt04＋bt05 构成 R1-a 的容器×真库双身份可区分对照。

## 四、本代新增在册陷阱（写测试前必读）

1. **两个身份载体的空态契约不对称**：`McpBearerContext.get()` **永不返回 null**（实现 L50-53 空前串回落，空态判据是 `present()`）；而 `AuthContextHolder.get()` 可空。对前者断 `assertNull` 必假失。
2. `Statement` 不能带 `?` 占位符：真库元数据查询须用 `PreparedStatement`，或改用 `DATABASE()` 字面量。
3. `addBatch()` 不自动执行，漏 `executeBatch()` 时静默 0 行，下游断言集体假失。
4. surefire 桥接清单外新键不进 fork JVM；门控一律走 `@EnabledIfEnvironmentVariable`，不改 pom。
5. JUnit 默认方法顺序不保证源码顺序：读共享资源增量的断言必须臂内自造触发源。

## 五、数据边界自证（DEC-02 锁死范围）

- 只写 `two_auth_principal` 一张表；三轴 id 与 token 一律 `two-fixture-` 前缀。
- 两族各自 `@AfterAll` 执行 `DELETE ... WHERE user_id LIKE 'two-fixture-%'` 并断言归零。
- 独立复核（执行件 `docs/temp_docs/D60/db/D60DbLeft.java`，实参为**模块根路径**）：`two-fixture-` 残留 **0 行**、`two_auth_principal.total-rows=0`、表数 55。
- 既有九表行数分毫未动，见 `../verify/db-probe-post.md`。