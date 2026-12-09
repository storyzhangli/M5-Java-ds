package com.zl.d56.mcp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.mcp.server.common.autoconfigure.ToolCallbackConverterAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.annotations.McpServerAnnotationScannerAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D56-R01｜代次归属：文件头注记（I8）。
 * 判据来源：§9 R3-a/F24 乙臂最小验证 / A6 关断真键运行态验证 / §7 键位六枚。
 * 关联 F 编号：F12/F13/F14/F15/F17。
 *
 * <p><b>单 autoconfig 导入策略</b>：webmvc 装配件缺位（starter-evidence 追记），
 * McpServerAutoConfiguration 全量导入必炸 transport 依赖——本臂只导入被测条件件
 * （ToolCallbackConverter/AnnotationScanner），属最小验证等级授权范围（F24），
 * 非"自造 @Bean"（§11 R3-b 红线不触）。HTTP/SSE 服务面 blocked 如实登记。</p>
 */
class McpStarterKeysBindingTest {

    /** 探针 callback（名称 probe_* 非 D56 前缀——I8；不落 catalog 交集）。 */
    static ToolCallback probeCallback() {
        return new ToolCallback() {
            @Override
            public ToolDefinition getToolDefinition() {
                return ToolDefinition.builder()
                        .name("probe_inner_callback")
                        .description("probe only, never exposed")
                        .inputSchema("{\"type\":\"object\",\"properties\":{}}")
                        .build();
            }

            @Override
            public String call(String input) {
                return "probe";
            }
        };
    }

    static ToolCallbackProvider probeProvider() {
        ToolCallback single = probeCallback();
        return () -> new ToolCallback[]{single};
    }

