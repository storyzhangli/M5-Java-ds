package com.zl.d58.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.zl.d58.knowledge.KnowledgeCorpus;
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
 * R01｜§6.6 冻结类表（表望 6 例）｜判据：R2-1 资源发现面（恰白名单三枚、零模板混入）
 * 与 I7 capability 声明一致。
 * 关联锚：sdk-probe P0/T4（A6b 实测：resourceTemplates 不进 resources/list 帧）；
 * A6b hello 实测 resources=ResourceCapabilities[subscribe=true, listChanged=false]
 * （builder 传参 (true,false) 的第一参落 subscribe——参数名与落位反序，E-D58 定稿）。
 */
@DisplayName("D58 资源发现面（list 三枚/元数据/声明形）")
class McpResourceDiscoveryTest {

    static KnowledgeCorpus corpus;
    static McpPipeHarness h;

    @BeforeAll
    static void setUp() {
        corpus = McpTestFixtures.corpus();
        h = McpPipeHarness.builder().spec(McpPipeHarness.Spec.of(
                McpTestFixtures.resourceSpecs(corpus, null, null),
                McpTestFixtures.templateSpecs(corpus, null, null),
                List.of(), List.of(), McpTestFixtures.full())).build();
    }

    @AfterAll
    static void tearDown() {
        h.close();
    }

    private static List<McpSchema.Resource> listed() {
        return h.client().listResources().resources();
    }

    @Test
    @DisplayName("d01 resources/list 恰三枚且 uri 集=文档级白名单（集合尺，散列序不锁）")
    void listExactlyWhitelist() {
        List<McpSchema.Resource> r = listed();
        assertEquals(3, r.size());
        Set<String> uris = r.stream().map(McpSchema.Resource::uri).collect(Collectors.toSet());
        assertEquals(McpResourceBoundary.DOCUMENT_IDS.stream()
                .map(McpResourceBoundary::documentUri).collect(Collectors.toSet()), uris);
    }

    @Test
    @DisplayName("d02 每枚 name/title=§6.1 显示名、mimeType=契约值、description 含 PUBLIC_CLIPPING 依据")
    void metadataShape() {
        for (McpSchema.Resource r : listed()) {
            String docId = r.uri().substring(McpResourceBoundary.URI_PREFIX.length());
            assertEquals(McpResourceRegistrationConfiguration.displayName(docId), r.name(), r.uri());
            assertEquals(McpResourceRegistrationConfiguration.displayName(docId), r.title(), r.uri());
            assertEquals(McpResourceRegistrationConfiguration.MIME_TYPE, r.mimeType(), r.uri());
            assertTrue(r.description().contains("PUBLIC_CLIPPING"), r.uri());
        }
    }

    @Test
    @DisplayName("d03 两次 list 集合一致（无状态漂移）")
    void stableAcrossCalls() {
        assertEquals(listed().size(), listed().size());
        Set<String> a = listed().stream().map(McpSchema.Resource::uri).collect(Collectors.toSet());
        Set<String> b = listed().stream().map(McpSchema.Resource::uri).collect(Collectors.toSet());
        assertEquals(a, b);
    }

    @Test
    @DisplayName("d04 模板占位符零混入 list（A6b T4 实测：uriTemplate 非可枚举资源）")
    void templateNotListed() {
        for (McpSchema.Resource r : listed()) {
            assertFalse(r.uri().contains("{"), r.uri());
            assertFalse(r.uri().contains("/chunks/"), "片段级不入 list 枚举: " + r.uri());
        }
    }

    @Test
    @DisplayName("d05 hello resources 声明形逐字（A6b 定稿：subscribe=true/listChanged=false——builder 参名反序 E-D58）")
    void helloCapabilityShape() throws Exception {
        String initFrame = h.frames().stream()
                .filter(f -> f.startsWith("in|") && f.contains("\"protocolVersion\""))
                .findFirst().orElse(null);
        assertNotNull(initFrame, "initialize 响应帧缺");
        JsonNode caps = McpPipeHarness.OM.readTree(initFrame.substring(3))
                .path("result").path("capabilities");
        assertTrue(caps.has("resources"), "resources 能力未声明");
        assertTrue(caps.path("resources").path("subscribe").asBoolean(),
                "A6b 实测 builder.resources(true, false) 第一参落 subscribe");
        assertFalse(caps.path("resources").path("listChanged").asBoolean(), "第二参落 listChanged");
        assertTrue(caps.has("prompts"), "prompt 能力未声明");
        assertFalse(caps.has("completions"), "completion=false 不得声明");
    }

    @Test
    @DisplayName("d06 声明 capability 但零注册时 list 空集合法（P204 自纠臂：空集合不炸协议面）")
    void emptyRegistrationStillResponds() {
        try (McpPipeHarness bare = McpPipeHarness.builder().spec(McpPipeHarness.Spec.of(
                List.of(), List.of(), List.of(), List.of(),
                McpTestFixtures.caps().resources(true, false).prompts(true).build())).build()) {
            assertTrue(bare.client().listResources().resources().isEmpty());
        }
    }
}
