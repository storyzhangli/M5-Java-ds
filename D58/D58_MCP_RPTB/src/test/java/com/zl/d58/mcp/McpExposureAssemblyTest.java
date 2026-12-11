package com.zl.d58.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d58.knowledge.KnowledgeCorpus;
import io.modelcontextprotocol.server.McpServerFeatures.SyncPromptSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.core.type.classreading.SimpleMetadataReaderFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 8 例）｜判据：I12 三键闸真值表（enabled×capabilities×exposure
 * 组合装配可达性）+ D-10 丙切片容器落地（boot 写库 ApplicationRunner 与容器装配解耦，
 * 全量 @SpringBootTest 不适合本代单元层）+ 闸键拼写与主 yml 对账（防双源拼写漂移）。
 * 关联锚：主 yml L45/L57-61/L455-459；两配置类 @ConditionalOnProperty 三键声明。
 */
@DisplayName("D58 装配闸真值表（三键组合/键拼写对账）")
class McpExposureAssemblyTest {

    static final String K_SERVER = "spring.ai.mcp.server.enabled";
    static final String K_CAP_RES = "spring.ai.mcp.server.capabilities.resource";
    static final String K_CAP_PROMPT = "spring.ai.mcp.server.capabilities.prompt";
    static final String K_EXPO = "app.mcp.exposure.enabled";
    static final String K_EXPO_RES = "app.mcp.exposure.resources";
    static final String K_EXPO_PROMPT = "app.mcp.exposure.prompts";

    @Configuration
    static class SliceConfig {
        @Bean
        KnowledgeCorpus knowledgeCorpus() {
            return McpTestFixtures.corpus();
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }

    static AnnotationConfigApplicationContext slice(Map<String, Object> props) {
        return slice(props, false);
    }

    static AnnotationConfigApplicationContext slice(Map<String, Object> props, boolean withPromptService) {
        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("slice", props));
        ctx.register(SliceConfig.class,
                McpResourceRegistrationConfiguration.class,
                McpPromptRegistrationConfiguration.class);
        if (withPromptService) {
            ctx.register(PromptServiceProvider.class);
        }
        ctx.refresh();
        return ctx;
    }

    @Service
    static class PromptServiceProvider {
        @Bean
        com.zl.d58.prompt.PromptTemplateService promptTemplateService() {
            return McpTestFixtures.promptService();
        }
    }

