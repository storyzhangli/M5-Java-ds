# ADR-D58-01｜资源白名单与 Prompt 声明集的唯一权威链

- 状态：Accepted（R01 实施即证据）
- 日期：2026-12-11｜关联：任务书 §6.1/§6.2/裁决二·三；sdk-probe P1/P2/A6b；surefire 92 例

## 背景

MCP 净新增 resources/prompts 暴露面若沿用"路径映射"惯例（uri→文件系统/DB 查询拼接），将把白名单问题降格为运行时字符串安全问题，且 prompt 变量清单易出现 spec 侧与实体侧双源漂移（D56/D57 的 I5/I6 泄漏红线在前代已有实测教训）。

## 决策

1. **资源面唯一权威=McpResourceBoundary 静态白名单**：3 文档 uri + 8 chunkId + 1 uriTemplate 全部逐字在册；`parse` 为唯一入口（scheme/宿主等值、段字符集锚定 AccessPolicyService 口径、显式拒点段、不受理 query/fragment）；**禁任何路径映射**（无 File/Paths/资源加载器拼接——l05 静态轨封死）。
2. **正文唯一源=KnowledgeCorpus**：handler 内 restoreFrom→parse→visible→语料四段固定序；越权与不存在**协议层同形**（I8：-32002/"Resource not found"/data.uri 三字段一致，p04 实测钉死）。
3. **Prompt 声明集唯一权威=库实体 variables**：装配期单次解析（findActiveById→EXPOSED_SCENE 过滤）；渲染唯一通道 PromptTemplateService.render（dv 兜底为既有语义，禁 handler 二次注入）；未声明键拒绝只回**键名**（S9，响应帧零值实证 n05）。
4. **归因三态权威=DocumentAttributionPort**：port null=档②fixture 显式放行带（生产路径 port 在位）；UNKNOWN 拒；ATTRIBUTED 交 AccessGuard 且 guard 缺席 fail-closed（p08）；拒绝一律转同形（guard 敏感 message 零外泄 p07）。

## 后果

- 白名单/语料错配在**装配期 fail-fast**（带病启动不可能）；新增文档必须同时改 boundary+语料+§6.1 表三处，漂移由 CatalogContractConsistencyTest/帧断言拦截。
- 归因端口缺席时资源面退化为 fixture 语义——已在类注记与终报申报（非生产默认；生产 boot 态 port bean 在位）。
- 服务面 HTTP 会话议题（S137）与本决策正交：三面装配与 handler 语义已按 stdio/管道/HTTP-hello 三轨验证。
