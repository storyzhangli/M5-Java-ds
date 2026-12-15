# 卫生核验（编码 / 凭据 / 跨线 / 进程 / 目录）

扫描工具＝PowerShell 字节级现扫 ＋ `Get-CimInstance Win32_Process`；时点＝**mvn-35 终版复跑之后**（本代最后一次全量为 `logs/D62/mvn-35-final-recheck.txt`）。

## 1. 编码与换行（终扫 57 件）

扫描对象＝本代自写／自落全部件：main 4 ＋ test 树 8 ＋ `docs/evidence/D62/**` 39 ＋ `docs/temp_docs/D62/**` 6 ＋ `docs/proj_docs/D62/**` 2 −（部分重叠按实际枚举 57 件计）。

| 指标 | 首扫 | 中间处置 | **终扫** |
| --- | --- | --- | --- |
| UTF-8 BOM 为真 | 0／49 | — | **0／57** |
| 含 CR（CRLF 或散落 `\r`） | **5 件** | 归一为 LF → 复跑后 `_index.txt` **再次带回 10 个 CR** | **0 件** |
| 本代 `.md` 件含 CR | 0／17（当时点） | — | **0／23** |
| 帧目录（11 json ＋ `_index.txt`） | 生成即含 CRLF | 见 §2 | **12 件全 CR=0** |

结论：本代全部件 **UTF-8 无 BOM ＋ LF**，与 `docs/evidence/D61/**` 同类前代件口径一致（前代抽样 6 md＋4 raw 均 CR=0）。

## 2. CR 的根因修（不靠事后清洗）

首扫发现 5 件 raw 含 CR（工具原始输出：Java `System.lineSeparator()`／git 管道／控制台重定向），先做归一并留哈希账；随后 **mvn-33／34 复跑使 `_index.txt` 重新带回 10 个 CR** ——证明事后清洗不可持续，遂在**测试侧改根因**：

```java
// McpTransportCallFlowTest#writeIndex（改动原文）
Files.writeString(FRAMES.resolve("_index.txt"),
        // 证据面统一 LF（前代 docs/evidence/D61/** 同类件 CR=0）；排序保证可重复对账。
        String.join("\n", FRAME_LOG.stream().sorted().toList()), StandardCharsets.UTF_8);
```

改动前后对照（sha256 前 16 位）：

| 件 | CR 首扫→终扫 | 归一时哈希账 | 终扫 |
| --- | --- | --- | --- |
| `demo/frames/_index.txt` | 10 → 0（复跑又 10 → **源码修好后 0**） | `743697321892CD7D→1A297928E07A3083` | 11 行有序、LF |
| `git/main-diff-raw.txt` | 1 → 0 | `0F882006E83B828C→330AEDA5F68BE714` | LF |
| `scan/a3-resources-diff-raw.txt` | 1 → 0 | `8B5BE0B266FF97A6→E2AC1CB744092425` | LF |
| `verify/db-probe-raw.txt` | 26 → 0 | `068E015E975231D0→8EF3D7F25F79BD73` | LF |
| `temp_docs/D62/case-index.txt` | 1 → 0 | `A0F14890FBBD7C72→359C577B29486DCA` | LF（mvn-35 后按源码现扫重生为 9313 B／112 行，终扫 CR=0） |

**未触碰**的字节级证据件：`verify/def-d62-01-illegal-frame-leak-before-fix.json`（11549 B，现核 sha256 前 16＝`55C15CF152501AFB`，与立项登记值一致）——整改前原文，任何"清洗"都会破坏证据完整性，故豁免归一（DEC-03 实质读法：判据为"零凭据明文／零凭据摘要"，文件完整性哈希豁免）。

## 3. 凭据扫描

判据＝DEC-03 实质读法（钉"零凭据明文／零凭据摘要"）；模式＝`api[-_]?key\s*[:=]\s*<16+位>`／`password\s*[:=]\s*<非空值>`／`sk-[A-Za-z0-9]{8,}`；对象＝§1 全部 57 件。

| 轮次 | 命中 | 处置 |
| --- | --- | --- |
| 首扫 | 1（`verify/db-probe.md` 内 `$env:MYSQL_PASSWORD='…占位…'` 的**写法**被模式命中，非真实凭据） | 改写该行：删除任何赋值形制，改为"由操作者当场注入＋`Write-Warning` 提示"，**本件不留字面赋值样例** |
| 终扫 | **0／57 件** | — |

在册合规形态（非命中）：`MYSQL_PASSWORD` 仅以**环境变量名**出现在探针件与文档说明中；boot 夹具 token 为 `two-fixture-` 前缀合成值且入库前经 `AuthTokenHasher.sha256Hex`；`app.ai.api-key`／`AI_API_KEY` 只出现键名层面。文档与帧体另经 S20／S20-b 实测：零堆栈、零类名、零绝对路径、零 SQL 痕迹。

## 4. 跨线禁词扫描（test 8 件＋工厂件）

模式＝`\bd61\b|\bd60\b|com\.zl\.d61|AI-Learning-one`。

| 结果 | 数量 | 定性 |
| --- | --- | --- |
| 总命中 | **12 行** | 全部为**同线前代引用**（把 D61／D60 在册基线写进断言与注释，例 `McpSurfaceExpansionTest.java:190` 断言母版硬编码"设备状态查询"；`NativeToolCallingRegressionTest.java:68` 原生枚数基线 7） |
| `com.zl.d61` 包引用 | **0** | 跨模块包根引用是死路，本代未犯 |
| `AI-Learning-one`（一线）字样 | **0** | **无跨线污染**：一线规则、表前缀、HEAD、端口、类名一律未带入 |

## 5. 进程与监听终判（mvn-35 之后现扫）

| 项 | 实测 |
| --- | --- |
| `java.exe` 进程数 | **1**（`pid 4620`，命令行含 `-Dnacos.standalone=true`）＝用户常驻 nacos，**非本代产物，未清理** |
| 本代 boot／surefire fork 残留 | **0**（跑毕自然退出） |
| `9090` 监听 | **不存在**（boot 用 `DEFINED_PORT=9090`，跑毕释放） |
| 其他监听 | 3306／33060（MySQL）、5432（PG）、6379（Redis）、8848/7848/9848/9849（nacos）、5672/15672（RabbitMQ）等用户既有服务，与本代无关 |

> 更正记录：早前在册"另见 `pid 31232/3664` 属 one 线同名 D62 运行"为**当时快照**，现扫两 pid 已不存在。自始至终未纳入本代清理动作——清理进程前必须读完整命令行确认归属，禁止只按进程名清理。

## 6. 目录纪律

| 项 | 状态 |
| --- | --- |
| 临时件 | 全部在 `docs/temp_docs/D62/`（任务书、扫描件、case-index、db 探针）；**零删除**（用户明令，交用户处置） |
| 日志 | `logs/D62/mvn-01…mvn-35`（**35 轮**，编号与 `iteration_records/d62-status.md` §三 一一对应） |
| 证据 | `docs/evidence/D62/`＝**39 件**（md 23〔含 ADR 2〕／json 12〔帧 11＋整改前原文 1〕／txt 4） |
| 技术文档 | `docs/proj_docs/D62/`＝2 件（D62-01 16921 B／209 行；D62-02 见该目录实测） |
| 覆盖既有交付 | **零覆盖**；未改任何前代证据与冻结契约 |
