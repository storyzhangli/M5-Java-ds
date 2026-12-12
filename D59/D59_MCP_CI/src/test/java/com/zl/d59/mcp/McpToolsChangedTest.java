package com.zl.d59.mcp;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D59｜S11 工具列表变化 + D-06 刷新策略（差集 + 显式 refresh + 通知可达性取证）。
 * 判据：§15-8（变更前后差集与刷新耗时入帧件）；D-06 甲（bundle.refresh() 语义）。
 */
class McpToolsChangedTest {

    private McpPipeHarness harness;

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    @DisplayName("c01 removeTool 后 refresh：可见集差集=空集（移除方向）")
    void removalDiff() {
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair())).build();
        D59McpToolBundle bundle = new D59McpToolBundle(List.of(harness.client()));
        assertEquals(java.util.Set.of("get_device_status"), bundle.visibleToolNames());
        harness.server().removeTool(McpTestFixtures.DEVICE_TOOL);
        bundle.refresh();
        assertEquals(java.util.Set.of(), bundle.visibleToolNames());
        assertEquals(0, bundle.callbacks().size());
    }

    @Test
    @DisplayName("c02 addTool 复原后 refresh：可见集回到 1（新增方向；双向差集闭合）")
    void additionDiff() {
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair())).build();
        D59McpToolBundle bundle = new D59McpToolBundle(List.of(harness.client()));
        harness.server().removeTool(McpTestFixtures.DEVICE_TOOL);
        bundle.refresh();
        assertEquals(java.util.Set.of(), bundle.visibleToolNames());
        harness.server().addTool(McpTestFixtures.deviceOk());
        bundle.refresh();
        assertEquals(java.util.Set.of("get_device_status"), bundle.visibleToolNames());
    }

    @Test
    @DisplayName("c03 server 增杂项枚后 refresh：白名单闸在动态面仍生效（可见集不扩权）")
    void dynamicWhitelistHolds() {
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair())).build();
        D59McpToolBundle bundle = new D59McpToolBundle(List.of(harness.client()));
        harness.server().addTool(McpTestFixtures.writeTool());
        harness.server().addTool(McpTestFixtures.noiseTool());
        bundle.refresh();
        assertEquals(java.util.Set.of("get_device_status"), bundle.visibleToolNames());
    }

    @Test
    @DisplayName("c04 不 refresh：快照保持旧值（缓存语义实证，差集非自动）")
    void cacheUntilRefresh() {
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair())).build();
        D59McpToolBundle bundle = new D59McpToolBundle(List.of(harness.client()));
        assertEquals(1, bundle.callbacks().size()); // 先固化快照（run-06 修正：惰性首取时点）
        harness.server().removeTool(McpTestFixtures.DEVICE_TOOL);
        assertEquals(1, bundle.callbacks().size()); // 缓存未失效=旧值仍在（模型面零感知窗口=S11 风险面）
    }

    @Test
    @DisplayName("c05 generation 每次 refresh 递增（缓存代数可观测）")
    void generationMonotonic() {
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair())).build();
        D59McpToolBundle bundle = new D59McpToolBundle(List.of(harness.client()));
        long g0 = bundle.generation();
        bundle.refresh();
        bundle.refresh();
        assertEquals(g0 + 2, bundle.generation());
    }

    @Test
    @DisplayName("c06 notifyToolsListChanged → client 消费者收到通知（U05 通知可达性）")
    void toolsChangeNotification() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        List<String> received = new CopyOnWriteArrayList<>();
        harness = McpPipeHarness.builder()
                .spec(McpTestFixtures.toolsSpec(McpTestFixtures.devicePair()))
                .toolsChangeConsumer(tools -> {
                    tools.forEach(t -> received.add(t.name()));
                    latch.countDown();
                })
                .build();
        harness.server().addTool(McpTestFixtures.noiseTool());
        harness.server().notifyToolsListChanged();
        assertTrue(latch.await(3, TimeUnit.SECONDS), "3s 内未收到 tools/list_changed 通知");
        assertTrue(received.contains("get_device_status"));
    }
}
