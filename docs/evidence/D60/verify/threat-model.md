# D60｜MCP 身份·权限·信任边界 威胁模型

列形依任务书 §6.2／R3-b｜日期 2026-12-13｜威胁编号 `T-D60-nn`，与在册 `T-P04/T-P10/T2/KP*` 交叉引用不重定义。

## 信任边界（六条，逐条给"谁能写、谁能读"）

| 边界 | 从 | 到 |  crossing 时的唯一合法载体 | 实测依据 |
|---|---|---|---|---|
| ① | 模型生成的 `arguments` | 服务端判定 | **不可信，一律不得作为身份输入** | M12–M19 全落 `TOOL_ARGS_UNKNOWN_FIELD` |
| ② | MCP client transport | HTTP 请求头 | `Authorization`（per-request 由 `transportContextProvider` 注入） | M45 真环回：同实例两用户 → 服务端实收两个不同头 |
| ③ | servlet 过滤器 | `ThreadLocal`（`AuthContextHolder`／`McpBearerContext`） | 仅 `AuthContextFilter` 单点建立，`finally` 必清 | M47 跨线程不继承；写入面 `set/restore` 实测包私有 |
| ④ | MCP server 工具回调 | `ToolInvokeService` | 同进程可信，但身份仍只从 ③ 取 | M10/M11 缺上下文即拒 |
| ⑤ | G3 权限判定 | 数据端口（会话事实） | args 值必须等于服务端重算事实 | M22/M23 空集 vs 正控有数据 |
| ⑥ | 响应帧／JSONL 台账／访问日志 | 落盘面 | 零凭据、零堆栈、零绝对路径 | M37–M41＋A20 扫描本代责任面 0 命中 |

## 威胁清单

