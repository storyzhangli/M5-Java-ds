package com.zl.d59.mcp;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

/**
 * R01｜代际归属：D59 重建（D-07 甲；D58 McpTestFixtures 同位件，工具面聚焦版——
 * 资源/Prompt 面夹具不移植，三面回归走 A18 跨代臂，U13 在册）。
 * 判据来源：任务书 §5 S 表（设备枚+写面枚的正负同权夹具）。
 *
 * <p>客户端集成测试的假 server 工具面：设备枚（{@code get_device_status}，与 F20 在册名
 * 逐字同形）+ 写面枚（{@code create_ticket_draft}，R1-c 负向锚——白名单必须挡掉它）
 * + 杂项枚（{@code noise_tool}，过滤面第三证）。</p>
 */
final class McpTestFixtures {

    static final String DEVICE_TOOL = "get_device_status";
    static final String WRITE_TOOL = "create_ticket_draft";
    static final String NOISE_TOOL = "noise_tool";
    static final String SLOW_TOOL = "slow_tool";

    private McpTestFixtures() {
    }

    /** 在册设备枚入参形状（简化形；权威 schema 属内环，harness 只做客户端面）。 */
    static McpSchema.JsonSchema deviceSchema() {
        return new McpSchema.JsonSchema("object",
                Map.of("deviceId", Map.of("type", "string")),
                List.of("deviceId"), null, null, null);
    }

    /** 通用工具 spec 工厂：Tool(builder 形) + 2 参 SyncToolSpecification（D58 javap 在册）。 */
    static SyncToolSpecification tool(String name, String desc,
                                      BiFunction<McpSyncServerExchange, Map<String, Object>, CallToolResult> handler) {
        McpSchema.Tool t = McpSchema.Tool.builder()
                .name(name)
                .description(desc)
                .inputSchema(deviceSchema())
                .build();
        return new SyncToolSpecification(t, (exchange, args) -> handler.apply(exchange, args));
    }

    /** 设备枚（OK 语义：稳定文本，零路径零堆栈）。 */
    static SyncToolSpecification deviceOk() {
        return tool(DEVICE_TOOL, "d59 fixture device status", (ex, args) ->
                new CallToolResult(List.of(new McpSchema.TextContent(
                        "{\"toolName\":\"" + DEVICE_TOOL + "\",\"status\":\"OK\","
                                + "\"deviceId\":\"" + args.get("deviceId") + "\"}")), false));
    }

    /** 写面枚（R1-c 反证——被调用即失败断言的靶）。 */
    static SyncToolSpecification writeTool() {
        return tool(WRITE_TOOL, "d59 fixture write tool", (ex, args) ->
                new CallToolResult(List.of(new McpSchema.TextContent("WRITE_CALLED")), false));
    }

    /** 杂项枚（白名单第三拒证）。 */
    static SyncToolSpecification noiseTool() {
        return tool(NOISE_TOOL, "d59 fixture noise", (ex, args) ->
                new CallToolResult(List.of(new McpSchema.TextContent("NOISE")), false));
    }

    /** 慢枚（S8 超时臂靶：handler 内 sleep，调用计数留痕证明确实到服）。 */
    static SyncToolSpecification slowTool(AtomicInteger counter, long millis) {
        return tool(SLOW_TOOL, "d59 fixture slow", (ex, args) -> {
            counter.incrementAndGet();
            try {
                Thread.sleep(millis);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
            return new CallToolResult(List.of(new McpSchema.TextContent("SLOW_DONE")), false);
        });
    }

    /** 抛错枚（S 面错误帧卫生靶：message 含敏感串，必须零入帧）。 */
    static SyncToolSpecification boomTool(String stableWord) {
        return tool("boom_tool", "d59 fixture boom", (ex, args) -> {
            throw new IllegalStateException(stableWord + " internal detail /absolute/marker");
        });
    }

    static List<SyncToolSpecification> devicePair() {
        return List.of(deviceOk(), writeTool());
    }

    static List<SyncToolSpecification> trio() {
        return List.of(deviceOk(), writeTool(), noiseTool());
    }

    /** 工具面 capability（声明 listChanged，S11 丙取证的前提声明面）。 */
    static McpSchema.ServerCapabilities toolsOnly() {
        return McpSchema.ServerCapabilities.builder().tools(true).build();
    }

    static McpPipeHarness.Spec toolsSpec(List<SyncToolSpecification> tools) {
        return McpPipeHarness.Spec.of(List.of(), List.of(), List.of(), tools, toolsOnly());
    }
}
