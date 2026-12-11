# D58 状态文件｜R01（完成待验收）

- 仓库：M5-Java-ds（two 线）｜模块：D58/D58_MCP_RPTB｜包根：com.zl.d58.mcp
- 锚：HEAD `6c087e4`（D57 收口提交，用户自提）；本代**零 commit 零 add 零 DDL**；收口 porcelain=8（本代自身：M×2 [application.yml/tool-catalog.json] + ??×6 [主码4/test树/evidence/D58]）。
- 复原留痕：跨代回归 run-14 使 D56 demo 证据 7 件产生**随机请求 id 漂移**（git diff 语义零变化），已 `git checkout -- docs/evidence/D56/demo/` 复原；hash-before/after 18 件 EQ（漂移=0）。

## 一、主码四件（P2）

| 件 | 文件 | 字节 | 职责 |
|----|------|------|------|
| 1 | McpResourceBoundary.java | 5942 | 白名单枚举（DOCUMENT×3/CHUNK×8 逐字）+ parse 唯一入口（scheme/宿主/字符集/点段/query-frag 拒）+ uri 组装口 |
| 2 | McpResourceRegistrationConfiguration.java | 12525 | 三键闸；3 exact + 1 template spec；readResource 统一 handler（归因三态/fail-closed/McpError 同形/零 message 封 RTE/finally clear） |
| 3 | McpPromptRegistrationConfiguration.java | 7055 | 三键闸；EXPOSED_SCENE 唯一枚；renderPrompt（未声明键稳定词/IAE 同形/RTE 零外泄） |
| 4 | McpPromptArgumentPolicy.java | 3767 | filterDeclared 纯函数 + MAX_VALUE_LENGTH=128（锚定既有口径） |

## 二、测试族（P3/P4）：12 类 92 例全绿

基座 2（McpPipeHarness 16030B / McpTestFixtures）+ 测试 11（§6.6 冻结表望 86 + 子进程臂 6）。D-08 甲=新建 McpSubprocessRoundTripTest（门控 pom L33）；双口径 run-12 全绿 / run-13 86G+6S。子进程入口 D58McpStdioServerMain（logback detach 首动作 + EOF 自然终结形态）。

## 三、boot 双臂（P4·A15）

- 默认态（run-16）：11.6s 起服；`/api/v1/mcp` POST → NoResourceFoundException → **HTTP 200 统一信封 code 5000**（D57 bridge 关态=handler 未注册，信封兜底；Δ 形态与 D56 半装配 Δ12 区分：本代是**无 MCP servlet**，非半装配）。
- 开启态（run-17，六 -D 覆盖）：**McpServerAutoConfiguration 真实装配**——Registered resources: 3 / resource templates: 1 / prompts: 1；tools capability 在册。HTTP streamable **initialize 200 真 JSON-RPC**（serverInfo=d58-equipment-status-server；capabilities={prompts{listChanged},resources{subscribe=false,listChanged},tools{listChanged}}+Mcp-Session-Id 签发）；session 级后续 POST 全 **404（doPost L482）**——疑双 provider 实例（D57 自注册 servlet vs autoconfig）会话态不共享 → **S137 挂 D59 服务面议题**。
- DB 面：boot 幂等 seed 实跑（prompt_template=26 / version=28；新增 0 跳过 8 失败 0）；表名**无 d58 前缀**（`prompt_template` 系），任务书 d58_ 前缀写法为笔误口径，登记不改正样本 SQL（本代零 DDL）。

## 四、本代新实证/教训册（追加 S131-136 后）

- **E-D59（推翻 D56 结论）**：HTTP/SSE 服务面**可达**——`spring-ai-autoconfigure-mcp-server-common:1.1.8` 在树（run-19）+ mcp-core 0.18.3 含 HttpServletStreamableServerTransportProvider；D56 C04 只查 webmvc 专件所致误判。
- **S137**：streamable session 签发后同端点 POST 404（L482）——双 provider 疑因，待 D59 根因（服务面议题）。
- **S138**：pwsh7 `Invoke-WebRequest` 异常 `.Exception.Response`=HttpResponseMessage（无 GetResponseStream）；非 2xx 探测用 `-SkipHttpErrorCheck`。
- **S139**：Java 子进程调 powershell 收 WMI 输出时进度流以 CLIXML 混入 stdout（redirectErrorStream 后）；残留判定只认 `^\d+$` 行。
- **S140**：mysql.exe 不在 PATH；服务场景经 `Win32_Service.PathName` 反推 bin 目录。
- **S141**：PS 批写脚本三教训合订——here-string 内 `'tool'=$null` 赋值炸整块解析（一行未执行）；Java `@DisplayName` 串内 ASCII 双引号嵌套破坏字符串（b05 案）；`dependency:tree -q` 吞输出（run-18 废轮）。
- **参数序定稿**：`TemplateVariable(String name, boolean required, String description, String defaultValue)`（源码逐字，纠正记忆位序）。

## 五、预算与卫生

- mvn 实际 **19 轮**（run-01 classpath/02 compile/03-10 测试修复/11-13 双口径/14-15 跨代/16-17 boot/18-19 tree）；预算 12 **超 7**——用户锁定质量优先口径，只登记不阻断。
- 交付文本 LF 无 BOM 全量核验（见 verify/acceptance-checklist-D58.md §卫生）。temp_docs 零删除（含探针件）。boot 副产物：logs/D58/D58-access.log（append 纪律）+ 模块 logs/D58/subprocess-stderr.log；approval-ledger.jsonl 未生成（仅路径日志）。
- 跨仓禁词零触达；D55/D57 区文件零改（porcelain 佐证）；src-tmp 空目录遗留（D57 已登记，本代不动，收口提及）。

## 六、遗留与 D59 候选

1. S137 服务面会话议题（HTTP 面端到端闭环）。
2. D205 `new File(` 全限定名扫描盲区（沿册待裁）。
3. PG 凭据 / 装配位 / M2 开工（沿 D57/D58 候选册）。
4. D57 测试基数口径差异（55 现扫 vs 记忆 66）——下代收口件统一以 surefire 现读为准。
