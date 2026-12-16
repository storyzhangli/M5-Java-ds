# 未执行清单（NOT RUN／BLOCKED）

纪律：任务书 §6 必做验收项不得以 `NOT RUN` 收口；本件把**范围外或环境受限**项统一登记并交用户裁决。
四码口径：`PASS`＝已执行且通过｜`FAIL`＝已执行但失败｜`NOT RUN`＝未执行（不得写成通过）｜`BLOCKED`＝因环境/授权无法执行。

## 一、本轮验收主判据：全部已执行

| 必做项（任务书） | 状态 | 证据 |
| --- | --- | --- |
| 连接族（A） | PASS 9 臂 | `test/A-connection.md` |
| 发现族（B） | PASS 52 例（含 42 例矩阵） | `test/B-discovery.md` |
| 调用族（C） | PASS 13 臂 | `test/C-invocation.md` |
| 断连族（D） | PASS 4 臂 | `test/D-disconnect.md` |
| 越权族（E） | PASS 19 臂 | `test/E-privilege.md` |
| 原生接口回归（F） | PASS 25 例 | `test/F-native-regression.md` |
| 冻结守卫（G） | PASS 46 例（37 注解臂） | `test/G-freeze-guard.md` |
| 文档对账（H） | PASS＋偏差回填 | `test/H-doc-reconcile.md` |
| boot 真双开（DEC-08 甲） | PASS | `mvn-23` 198／0F／0E／0skip |
| 真库前后对账（DEC-02 边界） | PASS | `verify/db-probe-{before,after}.txt` |

## 二、NOT RUN（范围外／需另授权）

| # | 项 | 为何未跑 | 影响 | 替代证据 | 解锁条件 |
| --- | --- | --- | --- | --- | --- |
| N1 | 资源／prompt／completion 面**开态端到端** | DEC-06 乙 授权的是"纳入判据"；开态须把主 yml 现成键 `capabilities.resource/prompt/completion`（L58/L59/L61）与 `app.mcp.exposure.{resources,prompts}`（L457-458）改真，属 L1 基线变更（本代未授权） | 无法证明开态下 `resources/list`／`prompts/list` 的真实帧形制 | 容器层 42 例真值矩阵证"声明即路由"；`McpResourceBoundary`／`McpPromptArgumentPolicy` 静态对账 | 用户授权新增 profile 键并置真 |
| N2 | `get_ticket_detail` **真数据**正向臂 | 候选来自会话历史重算；写历史行超出 DEC-02"仅 `two_auth_principal` 一张表"边界 | 详情面只证 EMPTY 与 DENIED 两态 | S42b 双态臂（同主→`TOOL_EMPTY`、异主→`TOOL_DENIED_SCOPE`）；写面已用 `create_ticket_draft` 真落库自证 | 授权向历史面写 `two-fixture-` 合成行 |
| N3 | 真模型工具选择 | surefire 强制注入 `app.ai.mode=mock`；真外呼需密钥与外网 | 无法证模型在 7 枚工具中的实际选择分布 | S34 系列证模型**出向集**正确（7 枚零重名） | 授权真实外呼（零密钥原则下不可自动做） |
| N4 | STDIO 传输面 | `ServerProtocol` 枚举 javap 实测无 STDIO；STDIO 形态由 `McpStdioServerMain`（55 行）独立 main 承载，不经 Boot 装配 | 不影响 v5 冻结结论（本代基线是 STREAMABLE） | G6 臂锁死枚举闭集 | 若需验，另立子任务起子进程往返 |
| N5 | 服务端主动销毁会话 | 无服务端销毁入口（仅 client 侧 `closeGracefully`） | 断连族只覆盖客户侧关闭 | `44-close.json`／`45-call-after-close.json`／`46-reconnect.json` | 需 SDK 侧接口或运维脚本配合 |
| N6 | 网络中断与退避重连 | 本机无受控断网手段；`open-connection-on-startup=false` 的惰性路径已测 | 不覆盖抖动场景 | S33 探针三态（`staleLocalFlag`） | 需混沌注入授权 |
| N7 | 令牌过期（`expires_at`）与 `enabled=0` 两态 | 身份表单轮只读复用，未插合成行（避免超出零数据污染边界） | 401 只覆盖"未知凭据"与"无凭据" | `38-bad-token.json`／`04-no-bearer-reject.json` | 授权向 `two_auth_principal` 写 `two-fixture-` 行并当代清理 |
| N8 | 审批 CAS 闭环 | 审批动词工具被 `ToolCatalog.java:224` 目录装载期禁入 | 不属 MCP 主题 | 装载期拒绝臂 | 独立代次 |
| N9 | 链账本三轴阈值的运行期不等式 | 只证一跳计数（S01-p）与配置静态对账 | 未证长跑聚合 | 预算三轴现读值 | 需长跑注入场景授权 |
| N10 | 跨机 TLS 链路（网关下 `Mcp-Session-Id` 透传） | 无外部部署环境 | 使用说明 §四为同机实测 | 同机 9090／9091 真双开 | 需部署环境 |
| N11 | 写面超时重放 | 写面实测 43ms／4ms，远低于 3000ms 预算 | 未证超时分支下的重放语义 | 重放幂等（`50-write-replay.json`） | 需超时键覆盖注入 |
| N12 | 依赖版本升级验证（Spring AI 2.x／SDK 0.19+） | AGENTS §6.2 与 DEC 边界：不得擅自升级、不改 pom | 结论只在 1.1.8／0.18.3 有效 | 依赖树现扫（`mvn-02`） | 另立代次并逐项授权 |

## 三、BLOCKED（环境/授权阻塞）

| # | 项 | 阻塞原因 | 处置 |
| --- | --- | --- | --- |
| B1 | 代码入库与提交 | AGENTS §2 默认禁止 commit/push，用户本轮未授权 | 交用户决定；工作区状态已快照 `git/status-snapshot.txt` |
| B2 | matrix／catalog／pom 的代次残留整改 | 超出 DEC-03 甲／DEC-05 乙 授权面 | 登记 DEF-D63-04／05，交 v6 |
| B3 | 未映射路径 404 语义整改 | 改 `GlobalExceptionHandler` 影响全局契约 | 登记 DEF-D63-03，交 v6 P1 |
| B4 | 删除前代 temp 台账残留（3 件 jsonl，83031B） | 用户明令"不要自动删除" | 保留并登记归属与体积 |

## 四、复现阻塞的自检（避免"未跑"被误读为"跑不动"）

```powershell
# PowerShell 7：确认 boot 轮的两个前置是否具备
$env:D63_BOOT_RUN='true'
([Environment]::GetEnvironmentVariable('MYSQL_PASSWORD','User') | Measure-Object -Character).Characters  # 期望 6
foreach($p in 9090,9091,3306,6379){ "{0} -> {1}" -f $p, ((Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue | Measure-Object).Count -gt 0) }
```

本轮实测：`MYSQL_PASSWORD` 长度 6；3306／6379 监听在册，9090／9091 在跑批期间由测试上下文占用、
跑批后释放（A22 复扫时两端口均空闲）。