| 编号 | 资产 | 信任边界 | 分类 | 在册控制（带 F 锚） | 实测状态 | 残余风险 |
|---|---|---|---|---|---|---|
| T-D60-01 | 用户身份 | ① | 仿冒（Spoofing） | `ToolArgumentValidator:56` 白名单＋schema `additionalProperties=false`（F14/F29）；filter 唯一建立点 F12 L88 | **PASS**（M12–M19，六轴各一臂＋合注入臂） | 无（注入即拒，且不改变授权结果） |
| T-D60-02 | 用户身份 | ② | 仿冒 | 裁决三甲：`transportContextProvider`＋customizer 第 5 参（F31/F35）；静态 token 降为回落臂（F19） | **PASS**（M45 K2-loopback） | 回落臂存在即保留"服务账号身份"通道；若上游忘记建立请求态，会以服务账号出帧（M46 已实测该形态）——须在部署面禁止裸跑 |
| T-D60-03 | 凭据表 | ③ | 信息泄露 | `AuthTokenHasher` SHA-256 单向（F12）；`AuthPrincipal` 不含明文（F13） | **PASS**（载体不可逆推；台账零凭据形态 M-S8 卫生臂） | `ai_db` 实测为**跨线共用库**（含 `one_auth_principal` 与 `d39–d44_auth_principal`），一次误删/误建影响多线 |
| T-D60-04 | 跨租户设备事实 | ⑤ | 数据篡改/泄露 | 设备轴 `ToolInvokeService:579`＋会话轴 adapter L61/L77-83（F22） | **PASS，但控制与预期不同**（S11 定论：型号臂由会话归属轴承担） | **最高残余**：设备事实一旦从"会话派生"改接真实主数据，型号臂立即失去隔离——因为门根本不在该路径上（M22 已证） |
| T-D60-05 | 工单写面 | ①④ | 抵赖/提权 | `WRITE_VERBS` 13 词（F26 L94-96）＋`isWriteAdmitted` 单点（F22 L175）＋`DEVICE_TOOL_WHITELIST` 1 枚（F16 L32） | **PASS**（M29/M35/M36 双闸正交） | 词表封闭且不含 `drop/truncate/purge`（M30），表外动词落较松的 `TOOL_UNKNOWN`；两码均拒绝且零执行，不构成旁路，但分级不严格 |
| T-D60-06 | 模型可见工具集 | ① | 提权 | 双键闸 `server.enabled ∧ app.tool.enabled`（F21 L93）；`tool-callback-converter=false`（I5）；`toolcallback/annotation-scanner` 恒 false（I6） | **PASS（K3-static 口径）**：白名单谓词与目录集实测；配置值经五份 yml 逐字核对 | 容器态"实际 `tools/list` 帧"未跑（M54 NOT RUN）→ 不能宣称运行期可见集已验证 |
| T-D60-07 | 会话历史 | ⑤ | 信息泄露 | `requireOwnedSession` 真身 `ChatHistoryService:283`（F24）；adapter 无 sessionId 组件→owner 聚合读（L61 实测） | **PASS（间接）**：跨身份读返回空集 | `ToolCallContext` 无 `sessionId` 组件 → **同 owner 多会话之间无法再细分**，聚合读是结构性取舍（非本代可修） |
| T-D60-08 | 授权判定可观测性 | ⑥ | 拒绝不可判别 | F34 拒绝形态（HTTP 200＋4001） | **PASS**（M01 断言化；D-03 采丙案只取证） | 三处码复用致归因变窄：版本漂移＝参数非法同码（M31）；越权与不存在同型（M21，KP4 有意为之）；`isError` 与业务码分轴（M38） |
| T-D60-09 | 访问日志与台账 | ⑥ | 信息泄露 | `AccessLogProperties.sensitiveFields` 13 枚（F25）；`excludePaths=["/error","/favicon.ico"]` → **`/api/v1/mcp` 全帧进日志** | **FAIL→已登记为风险**：日志面确实受理 MCP 全帧，而 `sensitiveFields` **不含设备字段** | 本代在册日志件（12122 B/52 行）对 `deviceId`/`Authorization`/`tools/call` 等 10 项关键词 0 命中，属历史帧；**本代未产生新帧入该文件**（D60 未做 boot）→ S15 第三源实际为 NOT RUN |
| T-D60-10 | stdio 子进程面 | ① | 仿冒 | `McpStdioServerMain` 无 G3 路径（F23）；I12 禁据此得授权结论 | **NOT RUN**（基座三件未入骨架，F04/D-08 重建未做） | 子进程面若可用则身份真空；**禁止**以 stdio 臂结论外推 HTTP 面安全性 |
| T-D60-11 | 资源/提示词面 | ① | 篡改 | `McpResourceBoundary` 段字符集＋白名单＋归属前缀（F21）；`McpPromptArgumentPolicy` | **PASS**（M42–M44，含跨文档错配臂） | 白名单为静态语料 3＋8 枚；扩集即改契约 |
| T-D60-12 | 特权写面装配 | 配置面 | 拒绝服务/默认放行 | `SyncAdminBoundaryConfiguration` L20/L24-31（F16） | **PASS（K3-static）**：M49 真实抛，M51 证无绑定 | 该闸只覆盖 `AccessGuard` 在场性，**不覆盖 MCP/tool 面**（§7 明令禁自行接）→ `enforce-admin=true` 时 MCP 面仍可因 `access.enabled=false` 而全拒（F34-①） |
| T-D60-13 | 载体写入面 | ③ | 提权 | `McpBearerContext.set/restore` **包私有**（本代实装选择） | **PASS**（M47 反射守卫；跨包编译不可达即为证据） | 同包内仍可写 → 若未来在 `access` 包引入模型可控代码路径，该收口失效 |
| T-D60-14 | 契约漂移 | ④ | 篡改 | `tool-catalog` v7 冻结＋SHA 锚（F27/F28） | **FAIL（在册缺陷复发）**：`catalog.module` 现值 `D60/D60_MCP_RPTB`（D58 模块名），非本代模块 | 属 §15-17 零触碰区，本代**只登记不改**；与上一代 G-07 同型复发，说明骨架复制流程缺一道 module 字段校验 |
| T-D60-15 | 认证路径覆盖 | ③ | 绕过 | `protected-path-patterns=[/api/v1/*]` 经 Servlet `addUrlPatterns` 透传 | **PASS，但注释误导**：`AccessConfiguration:47` 称"一级前缀通配"，按 Servlet 规约实为最长前缀匹配、覆盖任意深度 | 注释与规约冲突会误导后来者以为 `/api/v1/tools/invoke` 未受保护；容器级实际命中留 NOT RUN |

