# D60 A13｜S15 敏感字段三态矩阵（9 视图字段 ＋ 6 content 键）

三源定义与可达性（诚实标注，禁以两源冒充三源）：

| 源 | 本代是否取得 | 方式 |
|---|---|---|
| ① 响应帧（出帧） | **是** | `McpToolResultMapper` 真实映射后回读 JSON（K3-static） |
| ② JSONL 台账 | **是** | 真 `ToolCallLedger` 落临时文件后读回（K1-stub） |
| ③ 访问日志 | **否** | 需 boot 产生新帧；在册 `logs\D60\` 件对 10 项关键词全 0 命中，属历史帧 → **NOT RUN** |

## 视图 9 字段（`EquipmentStatusView`，本代实测组件数＝9）

| 字段 | 出帧 | 入台账 | 入日志 | 判定 |
|---|---|---|---|---|
| `deviceId` | **是**（`items` 原样透传） | 否（台账存 `argsSha256` 摘要，不存值） | NOT RUN | 业务数据，非敏感字段在册集内 |
| `deviceModel` | 是 | 否 | NOT RUN | 同上 |
| `deviceType` | 是 | 否 | NOT RUN | 同上 |
| `faultCode` | 是 | 否 | NOT RUN | 同上 |
| `currentState` | 是 | 否 | NOT RUN | 同上 |
| `onset` | 是 | 否 | NOT RUN | 同上 |
| `frequency` | 是 | 否 | NOT RUN | 同上 |
| `highRiskMentioned` | 是 | 否 | NOT RUN | 同上 |
| `observedSymptoms` | 是 | 否 | NOT RUN | 同上 |

> `McpToolResultMapper` 对 `items` 是**原样透传**（在册设计，非缺陷），因此"业务字段出帧"是预期行为。本件不为"扫得干净"而断言其缺席——那会掩盖真实数据流。

## content 6 键

| 键 | 出帧 | 入台账 | 入日志 | 判定 |
|---|---|---|---|---|
| `toolName` | 是 | 是 | NOT RUN | 无敏感 |
| `status` | 是 | 是 | NOT RUN | 无敏感 |
| `reasonCode` | 是 | 是 | NOT RUN | 无敏感（治理码，非凭据） |
| `message` | 是（稳定词封闭集） | 否 | NOT RUN | 词集 7＋1 枚，零堆栈零路径 |
| `items` | 是 | 否 | NOT RUN | 见上 |
| `totalCount` | 是 | 是 | NOT RUN | 无敏感 |

## 身份与凭据轴（这才是泄漏判据）

| 字段 | 出帧顶层 | 入台账 | 结论 |
|---|---|---|---|
| `userId` | **否**（断言化） | 是（`actorUserId`＝发起用户，属**设计要求**，见 R1-a） | 非泄漏：台账需可归因 |
| `tenantId` | 否 | 是（同上） | 同上 |
| `deptId` | 否 | 否 | — |
| `role` | 否 | 是 | 同上 |
| `Authorization` 头形态 | **否** | **否**（实测 `Bear`+`er` 拼接检索 0 命中） | 符合 KP6 |
| token 摘要值 | 否 | 否 | 符合"台账只写摘要列不写凭据" |

## 在册差异登记（D-04 相关）

`AccessLogProperties.sensitiveFields` 共 **13 枚，不含任何设备字段**；`excludePaths=["/error","/favicon.ico"]` ⇒ **`/api/v1/mcp` 全帧进访问日志**。二者叠加的后果已列 `threat-model.md` T-D60-09（P1）：一旦 boot 起来并产生含设备数据的帧，日志会原样落盘。本代未执行该臂，故为 NOT RUN 而非"已验证安全"。

`leakage` 位（§6.1）：本件所有格 **false**（源①②实测）；源③的 leakage **无法判定**，未以 false 冒充。
---

## 修订 R1（DEC-01～DEC-04 授权后本轮实测改判）

**本节为追加，上文原始读数与结论按"证据只追加"保留不改。**

1. **`sensitiveFields` 计数纠错：13 枚 → 实为 15 枚**。逐行读取 `logging/AccessLogProperties.java` L64-67 得 `password, passwd, pwd, token, secret, credential, apikey, api-key, authorization, cookie, idcard, id-card, bankcard, bank-card, cardno`（15 枚）。原 13 为漏数，**结论方向不变**：15 枚中无任何设备字段（`deviceId`/`deviceModel`/`faultCode`/`observedSymptoms` 均不命中）。
2. **访问日志实为三张独立清单**，此前只述其一：`sensitiveHeaders` **7 枚**（L59-61，含 `authorization`）、`sensitiveFields` **15 枚**（L64-67）、`sensitiveExactFields` **6 枚**（L73-75，含 `content`/`prompt`/`completion`）。`maskText="*****"`。
3. **`exclude-paths` 实测不含 `/api/v1/mcp` 与 `/api/v1/tools`**（`application.yml` L390-411 段扫描零命中）⇒ T-D60-09 前提成立。但风险须**收窄**：因 `authorization` 在 `sensitiveHeaders` 内，凭据头值本身已脱敏；残余是"响应正文含设备事实进访问日志"，boot 臂 bt08 已实测确证正文确有设备字段。**"设备事实入日志"由推断升为实测。**
4. **日志面由 NOT RUN 转 PASS（N4 闭合）**：S15 第三源在容器态实测到新帧（`logback-spring.xml` L11/L27 默认 `LOG_HOME=E:/AI/project/AI-Learning-two-lp/M5-Java-ds/logs`，落 `logs/D60/D60-access.log`）。零凭据原文、零凭据摘要。
5. **`ToolInvokeController` 定位补正**：真身在 `tool\web\` 包（此前引用缺 `.web.` 段）；L62 确为 `Result.fail(4001, reasonCode.code() + ": " + description)`，引用有效。**HTTP 面响应体实测 11 键**（原 8 键 ＋ `traceId`/`budgetUsed`/`budgetLimit`/`perTurn`），与 MCP 面 6 键**不同形**——两面键集不得互推。

证据：`../startup/boot-realdb.md`、`../test/realdb-arms.md`、`../verify/db-probe-post.md`。
