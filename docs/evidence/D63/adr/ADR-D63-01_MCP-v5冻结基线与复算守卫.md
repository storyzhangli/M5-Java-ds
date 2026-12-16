# ADR-D63-01｜MCP v5 冻结基线与复算守卫形制

- 状态：**已采纳（Accepted, 2026-12-16）**｜关联裁决：DEC-01 甲、DEC-07 甲、DEC-10 乙、DEC-13 乙、DEC-14 甲
- 作用域：`D63/D63_MCP_PA`，包根 `com.zl.d63.mcp`（15 件）＋ 冻结判据件

## 一、背景与问题

D55–D62 把"MCP 核心路径"写在文档里，没有任何机制能在改动后报警。D62 交付后暴露的三类问题
都属同一根因——**声明与实现漂移无人察觉**：

1. 说明件声明 `instructions` 会外显，真帧两轮（D62/D63）均无该字段（Δ-D63-02）。
2. 母件硬编码 title 与契约值不一致，两面异形（Δ-D62-A，本轮收口）。
3. 未声明能力面在 v4 是 10s 静默挂起（DEF-D62-07），文档却写作"协议层拒绝"。

阶段验收（D63）要冻结的不只是"当前行为"，更是"漂移必须被机器发现"这件事。

## 二、决策

### 2.1 冻结范围＝15 件源码 × 六轴指纹

`freeze/freeze-manifest.json` 记录 `file / bytes / lines / cr / bom / sha256` 六轴，
人读孪生件 `freeze-manifest.md` 转录。**不用"版本号"表达冻结**——版本号不可复算。

### 2.2 守卫是复算，不是比对文本

`McpV5FreezeGuardTest`（13 例）在每次跑批时**重新计算**这六轴并与清单比对（V5-G1）。
其余九臂把语义不变量拆成可判定的常量对账：暴露集三源一致（V5-G2）、
`supports()` 只放行 R1/R2（V5-G3）、风险枚举恰四值（V5-G4）、稳定错误体单点（V5-G5）、
`ServerProtocol` 闭集（V5-G6）、映射器零 `structuredContent`／零 `_meta`（V5-G7）、
工具面零数据访问（V5-G8）、四枚 bean 名在册（V5-G9）、端点与身份键单源（V5-G10）。

### 2.3 未声明能力面改由容器层截击（DEC-07 甲）

`McpErrorBodySanitizingServlet` 新增第二职责：按注入的三枚能力键
（`spring.ai.mcp.server.capabilities.{resource,prompt,completion}`）识别方法族，
未声明即在 servlet 层写 `-32601`，不再进 SDK 分发。

- 为什么在 servlet 层：Spring AI 1.1.8 的 server 侧**没有** `spring-ai-starter-mcp-server-webmvc`
  （依赖树实测），分发权在 SDK 的 provider 内，本代唯一可控切点是自注册 servlet。
- 为什么保留单参构造器：D62 的装配断言依赖它，删掉即破坏只读回归（最小改动原则）。
- 行为真值：42 例矩阵（`McpUndeclaredCapabilityTest`）覆盖三面×方法×能力键组合；
  实测 5／7／5ms，`notifications/cancelled` 仍 `202` 透传，批量帧 `400/-32600`。

### 2.4 模型出向工具集加同名去重（DEC-10 乙）

`DeepSeekAiChatService#dedupeByName`：仅当 provider 与 MCP bundle **同时非空**才启用；
保序、首次胜出；单源路径逐字原样。

- 备选方案①"装配处只注入一侧"被否：会破坏 S34-c/d 两个单源态，且把选择权写死在 bean 图里。
- 备选方案②"不处理，依赖 Spring AI 覆盖"被否：1.1.8 无此保证，且违反"以实码为准"。

### 2.5 title 取契约值而非母件硬编码（DEC-13 乙）

`EquipmentStatusMcpTool.java:102/:111` 的回落值改为 `"设备状态检索"`，权威源
`tool-catalog.json:44`。备选"改 catalog 迁就硬编码"被否：catalog 是三面对账的权威件，
为迁就一处硬编码而改契约，属反向污染。

## 三、后果

| 正面 | 代价 |
| --- | --- |
| 改任一冻结件→当轮即红，且红在断言里给出具体轴（bytes/行数/sha） | 加一行注释也会红，需同步更新清单（流程成本） |
| 行为漂移（如 instructions、title）被显式钉成"实测值"而非"应有值" | 冻结面若需演进，必须先出 ADR 追加行，评审成本上升 |
| 42 例真值表使"未声明面"语义可跨代比对 | 截击层在容器层，未来若改用官方 webmvc starter 需重做切点 |
| 去重仅在双源态生效，单源态零行为变化，回归风险面小 | 去重按 name 首胜，若未来 bundle 优先级需高于 provider，判据要重写 |

## 四、复算方法（防"清单手工填值"）

清单由执行轮脚本现算生成（`generator` 字段已声明"禁手工填值"）。复核命令：

```powershell
# PowerShell 7
Set-Location 'E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D63\D63_MCP_PA'
$m = 'docs\evidence\D63\freeze\freeze-manifest.json'   # 相对仓根，实际用绝对路径
Get-ChildItem 'src\main\java\com\zl\d63\mcp' -Filter *.java | ForEach-Object {
  $l=[IO.File]::ReadAllLines($_.FullName); $cr=($l | Where-Object { $_.EndsWith("`r") }).Count
  [pscustomobject]@{ file=$_.Name; bytes=$_.Length; lines=$l.Count; cr=$cr;
                     sha=(Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLower() }
} | Format-Table -AutoSize
```

与 `McpV5FreezeGuardTest#frozenManifestMatchesSources` 同源同判据，二者任一不符即为红。
