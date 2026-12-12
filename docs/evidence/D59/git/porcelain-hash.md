# D59 R01｜porcelain 归属与锚件 hash（A22）

终态时点：2026-12-12（run-11 全绿后）｜锚 HEAD `1b645fa` 零漂移｜零 commit/零 add 全程执行

## porcelain（6 行，逐条归属）

| 行 | 状态 | 归属 |
|---|---|---|
| D59/D59_MCP_CI/src/main/java/com/zl/d59/service/DeepSeekAiChatService.java | M | 本代前代件改造（+40/-4 三处一体，全文 diff=docs/temp_docs/D59/deepseek-diff.txt） |
| D59/D59_MCP_CI/src/main/java/com/zl/d59/mcp/D59McpToolBundle.java | ?? | 本代新主码件（含 run-06 修订惰性面） |
| D59/D59_MCP_CI/src/main/java/com/zl/d59/mcp/McpClientBridgeConfiguration.java | ?? | 本代新主码件（S146 手搓 transport 版） |
| D59/D59_MCP_CI/src/test/java/ | ?? | 本代测试族 10 类 + 基座 3 件 |
| D59/D59_MCP_CI/src/test/resources/application-mcpclient.yml | ?? | 本代测试 profile（含 exclude 位） |
| docs/evidence/D59/ | ?? | 本代证据目录（gitignore 外，历史同轨口径） |

temp_docs/D59 增量件（ProbeD59Client.java/cp-d59.txt/javap-ac-server.txt/deepseek-diff.txt 等）全部命中 `.gitignore` D*/docs/temp_docs 规则不出现在 porcelain——禁删纪律沿。

## 锚件 hash（git blob sha1 同算法 before/after）

| 件 | before(HEAD) | after(工作区) | 判定 |
|---|---|---|---|
| DeepSeekAiChatService.java | f0b59188b8d6 | 717895c24640 | **DIFF=本代唯一 M 锚件（授权改造面）** |
| D59McpToolBundle.java | ABSENT_AT_HEAD | cd7320f43c9e | 新增 |
| McpClientBridgeConfiguration.java | ABSENT_AT_HEAD | d6afb2181c36 | 新增 |
| application-mcpclient.yml | ABSENT_AT_HEAD | 31ff77ba53e3 | 新增 |
| D59_MCP_CI/pom.xml | a5e71c754d41 | a5e71c754d41 | **EQ 零动** |
| application.yml（主） | 2aeb8765fbf0 | 2aeb8765fbf0 | **EQ 零动（I7 缺省语义钉死兑现）** |
| tool-catalog.json | b77d5d7a9c18 | b77d5d7a9c18 | **EQ 零动（契约冻结承诺兑现）** |

## hash-before 补记说明

P3 开工前未单列冻结动作；本表 before 列直接取 HEAD blob（锚件自 P0 对账后无第三方写入，P0 三向 EQ 证据 git/pom-index-check.md 在案），等效成立。
