package com.zl.d58.mcp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 8 例）｜判据：I5（零路径零堆栈零身份外泄）/I6（禁跨代词与
 * 仓外绝对路径）/I3（四码互洗禁——HTTP 码不入 JSON-RPC error 语义）静态轨 + 交付卫生
 * （LF/无 BOM——D57 收口先例 3 件 CRLF 教训前移为机检）。
 * 关联锚：本代主源码四件 + 基座两件源文本；surefire working directory=模块根（basedir），
 * 源文件路径全部仓内相对（禁仓外绝对路径写入断言，本件自身即示范）。
 */
@DisplayName("D58 泄漏静态审计（主码四件文本轨机检）")
class McpExposureLeakStaticAuditTest {

    /** 本代主源码五件（含在役 transport 两件不在本轨——D57 代件由 hash 轨锁死）。 */
    private static final List<String> OWNED = List.of(
            "McpResourceBoundary.java", "McpResourceRegistrationConfiguration.java",
            "McpPromptRegistrationConfiguration.java", "McpPromptArgumentPolicy.java",
            "McpAuthContextBridge.java");

    private static Path mainSrcDir() {
        return Paths.get(System.getProperty("basedir", "."), "src", "main", "java", "com", "zl", "d58", "mcp");
    }

    private static String sourceOf(String file) throws IOException {
        Path p = mainSrcDir().resolve(file);
        assertTrue(Files.exists(p), "本代在册件缺失: " + p);
        return Files.readString(p, StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("l01 文件系统 API 零命中（§6.3 禁词集逐件扫描）")
    void noFileSystemApis() throws IOException {
        for (String file : List.of("McpResourceBoundary.java",
                "McpResourceRegistrationConfiguration.java",
                "McpPromptRegistrationConfiguration.java", "McpPromptArgumentPolicy.java")) {
            String src = sourceOf(file);
            for (String banned : new String[]{"Paths.get", "Path.of", "new File(", "Files.",
                    "toRealPath", "normalize(", "FileSystems", "ResourceUtils", "getCanonicalPath"}) {
                assertFalse(src.contains(banned), file + " 命中禁词 " + banned);
            }
        }
    }

    @Test
    @DisplayName("l02 主码四件零盘符绝对路径文本（E:\\ 类字面量禁入）")
    void noDriveLetterPaths() throws IOException {
        for (String file : OWNED) {
            String src = sourceOf(file);
            assertFalse(java.util.regex.Pattern.compile("[A-Za-z]:\\\\\\\\").matcher(src).find(),
                    file + " 命中盘符路径");
        }
    }

    @Test
    @DisplayName("l03 跨代禁词零命中（D54 线/M4 线/one 线字样不入 D58 交付文本）")
    void noCrossGenWords() throws IOException {
        for (String file : OWNED) {
            String src = sourceOf(file);
            for (String banned : new String[]{"D54_", "M4-Java", "one 线", "com.zl.d54", "com.zl.d56.mcp", "com.zl.d57"}) {
                assertFalse(src.contains(banned), file + " 命中 " + banned);
            }
        }
    }

    @Test
    @DisplayName("l04 HTTP 码零入协议面（4001/4041 字面量禁现 error 语境——I3 互洗防线）")
    void noHttpCodesInProtocol() throws IOException {
        for (String file : List.of("McpResourceRegistrationConfiguration.java",
                "McpPromptRegistrationConfiguration.java", "McpToolResultMapper.java")) {
            String src = sourceOf(file);
            assertFalse(src.contains("\"4001") || src.contains(", 4001") || src.contains("= 4001"),
                    file + " HTTP 码混入");
            assertFalse(src.contains("4041"), file + " HTTP 码混入");
        }
    }

    @Test
    @DisplayName("l05 逃逸异常 message 零引用（catch 收敛臂禁 unexpected.getMessage——P5b 运行时防线源文本轨）")
    void noRawExceptionMessage() throws IOException {
        String res = sourceOf("McpResourceRegistrationConfiguration.java");
        String prp = sourceOf("McpPromptRegistrationConfiguration.java");
        assertFalse(res.contains("unexpected.getMessage"));
        assertFalse(prp.contains("unexpected.getMessage"));
        assertFalse(res.contains("printStackTrace"));
        assertFalse(prp.contains("printStackTrace"));
    }

    @Test
    @DisplayName("l06 URI 组装口零身份查询参数（tenantId= principal= Authorization 不入 uri 字面量——I4）")
    void noIdentityQueryInUriBuilders() throws IOException {
        String b = sourceOf("McpResourceBoundary.java");
        for (String banned : new String[]{"tenantId=", "principal=", "Authorization", "deptId=", "deviceId="}) {
            assertFalse(b.contains(banned), b + banned);
        }
    }

    @Test
    @DisplayName("l07 本代主码四件 LF-only 无 CR 无 BOM（交付卫生机检前移）")
    void lfOnlyNoBom() throws IOException {
        for (String file : List.of("McpResourceBoundary.java", "McpResourceRegistrationConfiguration.java",
                "McpPromptRegistrationConfiguration.java", "McpPromptArgumentPolicy.java")) {
            byte[] raw = Files.readAllBytes(mainSrcDir().resolve(file));
            for (int i = 0; i < 3; i++) {
                assertFalse(raw[i] == (byte) 0xEF && raw[1] == (byte) 0xBB && raw[2] == (byte) 0xBF,
                        file + " BOM");
            }
            String text = new String(raw, StandardCharsets.UTF_8);
            assertFalse(text.indexOf('\r') >= 0, file + " CR 命中");
        }
    }

    @Test
    @DisplayName("l08 测试源零仓外绝对路径 + 在册件源文件齐备（本轨自身可移植性自证）")
    void testSourcesPortable() throws IOException {
        Path testDir = Paths.get(System.getProperty("basedir", "."), "src", "test", "java", "com", "zl", "d58", "mcp");
        try (var stream = Files.list(testDir)) {
            stream.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
                try {
                    String src = Files.readString(p, StandardCharsets.UTF_8);
                    assertFalse(java.util.regex.Pattern.compile("\"[A-Za-z]:\\\\").matcher(src).find(),
                            p + " 命中仓外绝对路径字面量");
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        for (String file : OWNED) {
            Path p = mainSrcDir().resolve(file);
            assertTrue(Files.exists(p), file);
        }
    }
}
