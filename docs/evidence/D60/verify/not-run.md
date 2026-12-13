# D60｜未验证项集中清单（§15-19）

四码纪律下，下列格**未执行**。任何"完成"表述均不含本节条目。

| # | 项 | 缺项原因 | 影响 | 建议处置 |
|---|---|---|---|---|
| N1 | 真库端到端认证（M53） | `d60_auth_principal` 实测不存在；建表属 L1 硬熔断且 `ai_db` 为**跨线共用库** | 无法证明真凭据链路；当前身份结论全部依赖替身仓储 | 需用户授权建表（并先裁命名冲突，见 `adjudication-pending.md`） |
| N2 | 容器启动态 MCP 面（M54、S1/S2/S3 的 `tools/list` 真实帧） | 未起 Spring 容器 | "模型可见集恰 1 枚"仅有静态证据，无运行期帧 | 下代补 boot 臂；D59 结论提示唯一可行形为 profile 去 tool 轨＋三枚 `@Primary` 垫块 |
| N3 | S18 stdio 面身份真空 | D59 基座三件（`McpPipeHarness`／`McpTestFixtures`／stdio server）未入 D60 骨架（F04），重建属 D-08 未做 | stdio 面结论空缺；但旁证存在：D58/D59 回归各 6 枚 stdio 臂为 skipped，说明该缺口自 D58 即在册 | 需用户确认是否本代重建（耗时较长） |
| N4 | S15 第三源（访问日志实际落盘） | 需 boot 产生新帧；在册日志件是历史帧 | 日志面泄漏**未判定**（不是"已证明安全"） | 与 N2 同批做 |
| N5 | `Mcp-Session-Id` 跨身份复用（M48） | 环回桩不回会话头，证据不足以定论 | "多用户就绪"只能声称**注头链成立**，不能声称会话面安全 | 需接真 server 或桩返回 `Mcp-Session-Id` 后重跑 |
| N6 | `tool-callback-converter=true` 的开态反证（A18） | 需 boot | 未实证"开＝内环 7 枚含写面全量投放 MCP 面"这一在册断言 | 与 N2 同批；注意该实验会临时改配置，须授权 |
| N7 | 守卫三值 `providerImplClasses`／`callbackBeanCount`／`mounted` | 需容器内 bean 计数 | 仅有配置值静态核对（五份 yml 逐字） | 与 N2 同批 |
| N8 | D60 全量 `mvn -o verify`（含打包/门禁全链） | 只跑到 `test` 阶段 | enforcer 已触发并通过，但下游插件未验 | 收口前可补一次 |
| N9 | 跨线 `two_knowledge_document` 相关面 | 该表实测不存在 | 与本轮需求无直接关系，登记以免下代误推 | 下代任务书澄清 |

## 明确不成立的"已完成"表述

- 不能写"真库身份链路已验证"（N1）。
- 不能写"运行期 tools/list 已验证"（N2）。
- 不能写"stdio 面已确认无风险"（N3）。
- 不能写"访问日志无泄漏"（N4）。
- 不能写"多用户会话隔离已验证"（N5）。
---

## 修订 R1：N 系列改判（追加，上文原状保留）

| 编号 | 原状态 | **本轮状态** | 说明 |
| --- | --- | --- | --- |
| **N1** 真库端到端认证（M53） | 阻塞：表不存在、建表属 L1 且 `ai_db` 跨线共用 | **闭合 → PASS（K4-realdb 15/15）** | DEC-01 建表 ＋ DEC-02 范围锁死后解除；结论仅覆盖 `two-fixture-` 合成数据，跑后残留 0 行 |
| **N2** 容器启动态 MCP 面／`tools/list` 真实帧 | 未起容器，"可见集恰 1 枚"仅静态 | **闭合 → PASS（K5-boot-realdb bt02/bt03/bt10）** | 运行期帧实测，"模型可见集恰 1 枚"由静态推断升为运行期实证 |
| **N4** S15 第三源（访问日志实际落盘） | 需 boot 产生新帧，在册件为历史帧 | **闭合 → PASS（bt08）** | 增量窗口内实测新帧；零凭据原文／零摘要；`Authorization` 头已脱敏；正文含设备事实（T-D60-09 残余成立） |
| **N3** `mvn -o verify` 全链 | NOT RUN | **NOT RUN**（不变） | 本轮未跑 verify 阶段，无新证据 |
| **N6** `tool-callback-converter=true` 开态反证 | NOT RUN，与 N2 同批 | **仍 NOT RUN** | boot 已可行，但该实验需**另起一个 context**（同 context 内无法翻转 profile 属性）；本轮未做，代价已降为一枚测试类 |
| **N7** 守卫三值（`providerImplClasses`／`callbackBeanCount`／`mounted`） | NOT RUN | **部分闭合**：bt01 实测 `McpSyncServer`=1 枚、bundle 非空、`clientCount≥1`；另两值未取 | 不宣称 N7 全闭 |
| **N8** 真实模型外呼 | NOT RUN | **NOT RUN**（有意为之） | boot 臂不调用 chat 链，零外呼是设计约束而非遗漏 |
| **N9** `two_knowledge_document` 不存在 | 在册事实 | **不变** | 未授权建第二张表（DEC-02 锁死范围） |

上文"不能写"清单第 19/22 行（禁写"真库身份链路已验证""访问日志无泄漏"）**继续有效但需限定**：真库链路已在合成夹具上验证（K4-realdb），生产凭据链路仍未验证；日志面已证凭据不入日志，而**设备事实确会入日志**（T-D60-09 成立，非"无泄漏"）。
