package com.zl.d58.mcp;

import com.zl.d58.prompt.model.PromptTemplateEntity;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 7 例）｜判据：裁决三（正文唯一通道 render；单条 user message）
 * + S8（缺省臂=全 dv 兜底 / 全输入臂）+ S9（未声明键拒绝稳定词，只键名）+ R2-4（未知 name
 * 与 handler 拒绝同形 P2=-32602）。
 * 关联锚：sdk-probe P2/P6；PromptTemplateService.render（ST4 占位替换；dv 兜底原文）。
 */
@DisplayName("D58 Prompt 渲染面（dv 兜底/全输入/越界拒绝/未知同形）")
class McpPromptRenderTest {

    static McpPipeHarness h;
    static PromptTemplateEntity entity;

    @BeforeAll
    static void setUp() {
        h = McpPipeHarness.builder().spec(McpPipeHarness.Spec.of(
                List.of(), List.of(),
                McpTestFixtures.promptSpecs(McpTestFixtures.promptService()),
                List.of(), McpTestFixtures.full())).build();
        entity = new McpTestFixtures.SeedPromptRepository()
                .findActiveById("equipment_technical_engineer").orElseThrow();
    }

    @AfterAll
    static void tearDown() {
        h.close();
    }

    static McpSchema.GetPromptResult get(Map<String, Object> args) {
        return h.client().getPrompt(new McpSchema.GetPromptRequest("equipment_technical_engineer", args));
    }

    static McpError expectError(String name, Map<String, Object> args) {
        return assertThrows(McpError.class,
                () -> h.client().getPrompt(new McpSchema.GetPromptRequest(name, args)));
    }

    @Test
    @DisplayName("n01 null arguments 正取：单条 USER 消息 + description 非空（P6 形态）")
    void nullArgsShape() {
        McpSchema.GetPromptResult r = get(null);
        assertEquals(entity.getDescription(), r.description());
        assertEquals(1, r.messages().size());
        assertEquals(McpSchema.Role.USER, r.messages().get(0).role());
        org.junit.jupiter.api.Assertions.assertInstanceOf(McpSchema.TextContent.class,
                r.messages().get(0).content());
    }

    @Test
    @DisplayName("n02 缺省臂=全 defaultValue 兜底（render 既有权威，禁 handler 注入）")
    void defaultValueFallback() {
        String text = text(get(null));
        for (var v : entity.getVariables()) {
            assertTrue(text.contains(v.defaultValue()), "dv 未入正文: " + v.name());
        }
    }

    @Test
    @DisplayName("n03 全输入臂：输入值逐字入正文（≤128 短值，S8）")
    void allInputsVerbatim() {
        String text = text(get(Map.of(
                "known_information", "冷却液液位低于下限",
                "missing_information", "缺最近保养记录",
                "business_context", "白班三班倒产线")));
        assertTrue(text.contains("冷却液液位低于下限"));
        assertTrue(text.contains("缺最近保养记录"));
        assertTrue(text.contains("白班三班倒产线"));
    }

    @Test
    @DisplayName("n04 未知 name → -32602 Invalid prompt name（P2 SDK 兜底形态钉死）")
    void unknownPromptSameShape() {
        McpError e = expectError("nope_prompt", null);
        assertEquals(-32602, e.getJsonRpcError().code());
        assertEquals("Invalid prompt name", e.getJsonRpcError().message());
    }

    @Test
    @DisplayName("n05 未声明键注入 → 稳定词拒绝，data 仅键名，敏感值零外泄（S9）")
    void unknownArgKeyStableWord() {
        String evil = "sk-SECRET-value-tenant-override";
        McpError e = expectError("equipment_technical_engineer",
                Map.of("known_information", "ok", "role", evil));
        assertEquals(-32602, e.getJsonRpcError().code());
        assertTrue(e.getJsonRpcError().message().contains("PROMPT_ARGS_UNKNOWN_FIELD"),
                e.getJsonRpcError().message());
        String inbound = h.frames().stream().filter(f -> f.startsWith("in|"))
                .collect(java.util.stream.Collectors.joining("\n"));
        assertFalse(inbound.contains(evil), "服务端响应帧回显越界键的值（应只回错误体）");
        assertTrue(inbound.contains("PROMPT_ARGS_UNKNOWN_FIELD"), "拒绝稳定词入响应帧");
    }

    @Test
    @DisplayName("n06 声明键超 128 值 → 同稳定词拒绝（值域不扩，键名入 rejected）")
    void overLongDeclaredValueRejected() {
        McpError e = expectError("equipment_technical_engineer",
                Map.of("known_information", "Y".repeat(129)));
        assertEquals(-32602, e.getJsonRpcError().code());
        assertTrue(e.getJsonRpcError().message().contains("PROMPT_ARGS_UNKNOWN_FIELD"));
    }

    @Test
    @DisplayName("n07 ST4 占位全消解 + 帧卫生（无声明变量残占位、零堆栈、handler 后线程上下文已清）")
    void renderedCleanAndHygienic() {
        String text = text(get(Map.of("known_information", "短输入")));
        assertFalse(text.contains("{known_information}"));
        assertFalse(text.contains("{missing_information}"));
        assertFalse(text.contains("java.lang"));
        assertFalse(String.join("\n", h.frames()).contains("at com."));
        org.junit.jupiter.api.Assertions.assertNull(com.zl.d58.access.AuthContextHolder.get());
    }

    static String text(McpSchema.GetPromptResult r) {
        return ((McpSchema.TextContent) r.messages().get(0).content()).text();
    }
}