    static Map<String, Object> props(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    static int resourceBeanSize(AnnotationConfigApplicationContext ctx) {
        if (!ctx.containsBean("d58McpResourceSpecifications")) {
            return -1;
        }
        return ((List<?>) ctx.getBean("d58McpResourceSpecifications")).size();
    }

    static int promptBeanSize(AnnotationConfigApplicationContext ctx) {
        if (!ctx.containsBean("d58McpPromptSpecifications")) {
            return -1;
        }
        return ((List<?>) ctx.getBean("d58McpPromptSpecifications")).size();
    }

    @Test
    @DisplayName("e01 全开三键 true → 资源 specs 恰 3 + 模板 specs 存在")
    void allOnAssembles() {
        try (var ctx = slice(props(K_SERVER, true, K_CAP_RES, true, K_EXPO, true, K_EXPO_RES, true))) {
            assertEquals(3, resourceBeanSize(ctx));
            assertTrue(ctx.containsBean("d58McpChunkTemplateSpecifications"));
            assertEquals(1, ((List<?>) ctx.getBean("d58McpChunkTemplateSpecifications")).size());
        }
    }

    @Test
    @DisplayName("e02 app.mcp.exposure.enabled=false → 资源面缺席（I12 总闸）")
    void exposureMasterOff() {
        try (var ctx = slice(props(K_SERVER, true, K_CAP_RES, true, K_EXPO, false, K_EXPO_RES, true))) {
            assertEquals(-1, resourceBeanSize(ctx));
        }
    }

    @Test
    @DisplayName("e03 exposure.resources=false（总闸 true）→ 资源面缺席")
    void exposureResourceGateOff() {
        try (var ctx = slice(props(K_SERVER, true, K_CAP_RES, true, K_EXPO, true, K_EXPO_RES, false))) {
            assertEquals(-1, resourceBeanSize(ctx));
        }
    }

    @Test
    @DisplayName("e04 server.enabled 缺席 → 资源面不装配（主码三键闸 havingValue=true 无 matchIfMissing，显式开启制）")
    void serverKeyMissingBlocks() {
        try (var ctx = slice(props(K_CAP_RES, true, K_EXPO, true, K_EXPO_RES, true))) {
            assertEquals(-1, resourceBeanSize(ctx));
        }
    }

    @Test
    @DisplayName("e05 Prompt 面全开（含 service 在位）→ specs 恰 1")
    void promptAllOn() {
        try (var ctx = slice(props(K_SERVER, true, K_CAP_PROMPT, true, K_EXPO, true, K_EXPO_PROMPT, true), true)) {
            assertEquals(1, promptBeanSize(ctx));
            assertNotNull(((List<SyncPromptSpecification>) ctx
                    .getBean("d58McpPromptSpecifications")).get(0).prompt());
        }
    }

    @Test
    @DisplayName("e06 Prompt 闸全开但 service 缺席 → 空列表诚实降级（bean 在、size=0，不 fail）")
    void promptServiceAbsentHonestEmpty() {
        try (var ctx = slice(props(K_SERVER, true, K_CAP_PROMPT, true, K_EXPO, true, K_EXPO_PROMPT, true), false)) {
            assertEquals(0, promptBeanSize(ctx));
        }
    }

    @Test
    @DisplayName("e07 资源闸开、Prompt 闸关 → 面间正交（互不牵连）")
    void gatesOrthogonal() {
        try (var ctx = slice(props(K_SERVER, true,
                K_CAP_RES, true, K_EXPO, true, K_EXPO_RES, true,
                K_CAP_PROMPT, false, K_EXPO_PROMPT, false), false)) {
            assertEquals(3, resourceBeanSize(ctx));
            assertEquals(-1, promptBeanSize(ctx));
        }
    }

    @Test
    @DisplayName("e08 闸键对账：主 yml 嵌套结构逐路径可达（capabilities 四键+server.enabled+exposure 三键）")
    void gateKeysMatchYaml() throws Exception {
        Path base = Path.of(System.getProperty("basedir", ".")).resolve("src/main");
        Map<String, Object> root = new org.yaml.snakeyaml.Yaml()
                .load(Files.newInputStream(base.resolve("resources/application.yml")));
        assertEquals(Boolean.FALSE, walk(root, "spring", "ai", "mcp", "server", "enabled"));
        assertEquals(Boolean.FALSE, walk(root, "spring", "ai", "mcp", "server", "capabilities", "resource"));
        assertEquals(Boolean.FALSE, walk(root, "spring", "ai", "mcp", "server", "capabilities", "prompt"));
        assertEquals(Boolean.TRUE, walk(root, "spring", "ai", "mcp", "server", "capabilities", "tool"));
        assertEquals(Boolean.FALSE, walk(root, "spring", "ai", "mcp", "server", "capabilities", "completion"));
        assertEquals(Boolean.FALSE, walk(root, "app", "mcp", "exposure", "enabled"));
        assertEquals(Boolean.FALSE, walk(root, "app", "mcp", "exposure", "resources"));
        assertEquals(Boolean.FALSE, walk(root, "app", "mcp", "exposure", "prompts"));
        for (String cls : List.of("McpResourceRegistrationConfiguration", "McpPromptRegistrationConfiguration")) {
            String src = Files.readString(base.resolve("java/com/zl/d58/mcp/" + cls + ".java"), StandardCharsets.UTF_8);
            assertTrue(src.contains("\"spring.ai.mcp.server.enabled\""), cls + " 缺 server 键声明");
            assertTrue(src.contains("\"app.mcp.exposure.enabled\""), cls + " 缺 exposure 总闸声明");
        }
    }

    @SuppressWarnings("unchecked")
    static Object walk(Map<String, Object> root, String... path) {
        Object cur = root;
        for (String seg : path) {
            cur = ((Map<String, Object>) cur).get(seg);
        }
        return cur;
    }
}

