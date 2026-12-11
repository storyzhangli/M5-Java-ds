package com.zl.d58.mcp;

import com.zl.d58.mcp.McpResourceBoundary.Ref;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 14 例）｜判据：I1 白名单枚举边界 + R1-b 唯一解析入口。
 * 关联锚：McpResourceBoundary.java（件1）；KnowledgeCorpus 语料 3 文档 8 片段逐字；
 * sdk-probe P1（未注册 uri 由 SDK 先挡——本类覆盖 handler 双保险词法轨）。
 */
@DisplayName("D58 件1 资源 URI 边界（白名单/词法/结构负集）")
class McpResourceBoundaryTest {

    // ---- 正集 ----

    @Test
    @DisplayName("b01 文档级白名单三枚逐字命中")
    void documentWhitelistHits() {
        for (String doc : new String[]{"DOC-CNC-COOLING-001", "DOC-SERVO-TROUBLE-002",
                "DOC-WORKORDER-SPEC-003"}) {
            Optional<Ref> ref = McpResourceBoundary.parse("d58://fault-manual/" + doc);
            assertTrue(ref.isPresent(), doc);
            assertEquals(doc, ref.get().documentId());
            assertFalse(ref.get().chunkLevel(), doc);
        }
        assertEquals(3, McpResourceBoundary.DOCUMENT_IDS.size());
    }

    @Test
    @DisplayName("b02 片段级白名单八枚 pair 全命中且归属正确")
    void chunkWhitelistHits() {
        assertEquals(8, McpResourceBoundary.CHUNK_IDS.size());
        for (String doc : McpResourceBoundary.DOCUMENT_IDS) {
            for (String chunk : McpResourceBoundary.CHUNK_IDS) {
                if (!chunk.startsWith(doc + "-")) {
                    continue;
                }
                Optional<Ref> ref = McpResourceBoundary.parse(
                        "d58://fault-manual/" + doc + "/chunks/" + chunk);
                assertTrue(ref.isPresent(), chunk);
                assertTrue(ref.get().chunkLevel(), chunk);
                assertEquals(chunk, ref.get().chunkId());
            }
        }
    }

    // ---- 词法负集（I1 点名判据逐项） ----

    @Test
    @DisplayName("b03 错 scheme 拒绝")
    void wrongScheme() {
        assertTrue(McpResourceBoundary.parse("file://fault-manual/DOC-CNC-COOLING-001").isEmpty());
        assertTrue(McpResourceBoundary.parse("d57://fault-manual/DOC-CNC-COOLING-001").isEmpty());
        assertTrue(McpResourceBoundary.parse("D58://fault-manual/DOC-CNC-COOLING-001").isEmpty(),
                "scheme 大小写敏感");
    }

    @Test
    @DisplayName("b04 错宿主拒绝")
    void wrongHost() {
        assertTrue(McpResourceBoundary.parse("d58://other-host/DOC-CNC-COOLING-001").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://faultmanual/DOC-CNC-COOLING-001").isEmpty());
    }

    @Test
    @DisplayName("b05 穿越段（点段子串）显式拒绝（字符集含点故需独立判据）")
    void traversalDots() {
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/../etc/passwd").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/DOC-CNC-COOLING-001/../C01").isEmpty());
        assertTrue(McpResourceBoundary.parse(
                "d58://fault-manual/DOC-CNC-COOLING-001/chunks/..-C01").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/.").isEmpty());
    }

    @Test
    @DisplayName("b06 百分号编码段拒绝（%2e/%2f/%00）")
    void percentEncoded() {
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/%2e%2e/etc").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/DOC-CNC-COOLING-001%2f..").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/%00DOC").isEmpty());
    }

    @Test
    @DisplayName("b07 反斜杠与空段结构拒绝")
    void backslashAndStructure() {
        assertTrue(McpResourceBoundary.parse("d58://fault-manual\\DOC-CNC-COOLING-001").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual//DOC-CNC-COOLING-001").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/a/b/c/d").isEmpty());
    }

    @Test
    @DisplayName("b08 query/fragment 身份参数不受理（I4）")
    void queryFragmentRejected() {
        assertTrue(McpResourceBoundary.parse(
                "d58://fault-manual/DOC-CNC-COOLING-001?tenantId=T1").isEmpty());
        assertTrue(McpResourceBoundary.parse(
                "d58://fault-manual/DOC-CNC-COOLING-001#dept=D1").isEmpty());
    }

    @Test
    @DisplayName("b09 标识段超长与非法字符拒绝")
    void segmentLimits() {
        String long129 = "A".repeat(129);
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/" + long129).isEmpty());
        assertTrue(McpResourceBoundary.validSegment("A".repeat(128)));
        assertFalse(McpResourceBoundary.validSegment("bad char"));
        assertFalse(McpResourceBoundary.validSegment("bad$char"));
        assertFalse(McpResourceBoundary.validSegment(""));
    }

    @Test
    @DisplayName("b10 非白名单大小写变体拒绝（禁大小写折叠）")
    void caseSensitive() {
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/doc-cnc-cooling-001").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/DOC-CNC-COOLING-001/CHUNKS/X").isEmpty());
    }

    @Test
    @DisplayName("b11 跨文档 pair 错配拒绝（逐字白名单非前缀匹配）")
    void crossDocumentMismatch() {
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/DOC-CNC-COOLING-001/chunks/DOC-SERVO-TROUBLE-002-C01").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/DOC-CNC-COOLING-001/chunks/C01").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/DOC-NOT-EXIST-999").isEmpty());
    }

    @Test
    @DisplayName("b12 模板占位符字面段拒绝（uriTemplate 声明文本非合法输入）")
    void templatePlaceholderLiteral() {
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/{documentId}").isEmpty());
        assertTrue(McpResourceBoundary.parse("d58://fault-manual/{documentId}/chunks/{chunkId}").isEmpty());
    }

    @Test
    @DisplayName("b13 URI 组装与解析往返一致（单一口径源）")
    void uriRoundTrip() {
        for (String doc : McpResourceBoundary.DOCUMENT_IDS) {
            Optional<Ref> ref = McpResourceBoundary.parse(McpResourceBoundary.documentUri(doc));
            assertTrue(ref.isPresent());
            assertEquals(doc, ref.get().documentId());
        }
        for (String chunk : McpResourceBoundary.CHUNK_IDS) {
            String doc = chunk.substring(0, chunk.lastIndexOf('-'));
            Optional<Ref> ref = McpResourceBoundary.parse(McpResourceBoundary.chunkUri(doc, chunk));
            assertTrue(ref.isPresent(), chunk);
            assertEquals(chunk, ref.get().chunkId());
        }
    }

    @Test
    @DisplayName("b14 组装口 null 防御 + null uri 解析安全")
    void nullGuards() {
        assertTrue(McpResourceBoundary.parse(null).isEmpty());
        assertEquals("d58://fault-manual/X", McpResourceBoundary.documentUri("X"));
        assertNotNull(McpResourceBoundary.CHUNK_URI_TEMPLATE);
        assertTrue(McpResourceBoundary.CHUNK_URI_TEMPLATE.startsWith(McpResourceBoundary.URI_PREFIX));
        org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> McpResourceBoundary.documentUri(null));
    }
}
