# D63 卫生终扫件（A22）

- 扫描时间：2026-12-16（末轮复扫）｜范围：`docs/evidence/D63/**`（84 件）＋ `docs/proj_docs/D63/**`（2 件）
   ＋ `src/test/java/**`（13 件）＋ 本轮工作区
- **体积口径**：本件与状态件属被统计对象，回填会自增体积，故下表数字是**末轮现扫快照**；
  复现命令见 `docs/proj_docs/D63/D63-02` §八，以命令现扫值为准。
- 口径：逐件读字节判定（BOM＝首三枚 EF BB BF；CR＝字节 0x0D 计数），不用文件名推断

## 一、编码与换行

| 判据 | 结果 | 数字（口径） |
| --- | --- | --- |
| UTF-8 无 BOM | **PASS** | BOM 命中 **0**（去重集全扫 **99 件**＝证据 84＋proj_docs 2＋测试源码 13） |
| 证据面 LF | **PASS（3 件豁免）** | 残留 CR 件仅 3 件，均为**命令原始转写件**（保留原样即证据本义）：`git/status-snapshot.txt` CR=55／`git/diff-numstat.txt` CR=11／`scan/schema-sha.txt` CR=7 |
| 本轮自建 md／json | **PASS** | 全部 CR=0；`freeze/freeze-manifest.json` 由 CRLF 归一为 LF（**4749B→4581B，CR 168→0**），归一后逐件 `ConvertFrom-Json` 复解析通过（`fileCount=15`、files 轴 `file/bytes/lines/cr/bom/sha256`、顶层 11 键） |

归一后复跑守卫（不等"应该没事"）：`logs/D63/mvn-25-hygiene-recheck.txt`；全部文档回填完成后再跑两轮
  `logs/D63/mvn-26-doc-final-guard.txt`（终稿后）与
  `logs/D63/mvn-27-docstate-final-guard.txt`（末次回填后）——同样 `Tests run: 28, Failures: 0, Errors: 0, Skipped: 0`／
  `BUILD SUCCESS`，即 V5-G1 六轴复算仍与清单全等（**冻结面在文档收口后依旧闭合**）：
→ `Tests run: 28, Failures: 0, Errors: 0, Skipped: 0`／BUILD SUCCESS
（`McpV5FreezeGuardTest` 13＋`McpGenerationHygieneTest` 8＋`McpIdentityTableNameAuthorityTest` 7＝28 例）。
**结论：清单换行归一未破坏冻结复算**——复算对象是 15 枚源码件的 sha256，与清单自身换行无关。

## 二、凭据与泄漏

| 扫描 | 结果 |
| --- | --- |
| 证据＋proj_docs 中 `sk-` 真值形态／`password=` 字面量／`token_sha256` 实际值 | 正则命中 3 处，逐条现读全部为**取密方式说明**（`GetEnvironmentVariable('MYSQL_PASSWORD','User')` 命令文本），**无凭据值落盘** → PASS |
| `logs/D63` 全 25 件（2004749B）中 `password=`／`PWD=` 字面量 | **零命中** → PASS |
| `logs/D63` 中 `sk-[A-Za-z0-9]{10,}` | **零命中** → PASS |
| 测试面同源断言 | `McpGenerationHygieneTest` 凭据轴 8 例全绿（G/H 族口径，含"台账零凭据"与"应答体零堆栈"） |
| 明文口令处置 | 本轮仅经 User 作用域环境变量注入（长度 6，值未打印、未写入任何文件、未进证据） |

## 三、跨线与残留

| 扫描 | 结果 |
| --- | --- |
| 跨线禁词（`AI-Learning-one`／`com.zl.one`／one 线标识） | 证据 84 件＋proj_docs 2 件共 86 件（逐件扫描）→ **零命中** PASS |
| 主源码／资源 D61 残留 | 由 `McpGenerationHygieneTest` 白名单机制在册（Q05 pom `pdfbox.fontcache`／Q09 surefire 桥接键名／Q08 前代 jsonl 3 件／catalog `module`+`ledgerFile`），本轮**未扩权修改**，登记 DEF-D63-05 |
| 前代 jsonl 3 件（83031B） | 仍在盘，`.gitignore` L82 排除 → git 不可见；**按用户指令未删除** |

## 四、端口与进程

| 项 | 实测 |
| --- | --- |
| 9090／9091 LISTEN | 双双**空闲**（`Get-NetTCPConnection`），boot 容器已自行退出，无残留监听 |
| `java.exe` 进程 | 现存 1 枚 PID 11676，命令行 `-Dnacos.standalone=true -Dnacos.deployment.mode="merged"` → **属用户既有 Nacos 服务，非本轮启动**，按纪律**未清理**（禁只按进程名杀） |
| `target/` | 已生成（含两枚 boot 台账与写面 ledger），属构建产物，未入库 |

## 五、工作区与副作用（终核）

| 项 | 值 | 说明 |
| --- | --- | --- |
| `git status --porcelain` | **16 行＝11 M ＋ 5 ??**（?? 新增 `docs/proj_docs/D63/`） | 与 `git/status-snapshot.txt` 终态复录一致；无第 12 个 M |
| `git diff --stat` | 377 insertions／20 deletions | 与 `git/diff-numstat.txt` 合计一致 |
| commit／push／stash／删除 | **0／0／0／0** | 全程未执行；临时件与日志全留 |
| 数据库 | `two_auth_principal` 行数与基线等值（0），夹具行 **0**，未碰任何既有表（前后 55 表对账） | 见 `verify/db-probe-*.txt` |
| 证据件 | `docs/evidence/D63` 现扫 **84 件／181600B**（adr 2／architecture 1／demo 56／deploy 1／freeze 2／git 2／iteration_records 1／milestone 1／scan 2／startup 1／test 9／verify 6） | 含本件与状态件 |
| proj_docs | 2 件／25249B（`D63-01` 10651B／142 行；`D63-02` 14598B／162 行） | `D63-01`＝八段全录；`D63-02`＝10 节指南（§四新增两行键位、§八复证表已按实测帧形制与终态计数重写） |
| temp_docs | 20 件／142450B | 任务书 47186B／扫描件 24581B／`db/D63DbProbe.java` 5621B／陈旧帧转存 1 件
   ＋本轮诊断与批量修正脚本 16 件（`at-scan`／`at-repair`／`keyfix*`）；**按用户指令一律未删** |
