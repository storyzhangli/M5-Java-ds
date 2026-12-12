package com.zl.d59.mcp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D59｜A10 键册断言（S1 零装配的键位前提；run-06 修正＝断言对齐主 yml 实态键形，
 * 教训登记：server.stdio 为布尔键非 .enabled；request-timeout 在 server/client 直属层——
 * 键位判定必须以实读为准，禁按任务书转写记忆）。
 */
class McpClientAssemblyGateTest {

    @SuppressWarnings("unchecked")
    private static Map<String, Object> load(String cp) {
        try (InputStream in = McpClientAssemblyGateTest.class.getClassLoader().getResourceAsStream(cp)) {
            assertNotNull(in, "classpath 缺件: " + cp);
            return new Yaml().load(in);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Object val(Map<String, Object> root, String... seg) {
        Object cur = root;
        for (String s : seg) {
            if (!(cur instanceof Map)) {
                return null;
            }
            cur = ((Map<String, Object>) cur).get(s);
            if (cur == null) {
                return null;
            }
        }
        return cur;
    }

    @Test
    @DisplayName("g01 主 yml：client.enabled=false（默认双闸关，S1 前提）")
    void mainClientDisabled() {
        Map<String, Object> root = load("application.yml");
        assertEquals(Boolean.FALSE, val(root, "spring", "ai", "mcp", "client", "enabled"));
    }

    @Test
    @DisplayName("g02 主 yml：server.enabled=false + server.stdio=false（布尔键实形）+ client stdio.connections 空")
    void mainStdioOff() {
        Map<String, Object> root = load("application.yml");
        assertEquals(Boolean.FALSE, val(root, "spring", "ai", "mcp", "server", "enabled"));
        assertEquals(Boolean.FALSE, val(root, "spring", "ai", "mcp", "server", "stdio"));
        Object conns = val(root, "spring", "ai", "mcp", "client", "stdio", "connections");
        assertNotNull(conns);
        assertTrue(conns instanceof Map && ((Map<?, ?>) conns).isEmpty());
    }

    @Test
    @DisplayName("g03 主 yml：client toolcallback=false + annotation-scanner=false（守卫 L254/L258 前提）")
    void mainCallbackKeys() {
        Map<String, Object> root = load("application.yml");
        assertEquals(Boolean.FALSE, val(root, "spring", "ai", "mcp", "client", "toolcallback", "enabled"));
        assertEquals(Boolean.FALSE, val(root, "spring", "ai", "mcp", "client", "annotation-scanner", "enabled"));
    }

    @Test
    @DisplayName("g04 主 yml：双侧 request-timeout=3s（S8 口径基线；server 与 client 直属层实形）")
    void mainTimeouts() {
        Map<String, Object> root = load("application.yml");
        assertEquals("3s", val(root, "spring", "ai", "mcp", "server", "request-timeout"));
        assertEquals("3s", val(root, "spring", "ai", "mcp", "client", "request-timeout"));
    }

    @Test
    @DisplayName("g05 mcpclient profile：开启键在册 + exclude 保险丝位 + connections.local 两键")
    void testProfileKeys() {
        Map<String, Object> root = load("application-mcpclient.yml");
        assertEquals(Boolean.TRUE, val(root, "spring", "ai", "mcp", "client", "enabled"));
        assertEquals("sync", String.valueOf(val(root, "spring", "ai", "mcp", "client", "type")));
        String excl = String.valueOf(val(root, "spring", "autoconfigure", "exclude"));
        assertTrue(excl.contains("McpClientAutoConfiguration"), "exclude 保险丝缺席");
        assertNotNull(val(root, "spring", "ai", "mcp", "client", "streamable-http", "connections", "local", "url"));
        assertEquals("/api/v1/mcp",
                val(root, "spring", "ai", "mcp", "client", "streamable-http", "connections", "local", "endpoint"));
    }

    @Test
    @DisplayName("g06 主 yml：app.mcp.exposure 三键 false + model-facing 占位符缺省 false（I9 双闸配置面）")
    void exposureKeys() {
        Map<String, Object> root = load("application.yml");
        assertEquals(Boolean.FALSE, val(root, "app", "mcp", "exposure", "enabled"));
        assertEquals(Boolean.FALSE, val(root, "app", "mcp", "exposure", "resources"));
        assertEquals(Boolean.FALSE, val(root, "app", "mcp", "exposure", "prompts"));
        String mf = String.valueOf(val(root, "app", "tool", "model-facing"));
        assertTrue(mf.contains("APP_TOOL_MODEL_FACING") && mf.endsWith(":false}"),
                "model-facing 缺省必须 false，实值=" + mf);
        Map<String, Object> mc = load("application-mcpclient.yml");
        assertEquals(Boolean.FALSE, val(mc, "spring", "ai", "mcp", "client", "toolcallback", "enabled"));
        assertFalse(mc.toString().contains("Bearer"));
        assertFalse(mc.toString().contains("Authorization"));
    }
}
