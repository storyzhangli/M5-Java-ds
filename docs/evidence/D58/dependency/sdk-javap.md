# dependency javap 复证（D58-R01，SDK 0.18.3 记录件 ctor 全集）

- ErrorCodes 实测 6 枚值：PARSE_ERROR=-32700 / INVALID_REQUEST=-32600 / METHOD_NOT_FOUND=-32601 / INVALID_PARAMS=-32602 / INTERNAL_ERROR=-32603 / **RESOURCE_NOT_FOUND=-32002**；**无 PROMPT_NOT_FOUND**（F08 复证）。
- `McpError`：`public static final Function<String,McpError> RESOURCE_NOT_FOUND`（I8 同形工厂）+ `builder(int).message().data().build()` + `getJsonRpcError()`。
- `SyncResourceSpecification(Resource, BiFunction<exchange,ReadResourceRequest,ReadResourceResult>)`；`SyncPromptSpecification(Prompt, BiFunction<…,GetPromptRequest,GetPromptResult>)`（C09 复证）。
- `Resource.builder()` 全链 uri/name/title/description/mimeType/size/annotations/meta；`TextResourceContents(String uri,String mimeType,String text)` 三参 canonical。
- `Prompt(String name,String description,List<PromptArgument>)` 三参 + 四参(含 title)；`PromptArgument(name,description,Boolean)` 三参 + 四参(含 title)；`PromptMessage(Role,Content)`，Role=enum{USER,ASSISTANT}；`GetPromptResult(String description,List<PromptMessage>)`。
- `ServerCapabilities.Builder`：resources(Boolean listChanged,Boolean subscribe) / prompts(Boolean) / tools(Boolean) / completions() / logging()。
- `McpSyncClient`：initialize/listResources(String)/readResource(Resource 或 ReadResourceRequest)/listPrompts/getPrompt(GetPromptRequest)/callTool。
- SyncSpecification 注册口：resources(List|Map|varargs)/prompts(…)/tools(…)/capabilities(ServerCapabilities)/serverInfo(String,String)——**无单数 resource()/prompt()**（F08 复证）。
