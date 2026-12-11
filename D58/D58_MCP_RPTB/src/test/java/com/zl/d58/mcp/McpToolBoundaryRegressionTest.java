package com.zl.d58.mcp;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 6 例）｜判据：R2-1 工具面不扩守卫（净新增资源/Prompt 面后
 * tools/list 仍恰一枚、面间正交）。
 * 口径登记：本类以契约同形 stub（name=equipment_status、schema 最小）验证注册面边界；
 * 真实 EquipmentStatusMcpTool 端到端臂在 boot 冒烟（P4）与 D57 工具族在册守卫；
 * 两轨分离避免跨代断言耦合。
 * 关联锚：McpServer.sync tools(List) 注册口（F07/C10）；autoconfig tool-callback-converter
 * =false 内环零转换基线不受本代影响（D57 在役键位）。
 */
@DisplayName("D58 工具边界回归（恰一枚/三面正交/声明稳定）")
class McpToolBoundaryRegressionTest {

    static McpPipeHarness h;

    static SyncToolSpecification stubTool() {
        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("equipment_status")
                .description("stub for boundary regression")
                .inputSchema(McpPipeHarness.JM, "{\"type\":\"object\",\"properties\":{},\"required\":[]}")
                .build();
        return new SyncToolSpecification(tool, (ex, args) ->
                new McpSchema.CallToolResult("STUB-OK", Boolean.FALSE));
    }

    @BeforeAll
    static void setUp() {
        h = McpPipeHarness.builder().spec(McpPipeHarness.Spec.of(
                McpTestFixtures.resourceSpecs(McpTestFixtures.corpus(), null, null),
                McpTestFixtures.templateSpecs(McpTestFixtures.corpus(), null, null),
                McpTestFixtures.promptSpecs(McpTestFixtures.promptService()),
                List.of(stubTool()), McpTestFixtures.full())).build();
    }

    @AfterAll
    static void tearDown() {
        h.close();
    }

    @Test
    @DisplayName("t01 三面并注后 tools/list 恰一枚 equipment_status（R2-1 核心守卫）")
    void toolsStayExactlyOne() {
        List<McpSchema.Tool> tools = h.client().listTools().tools();
        assertEquals(1, tools.size());
        assertEquals("equipment_status", tools.get(0).name());
    }

    @Test
    @DisplayName("t02 工具帧零资源/Prompt 面混入（tools 文本无 d58:// 与 scene 名）")
    void toolsFramesNoResourceLeak() {
        String frame = h.lastInFrameContaining("\"tools\"");
        assertNotNull(frame);
        assertFalse(frame.contains("d58://"), "资源 uri 混入工具帧");
        assertFalse(frame.contains("equipment_technical_engineer"), "prompt 名混入工具帧");
    }

    @Test
    @DisplayName("t03 stub callTool 正常往返（工具面行为不因资源面装配而破坏）")
    void callToolWorks() {
        var r = h.client().callTool(new McpSchema.CallToolRequest("equipment_status", Map.of()));
        assertEquals(Boolean.FALSE, r.isError());
        assertEquals(1, r.content().size());
        assertTrue(((McpSchema.TextContent) r.content().get(0)).text().contains("STUB-OK"));
    }

    @Test
    @DisplayName("t04 两次 tools/list 集合一致（无动态膨胀）")
    void stableToolSet() {
        assertEquals(h.client().listTools().tools().size(), h.client().listTools().tools().size());
    }

    @Test
    @DisplayName("t05 hello 声明：tools 在册 + completions 零声明（capability 与注册一致）")
    void helloDeclaresToolsNotCompletions() {
        String init = h.frames().stream()
                .filter(f -> f.startsWith("in|") && f.contains("\"protocolVersion\""))
                .findFirst().orElse("");
        assertTrue(init.contains("tools"), init);
        assertFalse(init.contains("completions"));
    }

    @Test
    @DisplayName("t06 未知工具名 → SDK 兜底拒绝且资源面随后仍可读（错误轨隔离互不污染）")
    void unknownToolIsolated() {
        McpError e = assertThrows(McpError.class, () ->
                h.client().callTool(new McpSchema.CallToolRequest("ghost_tool", Map.of())));
        assertNotNull(e.getJsonRpcError());
        assertEquals(3, h.client().listResources().resources().size(), "工具负例后资源面完好（3 枚 exact）");
        assertEquals(1, h.client().listPrompts().prompts().size(), "工具负例后 Prompt 面完好");
    }
}
