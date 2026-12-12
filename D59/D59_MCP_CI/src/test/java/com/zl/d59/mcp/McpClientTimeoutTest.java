package com.zl.d59.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D59｜S8 request-timeout 行为（超时臂）。
 * 判据：§15-5（异常类型链与 elapsed 下界入帧件；口径差异登记——主 yml client request-timeout=3s，
 * harness 用 1s 测试值仅为快跑，行为同源）。
 */
class McpClientTimeoutTest {

    private McpPipeHarness harness;

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    private McpPipeHarness slowHarness(long sleepMillis, Duration clientTimeout) {
        AtomicInteger counter = new AtomicInteger();
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(
                        java.util.List.of(McpTestFixtures.slowTool(counter, sleepMillis))))
                .requestTimeout(clientTimeout)
                .build();
        return harness;
    }

    @Test
    @DisplayName("t01 慢枚超 requestTimeout：调用抛异常且 elapsed≥超时下界")
    void timeoutThrows() {
        slowHarness(3000, Duration.ofMillis(800));
        long t0 = System.nanoTime();
        Throwable thrown = assertThrows(Throwable.class, () ->
                harness.client().callTool(new McpSchema.CallToolRequest(McpTestFixtures.SLOW_TOOL,
                        Map.of("deviceId", "EQ-T"))));
        long elapsedMs = (System.nanoTime() - t0) / 1_000_000;
        assertTrue(elapsedMs >= 700, "elapsed 早于超时窗口返回: " + elapsedMs);
        assertTrue(ThrowableChain.has(thrown, "imeout")
                        || ThrowableChain.hasType(thrown, "McpError"),
                "超时异常形态未入册: " + ThrowableChain.describe(thrown));
    }

    @Test
    @DisplayName("t02 控制臂：宽超时同 harness 慢枚正常返回（排除连接面故障）")
    void wideTimeoutSucceeds() {
        slowHarness(200, Duration.ofSeconds(10));
        McpSchema.CallToolResult r = harness.client()
                .callTool(new McpSchema.CallToolRequest(McpTestFixtures.SLOW_TOOL, Map.of()));
        assertInstanceOf(McpSchema.CallToolResult.class, r);
        assertTrue(String.valueOf(r.content()).contains("SLOW_DONE"));
    }

    @Test
    @DisplayName("t03 超时后 client 关闭动作不抛（状态机容错）")
    void closeAfterTimeout() {
        slowHarness(3000, Duration.ofMillis(800));
        assertThrows(Throwable.class, () ->
                harness.client().callTool(new McpSchema.CallToolRequest(McpTestFixtures.SLOW_TOOL, Map.of())));
        assertDoesNotThrow(() -> harness.client().closeGracefully());
    }

    private static String evidenceOf(Throwable t) {
        return ThrowableChain.describe(t);
    }

    /** 异常链取证工具（类型名 + message 拼接检索面）。 */
    static final class ThrowableChain {

        static boolean has(Throwable t, String needle) {
            return describe(t).contains(needle);
        }

        static boolean hasType(Throwable t, String simpleTypeName) {
            for (Throwable c = t; c != null; c = c.getCause() == c ? null : c.getCause()) {
                if (c.getClass().getSimpleName().contains(simpleTypeName)) {
                    return true;
                }
            }
            return false;
        }

        static String describe(Throwable t) {
            StringBuilder sb = new StringBuilder();
            for (Throwable c = t; c != null; c = c.getCause() == c ? null : c.getCause()) {
                sb.append(c.getClass().getName()).append(':').append(c.getMessage()).append(';');
            }
            return sb.toString();
        }
    }
}
