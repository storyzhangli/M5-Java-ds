package com.zl.d56.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D56-R01｜代次归属：文件头注记（I8）。
 * 判据来源：§9 R3-a（键实存断言）/ A6 成果（关断真键=不在册键）/ §7 键位表终值。
 * 关联 F 编号：F12（metadata 实物 24+13 键）；留痕件 C04。
 *
 * <p>口径：metadata 从 classpath 资源实读（autoconfigure jar 实物），application.yml 同法——
 * 禁断言"应有"清单之外的键（U9 残留风险按实登记）。</p>
 */
class McpConfigKeysTest {

    private static final ObjectMapper OM = new ObjectMapper();

    private static JsonNode metadataProps(String jarResPath) throws Exception {
        try (InputStream in = McpConfigKeysTest.class.getClassLoader().getResourceAsStream(jarResPath)) {
            assertNotNull(in, "metadata 资源在 test classpath: " + jarResPath);
            return OM.readTree(in).get("properties");
        }
    }

    private static Set<String> names(JsonNode props) {
        Set<String> s = new HashSet<>();
        props.forEach(p -> s.add(p.get("name").asText()));
        return s;
    }

    @Test
    @DisplayName("R3-a①：server-common metadata 实测 24 键全量锁（run3 实物清单）")
    void r3a_server_keys_present() throws Exception {
        Set<String> server = null;
        var urls = McpConfigKeysTest.class.getClassLoader().getResources("META-INF/spring-configuration-metadata.json");
        while (urls.hasMoreElements()) {
            Set<String> ks = names(OM.readTree(urls.nextElement()).get("properties"));
            if (ks.contains("spring.ai.mcp.server.protocol")) {
                server = ks;
                break;
            }
        }
        assertNotNull(server, "server-common metadata 在 test classpath（jar 实测在位）");
        Set<String> expect24 = Set.of(
                "spring.ai.mcp.server.annotation-scanner.enabled", "spring.ai.mcp.server.base-url",
                "spring.ai.mcp.server.capabilities.completion", "spring.ai.mcp.server.capabilities.prompt",
                "spring.ai.mcp.server.capabilities.resource", "spring.ai.mcp.server.capabilities.tool",
                "spring.ai.mcp.server.enabled", "spring.ai.mcp.server.instructions",
                "spring.ai.mcp.server.keep-alive-interval", "spring.ai.mcp.server.name",
                "spring.ai.mcp.server.prompt-change-notification", "spring.ai.mcp.server.protocol",
                "spring.ai.mcp.server.request-timeout", "spring.ai.mcp.server.resource-change-notification",
                "spring.ai.mcp.server.sse-endpoint", "spring.ai.mcp.server.sse-message-endpoint",
                "spring.ai.mcp.server.stdio", "spring.ai.mcp.server.streamable-http.disallow-delete",
                "spring.ai.mcp.server.streamable-http.keep-alive-interval", "spring.ai.mcp.server.streamable-http.mcp-endpoint",
                "spring.ai.mcp.server.tool-change-notification", "spring.ai.mcp.server.tool-response-mime-type",
                "spring.ai.mcp.server.type", "spring.ai.mcp.server.version");
        for (String k : expect24) {
            assertTrue(server.contains(k), "server 键实存: " + k);
        }
        // §7 键位表修正申报（Δ 登记 D56-01）：stdio 系布尔键 spring.ai.mcp.server.stdio，无 .enabled 后缀
        assertFalse(server.contains("spring.ai.mcp.server.stdio.enabled"), "无 .stdio.enabled 键位（实物修正）");
    }

    @Test
    @DisplayName("A6 核心：关断真键不在 metadata 24 键册（在册的仅无后缀真键本身不存在）")
    void a6_true_key_not_in_metadata() throws Exception {
        var urls = McpConfigKeysTest.class.getClassLoader().getResources("META-INF/spring-configuration-metadata.json");
        boolean sawServer = false;
        while (urls.hasMoreElements()) {
            Set<String> ks = names(OM.readTree(urls.nextElement()).get("properties"));
            if (ks.contains("spring.ai.mcp.server.protocol")) {
                sawServer = true;
                assertFalse(ks.contains("spring.ai.mcp.server.tool-callback-converter"),
                        "A6：关断真键不在 metadata 册（javap havingValue=true 实测，§13 死路 13）");
                assertFalse(ks.contains("spring.ai.mcp.server.tool-callback-converter.enabled"),
                        "同样无 .enabled 后缀版（run3 实物——防两版混写均无效）");
            }
        }
        assertTrue(sawServer, "server metadata 在 test classpath");
    }

