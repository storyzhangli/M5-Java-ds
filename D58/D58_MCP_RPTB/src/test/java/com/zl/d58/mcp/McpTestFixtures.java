package com.zl.d58.mcp;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zl.d58.access.AccessGuard;
import com.zl.d58.knowledge.KnowledgeCorpus;
import com.zl.d58.knowledge.KnowledgeProperties;
import com.zl.d58.prompt.PromptTemplateRepository;
import com.zl.d58.prompt.PromptTemplateService;
import com.zl.d58.prompt.PromptTemplateValidator;
import com.zl.d58.prompt.PromptTemplateVersionRepository;
import com.zl.d58.prompt.PromptTemplateVersionService;
import com.zl.d58.prompt.model.PromptTemplateEntity;
import com.zl.d58.prompt.model.TemplateStatus;
import com.zl.d58.tool.port.DocumentAttributionPort;
import io.modelcontextprotocol.server.McpServerFeatures.SyncPromptSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceTemplateSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * R01｜D58 测试夹具（非 @Test 类）。
 * 判据来源：D-10 丙兜底（本代测试零真连库零 RAG 全量 context——语料=classpath 静态件、
 * prompt 权威=seed json 内存仓库直构 service，与 boot 生产装配的 Mybatis 权威同形态接口）；
 * A4 实测（PromptTemplateService 构造器三依赖，render/resolve 通道零版本面耦合）。
 * 关联实物锚：KnowledgeCorpus.java（@PostConstruct load 可手动触发，类注释原文允许纯单测）；
 * prompt-templates/seed-templates.json（与 PromptSeedInitializer 同源的 classpath 种子）；
 * §6.3 件2/件3 @Bean 方法直接调用（配置类零实例化依赖——与生产同一 spec 对象代码路径）。
 */
final class McpTestFixtures {

    static final String SEED_RESOURCE = "prompt-templates/seed-templates.json";

    private McpTestFixtures() {
    }

    static KnowledgeCorpus corpus() {
        KnowledgeCorpus c = new KnowledgeCorpus(McpPipeHarness.OM, new KnowledgeProperties());
        c.load();
        return c;
    }

    /** seed json 内存仓库（四方法权威同构；生产权威为 MySQL，本代 D-10 丙不连库）。 */
    static final class SeedPromptRepository implements PromptTemplateRepository {
        final List<PromptTemplateEntity> entities;

        SeedPromptRepository() {
            try (InputStream in = new ClassPathResource(SEED_RESOURCE).getInputStream()) {
                entities = new ArrayList<>(McpPipeHarness.OM.readValue(in,
                        new TypeReference<List<PromptTemplateEntity>>() {
                        }));
            } catch (Exception e) {
                throw new IllegalStateException("d58 fixture seed load failed", e);
            }
        }

        @Override
        public List<PromptTemplateEntity> findAllActive() {
            return entities.stream().filter(e -> e.getStatus() == TemplateStatus.ENABLED).toList();
        }

        @Override
        public Optional<PromptTemplateEntity> findActiveById(String templateId) {
            return entities.stream()
                    .filter(e -> e.getTemplateId().equals(templateId) && e.getStatus() == TemplateStatus.ENABLED)
                    .findFirst();
        }

        @Override
        public Optional<PromptTemplateEntity> findAnyById(String templateId) {
            return entities.stream().filter(e -> e.getTemplateId().equals(templateId)).findFirst();
        }

        @Override
        public PromptTemplateEntity save(PromptTemplateEntity entity) {
            entities.removeIf(e -> e.getTemplateId().equals(entity.getTemplateId()));
            entities.add(entity);
            return entity;
        }
    }

    static PromptTemplateService promptService() {
        return new PromptTemplateService(new SeedPromptRepository(), new PromptTemplateValidator(),
                new PromptTemplateVersionService(
                        Mockito.mock(PromptTemplateVersionRepository.class)));
    }

    /** 生产装配的三键闸由容器求值；本代测试直调 @Bean 方法，ObjectProvider 以 mock 表达"缺席/在位"两态。 */
    @SuppressWarnings("unchecked")
    static <T> ObjectProvider<T> provider(T value) {
        ObjectProvider<T> p = Mockito.mock(ObjectProvider.class);
        Mockito.when(p.getIfAvailable()).thenReturn(value);
        return p;
    }

    static List<SyncResourceSpecification> resourceSpecs(KnowledgeCorpus c, DocumentAttributionPort port,
                                                          AccessGuard guard) {
        return new McpResourceRegistrationConfiguration()
                .d58McpResourceSpecifications(c, provider(port), provider(guard));
    }

    static List<SyncResourceTemplateSpecification> templateSpecs(KnowledgeCorpus c,
                                                                 DocumentAttributionPort port,
                                                                 AccessGuard guard) {
        return new McpResourceRegistrationConfiguration()
                .d58McpChunkTemplateSpecifications(c, provider(port), provider(guard));
    }

    static List<SyncPromptSpecification> promptSpecs(PromptTemplateService service) {
        return new McpPromptRegistrationConfiguration().d58McpPromptSpecifications(provider(service));
    }

    static McpSchema.ServerCapabilities.Builder caps() {
        return McpSchema.ServerCapabilities.builder();
    }

    /** 全开 capability（与 autoconfig D58 开态声明形一致：resources(listChanged=true,subscribe=false)）。 */
    static McpSchema.ServerCapabilities full() {
        return caps().resources(true, false).prompts(true).tools(true).build();
    }
}
