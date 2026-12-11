package com.zl.d58.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.zl.d58.access.AccessGuard;
import com.zl.d58.knowledge.KnowledgeCorpus;
import com.zl.d58.tool.port.DocumentAttributionPort;
import com.zl.d58.tool.port.model.DocumentAttribution;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 9 例）｜判据：I8（越权与不存在协议层不可辨）/R2-2（词法负集
 * 经真实往返）/R2-3（归因三态权威=端口；guard 缺席 fail-closed）+ P5b 帧卫生。
 * 关联锚：sdk-probe P1（未注册 -32002 兜底）/P4b（handler McpError 透传）；
 * A6b T2（模板 handler 可达）；McpResourceRegistrationConfiguration#visible（三态唯一通道）。
 */
@DisplayName("D58 资源权限面（同形拒绝/归因三态/fail-closed）")
class McpResourcePermissionTest {

    static KnowledgeCorpus corpus;
    static McpPipeHarness base; // port=null fixture 模式（档②基线）

    @BeforeAll
    static void setUp() {
        corpus = McpTestFixtures.corpus();
        base = harness(null, null);
    }

    @AfterAll
    static void tearDown() {
        base.close();
    }

    static McpPipeHarness harness(DocumentAttributionPort port, AccessGuard guard) {
        return McpPipeHarness.builder().spec(McpPipeHarness.Spec.of(
                McpTestFixtures.resourceSpecs(corpus, port, guard),
                McpTestFixtures.templateSpecs(corpus, port, guard),
                List.of(), List.of(), McpTestFixtures.full())).build();
    }

    static McpError expectError(McpPipeHarness h, String uri) {
        return assertThrows(McpError.class,
                () -> h.client().readResource(new McpSchema.ReadResourceRequest(uri)));
    }

    static int codeOf(McpError e) {
        return e.getJsonRpcError().code();
    }

    @Test
    @DisplayName("p01 未注册文档 uri → -32002 SDK 兜底（P1 形态钉死）")
    void unregisteredDenied() {
        McpError e = expectError(base, "d58://fault-manual/DOC-NEVER-REGISTERED");
        assertEquals(-32002, codeOf(e));
        assertEquals("Resource not found", e.getJsonRpcError().message());
    }

    @Test
    @DisplayName("p02 穿越编码 uri（%2e%2e 等）→ -32002 同形且零路径解析痕迹")
    void traversalDeniedSameForm() {
        for (String evil : new String[]{
                "d58://fault-manual/%2e%2e/Windows/win.ini",
                "d58://fault-manual/DOC-CNC-COOLING-001/../DOC-EVIL"}) {
            McpError e = expectError(base, evil);
            assertEquals(-32002, codeOf(e), evil);
            assertEquals("Resource not found", e.getJsonRpcError().message(), evil);
        }
    }

    @Test
    @DisplayName("p03 模板展开白名单外 pair → -32002 handler 同形（A6b T2 可达线负例）")
    void templatePairMissSameForm() {
        McpError e = expectError(base, "d58://fault-manual/DOC-CNC-COOLING-001/chunks/DOC-CNC-COOLING-001-C99");
        assertEquals(-32002, codeOf(e));
        assertEquals("Resource not found", e.getJsonRpcError().message());
    }

    @Test
    @DisplayName("p04 I8 终判：不存在帧与越权帧 error 逐字段同形（码/文/数据结构不可辨）")
    void sameShapeAcrossDenyPaths() {
        McpError absent = expectError(base, "d58://fault-manual/DOC-NOPE");
        DocumentAttributionPort unknownPort =
                (DocumentAttributionPort) documentId -> DocumentAttribution.unknown(documentId);
        try (McpPipeHarness h = harness(unknownPort, null)) {
            McpError denied = expectError(h, McpResourceBoundary.documentUri("DOC-CNC-COOLING-001"));
            assertEquals(codeOf(absent), codeOf(denied));
            assertEquals(absent.getJsonRpcError().message(), denied.getJsonRpcError().message());
        }
    }

