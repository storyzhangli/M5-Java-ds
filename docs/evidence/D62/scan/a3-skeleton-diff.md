# D62-A3｜骨架语义对账（D61 母本 → D62 骨架，只读）

命令口径（PowerShell）：`git diff --no-index --stat / -U1` 对 `D61\D61_MCP_FATT\src\main` 与 `D62\D62_MCP_NATIVE\src\main` 逐目录比较。原始输出归档：`scan\a3-resources-diff-raw.txt`（23269 B，含 git 的 CRLF 警告行，非差异内容）。

## 1. 差异总量

| 范围 | 差异件数 | 定性 |
|---|---|---|
| `src/main/java/com/zl/**` | **454 件全部命中差异**（终扫对账：D61 模块 454／D62 骨架 HEAD 454／D62 现态 456；本行原记 455 为笔误，已按实测更正） | 代次重命名（`com.zl.d61` → `com.zl.d62`、`D61SpringAiApplication` → `D62SpringAiApplication`），单件差异 2～42 行 |
| `src/main/resources/**` | **3 件** | 见 §2 逐条 |

结论：D62 骨架＝D61 完整项目的机械改名，主源码逻辑零差异（`--stat` 显示的行数即为包名字符串出现次数）；本轮迭代的功能面唯一变化来自执行轮自身（`CatalogMcpToolSpecFactory` + 2 件修改）。

## 2. 资源三件差异逐条

| 文件 | 差异位置（D61 侧行号） | 内容 | 定性 |
|---|---|---|---|
| `application.yml` | L48 | `spring.ai.mcp.server.name`: `d61-equipment-status-server` → **`d62-equipment-status-server`** | D-10 甲三处双锁的键位面，改名符合本代语义 |
| `application.yml` | L66 | `spring.ai.mcp.client.name`: `d61-local-status-client` → **`d62-local-status-client`** | 同上 |
| `application.yml` | L141 | `embedding.index-version`: `d61-local-384-v1` → **`d62-local-384-v1`** | 索引版本位改名，无运行期影响 |
| `application.yml` | L415 | 注释内 `d61_auth_principal` → **`d62_auth_principal`** | 注释随改名漂移，与线级新规（身份表统一 `two_auth_principal`）不一致 → 登记 DEF-D62-03 |
| `tool-catalog/permission-side-effect-matrix.json` | L125/L191/L220/L236 | `d61_table_extract`/`d61_auth_principal` → `d62_*`；`com.zl.d61.tool.draft.*` → `com.zl.d62.*` | 表名/FQCN 字符串被改名连带，但同行 `evidenceAnchor` 仍指 `docs/evidence/D61/**` → 跨代证据路径残留，登记 DEF-D62-04 |
| `tool-catalog/tool-catalog.json` | L3 | `catalogId`: `d61-tool-catalog` → **`d62-tool-catalog`** | 正常 |
| `tool-catalog/tool-catalog.json` | L4 | `module`: **仍为 `D61/D61_MCP_RPTB`**（未随代次改） | 在册残留，本轮复核仍在（现扫正则命中） → 登记 DEF-D62-04 |
| `tool-catalog/tool-catalog.json` | `ledgerFile` | **仍为 `docs/temp_docs/D61/tool-ledger.jsonl`** | 在册残留；本代 boot 臂已用测试侧属性覆盖为 `target/d62-boot-ledger.jsonl`（D-11 甲不改主配置） |
| `tool-catalog/tool-catalog.json` | L158 | `catalogVersion` 保持 **v7**，7 枚条目（6 只读 + `create_ticket_draft`） | 契约面本代未变更，工厂与对照表以此为唯一权威 |

## 3. 换行口径

`git diff` 警告显示仓内既有文件工作副本为 **LF**，且 `core.autocrlf=true`、仓根与模块根均无 `.gitattributes`（`Test-Path` 均为 False）。按线级 §5.3「对齐同目录同类前代文件」，本轮新建件（12 个 java 件）统一 **UTF-8 无 BOM + LF**，实测 `CR=0`、`BOM=False`，见 `verify/hygiene.md`。

> 风险提示（不改代码，仅登记）：`core.autocrlf=true` 且无 `.gitattributes` 时，未来 `git add` 可能把 LF 文件转 CRLF 入库。本代未产生任何 commit（L1），故无影响。

## 4. 改造前 MCP 工具面基线（`git diff -U3` 原文，见 `git\main-diff-raw.txt`）

骨架期（HEAD `ee55359`）MCP server 面**只有 1 枚**工具，两处直接证据：

1. `McpServerTransportConfiguration` 改造前原行：
   `return List.of(new McpServerFeatures.SyncToolSpecification(tool.spec(), tool::handle));`
   （单枚 `EquipmentStatusMcpTool`，日志键为 `d62_mcp_tool_spec_registered`，单数）
2. `EquipmentStatusMcpTool.SERVER_INSTRUCTIONS` 改造前原文：
   `"equipment-status MCP surface: exactly one read-only catalog tool (get_device_status). ..."`

即「MCP 面＝catalog 只读子集」在骨架期不成立（catalog 7 枚 vs MCP 面 1 枚），本代改造正是补齐这一缺口；改造后两面枚数差恒为写面 1 枚，由 M/X 族与 B/D 族双向钉住。

