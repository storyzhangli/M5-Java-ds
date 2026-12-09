# A5 · MCP 键位实物全量（本地 jar spring-configuration-metadata.json，非网页抄录，2026-12-09 17:52:16）

== server mcp 域 24 键 ==
- spring.ai.mcp.server.annotation-scanner.enabled default=True type=java.lang.Boolean
- spring.ai.mcp.server.base-url default= type=java.lang.String
- spring.ai.mcp.server.capabilities.completion default=True type=java.lang.Boolean
- spring.ai.mcp.server.capabilities.prompt default=True type=java.lang.Boolean
- spring.ai.mcp.server.capabilities.resource default=True type=java.lang.Boolean
- spring.ai.mcp.server.capabilities.tool default=True type=java.lang.Boolean
- spring.ai.mcp.server.enabled default=True type=java.lang.Boolean
- spring.ai.mcp.server.instructions default= type=java.lang.String
- spring.ai.mcp.server.keep-alive-interval default= type=java.time.Duration
- spring.ai.mcp.server.name default=mcp-server type=java.lang.String
- spring.ai.mcp.server.prompt-change-notification default=True type=java.lang.Boolean
- spring.ai.mcp.server.protocol default=sse type=org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties$ServerProtocol
- spring.ai.mcp.server.request-timeout default=20s type=java.time.Duration
- spring.ai.mcp.server.resource-change-notification default=True type=java.lang.Boolean
- spring.ai.mcp.server.sse-endpoint default=/sse type=java.lang.String
- spring.ai.mcp.server.sse-message-endpoint default=/mcp/message type=java.lang.String
- spring.ai.mcp.server.stdio default=False type=java.lang.Boolean
- spring.ai.mcp.server.streamable-http.disallow-delete default=False type=java.lang.Boolean
- spring.ai.mcp.server.streamable-http.keep-alive-interval default= type=java.time.Duration
- spring.ai.mcp.server.streamable-http.mcp-endpoint default=/mcp type=java.lang.String
- spring.ai.mcp.server.tool-change-notification default=True type=java.lang.Boolean
- spring.ai.mcp.server.tool-response-mime-type default= type=java.util.Map<java.lang.String,java.lang.String>
- spring.ai.mcp.server.type default=sync type=org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties$ApiType
- spring.ai.mcp.server.version default=1.0.0 type=java.lang.String

== client mcp 域 13 键 ==
- spring.ai.mcp.client.annotation-scanner.enabled default=True type=java.lang.Boolean
- spring.ai.mcp.client.enabled default=True type=java.lang.Boolean
- spring.ai.mcp.client.initialized default=True type=java.lang.Boolean
- spring.ai.mcp.client.name default=spring-ai-mcp-client type=java.lang.String
- spring.ai.mcp.client.request-timeout default=20s type=java.time.Duration
- spring.ai.mcp.client.root-change-notification default=True type=java.lang.Boolean
- spring.ai.mcp.client.sse.connections default= type=java.util.Map<java.lang.String,org.springframework.ai.mcp.client.common.autoconfigure.properties.McpSseClientProperties$SseParameters>
- spring.ai.mcp.client.stdio.connections default= type=java.util.Map<java.lang.String,org.springframework.ai.mcp.client.common.autoconfigure.properties.McpStdioClientProperties$Parameters>
- spring.ai.mcp.client.stdio.servers-configuration default= type=org.springframework.core.io.Resource
- spring.ai.mcp.client.streamable-http.connections default= type=java.util.Map<java.lang.String,org.springframework.ai.mcp.client.common.autoconfigure.properties.McpStreamableHttpClientProperties$ConnectionParameters>
- spring.ai.mcp.client.toolcallback.enabled default=True type=java.lang.Boolean
- spring.ai.mcp.client.type default=sync type=org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties$ClientType
- spring.ai.mcp.client.version default=1.0.0 type=java.lang.String

注：A6 实证的 tool-callback-converter 键在本 metadata 中**不存在**（U1 预言证实），键位全集须 javap 补充。
