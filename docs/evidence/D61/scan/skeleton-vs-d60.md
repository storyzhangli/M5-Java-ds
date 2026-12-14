# D61 A2｜骨架 vs D60 全量语义复核（归一化逐件比对，非抽样）

- 脚本：``docs\temp_docs\D61\gen-skeleton-diff-v3.ps1``；本件数字全部由脚本现算。
- 比对面：``D60_MCP_IAATB\src\main`` 对 ``D61_MCP_FATT\src\main``（java＋resources 全量逐件）。
- 归一口径（唯一豁免）：文本与相对路径内 ``(?i)d6[01]`` → ``DNN``，吸收克隆的代次改名面（包名／主类名／模块名／bean 名／配置键）。
- 分类判据（自上而下）：IDENTICAL → LAYOUT（去空白相同）→ COMMENT_ONLY（差异行全为注释/空行，含 yaml ``#``）→
  IMPORT_ONLY（差异行全为 **同包** import 增删，语义惰性）→ SEMANTIC（其余）。
- 版本沿革：v1 按下标逐行比（插入删除致行错位，虚报 26 件）作废；v2 用 ``git diff --no-index`` 取真差异行，
  但未识别 yaml 注释与同包 import，误判 17 件为 SEMANTIC；v3 补两类判据并输出逐行明细（§5）供复核。

## 1. 总量

| 分类 | 数量 | 口径 |
|---|---|---|
| D61 侧归一路径数 | 485 | `src/main` 全量 |
| D60 侧归一路径数 | 484 | 同口径 |
| IDENTICAL | 465 | 归一后逐字相同 |
| LAYOUT | 0 | 去全部空白后相同 |
| COMMENT_ONLY | 1 | 差异行全为注释/空行 |
| IMPORT_ONLY | 16 | 差异行全为同包 import 增删（语义惰性） |
| **SEMANTIC** | **2** | 含真实代码语义差异 |
| 其中本代授权改动件 | 2 | §9 授权（filter／bridge） |
| 其中非授权件 | 0 | 见 §5，本代零改动只登记 |
| 仅 D61 有 | 1 | 见 §3 |
| 仅 D60 有 | 0 | 见 §3 |

## 2. 非 IDENTICAL 件逐件定性

