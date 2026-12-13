# D60｜boot 容器态 × 真库身份臂（K5-boot-realdb）

DEC-04② 用户授权本轮补做。执行件 `D60/D60_MCP_IAATB/src/test/java/com/zl/d60/mcp/McpBootIdentityTest.java`。

## 一、结果

- 命令：`mvn -o -q test -Dtest=McpBootIdentityTest`（`$env:D60_BOOT_RUN=true`）
- 轮次：mvn-25（1 失败，见 §四）→ mvn-26 全绿
- surefire：`tests=10 failures=0 errors=0 skipped=0 time=25.936s`（`target/surefire-reports/TEST-com.zl.d60.mcp.McpBootIdentityTest.xml`）
- 判定：**PASS（K5-boot-realdb 口径）**

## 二、基座形制

沿用 D59 `McpClientBootTest`（S147 在册唯一可行形）并做真库差异化：

| 项 | D59 S147 | 本代 K5-boot-realdb |
| --- | --- | --- |
| profiles | `tool`＋`mcpclient` | 同 |
| 端口 | `DEFINED_PORT` 9090 | 同（`RANDOM_PORT` 的鸡生蛋不可行为前代在册） |
| 垫块 | 知识链三 service ＋ 端口 ＋ **stub `PrincipalRepository`** | 知识链三 service ＋ 端口，**不桩 `PrincipalRepository`** |
| 身份来源 | 静态 token 直入替身仓储 | 真库 `two_auth_principal` 夹具行（`two-fixture-` 前缀） |
| 结论口径 | K5-boot（接线） | K5-boot-**realdb**（接线＋判定） |

零 pom 改动：门控用 `@EnabledIfEnvironmentVariable(named="D60_BOOT_RUN")`。依据 `pom.xml:254-260` 实测，surefire 只桥接 `spring.profiles.active`／`D60_E2E_RUN`／`D60_E2E_DRILL`／`mcp.subprocess.run`／`pdfbox.fontcache`／`app.ai.*` 六类键，新增 `-D` 键不进 fork JVM；`<environmentVariables>` 机制已在册（`AI_MODE`），故环境变量是零 pom 的正解。

## 三、逐例结论

| 例 | 断言 | 结果 | 闭合项 |
| --- | --- | --- | --- |
| bt01 | client 在场、`McpSyncServer` 恰 1 枚、bundle 非空、`clientCount≥1` | PASS | §15-8 装配格 |
| bt02 | 真实 HTTP 自环后 `visibleToolNames()=={get_device_status}` | PASS | **§15-6 真实 `tools/list` 帧、N2** |
| bt03 | 六枚写面不在运行期可见集；回调表零写面 | PASS | §15-6 三面零命中复证 |
| bt04 | HTTP 面 `Bearer two-fixture-tk-user-a` → 台账 `actorUserId=two-fixture-user-a`／`tenantId`／`role=USER` 逐字等值 | PASS | **R1-a（容器×真库）** |
| bt05 | MCP 面（服务账号回落臂）→ 台账 `actorUserId=two-fixture-service-account`，且 ≠ bt04 主体 | PASS | **R1-a 可区分对照** |
| bt06 | 无 `Authorization` 裸 `POST /api/v1/mcp` → `AUTH_REQUIRED`／4001 | PASS | 见 §五在册新发现 |
| bt07 | args 夹带 `userId` 自报身份 → 闭集拒（`TOOL_ARGS_UNKNOWN_FIELD`/`INVALID`），回显零命中注入值 | PASS | 越权防线容器态 |
| bt08 | 本例自发的 POST 落进 `logs/D60/D60-access.log` 增量：含 `/api/v1/tools/invoke`、零 token 原文、零 token 摘要、`Authorization` 已脱敏、正文含设备事实 | PASS | **N4／S15 第三源** |
| bt09 | 真实往返结果帧零堆栈、零 `jdbc` 字样、零夹具身份串 | PASS | 帧卫生 |
| bt10 | `refresh()`×2 后运行期可见集不变；`generation≥0` | PASS | §15-6 幂等 |

台账实测：`target/d60-boot-ledger.jsonl` 5 行，`actorUserId` 恰出现两值（`two-fixture-user-a`／`two-fixture-service-account`）——同一工具 `get_device_status` 的两种身份可区分，R1-a 成立。

## 四、首轮唯一失败（测试代码缺陷，非产品缺陷）

mvn-25：`accessLogThirdSource:250 新帧未含工具调用路径 expected true but was false`。

根因：JUnit 5 默认方法顺序**不保证源码声明顺序**，bt08 先于 bt04/bt05 执行，其"读增量"窗口内还没有任何工具调用帧。修法：改为**臂内自给**——bt08 自己发一次 `POST /api/v1/tools/invoke`，以发送前的文件字节数为基线读增量，不再依赖任何兄弟例的副作用。

在册教训：凡"读共享资源增量"的断言必须在例内自造触发源，禁止假设执行顺序。

## 五、本臂新增在册发现

1. **`/api/v1/mcp` 在 `app.access.enabled=true` 时受全局身份门禁覆盖**（bt06）。此前威胁模型的 T-D60-01 表述须限定条件：无鉴权态成立于总闸关闭（默认 yml `access.enabled=false`）；开闸后保护面覆盖 mcp 端点。保护面范围取决于 `protected-path-patterns=[/api/v1/*]` 的 Servlet 匹配语义（一级通配实为任意深度，前代在册）。
2. **访问日志三清单实测**（`AccessLogProperties`）：`sensitiveHeaders` **7 枚**、`sensitiveFields` **15 枚**、`sensitiveExactFields` **6 枚**；本代此前口径"13 枚"为**计数错误**，已作废。因 `authorization` 在 headers 清单内，凭据头值本身被脱敏；残余风险收窄为**响应正文含设备事实入日志**（bt08 同时证明正文确有设备字段）。
3. **JVM 退出延迟**：mvn-26 后 surefire 报 `The exit has elapsed 30 seconds after System.exit(0)` 并强杀 fork。成因是 MCP 客户端传输线程非守护；生产态由 `@Bean(destroyMethod="closeGracefully")` 收敛。此为测试基座现象，不计入产品缺陷，但影响 CI 时长。

## 六、边界（本臂不证明）

- 不证明真实模型外呼行为（本臂未调用 chat 链，零外呼）。
- 不证明 stdio 轨（S18，DEC-09 走乙案自建 harness）。
- 不证明 `Mcp-Session-Id` 不跨身份复用（M48，桩不回该头）。
- 不证明 `tool-callback-converter=true` 的开态反证（N6，需另起 context，见 `not-run.md` 修订）。