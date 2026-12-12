# D59-A11｜前代件改动对账（D-03 甲授权口径，待裁登记）

- 文件：`D59/D59_MCP_CI/src/main/java/com/zl/d59/service/DeepSeekAiChatService.java`
- 前态：HEAD blob sha1 = `f0b59188b8d6844d75ccd0a4473b45c0e1135c8f`（锚 1b645fa，porcelain=0 时点）
- 后态：工作区 SHA256 = `80909DD152890469FB4CD928E19F4DED06E684107F177CEE1E04F7428C705774`
- numstat：+40 / -4（唯一前代件改动；ToolRegistrationGuard/ToolCatalog/CatalogToolCallbackProvider 零触碰）
- diff 全文：docs\temp_docs\D59\deepseek-diff.txt（临时件，gitignore 命中）

## 改动语义（三处一体）

1. import 增 2：`D59McpToolBundle`、`org.springframework.ai.tool.ToolCallback`（零删除）。
2. 第二可选注入口：volatile 字段 + `@Autowired(required=false)` setter + `isMcpDeviceMounted()` 诊断面（与 modelFacing 同纪律，未开即 null）。
3. `buildModelOptions`：合并数组（catalog 前、MCP 后）；**零差异承诺**——bundle==null 时逐字等价原逻辑（provider==null → 原表达式；provider!=null → beginChain + 单源数组）。

## 判据关联

- R1-b：调用链 options 产地仍唯一（L398/L406 语义位点未迁移，四出口 :187/:216/:246/:261 自动继承）。
- I2/I3：注入的是 bundle（非 ToolCallback/Provider bean），守卫 L182/L208 收集面零变化（A10 复证在册）。
- L1 登记：本件属任务书 §0.2 前代件清单第 2 项，按 §0.5 D-03 甲默认执行，改判以最小 diff 返工。
