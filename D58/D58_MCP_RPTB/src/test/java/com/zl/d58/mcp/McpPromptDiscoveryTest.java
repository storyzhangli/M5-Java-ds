package com.zl.d58.mcp;

import com.zl.d58.prompt.model.PromptTemplateEntity;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 6 例）｜判据：R1-c 暴露集恰 1 枚（D-02 甲）+ 声明元数据
 * 权威=实体 variables（F15，禁 spec 侧第二份清单）+ §6.2 禁造假必填（required 逐字=false）。
 * 关联锚：prompt-templates/seed-templates.json equipment_technical_engineer 条目；
 * McpPromptRegistrationConfiguration#d58McpPromptSpecifications（装配期实体单次解析）。
 */
@DisplayName("D58 Prompt 发现面（恰一枚/声明集/必填如实）")
class McpPromptDiscoveryTest {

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

    private static List<McpSchema.Prompt> listed() {
        return h.client().listPrompts().prompts();
    }

    @Test
    @DisplayName("q01 prompts/list 恰一枚且 name=equipment_technical_engineer")
    void exactlyOnePrompt() {
        List<McpSchema.Prompt> r = listed();
        assertEquals(1, r.size());
        assertEquals("equipment_technical_engineer", r.get(0).name());
    }

    @Test
    @DisplayName("q02 description 与实体权威逐字（禁 spec 侧改写）")
    void descriptionFromEntity() {
        assertEquals(entity.getDescription(), listed().get(0).description());
        assertTrue(entity.getDescription().contains("只生成候选判断"));
    }

    @Test
    @DisplayName("q03 arguments 声明集恰三枚（键集=实体 variables，无多无少）")
    void argumentSetEqualsDeclared() {
        Set<String> got = listed().get(0).arguments().stream()
                .map(McpSchema.PromptArgument::name).collect(Collectors.toSet());
        assertEquals(Set.of("known_information", "missing_information", "business_context"), got);
    }

    @Test
    @DisplayName("q04 每枚 required=false 逐字（seed 全非必填，禁造假必填）且 description 非空")
    void requiredHonest() {
        for (McpSchema.PromptArgument arg : listed().get(0).arguments()) {
            assertEquals(Boolean.FALSE, arg.required(), arg.name());
            assertNotNull(arg.description());
        }
        assertEquals(3, entity.getVariables().size());
    }

    @Test
    @DisplayName("q05 hello prompt capability 在册 + completion 零声明（I7 声明一致性）")
    void helloShape() {
        String init = h.frames().stream()
                .filter(f -> f.startsWith("in|") && f.contains("\"protocolVersion\""))
                .findFirst().orElse("");
        assertTrue(init.contains("prompt"), init);
        assertFalse(init.contains("completions"), "completion=false 不得声明");
    }

    @Test
    @DisplayName("q06 两次 list 稳定（无装配漂移）+ 资源面零 prompt 混入（正交）")
    void stableAndOrthogonal() {
        assertEquals(listed().size(), listed().size());
        assertFalse(listed().get(0).name().contains("d58://"));
        assertTrue(h.client().listResources().resources().isEmpty(), "本 harness 未注册资源");
    }
}
