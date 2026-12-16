# 裁决登记（DEC-D63-01 … 14）

- 登记日期：2026-12-16｜依据件：`docs/temp_docs/D63/D63-项目迭代任务书Prompt-MCP 阶段验收.md` §14（L243-260）
- 用户原话（本轮消息，逐字）：
  > DEC-01 甲／DEC-02 甲／DEC-03 甲／DEC-04 乙／DEC-05 乙／DEC-06 乙／DEC-07 甲／DEC-08 甲／
  > DEC-09 乙／DEC-10 乙／DEC-11 甲／DEC-12 乙／DEC-13 乙／DEC-14 甲
- 另两条同时生效的用户口径（原话）：
  > 「§14 的裁决：全部走推荐；项目迭代时，读取分析落盘的迭代书与扫描件，进行 D63 项目迭代」
  > 「所有的临时脚本、文本文件…**不要自动删除，交给用户自己决定是否删除**」
- 冲突处理：DEC-04/05/06/09/10/12/13 的"乙"与"全部走推荐"并存时，**以逐项字母为准**（更具体、更新），
  按 AGENTS §0.2 记入下表"采法"列，不因"推荐案"字样回退。

## 一、逐条登记

| 编号 | 议题 | 采法 | 实施 | 证据锚 | 状态 |
| --- | --- | --- | --- | --- | --- |
| DEC-01 | v1–v5 序列命名与映射 | **甲** | 里程碑采能力五段制，并声明"回溯指派" | `milestone/mcp-v5-milestone.md` §一 | 已执行 |
| DEC-02 | Q01 profile 单值 exclude | **甲** | `application-mcpclient.yml` 改列表并同列两枚排除 | 该件 L7-12（2277B／43 行）；boot 轮无 DeepSeek 回流异常（`mvn-23`） | 已执行 |
| DEC-03 | Q02 表名注释 6 处 | **甲** | 改 4 处（java 注释 2＋主 yml 1＋e2e profile 1），matrix 2 处仅登记 | `AuthPrincipal.java:7`、`AuthTokenHasher.java:9`、`application.yml:415`、`application-e2e.yml:4`；matrix `:234/:239` 登记 DEF-D63-04（强度已按"命名迁移待办"语义下调） | 已执行 |
| DEC-04 | Q03 日志落点 | **乙**（授权改 logback 两行，非仅注入） | `logback-spring.xml` 的 `<file>` 与 `<fileNamePattern>` 两行（L27／L29）由 `D61/D61-access.log` 改指 `D63/D63-access.log`（`LOG_HOME` 默认即仓内 `logs`，见该件 L11；该件现值 2022B／44 行） | `logs/D63/D63-access.log` 876522B（真容器实写）；G5 臂 | 已执行 |
| DEC-05 | Q04 账本落点 | **乙**（授权改 profile 两键） | `application-tool.yml` 的 `ledger-path`（L48）／`exec-record-path`（L66）→ D63 目录（该件现值 3088B／71 行） | `frames/53-ledger-tail.json`；G5 臂；主 yml 两键仍指 D61 → DEF-D63-05 | 部分执行（授权面内完成） |
| DEC-06 | 资源／prompt 面是否纳入 v5 开态验收 | **乙** | 采"开态语义纳入判据"：以 servlet 层能力键真值矩阵复证"声明即路由"，并在文档写明基线声明值不改 | `McpUndeclaredCapabilityTest` 42 例（含 `resource=true` 透传臂）；`frames/11-*`／`11b`／`11c` | 已执行（开态端到端 `NOT RUN`，见 §二） |
| DEC-07 | Q06 `resources/list` 沉默 | **甲**（动冻结件＋负向测试） | `McpErrorBodySanitizingServlet` 加未声明面显式 `-32601` 截击；清单迭代内刷新一次 | 该件 27824B／666 行，sha `9c47b0cf99192b2d…`；三面实测 7／5／5ms（原 10s 挂起消除）；三面方法集见 `:98-105`（资源面 5 枚、prompt 2 枚、completion 1 枚，合计 8 枚） | 已执行 |
| DEC-08 | 是否授权跑 boot 真双开（含真库） | **甲**（授权） | 同 JVM 分端口 9090／9091，profile `{tool,mcpclient}`，`D63_BOOT_RUN=true` | `mvn-23`：198／0F／0E／0skip；`startup/boot.md` | 已执行 |
| DEC-09 | 写面 `create_ticket_draft` 正向臂 | **乙**（开正向） | 新建 `McpV5WriteFaceBootTest`（9091，`allow-write=true`＋白名单＋非 prod），HTTP 面真落库＋重放幂等＋当代清理 | `frames/49/50/51/52/53/55-*`；`55-cleanup.json {"before":1,"after":0}`；白名单权威点为 Java 常量 `ToolCatalog.WRITE_ALLOWED_TOOLS`（L44） | 已执行 |
| DEC-10 | Q07 同名双投是否加去重闸 | **乙**（授权 provider 侧去重） | `DeepSeekAiChatService#dedupeByName`：双源并存才启用、保序首胜、单源零差异 | `NativeToolCallingRegressionTest` S34-a/a2/a3/b/c/d（N 族 25 例；合并点 `:180`） | 已执行 |
| DEC-11 | Q10 `spring.application.name` | **甲**（改 1 行＋复跑） | → `D63_SpringAI`；H6 臂复跑通过 | `application.yml:10`；`mvn-23` | 已执行 |
| DEC-12 | `.gitattributes`（N-D62-09 挂账） | **乙**（授权新增） | 仓根新建分类型 LF 声明（**不写** `* text=auto`） | `.gitattributes` 819B／24 行；G3/G4 臂 | 已执行 |
| DEC-13 | Δ-D62-A（title）／Δ-D62-R1（B/D 配额） | **乙**（本轮收口） | MCP 面两处 title 一律回落契约值；B/D 族按拆分臂回填 | `EquipmentStatusMcpTool.java:100-102/:111`；`frames/03-tools-list.json`（7161B，六枚 title 与契约逐字全等）；B/D 24 例 | 已执行 |
| DEC-14 | 测试规模档位 | **甲**（≥61 臂／≥110 例） | 现测 **146 注解臂／198 执行例**（口径见 §三） | `scan/a4-post-execution-rescan.md` §8 | 超额达标 |

