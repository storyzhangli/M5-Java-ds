package com.zl.d57.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d57.access.AuthPrincipal;
import com.zl.d57.access.AuthTokenHasher;
import com.zl.d57.access.PrincipalRepository;
import com.zl.d57.tool.ToolCatalog;
import com.zl.d57.tool.ToolDefinitionSpec;
import com.zl.d57.tool.port.EquipmentQueryPort;
import com.zl.d57.tool.port.model.EquipmentQueryArgs;
import com.zl.d57.tool.port.model.EquipmentStatusView;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D57-R01｜代次归属：本代新建测试件（§5 契约对账族；类名令 McpXxxTest）。
 * 判据来源：§6.1（catalog 单权威：name/description/schema 三字段禁自造）/
 * §6.2（D-02 甲 ≤4 件形态）/ D-10 甲（server.name 三处双锁）/ §7 键位 /
 * E-D57-2（oneOf SDK 结构性剥离的双面证据：内存 catalog 有、MCP 声明面无）。
 * 关联实物锚：CatalogBackedToolCallback.java:147-148（sha256Hex==schemaSha256
 * 对账手法本件复刻）、McpServerTransportConfiguration（List-bean 形态 run9 实证）。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.datasource.hikari.initialization-fail-timeout=-1"})
@ActiveProfiles("tool")
@DisplayName("D57 契约对账族（装配形态×三处双锁×摘要×键位面）")
class McpContractAlignTest {

    static final String TOKEN = "d57-mcp-contract-token";
    static final String DEVICE = "DEV-A100";
    /** 磁盘原文实算定版（run10 时点 PowerShell SHA256）；文件若变，本值随契约迭代。 */
    static final String SCHEMA_SHA256 =
            "d3f8a67b28da9c1a7fcb5d22a5c60f7faa26e4989b6d4401b411469066ba4adc";

    @Autowired
    ApplicationContext context;

    @Autowired
    ObjectMapper json;

    @Autowired
    ToolCatalog catalog;

    @org.springframework.boot.test.web.server.LocalServerPort
    int port;

    @TestConfiguration
    static class ContractFixture {

        @Bean
        @Primary
        com.zl.d57.knowledge.retrieval.service.SimilarityRetrievalService stubSimilarity() {
            return org.mockito.Mockito.mock(
                    com.zl.d57.knowledge.retrieval.service.SimilarityRetrievalService.class);
        }

        @Bean
        @Primary
        com.zl.d57.knowledge.vectorindex.service.VectorReconciliationService stubRecon() {
            return org.mockito.Mockito.mock(
                    com.zl.d57.knowledge.vectorindex.service.VectorReconciliationService.class);
        }

        @Bean
        @Primary
        com.zl.d57.knowledge.vectorindex.service.DocumentVectorIndexService stubDocIndex() {
            return org.mockito.Mockito.mock(
                    com.zl.d57.knowledge.vectorindex.service.DocumentVectorIndexService.class);
        }

        @Bean
        @Primary
        EquipmentQueryPort contractPort() {
            return new EquipmentQueryPort() {
                @Override
                public List<EquipmentStatusView> lookupEquipmentStatus(EquipmentQueryArgs args) {
                    return List.of(new EquipmentStatusView(DEVICE, "X-200", "CNC",
                            "E-441", "FAULT", "2026-12-01T08:00:00Z", "recurring",
                            true, List.of("vibration", "overheat")));
                }
            };
        }

        @Bean
        @Primary
        PrincipalRepository contractRepo() {
            PrincipalRepository mock = org.mockito.Mockito.mock(PrincipalRepository.class);
            String hash = AuthTokenHasher.sha256Hex(TOKEN);
            org.mockito.Mockito.when(mock.findByTokenHash(hash)).thenReturn(List.of(
                    new AuthPrincipal(hash, "u-ct-1", "t-c", "d-1",
                            List.of(DEVICE), "USER", true, null)));
            return mock;
        }
    }

    @Test
    @DisplayName("C1 装配形态：恰 1 枚 List<SyncToolSpecification> bean 且内含唯一设备工具")
    @SuppressWarnings("unchecked")
    void toolSpecsListBeanShape() {
        Object bean = context.getBean("d57EquipmentToolSpecs");
        assertTrue(bean instanceof List, "run8 实测：收集口要求 List 声明形态");
        List<McpServerFeatures.SyncToolSpecification> specs =
                (List<McpServerFeatures.SyncToolSpecification>) bean;
        assertEquals(1, specs.size(), "D-02 甲：MCP 面仅设备查询 1 枚，禁顺手多挂");
        assertEquals(EquipmentStatusMcpTool.TOOL_NAME, specs.get(0).tool().name());
    }

    @Test
    @DisplayName("C2 server 权威单一：恰 1 枚 McpSyncServer 且名=mcpSyncServer（autoconfig 产）")
    void singleAutoconfigServer() {
        String[] servers = context.getBeanNamesForType(McpSyncServer.class);
        assertEquals(1, servers.length, "run6 双枚缺陷收敛实证");
        assertEquals("mcpSyncServer", servers[0],
                "装配权归 starter autoconfig（本代撤手搓，Δ 登记 ADR）");
    }

