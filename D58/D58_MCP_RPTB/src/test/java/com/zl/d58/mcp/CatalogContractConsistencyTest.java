package com.zl.d58.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 6 例）｜判据：A10/D-06 甲（catalog module 值本代修正
 * D58/D58_MCP_PAVB→D58/D58_MCP_RPTB 且 ToolCatalog 零消费该字段=纯声明面）+ 契约文件
 * 跨件一致性（catalog/matrix/主 yml 七键基线/语料结构）。
 * 关联锚：tool-catalog/tool-catalog.json L2-L4；permission-side-effect-matrix.json
 * catalogVersion 同版本；application.yml L45/L57-61/L455-459（本代插键后行位）。
 */
@DisplayName("D58 契约一致性（catalog v7 module 修正+matrix+yml 基线+语料结构）")
class CatalogContractConsistencyTest {

    private static String read(String cp) throws Exception {
        try (InputStream in = new ClassPathResource(cp).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("c01 catalog 头三字段逐字（catalogVersion v7 / catalogId / module 修正后值）")
    void catalogHeader() throws Exception {
        JsonNode n = McpPipeHarness.OM.readTree(read("tool-catalog/tool-catalog.json"));
        assertEquals("v7", n.path("catalogVersion").asText());
        assertEquals("d58-tool-catalog", n.path("catalogId").asText());
        assertEquals("D58/D58_MCP_RPTB", n.path("module").asText(),
                "本代唯一改动行（I10 例外登记 A10/D-06）");
    }

    @Test
    @DisplayName("c02 catalog 零 PAVB 残留 + REST 治理面七枚在册（口径：MCP 面唯一枚权威=D57 注册配置类，catalog 不载）")
    void catalogNoStaleModule() throws Exception {
        String raw = read("tool-catalog/tool-catalog.json");
        assertFalse(raw.contains("D58_MCP_PAVB"), "PAVB 残留=修正未生效");
        JsonNode n = McpPipeHarness.OM.readTree(raw);
        java.util.List<String> names = new java.util.ArrayList<>();
        for (JsonNode tool : n.path("tools")) {
            names.add(tool.path("toolName").asText());
        }
        assertEquals(7, names.size());
        assertTrue(names.contains("search_fault_manual"));
        assertFalse(names.contains("equipment_status"), "MCP 面枚不得混入 REST 治理 catalog（两轨分离）");
    }

    @Test
    @DisplayName("c03 matrix 与 catalog 同版本钉（v7 双文件一致）")
    void matrixVersionAlign() throws Exception {
        JsonNode m = McpPipeHarness.OM.readTree(read("tool-catalog/permission-side-effect-matrix.json"));
        assertEquals("v7", m.path("matrixVersion").asText());
        assertEquals("v7", m.path("catalogVersion").asText());
    }

    @Test
    @DisplayName("c04 主 yml 七键基线逐字（fail-closed 六枚 + tool capability 显式 true）")
    void ymlSevenKeysBaseline() throws Exception {
        String y = read("application.yml");
        assertTrue(y.contains("enabled: false"), "server 总闸基线");
        assertTrue(y.contains("resource: false"), "capabilities.resource 基线");
        assertTrue(y.contains("prompt: false"), "capabilities.prompt 基线");
        assertTrue(y.contains("tool: true"), "capabilities.tool 显式钉位");
        assertTrue(y.contains("completion: false"), "capabilities.completion 显式 false");
        assertTrue(y.contains("resources: false"), "exposure.resources 基线");
        assertTrue(y.contains("prompts: false"), "exposure.prompts 基线");
    }

    @Test
    @DisplayName("c05 语料结构契约（3 文档 8 片段白名单同源，禁清单漂移）")
    void corpusStructure() throws Exception {
        JsonNode docs = McpPipeHarness.OM.readTree(read("knowledge/equipment-fault-corpus.json"));
        assertEquals(3, docs.size());
        int chunks = 0;
        for (JsonNode d : docs) {
            assertTrue(McpResourceBoundary.DOCUMENT_IDS.contains(d.path("documentId").asText()),
                    "语料文档必须先入白名单: " + d.path("documentId").asText());
            for (JsonNode c0 : d.path("chunks")) {
                assertTrue(McpResourceBoundary.CHUNK_IDS.contains(c0.path("chunkId").asText()),
                        "语料片段必须先入白名单: " + c0.path("chunkId").asText());
                chunks++;
            }
        }
        assertEquals(8, chunks);
    }

    @Test
    @DisplayName("c06 语料正文零身份文本（教学夹具声明的机检面——tenant/dept 归属列值不出现）")
    void corpusZeroIdentityText() throws Exception {
        String raw = read("knowledge/equipment-fault-corpus.json");
        JsonNode docs = McpPipeHarness.OM.readTree(raw);
        StringBuilder body = new StringBuilder();
        docs.forEach(d -> d.path("chunks").forEach(ch -> body.append(ch.path("excerpt").asText())));
        String text = body.toString();
        for (String marker : new String[]{"tenant_id", "dept_id", "device_id", "T-1001", "ALL|"}) {
            assertFalse(text.contains(marker), marker);
        }
    }
}