## 二、DEC-06 乙 的边界（必须如实限定，不得写成"开态已验收"）

1. 用户授权的是"**纳入验收判据**"。本轮以两层实现：
   - 容器层真值矩阵：三能力键 × 方法族 × 声明态的 42 例组合（`McpUndeclaredCapabilityTest`），
     证明"能力声明为真即透传 SDK、为假即 `-32601`"，且透传臂真实走通（`11b-notify-passthrough.json`）。
   - 装配层静态对账：`McpResourceRegistrationConfiguration`（236 行）／
     `McpPromptRegistrationConfiguration`（127 行）在 `app.mcp.exposure.*=false` 下**不注册 bean**。
2. **未做**：把主 yml `L58-59/L61` 的 `capabilities.resource/prompt/completion` 与
   `L457-458` 的 `app.mcp.exposure.{resources,prompts}` 真改为 `true` 后跑端到端
   `resources/list`／`prompts/list`／`resources/read` 取真帧。
   （更正记录：本件上一轮曾误写"键在 yml 不存在、须新增键"——原因是按**点号全名**字面搜 yml，
   而 yml 是嵌套缩进写法，属假阴性；现按实盘键位更正为"改现有键即可"。）
   该改动仍属 L1 基线声明值变更，为独立授权项，故记 `NOT RUN`（见 `verify/not-run.md` N1）。
3. 因此里程碑件的表述是"未声明面行为已闭合、开态路由语义已复证、开态端到端未验"，不作"全量验收"结论。

## 三、统计口径（随数字给出）

| 口径 | 数值 | 计算方式 |
| --- | --- | --- |
| 测试注解臂 | 146 | `src/test/java` 下 `@Test` 137＋`@ParameterizedTest` 9 声明行现扫 |
| 执行例数 | 198 | surefire 汇总行（`mvn-23`），含参数化展开 52 例 |
| 测试类 | 11 个 `*Test.java` ＋ 2 支撑类 | 文件名匹配 `*Test.java`；`McpTestHarness.java`（47 行）与 `ToolSurfaceFixture.java`（337 行）不计入跑批 |
| skip | 默认轮 31＝24（B/D）＋7（C） | 全部由 `@EnabledIfEnvironmentVariable(D63_BOOT_RUN)` 产生 |
| mvn 轮次 | 27 轮 | `logs/D63` 现扫 `mvn-*.txt` 文件数（另有 `D63-access.log`）；终局回归为 mvn-23／24，mvn-25／26／27 为归一、终稿与末次回填后的守卫复跑 |