| 分类 | 归一路径 | 差异行数 | 差异明细（归一后原文，节选） |
|---|---|---|---|
| COMMENT_ONLY | `resources/application.yml` | 1 | -    # （T-K 三断言件级定位见 evidence/DNN/test/）。 |
| IMPORT_ONLY | `java/com/zl/DNN/access/AccessConfiguration.java` | 3 | +import com.zl.DNN.access.AccessGuard; ~ +import com.zl.DNN.access.AccessPolicyService; ~ +import com.zl.DNN.access.AccessProperties; |
| IMPORT_ONLY | `java/com/zl/DNN/access/AccessGuard.java` | 1 | +import com.zl.DNN.access.AuthContext; |
| IMPORT_ONLY | `java/com/zl/DNN/access/McpBearerContext.java` | 1 | +import com.zl.DNN.access.AuthContextHolder; |
| IMPORT_ONLY | `java/com/zl/DNN/knowledge/chunking/TextCleaner.java` | 1 | +import com.zl.DNN.knowledge.chunking.CleanedDocument; |
| IMPORT_ONLY | `java/com/zl/DNN/knowledge/embedding/ChunkEmbeddingService.java` | 1 | +import com.zl.DNN.knowledge.embedding.EmbeddingCostEstimate; |
| IMPORT_ONLY | `java/com/zl/DNN/knowledge/table/TableRecordService.java` | 1 | +import com.zl.DNN.knowledge.table.TableDegrade; |
| IMPORT_ONLY | `java/com/zl/DNN/knowledge/vectorindex/repository/VectorChunkRepository.java` | 1 | +import com.zl.DNN.knowledge.vectorindex.repository.VectorIndexTaskRow; |
| IMPORT_ONLY | `java/com/zl/DNN/mcp/McpResourceRegistrationConfiguration.java` | 1 | +import com.zl.DNN.mcp.McpAuthContextBridge; |
| IMPORT_ONLY | `java/com/zl/DNN/rerank/experiment/RerankValueExperimentRunner.java` | 4 | +import com.zl.DNN.rerank.experiment.RerankDecisionEvaluator; ~ +import com.zl.DNN.rerank.experiment.RerankDecisionRecord; ~ +import com.zl.DNN.rerank.experiment.RerankExperimentGroup; ~ +import com.zl.DNN.rerank.experiment.RerankGroupSummary; |
| IMPORT_ONLY | `java/com/zl/DNN/rerank/LocalLexicalReranker.java` | 3 | -import com.zl.DNN.rerank.RerankCandidate; ~ -import com.zl.DNN.rerank.RerankOutcome; ~ -import com.zl.DNN.rerank.RerankedHit; |
| IMPORT_ONLY | `java/com/zl/DNN/rerank/RerankController.java` | 2 | -import com.zl.DNN.rerank.LocalLexicalReranker; ~ -import com.zl.DNN.rerank.RerankRequest; |
| IMPORT_ONLY | `java/com/zl/DNN/service/DeepSeekAiChatService.java` | 4 | +import com.zl.DNN.service.AiChatService; ~ +import com.zl.DNN.service.ChatInvocation; ~ +import com.zl.DNN.service.StreamChunk; ~ +import com.zl.DNN.service.ThinkingSettings; |
| IMPORT_ONLY | `java/com/zl/DNN/tool/adapter/DisabledSparePartQueryAdapter.java` | 1 | -import com.zl.DNN.tool.adapter.TableOrDocSourcedSparePartAdapter; |
| IMPORT_ONLY | `java/com/zl/DNN/tool/draft/MybatisTicketDraftRepository.java` | 1 | +import com.zl.DNN.tool.draft.TicketDraftIdempotencyPolicy; |
| IMPORT_ONLY | `java/com/zl/DNN/tool/ToolCatalog.java` | 1 | +import com.zl.DNN.tool.ToolCatalogLoader; |
| IMPORT_ONLY | `java/com/zl/DNN/tool/ToolInvokeService.java` | 3 | +import com.zl.DNN.tool.ToolExecutionResult; ~ +import com.zl.DNN.tool.ToolFailureKind; ~ +import com.zl.DNN.tool.ToolInvocationRequest; |
| SEMANTIC | `java/com/zl/DNN/access/AuthContextFilter.java` | 27 | +    static final String MCP_ENDPOINT_PATH = "/api/v1/mcp"; ~ +        if (targetsMcpEndpoint(request)) { ~ +            response.setStatus(mcpRejectStatus(reasonCode)); ~ +            response.setContentType("application/json;charset=UTF-8"); ~ +import com.zl.DNN.access.McpBearerContext; |
| SEMANTIC | `java/com/zl/DNN/mcp/McpClientBridgeConfiguration.java` | 8 | -            @Value("${spring.ai.mcp.client.name:DNN-local-status-client}") String clientName) { ~ +            @Value("${spring.ai.mcp.client.name:DNN-local-status-client}") String clientName, ~ +            @Value("${spring.ai.mcp.client.connect-timeout:3s}") Duration connectTimeout, ~ +          … |

## 3. 单侧存在件

- 仅 D61：java/com/zl/DNN/mcp/McpClientHealthProbe.java
- 仅 D60：（无）

## 4. 与任务书在册口径对账（F04/F05：434 归一同／18 排版差异／0 语义差异）

- 本代归一口径下 **IDENTICAL=465**，非 IDENTICAL 共 19 件；
  其中 LAYOUT=0／COMMENT_ONLY=1／IMPORT_ONLY=16／SEMANTIC=2。前代「18 排版差异」与本代「注释＋同包 import」类件数（17）
  属同一现象的不同分类口径，本代按 §5.3 规则登记为口径差异而非冲突。
- 「0 语义差异」判词：**复证成立**：除 §9 授权改动外未发现语义差异，前代「0 语义差异」口径成立。
- 注意：同包 ``import`` 冗余增删在本代单列为 IMPORT_ONLY——它不改变编译语义，但**不是排版差异**，
  前代若把它计入「18 排版差异」属分类不严，本代如实分列。

## 5. 非授权面 SEMANTIC 件明细（本代零改动）

（无）

*生成时间 2026-12-14 12:23:12；归一临时件留在 ``docs\temp_docs\D61\norm-diff\``（禁自动删除）。*