| logs | 28 件／2013635B（mvn 轮次 27＋访问日志 1；本轮新增 `mvn-25-hygiene-recheck.txt`／`mvn-26-doc-final-guard.txt`／`mvn-27-docstate-final-guard.txt`） | 轮次台账已续；三轮守卫复跑均 28 例／0F／0E／0skip，证明文档收口与末次回填都未触碰 15 枚冻结件指纹 |

## 六、本轮文档侧口径修正清单（与 `test/H-doc-reconcile.md` 一致）

1. **二次更正——`capabilities` 键位**：上一轮申报"主 yml 无 `capabilities.*` 字面键"是**误判**，
   根因是按**点号全名**去搜 yml，而 yml 用嵌套缩进写法。实盘在册：
   `application.yml:43` `mcp:` → `:44` `server:` → `:57` `capabilities:` →
   `:58 resource: false`／`:59 prompt: false`／`:60 tool: true`／`:61 completion: false`。
   server 块真实跨度 **L44-61**（先前写 L44-56 亦偏）；client 块 **L62-80**。
   `McpServerTransportConfiguration.java:94-96` 三枚 `@Value` 的默认值在本代未被使用（键有真值）。
   开态端到端只需把 `:58/:59/:61` 与 `app.mcp.exposure.{resources,prompts}`（`:457/:458`）
   经 profile／命令行覆盖置真，**无需新增键名**。
2. **二次更正——`app.tool.write-allowed-tools` 不是假键**：该键在册且在用——
   `application.yml:469` `write-allowed-tools: []`（`app.tool` 块自 `:464`；总闸 `allow-write` 在 `:467`）、
   `ToolProperties.java:54` 字段／`:205-207` 存取器／`:123-157` 校验（越出 Java 权威集或含审批动词
   即 `TOOL_CONFIG_INVALID`）、`ToolCatalog.java:156-158` 消费（`allow-write=true` 而白名单空即拒）、
   `application-draft.yml:22` 同键在册、写面 boot 件 `McpV5WriteFaceBootTest.java:50/:87` 用它开闸。
   写面真形制＝**四条件合取**：`allow-write` ∧ 配置白名单 ∧ Java 权威白名单
   `ToolCatalog.WRITE_ALLOWED_TOOLS`（`:44`，配置不得扩权）∧ 非 prod。
   仅一项维持原结论：`app.mcp.exposure.completion` 确实不存在（全仓只有 `.enabled/.resources/.prompts`）。
3. **二次更正——未声明面方法名枚数**（现读 `McpErrorBodySanitizingServlet.java:98-105`）：
   资源面 **5 枚**（`resources/list`／`resources/templates/list`／`resources/read`／
   `resources/subscribe`／`resources/unsubscribe`，L98-100）、prompt 面 **2 枚**
   （`prompts/list`／`prompts/get`，L102-103）、completion 面 **1 枚**（`completion/complete`，L105），
   合计 **8 枚**——与 `McpUndeclaredCapabilityTest` "三能力键 × 8 枚方法名"真值矩阵同口径。
   先前写法（资源面 3 枚／三面各 1 枚、锚点 `:272`）作废；`:266-271` 实为 `isUndeclared()` 判定体。
4. 表名证据强度：`permission-side-effect-matrix.json` 仅 `:234/:239` 命中且语义为"命名迁移待办"，
   DEF-D63-04 强度相应下调。
5. 数字回填：`application-tool.yml` 3088B／71 行；测试件 11＋2 支撑；logback 改动 L27／L29；
   `application-e2e.yml` 改动 L4；`freeze-manifest.json` 4581B／LF。
6. 新增强证据：`demo/frames/03-tools-list.json` 六枚 `title` 与 `tool-catalog.json`
   L25/44/64/84/103/123 逐字全等（DEC-13 乙 全量核）。
7. **帧形制与命令口径**：`03-tools-list.json` **顶层键即 `tools`**（原生 JSON 应答件，无
   `{recordName,raw,dataPayload}` 包壳）；此前复证命令写 `.dataPayload.params.tools` 取不到值，已改
   `.tools`。未声明三面帧（`11-undeclared-*.json`）才是包壳件——同目录内两种形制并存，
   取值前必须现读顶层键（现扫：包壳 24 件／原生 30 件）。
8. **过程性事故登记**（详见 `verify/defects-triage.md` 末节）：本窗口两次批量替换脚本的 PowerShell
   数组字面量写法缺陷，使 4 件证据件（architecture／milestone／not-run／adjudication）发生字符级损坏，
   已整件重写并全仓指纹复扫确认零残留受损件；根因与规避方式已入台账。

## 七、终局判定

- 卫生四项（编码／凭据／跨线／进程端口）：**PASS**。
- 唯一豁免：3 件命令原始转写件的 CRLF，属证据本义，**已登记不归一**。
- 结项条件对照任务书 §11 七条：全部满足，其中第 4／7 条附带"残留申报"而非零偏差。
