package com.zl.d59.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D59｜S10 断连行为 + U07 双侧断连形态登记。
 * 判据：§15-6（双侧 close 后行为与帧残留；closeGracefully 幂等入册）。
 */
class McpClientDisconnectTest {

    private McpPipeHarness harness;

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    @DisplayName("k01 client closeGracefully 正常完成且幂等（重复调用不抛）")
    void gracefulCloseIdempotent() {
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair())).build();
        assertNotNull(harness.client());
        assertDoesNotThrow(() -> harness.client().closeGracefully());
        assertDoesNotThrow(() -> harness.client().closeGracefully());
    }

    @Test
    @DisplayName("k02 client 关闭后新调用抛异常（状态机拒绝，非静默）")
    void callAfterCloseThrows() {
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair())).build();
        harness.client().closeGracefully();
        assertThrows(Throwable.class, () ->
                harness.client().callTool(new McpSchema.CallToolRequest(McpTestFixtures.DEVICE_TOOL,
                        Map.of("deviceId", "EQ-X"))));
    }

    @Test
    @DisplayName("k03 server 侧 closeGracefully 后 client 调用抛异常（U07 形态登记）")
    void serverSideDisconnect() {
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair())).build();
        McpSchema.CallToolResult before = harness.client()
                .callTool(new McpSchema.CallToolRequest(McpTestFixtures.DEVICE_TOOL, Map.of()));
        assertInstanceOf(McpSchema.CallToolResult.class, before);
        harness.server().closeGracefully(); // SDK 形参 void（run-04 实测：非 boolean，登记 Δ）
        Throwable thrown = assertThrows(Throwable.class, () ->
                harness.client().callTool(new McpSchema.CallToolRequest(McpTestFixtures.DEVICE_TOOL,
                        Map.of("deviceId", "EQ-Y"))));
        // U07 登记：异常形态原样入证据件，不预设结论
        System.out.println("D59-U07-SHAPE: " + McpClientTimeoutTest.ThrowableChain.describe(thrown));
    }

    @Test
    @DisplayName("k04 断连后帧历史无半包（最后一帧必为完整 JSON 行）")
    void noHalfFrameAfterDisconnect() {
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair())).build();
        harness.client().callTool(new McpSchema.CallToolRequest(McpTestFixtures.DEVICE_TOOL, Map.of()));
        harness.client().closeGracefully();
        List<String> frames = harness.frames();
        assertTrue(frames.size() >= 2);
        for (String f : frames) {
            String body = f.substring(f.indexOf('|') + 1);
            assertTrue(body.startsWith("{") && body.endsWith("}"), "半包帧: " + body);
        }
    }

    @Test
    @DisplayName("k05 harness 全关双次幂等（资源回收面，供泄漏族复用同形态）")
    void harnessDoubleClose() {
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair())).build();
        harness.close();
        assertDoesNotThrow(() -> harness.close());
    }
}
