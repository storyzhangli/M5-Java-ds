package com.zl.d58.mcp;

import com.zl.d58.knowledge.KnowledgeChunk;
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 8 例）｜判据：R1-a（文档级正文=该文档全部片段 excerpt 顺序拼接）
 * / R1-b（模板展开读单片段）+ I5 运行时帧轨 + blob 禁用。
 * 关联锚：sdk-probe P3/P8（TextResourceContents 透传形态）；A6b T2（模板 handler 收展开态
 * 具体 uri——D-07 甲线路实证可达）。
 */
@DisplayName("D58 资源读取面（正文保真/模板展开/类型/帧卫生）")
class McpResourceReadTest {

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

    private static McpSchema.ReadResourceResult read(String uri) {
        return h.client().readResource(new McpSchema.ReadResourceRequest(uri));
    }

    @Test
    @DisplayName("r01 文档级正读三枚：contents 恰 1 / Text 类型 / uri 逐字回显 / mimeType 契约")
    void documentPositiveReads() {
        for (String doc : McpResourceBoundary.DOCUMENT_IDS) {
            String uri = McpResourceBoundary.documentUri(doc);
            McpSchema.ReadResourceResult r = read(uri);
            assertEquals(1, r.contents().size(), uri);
            McpSchema.ResourceContents c0 = r.contents().get(0);
            assertInstanceOf(McpSchema.TextResourceContents.class, c0, uri);
            assertEquals(uri, ((McpSchema.TextResourceContents) c0).uri());
            assertEquals(McpResourceRegistrationConfiguration.MIME_TYPE,
                    ((McpSchema.TextResourceContents) c0).mimeType());
            assertFalse(((McpSchema.TextResourceContents) c0).text().isBlank(), uri);
        }
    }

    @Test
    @DisplayName("r02 文档正文=语料片段 excerpt 以双换行顺序拼接（段数=语料该文档片段数）")
    void bodyJoinShape() {
        for (String doc : McpResourceBoundary.DOCUMENT_IDS) {
            List<KnowledgeChunk> chunks = corpus.allChunks().stream()
                    .filter(c -> doc.equals(c.documentId())).toList();
            String body = ((McpSchema.TextResourceContents)
                    read(McpResourceBoundary.documentUri(doc)).contents().get(0)).text();
            assertEquals(chunks.size(), body.split("\n\n", -1).length, doc);
            for (KnowledgeChunk c : chunks) {
                assertTrue(body.contains(c.excerpt()), doc + " 缺片段正文");
            }
        }
    }

    @Test
    @DisplayName("r03 正文保真首末片段逐字（语料序=拼接序，禁重排）")
    void bodyOrderFidelity() {
        List<KnowledgeChunk> chunks = corpus.allChunks().stream()
                .filter(c -> "DOC-CNC-COOLING-001".equals(c.documentId())).toList();
        String body = ((McpSchema.TextResourceContents)
                read(McpResourceBoundary.documentUri("DOC-CNC-COOLING-001")).contents().get(0)).text();
        assertTrue(body.startsWith(chunks.get(0).excerpt()));
        assertTrue(body.endsWith(chunks.get(chunks.size() - 1).excerpt()));
    }

    @Test
    @DisplayName("r04 模板展开态正读：handler 收具体 uri，正文=单片段 excerpt 逐字（A6b T2 线路）")
    void templateExpandedRead() {
        for (String chunk : McpResourceBoundary.CHUNK_IDS) {
            String doc = chunk.substring(0, chunk.lastIndexOf('-'));
            String uri = McpResourceBoundary.chunkUri(doc, chunk);
            String expected = corpus.allChunks().stream()
                    .filter(c -> chunk.equals(c.chunkId())).findFirst().orElseThrow().excerpt();
            McpSchema.TextResourceContents c0 = (McpSchema.TextResourceContents)
                    read(uri).contents().get(0);
            assertEquals(expected, c0.text(), uri);
            assertEquals(uri, c0.uri());
        }
    }

    @Test
    @DisplayName("r05 八枚片段全可读（白名单与线路无一死臂）")
    void allEightChunksReachable() {
        int ok = 0;
        for (String chunk : McpResourceBoundary.CHUNK_IDS) {
            String doc = chunk.substring(0, chunk.lastIndexOf('-'));
            ok += read(McpResourceBoundary.chunkUri(doc, chunk)).contents().size();
        }
        assertEquals(8, ok);
    }

    @Test
    @DisplayName("r06 BlobResourceContents 零出现（本代禁 blob，全部 contents 恰为 Text 型）")
    void noBlobContents() {
        for (String doc : McpResourceBoundary.DOCUMENT_IDS) {
            for (McpSchema.ResourceContents c : read(McpResourceBoundary.documentUri(doc)).contents()) {
                assertInstanceOf(McpSchema.TextResourceContents.class, c);
            }
        }
        h.frames().forEach(f -> assertFalse(f.contains("\"blob\""), "帧含 blob 字段"));
    }

    @Test
    @DisplayName("r07 list 到 read 闭环：list 记录件直接回读成功（Resource 便捷重载 P8 形态）")
    void listReadRoundTrip() {
        Set<String> uris = h.client().listResources().resources().stream()
                .map(McpSchema.Resource::uri).collect(Collectors.toSet());
        for (McpSchema.Resource r : h.client().listResources().resources()) {
            assertEquals(1, h.client().readResource(r).contents().size(), r.uri());
            assertTrue(uris.contains(r.uri()));
        }
    }

    @Test
    @DisplayName("r08 帧轨运行时卫生（I5）：全部往返零路径零堆栈零租户字样 + 线程上下文已清")
    void frameHygieneAndContextClear() {
        read(McpResourceBoundary.documentUri("DOC-SERVO-TROUBLE-002"));
        List<String> in = h.frames().stream().filter(f -> f.startsWith("in|")).toList();
        String all = String.join("\n", in);
        assertFalse(all.contains("E:" + "\\") || all.contains("java.lang.") || all.contains("at com."),
                "帧含堆栈/路径");
        assertFalse(all.contains("tenant"), "帧含租户字样");
        assertNull(com.zl.d58.access.AuthContextHolder.get(), "handler 后 ThreadLocal 未清");
    }
}
