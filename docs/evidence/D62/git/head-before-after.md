# Git 基线与终态对账（执行轮）

命令源：`D:\SoftwareInstall\Git\cmd\git.exe`，工作目录＝仓根 `E:\AI\project\AI-Learning-two-lp\M5-Java-ds`

## 1. HEAD

| 项 | 值 |
| --- | --- |
| 执行轮起始 HEAD | `ee55359`（提交标题：`D62 项目基础骨架`） |
| 执行轮终态 HEAD | **`ee55359`（未变）** |
| 本轮 commit / push | **零次**（L1 默认禁令，未获授权，未执行） |
| 执行轮起始 porcelain（tracked） | **0 条**（工作区干净） |

## 2. 终态 porcelain（现扫 7 条，全部落在授权对象内）

```text
 M D62/D62_MCP_NATIVE/src/main/java/com/zl/d62/mcp/EquipmentStatusMcpTool.java
 M D62/D62_MCP_NATIVE/src/main/java/com/zl/d62/mcp/McpServerTransportConfiguration.java
?? D62/D62_MCP_NATIVE/src/main/java/com/zl/d62/mcp/CatalogMcpToolSpecFactory.java
?? D62/D62_MCP_NATIVE/src/main/java/com/zl/d62/mcp/McpErrorBodySanitizingServlet.java
?? D62/D62_MCP_NATIVE/src/test/java/
?? docs/evidence/D62/
?? logs/
```

| 类别 | 计数 | 明细 |
| --- | --- | --- |
| 修改（`M`） | 2 | 见上（§7 装配改造＋`SERVER_INSTRUCTIONS` 文案更正） |
| 新增 main（`??`） | 2 | `CatalogMcpToolSpecFactory.java`（11264 B／210 行）、`McpErrorBodySanitizingServlet.java`（14984 B／379 行） |
| 新增 test 树 | 8 件 | 6 测试类＋`McpTestHarness`＋`ToolSurfaceFixture` |
| 新增证据／日志树 | 2 目录 | `docs/evidence/D62/`、`logs/`（`logs/D62/mvn-01…32`） |
| **未授权文件变更** | **0** | 无 `pom.xml`、无 `src/main/resources`、无既有 yml、无前代交付件改动 |

## 3. main 侧差异统计（`git diff --numstat`，现扫）

| 文件 | 增 | 删 |
| --- | --- | --- |
| `EquipmentStatusMcpTool.java` | **15** | **3** |
| `McpServerTransportConfiguration.java` | **24** | **6** |
| 合计 | **39** | **9** |

原文差异存 `git/main-diff-raw.txt`（4687 B；本轮已由 CRLF 归一为 LF，见 `verify/hygiene.md`）。

> 口径更正说明：本代早前在册的"28 insertions／7 deletions"是 **D-13 甲整改之前**的测量值；加入 `McpErrorBodySanitizingServlet` 与 servlet 注册改造后，现扫值为 **39／9**。以现扫为准。

## 4. 换行与属性口径（实测）

```text
core.autocrlf = true
.gitattributes 存在性 = False
```

- 实测 `git diff` 附带告警：`LF will be replaced by CRLF the next time Git touches it`（两个被修改的 main 件）。
- 结论：仓内既有 java 件工作副本现为 **LF**，而 `autocrlf=true` 且无 `.gitattributes` → 一旦 git 触写即翻转为 CRLF。本代自建件（main 2 件＋test 8 件＋md 17 件＋raw 5 件）统一 **UTF-8 无 BOM＋LF**，与同目录前代件一致。
- **未新增 `.gitattributes`**：属仓库级配置变更，超出本轮授权（one 线已有同类治理件，two 线不跨线照抄）→ 登记为遗留事项，见 `verify/defects-registered.md` 与本轮"待用户裁决"清单。

## 5. 复证命令

```powershell
# Shell: PowerShell
Set-Location 'E:\AI\project\AI-Learning-two-lp\M5-Java-ds'
$g='D:\SoftwareInstall\Git\cmd\git.exe'
& $g rev-parse --short HEAD
& $g status --porcelain
& $g diff --numstat -- 'D62/D62_MCP_NATIVE/src/main'
& $g config --get core.autocrlf
Test-Path -LiteralPath '.gitattributes'
```
