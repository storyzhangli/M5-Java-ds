package com.zl.d59.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D59｜A16 只读裁剪面（R1-c）：bundle 白名单谓词与空态形态。
 * 判据：任务书 §15-7（client 可见集设备工具恰 1 枚；写面双查之一——声明/谓词面）。
 * 代际归属注记（I10）：本类为 D59 新增，无代际前缀。
 */
class McpToolFilterReadonlyTest {

    private static McpSchema.Tool tool(String name) {
        return McpSchema.Tool.builder().name(name).description("t-" + name)
                .inputSchema(McpTestFixtures.deviceSchema()).build();
    }

    @Test
    @DisplayName("f01 白名单常量恰一枚设备名（在册 F20 逐字）")
    void whitelistExact() {
        assertEquals(java.util.Set.of("get_device_status"), D59McpToolBundle.DEVICE_TOOL_WHITELIST);
    }

    @Test
    @DisplayName("f02 谓词放行设备枚")
    void filterAdmitsDevice() {
        assertTrue(D59McpToolBundle.deviceFilter().test(null, tool(McpTestFixtures.DEVICE_TOOL)));
    }

    @Test
    @DisplayName("f03 谓词拒绝写面 create_ticket_draft")
    void filterRejectsWriteTool() {
        assertFalse(D59McpToolBundle.deviceFilter().test(null, tool(McpTestFixtures.WRITE_TOOL)));
    }

    @Test
    @DisplayName("f04 谓词拒绝杂项枚（白名单外一律拒，非黑名单式）")
    void filterRejectsNoise() {
        assertFalse(D59McpToolBundle.deviceFilter().test(null, tool(McpTestFixtures.NOISE_TOOL)));
    }

    @Test
    @DisplayName("f05 谓词 null 工具拒（边界 fail-closed）")
    void filterRejectsNull() {
        assertFalse(D59McpToolBundle.deviceFilter().test(null, null));
    }

    @Test
    @DisplayName("f06 空 clients：零回调/未连接/计数零（关态空转不炸）")
    void emptyClients() {
        D59McpToolBundle bundle = new D59McpToolBundle(List.of());
        assertTrue(bundle.callbacks().isEmpty());
        assertFalse(bundle.connected());
        assertEquals(0, bundle.clientCount());
    }
}