    @Test
    @DisplayName("p05 归因 UNKNOWN → 拒绝（登记缺失≠公共，整改三语义入资源面）")
    void unknownAttributionDenied() {
        DocumentAttributionPort port =
                (DocumentAttributionPort) id -> DocumentAttribution.unknown(id);
        try (McpPipeHarness h = harness(port, null)) {
            assertEquals(-32002, codeOf(expectError(h,
                    McpResourceBoundary.documentUri("DOC-SERVO-TROUBLE-002"))));
        }
    }

    @Test
    @DisplayName("p06 归因 ATTRIBUTED + guard 可见 → 放行（端口在位不是一律拒）")
    void attributedVisibleAllowed() {
        DocumentAttributionPort port = (DocumentAttributionPort) id ->
                DocumentAttribution.attributed(id, "T1", "D1", "DEV-A100", null);
        AccessGuard guard = Mockito.mock(AccessGuard.class); // 默认不抛=可见
        try (McpPipeHarness h = harness(port, guard)) {
            var r = h.client().readResource(new McpSchema.ReadResourceRequest(
                    McpResourceBoundary.documentUri("DOC-WORKORDER-SPEC-003")));
            assertEquals(1, r.contents().size());
            Mockito.verify(guard).requireDocumentVisible("T1", "D1", "DEV-A100");
        }
    }

    @Test
    @DisplayName("p07 归因 ATTRIBUTED + guard 拒（带敏感 message）→ -32002 同形且 message 零外泄")
    void attributedDeniedLeaksNothing() {
        DocumentAttributionPort port = (DocumentAttributionPort) id ->
                DocumentAttribution.attributed(id, "T1", "D1", "DEV-ZZZ", null);
        AccessGuard guard = Mockito.mock(AccessGuard.class);
        Mockito.doThrow(new IllegalStateException("deny tenant=T1 path=" + "E:" + "\\secret"))
                .when(guard).requireDocumentVisible(Mockito.any(), Mockito.any(), Mockito.any());
        try (McpPipeHarness h = harness(port, guard)) {
            McpError e = expectError(h, McpResourceBoundary.documentUri("DOC-CNC-COOLING-001"));
            assertEquals(-32002, codeOf(e));
            assertEquals("Resource not found", e.getJsonRpcError().message());
            String frames = String.join("\n", h.frames());
            assertFalse(frames.contains("deny tenant"), "guard 异常 message 泄漏入帧");
            assertFalse(frames.contains("E:" + "\\secret"), "guard 异常路径泄漏入帧");
        }
    }

    @Test
    @DisplayName("p08 归因 ATTRIBUTED + guard 缺席 → fail-closed 拒（判定通道不可用禁默认放行）")
    void attributedWithoutGuardFailClosed() {
        DocumentAttributionPort port = (DocumentAttributionPort) id ->
                DocumentAttribution.attributed(id, "T1", "D1", "DEV-A100", null);
        try (McpPipeHarness h = harness(port, null)) {
            assertEquals(-32002, codeOf(expectError(h,
                    McpResourceBoundary.documentUri("DOC-CNC-COOLING-001"))));
        }
    }

    @Test
    @DisplayName("p09 PUBLIC 归因放行 + 全部负臂帧零堆栈零系统类名（三态正臂补齐 I5 帧轨）")
    void publicAttributionAllowedAndFramesClean() {
        DocumentAttributionPort port = (DocumentAttributionPort) id ->
                DocumentAttribution.publicOf(id, null);
        try (McpPipeHarness h = harness(port, null)) {
            var r = h.client().readResource(new McpSchema.ReadResourceRequest(
                    McpResourceBoundary.documentUri("DOC-CNC-COOLING-001")));
            assertFalse(((McpSchema.TextResourceContents) r.contents().get(0)).text().isBlank());
            expectError(h, "d58://fault-manual/DOC-NOPE");
            String frames = String.join("\n", h.frames());
            assertFalse(frames.contains("java.lang") || frames.contains("at com."), frames);
            JsonNode err = McpPipeHarness.OM.readTree(h.lastInFrameContaining("DOC-NOPE")).path("error");
            assertEquals(-32002, err.path("code").asInt());
            assertTrue(err.path("data").has("uri"), "同形含 data.uri 与 SDK 兜底结构一致（P1）");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
