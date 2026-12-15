# NOT RUN 台账（本代未执行项，不得读作通过）

口径：`PASS`＝已执行且通过（附日志）；`FAIL`＝已执行且失败（附实际错误）；`NOT RUN`＝未执行。空结果≠失败，编译通过≠功能正确。

| 编号 | 未执行项 | 原因 | 替代证据 | 影响 |
| --- | --- | --- | --- | --- |
| **N-D62-01** | 同名双投（`get_device_status` 两个实现体）在**真实模型侧**是否报错 | 需真实外呼（禁：`app.ai.mode=mock`、零联网纪律） | `S34` 实测装配层结果：合并 **8 枚、唯一名 7、2 个实现体、不抛** → 装配层**无去重**（DEF-D62-06） | 上游行为未知；不影响本轮"三面治理值一致"结论 |
| **N-D62-02** | `mvn -o help:effective-pom` 全量核对 | 未跑该目标（`dependency:tree` 已足够定位 MCP／Spring AI 版本） | `logs/D62/mvn-18-dep-tree.txt`（BUILD SUCCESS，含 1.1.8／0.18.3／0.9.0／6.2.19／10.1.55／2.21.4） | 低；版本敏感结论已以依赖树＋实跑双证 |
| **N-D62-03** | 真实模型 Tool Calling 端到端（模型自选工具→回执行） | 同 N-D62-01（凭据与外呼约束） | 反射调用真实私有装配点 `DeepSeekAiChatService#buildModelOptions(String)` 产 `DeepSeekChatOptions`（实码类名，非推断） | 中；模型侧只证到"装配选项已带 callbacks" |
| **N-D62-04** | MCP **资源面／prompt 面**运行时正向核验（4 枚资源在册、prompt 唯一 scene） | 本 boot profile 未开 `app.mcp.exposure.enabled` ＋ `.resources`／`.prompts` 双键闸（`McpResourceRegistrationConfiguration.java:47-51`／`McpPromptRegistrationConfiguration.java:46-50`） | `S35` 实测：`resources/list` → `-32601 Method not found`；`prompts/list` → 无响应（10 s 超时兜底，DEF-D62-07）；`initialize` `capabilities` 仅 `logging`＋`tools` | 中：**故本代不宣称"MCP 全能力面已核验"**，只宣称工具面（I10 已按此定性） |
| **N-D62-05** | 写面（`create_ticket_draft`）**正向落库**臂 | 需建业务表＋DDL 授权，越出 DEC-02（仅 `two_auth_principal` ＋ `two-fixture-` ＋ 当代清理） | `S32` 拒止臂 ＋ 原生三闸拒止 ＋ 真库探针（工单族表存在性计数 **0**、`two-fixture-` 表 **0**、`two_auth_principal` **0 行**） | 低（本代主题不含写面实装）；写面正确性留给后续代次 |
| **N-D62-06** | `tool-callback-converter=true` 的开态对照 | 键位在册禁改（§7），且开态属另一条装配路径 | `S15` 关态复证：内环 `ToolCallback → SyncToolSpecification` **零转换** | 低 |
| **N-D62-07** | stdio／SSE 传输形态对照 | SDK `ServerProtocol` 枚举实测仅 `{SSE,STREAMABLE,STATELESS}`；`mcp.subprocess.run` 点名的 `McpSubprocessRoundTripTest` 在 D62 **不存在** | `C05↔F15` 注释原文＋`C06↔F14` pom 现扫；D61 `ADR-D61-01` 已收敛为 STREAMABLE 单传输 | 低（前代已定性，本代不重复） |
| **N-D62-08** | `git commit` / `push` | 默认禁令 L1，未获授权 | HEAD 仍 `ee55359`；终态 porcelain 7 条全部在册（`git/head-before-after.md`） | 无（用户自行决定是否提交） |
| **N-D62-09** | 新增 `.gitattributes` 治理仓内 LF/CRLF 翻转 | 属仓库级配置变更，越出本轮授权；one 线同类件不跨线照抄 | 实测 `core.autocrlf=true` 且无 `.gitattributes`；`git diff` 告警原文已留证 | 中：后续任何 git 写操作会把 LF 件翻成 CRLF → 已列为待用户裁决 |

## 三条"看似未做、实则已做"的澄清

| 疑问 | 事实 |
| --- | --- |
| D62 骨架 `@Test`=0，是否复用了 D61 的测试？ | **否**。本代自建 6 测试类＋2 支撑类（`C02↔F02` 实扫骨架 `@Test`=0；禁称"复用 D61 的 138 例"） |
| 未起容器是否就无真链路？ | **否**。默认跑的 95 例（M16＋N23＋X23＋E15＋Z18，终版全量 104 例含 boot 9 臂）走真实 `ToolInvokeService`／`ToolCatalog`／真实 mapper；仅设备端口与模型出口受控 |
| boot 曾失败是否为业务缺陷？ | **否**。mvn-13→16 四轮失败根因全在测试侧（profile 覆盖、`readOnlyHint` 断言写反、非法字段 `status`、HTTP 拒绝态 `data=null` NPE），改判据后 8/8→9/9 全绿 |
