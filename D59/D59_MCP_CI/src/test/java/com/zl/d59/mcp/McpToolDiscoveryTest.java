package com.zl.d59.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D59｜S3 工具发现 + bundle 消费面（管道基座，进程内双端真帧）。
 * 判据：§15-4（listTools 枚数与名称入帧件）、§15-7（可见集恰设备枚）、U06（前缀实取值登记）、
 * §15-13（帧方向标注一致）。
 */
class McpToolDiscoveryTest {

    private McpPipeHarness harness;

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    private McpPipeHarness startHarness() {
        harness = McpPipeHarness.builder().spec(McpTestFixtures.toolsSpec(McpTestFixtures.trio())).build();
        return harness;
    }

    @Test
    @DisplayName("d01 server 权威面 listTools 恰三枚（客户端未过滤前）")
    void rawListToolsAuthoritative() {
        McpSchema.ListToolsResult r = startHarness().client().listTools();
        List<String> names = r.tools().stream().map(McpSchema.Tool::name).sorted().toList();
        assertEquals(List.of("create_ticket_draft", "get_device_status", "noise_tool"), names);
    }

    @Test
    @DisplayName("d02 bundle 可见集恰设备枚 1（白名单生效面）")
    void bundleVisibleExactlyOne() {
        startHarness();
        D59McpToolBundle bundle = new D59McpToolBundle(List.of(harness.client()));
        assertEquals(java.util.Set.of("get_device_status"), bundle.visibleToolNames());
        assertEquals(1, bundle.callbacks().size());
        assertTrue(bundle.connected());
    }

    @Test
    @DisplayName("d03 回调定义名实取值（U06 默认前缀生成器形态登记）")
    void callbackDefinitionName() {
        startHarness();
        D59McpToolBundle bundle = new D59McpToolBundle(List.of(harness.client()));
        ToolCallback cb = bundle.callbacks().get(0);
        assertEquals("get_device_status", cb.getToolDefinition().name());
        assertFalse(cb.getToolDefinition().description().isBlank());
    }

    @Test
    @DisplayName("d04 组件级 call：回调执行达服并回显 deviceId（裁决六备选臂）")
    void callbackCallRoundTrip() {
        startHarness();
        D59McpToolBundle bundle = new D59McpToolBundle(List.of(harness.client()));
        String out = bundle.callbacks().get(0).call("{\"deviceId\":\"EQ-D59-1\"}");
        assertNotNull(out);
        assertTrue(out.contains("OK"));
        assertTrue(out.contains("EQ-D59-1"));
    }

    @Test
    @DisplayName("d05 帧双向标注一致（out| 请求帧与 in| 响应帧同现）")
    void frameDirectionAnnotation() {
        startHarness();
        D59McpToolBundle bundle = new D59McpToolBundle(List.of(harness.client()));
        bundle.callbacks().get(0).call("{\"deviceId\":\"EQ-D59-2\"}");
        List<String> frames = harness.frames();
        assertTrue(frames.stream().anyMatch(f -> f.startsWith("out|") && f.contains("tools/call")));
        assertTrue(frames.stream().anyMatch(f -> f.startsWith("in|") && f.contains("EQ-D59-2")));
    }

    @Test
    @DisplayName("d06 写面帧零命中：运行面 create_ticket_draft 不可达（双查之二）")
    void writeToolNeverInvoked() {
        startHarness();
        D59McpToolBundle bundle = new D59McpToolBundle(List.of(harness.client()));
        bundle.callbacks().forEach(cb -> cb.call("{}"));
        // 只扫客户端出帧（tools/list 响应帧合法携带全集名——server 权威面 ≠ client 调用面）
        assertTrue(harness.frames().stream()
                .noneMatch(f -> f.startsWith("out|") && f.contains(McpTestFixtures.WRITE_TOOL)));
    }
}
