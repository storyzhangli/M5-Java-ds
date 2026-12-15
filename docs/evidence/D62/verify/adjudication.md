# D62-A4｜§14 裁决登记与授权范围锁定

用户裁决原话（本轮唯一授权来源）：
> 「§14 的裁决：全部走推荐；项目迭代时，读取分析落盘的迭代书与扫描件，进行 D62 项目迭代」
> 预算条款（逐字沿用）：「优先保证项目迭代完成与质量，不以 token 预算、mvn 轮次、冒烟测试次数，打断项目迭代的完成质量」

登记口径：**D-01…D-15 全部取任务书推荐案**，等同于用户对推荐案的逐项放行；B／C 档（未列入 D 表的默认项）按任务书推荐默认执行并登记为「用户默许推荐案」。

## 1. D 表逐条执行结果

| 编号 | 事项 | 推荐案（本次采纳） | 本代实际执行 | 证据 |
|---|---|---|---|---|
| D-01 | MCP 暴露集扩到几枚 | **乙：只读 6 枚全扩，写面不入 server 面** | 工厂 `EXPOSED_TOOLS`＝6 枚只读；写面由风险档闸在装配期拒装 | `test/mcp-surface.md`、`demo/frames/03-tools-list.json`、`09-write-tool-attempt.json` |
| D-02 | 泛化形制 | **甲：新增单件泛化工厂，零逐工具类** | 新增 `CatalogMcpToolSpecFactory.java`（210 行）；未新增 `CatalogMcpToolExposurePolicy`（判定直接取 catalog 风险档，无需第二配置源） | `git/main-diff-raw.txt`、`verify/no-second-logic.md` |
| D-03 | client 白名单是否同步扩 | **甲：不扩（仍 1 枚），不对称写进对比表与 ADR** | `McpToolBundle` 未改（0 变更）；server 6／client 1 不对称进表 A 与 ADR-D62-01 后果段 | `test/native-regression.md` S34-c/d、`verify/architecture-comparison.md` |
| D-04 | 三面键集差异口径 | **甲：治理值等价**（`status/reasonCode/totalCount/items` 逐值等） | X/E 族全部按治理值等价断言；键集差作为断言对象而非抹平 | `test/surface-parity.md`、`test/error-semantics.md` |
| D-05 | 资源面 `visible()` 旁路 | **甲：只定性不整改** | 未改 `McpResourceRegistrationConfiguration`（0 变更）；列为「现存第二套」样本进表 A／ADR；Z 族 S22 把其域依赖固化为封闭登记集（新增违规必红） | `verify/no-second-logic.md` S22、`verify/defects-registered.md` DEF-D62-05 |
| D-06 | 同名双投是否修 | **甲：只实测＋登记，不改 `DeepSeekAiChatService`** | 该件 0 变更；S34 四臂在真实装配点取到「8 枚、重名 1 枚 2 体、不抛」 | `test/native-regression.md` S34 |
| D-07 | 写面是否过三闸 | **甲：只跑拒绝向，零库写** | S32 真传输硬调写面 → 协议层拒；`two_ticket_draft` 零写入；写面名在 MCP 面不可见 | `demo/frames/09-write-tool-attempt.json`、`verify/db-probe.md` |
| D-08 | 测试规模与门控 | **甲：默认跑族一次跑齐＋B/D 族环境量门控** | 默认族 M/N/X/E/Z＝95 例；B/D 族 8 例走 `D62_BOOT_RUN`；类名无代际前缀 | `test/regression-full.md` |
| D-09 | 日志落点冲突 | **乙：不改 `logback-spring.xml`，用 `APP_LOG_HOME` 覆盖到 `logs\D62\`** | logback 0 变更；boot 臂应用日志实测落 `logs\D62\`（见留痕） | `startup/boot.md`、`logs/D62/mvn-28-final-with-boot.txt` |
| D-10 | catalog 元数据代次残留 | **甲：只登记，本代不改 catalog**（＋丙并行：断言补进 Z 族） | catalog／matrix／schema 全部 0 变更；`module`/`ledgerFile` 残留以 S22/登记集固化而非静默 | `scan/a3-skeleton-diff.md` §2、`verify/defects-registered.md` DEF-D62-04 |
| D-11 | 门控键名错配 | **甲：不改 pom，新臂走环境变量** | pom 0 变更；boot 族用 `@EnabledIfEnvironmentVariable(D62_BOOT_RUN)` | `verify/config-matrix.md` |
| D-12 | 表名三代并存 | **甲：只登记** | 代码内表名 0 变更；真库唯一实体为 `two_auth_principal`（本代实测） | `verify/db-probe.md`、DEF-D62-03 |
| D-13 | D61 点名的两项 | **甲：DEF-D61-02（400 错误体泄漏）本代立项；DEF-D61-01（bundle 抛异常）只登记** | 已立项并**整改完成**：新增 `McpErrorBodySanitizingServlet`＋注册改造；400 体 11480→79 字符；`McpToolBundle` 0 变更（只登记） | `verify/defects-registered.md` DEF-D62-01/02、`demo/frames/10-illegal-frame.json`、`verify/def-d62-01-illegal-frame-leak-before-fix.json` |
| D-14 | 架构图形态 | **甲：Mermaid `graph TD` 入文档① ＋ ASCII 拓扑为权威底稿** | 文档①含 Mermaid `graph TD`；未出 PNG | `docs/proj_docs/D62-01_*.md` §3 |
| D-15 | 上代 DEC-15 旧表名注释 | **甲：并入 D-12 一并裁决** | 未单列执行；随 D-12 只登记 | DEF-D62-03 |

## 2. L1（须逐项显式授权）执行台账

| 候选对象 | 任务书列出的 L1 风险 | 本代是否改动 | 授权依据 |
|---|---|---|---|
| `mcp\McpServerTransportConfiguration` | 替换 `SyncToolSpecification` bean／注册对象 | **是（+17／−4 行）** | D-01 乙＋D-02 甲＋D-13 甲 |
| `mcp\EquipmentStatusMcpTool` | `SERVER_INSTRUCTIONS` 文案失真 | **是（+11／−3 行）** | D-01 乙（三处"1"同改）＋Δ-D62-4 |
| `mcp\McpToolBundle` | 白名单扩面 | **否** | D-03 甲 |
| `mcp\McpResourceRegistrationConfiguration` | 资源面权限并轨 | **否** | D-05 甲 |
| `service\DeepSeekAiChatService` | 同名去重 | **否** | D-06 甲 |
| `mcp\McpClientBridgeConfiguration` | client 注头 | **否** | 未列入本轮推荐案 |
| `pom.xml` | 依赖／桥接键名 | **否** | D-11 甲 |
| `application*.yml` | 代次字样／排除列表 | **否** | D-11 甲（DEF-D62-02 只在测试侧补排除） |
| `logback-spring.xml` | 日志落点 | **否** | D-09 乙 |
| DDL／建表 | 新表 | **否**（沿用 D60 已建 `two_auth_principal`） | DEC-01 已结项，本代无新建 |
| 封闭枚举 | `ToolStatus`/`ToolReasonCode`/`ResultCode`/`ToolRiskLevel`/`ToolSideEffect` | **否**（现扫复核 7／12／23／4／4 全等） | I4 |
| `git add`／`commit`／`push` | 版本写操作 | **否**（只读 status／log／diff） | L1 默认禁，用户未授权 |

新增主源码件计数＝**2 件**（`CatalogMcpToolSpecFactory`、`McpErrorBodySanitizingServlet`），在 D-02／D-13 上限 3 件内。

## 3. 数据边界（DEC-02 跨代沿用，逐字执行）

- 写入对象仅 **`two_auth_principal`** 一张表；三轴 id 一律 `two-fixture-` 前缀；`@AfterAll` 按前缀清理。
- 终态实测：**表 55 张、`two-fixture-` 前缀表 0、`two_auth_principal` 总行数 0、其中 `two-fixture-` 残留 0**（`verify/db-probe.md`）。
- 写面 `create_ticket_draft` 走 D-07 甲拒绝向 → `two_ticket_draft`／`two_ticket_approval` **零写入**（未新建表、未 ALTER）。

## 4. 本轮新出、需用户在结项时知悉（非阻塞，未自行扩权）

1. **对外可见差异 Δ-D62-A**：MCP 面 `get_device_status` 的 `title` 由母版件硬编码「设备状态查询」改为取契约原文「**设备状态检索**」。这是泛化后唯一对外可见的字段变化，工厂逐字段对照测试已用 `assertNotEquals` 锁死母版失真（`McpSurfaceExpansionTest.parityWithMasterTemplate`）。若用户要求保持旧字面量，需反向改契约或改前代件，属另轮授权。
2. **DEF-D62-02（profile 覆盖缺陷，未整改）**：`application-mcpclient.yml:8` 以单值写法覆盖主 `application.yml:14` 的 `spring.autoconfigure.exclude` 列表，导致 `DeepSeekChatAutoConfiguration` 在无 Key 的 boot 臂复活并使上下文启动失败。本轮**仅以测试侧属性补全两条排除**绕过（D-11 甲未授权改 yml）。建议下代把该 profile 键改为列表形态并加一条装配断言。
3. **族内配额偏差 Δ-D62-R1**：任务书 §5.1 建议 B 族 ≥10 例、D 族 ≥6 例；本代把 B／D 合并为一类 8 臂（S26–S33），每臂对应一个在册场景，**判据覆盖未减、臂数未按配额拆分**。默认族 95 例已远超 §5.1 下限 55 例，总数 103 ≥ 71。