    @Test
    @DisplayName("C3 server.name 三处双锁：yml==MCP 件常量==stdio 对照臂常量")
    void serverNameTripleLock() {
        String ymlName = context.getEnvironment().getProperty("spring.ai.mcp.server.name");
        assertEquals(EquipmentStatusMcpTool.SERVER_NAME, ymlName, "yml L48 锁");
        assertEquals(LocalStatusTool.SERVER_NAME, ymlName, "stdio 臂锁（D-10 甲三处同步）");
        assertEquals("d57-equipment-status-server", ymlName);
    }

    @Test
    @DisplayName("C4 schemaResource 指针唯一且落位可读")
    void schemaResourcePointer() throws Exception {
        ToolDefinitionSpec spec = catalog.get(EquipmentStatusMcpTool.TOOL_NAME);
        assertEquals("classpath:tool-catalog/schema/get_device_status.schema.json",
                spec.schemaResource());
        ClassPathResource res = new ClassPathResource(
                "tool-catalog/schema/get_device_status.schema.json");
        assertTrue(res.exists(), "装配期 fail-fast 的磁盘前提（缺件=启动炸，见 C6）");
    }

    @Test
    @DisplayName("C5 摘要三方对账：catalog.schemaSha256==磁盘重算==定版常量（CatalogBackedToolCallback 手法）")
    void schemaDigestAlignment() throws Exception {
        String fromCatalog = catalog.schemaSha256(EquipmentStatusMcpTool.TOOL_NAME);
        byte[] bytes = new ClassPathResource(
                "tool-catalog/schema/get_device_status.schema.json").getInputStream().readAllBytes();
        String recomputed = com.zl.d57.tool.ToolCatalogLoader.sha256Hex(bytes);
        assertEquals(fromCatalog, recomputed, "loader 对账位同源");
        assertEquals(SCHEMA_SHA256, recomputed, "run10 时点磁盘实算定版");
    }

    @Test
    @DisplayName("C6 E-D57-2 双面证据：catalog 内存原文含 oneOf，MCP 声明面无（SDK JsonSchema 六槽剥离）")
    void oneOfStrippedBySdkOnly() throws Exception {
        JsonNode mem = catalog.schemaOf(EquipmentStatusMcpTool.TOOL_NAME);
        assertTrue(mem.has("oneOf"), "catalog 原文权威位必须含 oneOf（禁 catalog 侧篡改）");
        String session = McpTestHttp.handshake(port, json, TOKEN);
        HttpResponse<String> r = McpTestHttp.post(port,
                McpTestHttp.rpc(json, 21, "tools/list", json.createObjectNode()), session, TOKEN);
        JsonNode tools = json.readTree(McpTestHttp.extractJson(r.body()))
                .path("result").path("tools");
        assertFalse(tools.get(0).path("inputSchema").toString().contains("oneOf"),
                "声明面剥离=SDK 通道所限（强制面在 G1，见 Frame F8）");
    }

    @Test
    @DisplayName("C7 名集包含关系：catalog v7 七枚 ⊃ MCP 面恰一枚（禁全量投放）")
    void nameSetContainment() throws Exception {
        Set<String> all = catalog.names();
        assertEquals(7, all.size(), "catalog v7 名集（死路 19 反证：converter=false 未投 7 枚）");
        assertEquals("v7", catalog.catalogVersion());
        String session = McpTestHttp.handshake(port, json, TOKEN);
        HttpResponse<String> r = McpTestHttp.post(port,
                McpTestHttp.rpc(json, 22, "tools/list", json.createObjectNode()), session, TOKEN);
        JsonNode tools = json.readTree(McpTestHttp.extractJson(r.body()))
                .path("result").path("tools");
        assertEquals(1, tools.size());
        assertTrue(all.contains(tools.get(0).path("name").asText()),
                "MCP 面名必须是 catalog 成员（单权威派生）");
    }

    @Test
    @DisplayName("C8 键位面：stdio/converter 禁动位原状 + servlet 注册单值同端点")
    @SuppressWarnings("unchecked")
    void keyPlaneAndRegistrationShape() {
        var env = context.getEnvironment();
        assertEquals("false", env.getProperty("spring.ai.mcp.server.stdio"),
                "同 JVM stdio 禁开（死路 15 语义继承）");
        assertEquals("false", env.getProperty("spring.ai.mcp.server.tool-callback-converter"),
                "I7 禁动位（true=投放 7 枚，死路 19）");
        assertEquals("STREAMABLE", env.getProperty("spring.ai.mcp.server.protocol"));
        var regs = context.getBeanNamesForType(ServletRegistrationBean.class);
        boolean found = false;
        for (String name : regs) {
            ServletRegistrationBean<HttpServletStreamableServerTransportProvider> reg =
                    context.getBean(name, ServletRegistrationBean.class);
            if (reg.getServlet() instanceof HttpServletStreamableServerTransportProvider p) {
                found = true;
                assertSame(context.getBean(HttpServletStreamableServerTransportProvider.class), p,
                        "registration 与 transport bean 同枚（禁双实例分裂会话面）");
                assertTrue(reg.getUrlMappings().contains(
                        McpServerTransportConfiguration.MCP_ENDPOINT),
                        "urlMapping 与 mcpEndpoint 同源：" + reg.getUrlMappings());
            }
        }
        assertTrue(found, "servlet 面注册 bean 缺席");
    }
}