## 残余风险汇总（按优先级）

| 级别 | 风险 | 处置建议 |
|---|---|---|
| **P0** | T-D60-04：型号臂隔离的唯一支柱是"数据源＝会话派生"，属**架构性巧合而非权限门**。接真实设备主数据前必须先把设备轴判定改为不依赖 `deviceId` 在场 | 登记为下一代替换数据源时的强制回归项 |
| P1 | T-D60-09：`/api/v1/mcp` 全帧进访问日志，而敏感字段表不含设备字段；本代未产生新帧，第三源未验 | 需 boot 臂＋现跑新帧才能定 `leakage` |
| P1 | T-D60-14：catalog `module` 字段错值二次复发 | 建议在下代加骨架校验（本代禁改） |
| P2 | T-D60-02：静态 token 回落臂保留服务账号通道 | 部署面显式禁裸跑；或加"无请求态即不出帧"开关（需授权） |
| P2 | T-D60-05：`WRITE_VERBS` 表外动词分级不严格 | 扩词表属封闭枚举变更，L1 须授权 |
| P2 | T-D60-08：三处码复用致可观测性归因变窄 | 建议加独立 reasonCode（L1 扩枚举）或文档化"必须读 message" |
| P3 | T-D60-07：`ToolCallContext` 无会话轴，同用户多会话不可分 | 结构性取舍，改需扩组件 |
| P3 | T-D60-10／M48／M54：stdio、跨身份会话、容器端到端三格未跑 | 见 `not-run.md` |

## 本件不声明的内容

未对 `ai_db` 做任何写操作；未建表；未 `git commit`；未联网；未调用真实模型。真库相关一格为 BLOCKED 而非 PASS。
---

## 修订 R1（DEC-01～DEC-04 授权后本轮实测改判）

**本节为追加，上文原始读数与结论按"证据只追加"保留不改。**

1. **`sensitiveFields` 计数纠错：13 枚 → 实为 15 枚**。逐行读取 `logging/AccessLogProperties.java` L64-67 得 `password, passwd, pwd, token, secret, credential, apikey, api-key, authorization, cookie, idcard, id-card, bankcard, bank-card, cardno`（15 枚）。原 13 为漏数，**结论方向不变**：15 枚中无任何设备字段（`deviceId`/`deviceModel`/`faultCode`/`observedSymptoms` 均不命中）。
2. **访问日志实为三张独立清单**，此前只述其一：`sensitiveHeaders` **7 枚**（L59-61，含 `authorization`）、`sensitiveFields` **15 枚**（L64-67）、`sensitiveExactFields` **6 枚**（L73-75，含 `content`/`prompt`/`completion`）。`maskText="*****"`。
3. **`exclude-paths` 实测不含 `/api/v1/mcp` 与 `/api/v1/tools`**（`application.yml` L390-411 段扫描零命中）⇒ T-D60-09 前提成立。但风险须**收窄**：因 `authorization` 在 `sensitiveHeaders` 内，凭据头值本身已脱敏；残余是"响应正文含设备事实进访问日志"，boot 臂 bt08 已实测确证正文确有设备字段。**"设备事实入日志"由推断升为实测。**
4. **日志面由 NOT RUN 转 PASS（N4 闭合）**：S15 第三源在容器态实测到新帧（`logback-spring.xml` L11/L27 默认 `LOG_HOME=E:/AI/project/AI-Learning-two-lp/M5-Java-ds/logs`，落 `logs/D60/D60-access.log`）。零凭据原文、零凭据摘要。
5. **`ToolInvokeController` 定位补正**：真身在 `tool\web\` 包（此前引用缺 `.web.` 段）；L62 确为 `Result.fail(4001, reasonCode.code() + ": " + description)`，引用有效。**HTTP 面响应体实测 11 键**（原 8 键 ＋ `traceId`/`budgetUsed`/`budgetLimit`/`perTurn`），与 MCP 面 6 键**不同形**——两面键集不得互推。

证据：`../startup/boot-realdb.md`、`../test/realdb-arms.md`、`../verify/db-probe-post.md`。