    @Test
    @DisplayName("R3-a②：client metadata 实测 13 键锁（stdio.enabled 不存在=Δ 修正申报）")
    void r3a_client_keys() throws Exception {
        var urls = McpConfigKeysTest.class.getClassLoader().getResources("META-INF/spring-configuration-metadata.json");
        boolean sawClient = false;
        while (urls.hasMoreElements()) {
            Set<String> ks = names(OM.readTree(urls.nextElement()).get("properties"));
            if (ks.contains("spring.ai.mcp.client.type")) {
                sawClient = true;
                Set<String> expect13 = Set.of(
                        "spring.ai.mcp.client.annotation-scanner.enabled", "spring.ai.mcp.client.enabled",
                        "spring.ai.mcp.client.initialized", "spring.ai.mcp.client.name",
                        "spring.ai.mcp.client.request-timeout", "spring.ai.mcp.client.root-change-notification",
                        "spring.ai.mcp.client.sse.connections", "spring.ai.mcp.client.stdio.connections",
                        "spring.ai.mcp.client.stdio.servers-configuration",
                        "spring.ai.mcp.client.streamable-http.connections",
                        "spring.ai.mcp.client.toolcallback.enabled", "spring.ai.mcp.client.type",
                        "spring.ai.mcp.client.version");
                for (String k : expect13) {
                    assertTrue(ks.contains(k), "client 键实存: " + k);
                }
                assertFalse(ks.contains("spring.ai.mcp.client.stdio.enabled"),
                        "无 client.stdio.enabled 键位（§7 表按实修正，Δ 登记 D56-01）");
            }
        }
        assertTrue(sawClient, "client metadata 在 test classpath");
    }

    @Test
    @DisplayName("§7 键位终值①：application.yml mcp.server.protocol 存在且不为 stdio（I7）")
    void y7_protocol_not_stdio() throws Exception {
        String yml = readAppYml();
        String seg = mcpServerSegment(yml);
        String protocol = null;
        for (String line : seg.split("\n")) {
            String t = line.trim();
            if (t.startsWith("protocol:")) {
                protocol = t.substring("protocol:".length()).trim();
                break;
            }
        }
        assertNotNull(protocol, "mcp.server 段内 protocol 键位行在位（§7 终值 ${D56_MCP_PROTOCOL:http}）");
        assertFalse(protocol.contains("stdio"), "protocol 值禁 stdio（I7，占位符默认段亦不得为 stdio）");
    }

    @Test
    @DisplayName("§7 键位终值②：stdio=false 布尔键 / tool-callback-converter=false / scanner=false / 3s / server 名")
    void y7_final_keys() throws Exception {
        String yml = mcpSegment(readAppYml());
        assertTrue(yml.contains("stdio: false"), "§7 真键位：spring.ai.mcp.server.stdio 布尔键（run3 实物修正）");
        assertTrue(yml.contains("tool-callback-converter: false"), "A6 真键回填（§11 版本动作 2）");
        assertTrue(yml.contains("annotation-scanner:") && yml.contains("enabled: false"), "F15 键终值 false");
        assertTrue(yml.contains("request-timeout: 3s"), "§7 终值 3s");
        assertTrue(yml.contains("d56-local-status-server"), "server.name 终值（与代码常量双锁）");
        assertTrue(yml.contains("STREAMABLE"), "protocol 终值=枚举实存值（{SSE,STREAMABLE,STATELESS} 实测）");
    }

    @Test
    @DisplayName("§7 键位终值③：client 关断=enabled:false + stdio.connections 空集（修正键位）")
    void y7_client_stdio_off() throws Exception {
        String yml = mcpSegment(readAppYml());
        int ci = yml.indexOf("client:");
        assertTrue(ci > 0, "mcp.client 段在位");
        String clientSeg = yml.substring(ci);
        assertTrue(clientSeg.contains("enabled: false"), "client.enabled=false 总闸（外环零实连）");
        assertTrue(clientSeg.contains("connections: {}"), "stdio.connections 空集=零子进程连接");
    }

    @Test
    @DisplayName("I7 禁词面：application.yml 零出现 2026-07-28 / d56_local_status_tool")
    void y7_forbidden_strings() throws Exception {
        String yml = readAppYml();
        assertFalse(yml.contains("2026-07-28"));
        assertFalse(yml.toLowerCase().contains("d56_local_status_tool"), "留痕件 C07 红线名");
        assertFalse(yml.contains("stdio: true"), "stdio 不得布尔直写 true（本代双 false）");
    }

    private static String readAppYml() throws Exception {
        try (InputStream in = McpConfigKeysTest.class.getClassLoader().getResourceAsStream("application.yml")) {
            assertNotNull(in, "application.yml 在 classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** 顶层 spring.ai.mcp 段截取（缩进 4；避开 app.ai.client=anthropic 同名词干扰）。 */
    private static String mcpSegment(String yml) {
        int i = yml.indexOf("\n    mcp:");
        assertTrue(i > 0, "mcp 段存在（spring.ai 下缩进 4）");
        return yml.substring(i);
    }

    private static String mcpServerSegment(String yml) {
        String seg = mcpSegment(yml);
        int s = seg.indexOf("server:");
        assertTrue(s > 0, "mcp.server 段存在");
        int c = seg.indexOf("client:", s);
        return c < 0 ? seg.substring(s) : seg.substring(s, c);
    }
}
