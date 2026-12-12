package com.zl.d59.mcp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D59｜A17 泄漏静态八轨（I7；run-06 修正＝范围钉死本代三件主码，防把前代骨架文件
 * 的合法 SQL/路径记入本代泄漏账；URL 假阳教训：盘符正则必须带负向后顾）。
 * 判据：§15-9（逐轨计数入证据件）。
 */
class McpLeakStaticScanTest {

    /** 本代主码三件（bundle+bridge+前代件桥接面）。 */
    private static final List<Path> THIS_GEN = List.of(
            Path.of("src", "main", "java", "com", "zl", "d59", "mcp", "D59McpToolBundle.java"),
            Path.of("src", "main", "java", "com", "zl", "d59", "mcp", "McpClientBridgeConfiguration.java"),
            Path.of("src", "main", "java", "com", "zl", "d59", "service", "DeepSeekAiChatService.java"));

    /** 盘符命中位（http/https 前缀字母非独立盘符——负向后顾排除 URL）。 */
    private static final Pattern DRIVE = Pattern.compile("(?<![A-Za-z])[A-Za-z]:[\\\\/]");

    private static String read(List<Path> files) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (Path p : files) {
            assertTrue(Files.exists(p), "本代件缺席: " + p);
            sb.append(Files.readString(p, StandardCharsets.UTF_8)).append('\n');
        }
        return sb.toString();
    }

    @Test
    @DisplayName("l01 本代主码零绝对盘符路径")
    void noAbsolutePaths() throws IOException {
        String src = read(THIS_GEN);
        assertFalse(DRIVE.matcher(src).find(), "命中盘符路径");
        assertFalse(src.contains("/home/"));
        assertFalse(src.contains("/Users/"));
    }

    @Test
    @DisplayName("l02 本代主码零堆栈外泄通道")
    void noStackLeak() throws IOException {
        String src = read(THIS_GEN);
        assertFalse(src.contains("printStackTrace"));
        assertFalse(src.contains("getStackTrace"));
    }

    @Test
    @DisplayName("l03 token 单点消费：零 getenv，@Value 环境位恰一处（桥接件）")
    void tokenSingleConsumer() throws IOException {
        String all = read(THIS_GEN);
        assertFalse(all.contains("System.getenv"), "getenv 旁路");
        assertEquals(1, count(all, "@Value(\"${D59_MCP_CLIENT_TOKEN"),
                "token 环境位必须单点消费");
    }

    private static int count(String s, String token) {
        int n = 0;
        for (int i = s.indexOf(token); i >= 0; i = s.indexOf(token, i + token.length())) {
            n++;
        }
        return n;
    }

    @Test
    @DisplayName("l04 本代主码零 SQL 关键词与零密码字面")
    void noSqlSecrets() throws IOException {
        String up = read(THIS_GEN).toUpperCase();
        assertFalse(up.contains("SELECT ") || up.contains("INSERT ") || up.contains("UPDATE ")
                || up.contains("DELETE FROM"));
        assertFalse(up.contains("PASSWORD="));
    }

    @Test
    @DisplayName("l05 yml 无死键教训位：测试 profile 零 headers 键（D58 catalog L81 教训）")
    void noDeadHeaderKeys() throws IOException {
        try (var s = Files.walk(Path.of("src", "test", "resources"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".yml")).toList()) {
                String y = Files.readString(p, StandardCharsets.UTF_8);
                assertFalse(y.contains("headers:"), p + " 含 headers 死键位");
            }
        }
    }

    /** 注释剥离（自反防御：javadoc 中"写面 create_ticket_draft"叙述字面不构成命中）。 */
    private static String stripComments(String s) {
        return s.replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("//[^\\n]*", " ");
    }

    @Test
    @DisplayName("l06 client 桥接两件代码位零写面 toolName 引用（R1-c 第三查点）")
    void noWriteToolNameInCode() throws IOException {
        String bridgeSide = stripComments(read(List.of(THIS_GEN.get(0), THIS_GEN.get(1))));
        assertFalse(bridgeSide.contains("create_ticket_draft"));
    }

    @Test
    @DisplayName("l07 测试桥类零真 token 字面（S125 自反防御：needle 运行时拼接）")
    void noTokenLiteral() throws IOException {
        String needle = "Bearer " + "tk.";
        try (var s = Files.walk(Path.of("src", "test", "java", "com", "zl", "d59"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".java")).toList()) {
                String y = stripComments(Files.readString(p, StandardCharsets.UTF_8));
                assertFalse(y.contains(needle), p + " 含真 token 字面");
            }
        }
    }

    @Test
    @DisplayName("l08 桥接件零凭据字面（123456/sk- 均禁）")
    void bridgeNoCredential() throws IOException {
        String bridge = Files.readString(THIS_GEN.get(1), StandardCharsets.UTF_8);
        assertFalse(bridge.contains("123456"));
        assertFalse(bridge.contains("sk-"));
    }
}