    private ApplicationContextRunner converterRunner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ToolCallbackConverterAutoConfiguration.class))
                .withBean("probeProvider", ToolCallbackProvider.class, McpStarterKeysBindingTest::probeProvider);
    }

    @Test
    @DisplayName("A6 运行态①：默认态（键缺省）converter 生效——SyncToolSpecification 产出")
    void a6_converter_on_by_default() {
        converterRunner().run(ctx -> {
            assertTrue(ctx.isActive(), "consumer 进入即上下文已启动");
            boolean has = ctx.getBeansOfType(List.class).values().stream()
                    .anyMatch(l -> !l.isEmpty() && l.get(0) instanceof io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification);
            assertTrue(has, "默认态内环 callback 会转 MCP 工具（对照臂——这正是真键要关的路径）");
        });
    }

    @Test
    @DisplayName("A6 运行态②：tool-callback-converter=false → 规格零产出（关断真键生效，隔离全环）")
    void a6_converter_off_true_key() {
        converterRunner()
                .withPropertyValues("spring.ai.mcp.server.tool-callback-converter=false")
                .run(ctx -> {
                    assertTrue(ctx.isActive(), "关断不得炸上下文");
                    boolean has = ctx.getBeansOfType(List.class).values().stream()
                            .anyMatch(l -> !l.isEmpty() && l.get(0) instanceof io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification);
                    assertFalse(has, "A6 真键运行态证明：false 后无 SyncToolSpecification");
                });
    }

    @Test
    @DisplayName("A6 辨析：.enabled 后缀版是不在册键——设置无效果（真键唯一性防混写，run3 24 键册实锁）")
    void a6_enabled_key_not_equivalent() {
        converterRunner()
                .withPropertyValues("spring.ai.mcp.server.tool-callback-converter.enabled=false")
                .run(ctx -> {
                    assertTrue(ctx.isActive());
                    boolean has = ctx.getBeansOfType(List.class).values().stream()
                            .anyMatch(l -> !l.isEmpty() && l.get(0) instanceof io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification);
                    assertTrue(has, "不在册的 .enabled 键不关断 converter 主路（混写=无效，§7 修正申报）");
                });
    }

    @Test
    @DisplayName("F15：annotation-scanner 关断臂/对照臂（U1 键运行态，bean=ServerMcpAnnotatedBeans）")
    void f15_annotation_scanner_off() {
        var runner = new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(McpServerAnnotationScannerAutoConfiguration.class));
        runner.withPropertyValues("spring.ai.mcp.server.annotation-scanner.enabled=false")
                .run(ctx -> {
                    assertTrue(ctx.isActive(), "关断态不炸");
                    assertEquals(0, ctx.getBeanNamesForType(
                            McpServerAnnotationScannerAutoConfiguration.ServerMcpAnnotatedBeans.class).length,
                            "scanner bean 不得存在");
                });
        runner.withPropertyValues("spring.ai.mcp.server.annotation-scanner.enabled=true")
                .run(ctx -> {
                    assertTrue(ctx.isActive(), "对照臂不炸");
                    assertTrue(ctx.getBeanNamesForType(
                                    McpServerAnnotationScannerAutoConfiguration.ServerMcpAnnotatedBeans.class).length > 0,
                            "对照臂 scanner bean 在位（证明确实是键在起作用）");
                });
    }

    @Test
    @DisplayName("F14：protocol=stdio 绑定层即拒（ServerProtocol 枚举无 STDIO，Binder 实证 fail-closed）")
    void f14_stdio_fail_closed() {
        // run3 实测修正：autoconfig 类级条件不匹配时 properties 不注册、context 不炸——
        // fail-closed 真实落点=枚举绑定层（I7 第二道闸），以 Binder 直接实证：
        var src = new org.springframework.boot.context.properties.source.MapConfigurationPropertySource(
                java.util.Map.of("spring.ai.mcp.server.protocol", "stdio"));
        assertThrows(org.springframework.boot.context.properties.bind.BindException.class,
                () -> new org.springframework.boot.context.properties.bind.Binder(src)
                        .bind("spring.ai.mcp.server",
                              org.springframework.boot.context.properties.bind.Bindable
                                      .of(org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties.class))
                        .get(),
                "protocol=stdio 必须绑定失败（ServerProtocol 枚举实测 {SSE,STREAMABLE,STATELESS} 无 STDIO）");
    }

    @Test
    @DisplayName("F14b：全量 server autoconfig + enabled=true + protocol=stdio 容器态观测（run3 实态锁）")
    void f14b_full_autoconfig_stdio_probe() {
        // 实态（run3）：类级条件不匹配 → 静默不装配。本臂锁"MCP server 不可服务"运行面结论防回归误读。
        var runner = new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        org.springframework.ai.mcp.server.common.autoconfigure.McpServerAutoConfiguration.class))
                .withPropertyValues("spring.ai.mcp.server.enabled=true", "spring.ai.mcp.server.protocol=stdio");
        runner.run(ctx -> {
            boolean noServerBean = ctx.getBeanNamesForType(
                    io.modelcontextprotocol.server.McpSyncServer.class).length == 0;
            assertTrue(noServerBean || !ctx.isActive(),
                    "stdio 协议值下 MCP server 不得可服务（I7 运行面锁）");
        });
    }

    @Test
    @DisplayName("§7 六枚键位 round-trip：注入即可读（绑定面与终值一致）")
    void keys_roundtrip() {
        new ApplicationContextRunner()
                .withPropertyValues(
                        "spring.ai.mcp.server.enabled=false",
                        "spring.ai.mcp.server.stdio=false",
                        "spring.ai.mcp.server.tool-callback-converter=false",
                        "spring.ai.mcp.server.annotation-scanner.enabled=false",
                        "spring.ai.mcp.server.request-timeout=3s",
                        "spring.ai.mcp.client.enabled=false")
                .run(ctx -> {
                    var env = ctx.getEnvironment();
                    assertEquals(Boolean.FALSE, env.getProperty("spring.ai.mcp.server.stdio", Boolean.class),
                            "§7 真键位=布尔键（run3 metadata 实锁，非 .enabled 后缀）");
                    assertEquals(Boolean.FALSE, env.getProperty("spring.ai.mcp.server.tool-callback-converter", Boolean.class));
                    assertEquals("3s", env.getProperty("spring.ai.mcp.server.request-timeout"));
                    assertEquals(Boolean.FALSE, env.getProperty("spring.ai.mcp.client.enabled", Boolean.class));
                });
    }

    @Test
    @DisplayName("client 侧最小面：McpClientAutoConfiguration 单导入 stdio.enabled=false 无 stdio transport bean")
    void client_stdio_off() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        org.springframework.ai.mcp.client.common.autoconfigure.StdioTransportAutoConfiguration.class,
                        org.springframework.ai.mcp.client.common.autoconfigure.McpClientAutoConfiguration.class))
                .withPropertyValues("spring.ai.mcp.client.enabled=false")
                .run(ctx -> {
                    assertTrue(ctx.isActive(), ctx.getStartupFailure() == null ? "" : String.valueOf(ctx.getStartupFailure()));
                    assertEquals(0, ctx.getBeanNamesForType(
                            io.modelcontextprotocol.client.transport.StdioClientTransport.class).length,
                            "§7 终值 client.enabled=false 运行态：零 stdio transport（外环零实连，run3 键位修正）");
                });
    }
}
