package com.zl.d59.mcp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D59｜裁决六/§15-1 源码契约：options 唯一产地不变量 + 桥接并入形态（零容器）。
 * 判据：buildModelOptions 调用点计数漂移即失败（防第二产地）；零差异承诺的源码形态钉死。
 * 计数基线＝本代修改后实测（deepseek-diff.txt 同批），后续任何新增调用点需同步修订本表并登记。
 */
class McpChatPathContractTest {

    private static final Path SVC = Path.of("..", "..", "D59_MCP_CI", "src", "main", "java",
            "com", "zl", "d59", "service", "DeepSeekAiChatService.java");

    private static String src() throws IOException {
        // surefire 工作目录=模块根，双兜底定位（绝对路径仅测试侧，I7 泄漏轨不扫 test 树源码）
        Path p = Files.exists(SVC) ? SVC
                : Path.of(System.getProperty("basedir", "."), "src", "main", "java",
                        "com", "zl", "d59", "service", "DeepSeekAiChatService.java");
        return Files.readString(p, StandardCharsets.UTF_8);
    }

    private static int count(String s, String token) {
        int n = 0;
        for (int i = s.indexOf(token); i >= 0; i = s.indexOf(token, i + token.length())) {
            n++;
        }
        return n;
    }

    @Test
    @DisplayName("k01 options 唯一产地：buildModelOptions( 恰 6 处（定义1+javadoc1+调用4）")
    void singleOptionsFactory() throws IOException {
        assertEquals(6, count(src(), "buildModelOptions("));
    }

    @Test
    @DisplayName("k02 ChatClient 环两出口经 options（.options(buildModelOptions 恰 2）")
    void streamPathsUseOptions() throws IOException {
        assertEquals(2, count(src(), ".options(buildModelOptions"));
    }

    @Test
    @DisplayName("k03 ChatModel 直调环五出口保持 prompt/options 原形（chatModel.call(prompt) 恰 5）")
    void chatModelCallsPinned() throws IOException {
        assertEquals(5, count(src(), "chatModel.call(prompt"));
    }

    @Test
    @DisplayName("k04 挂载面单点：mcpDeviceTools 引用数钉死（字段+setter写+读×2+isMounted）")
    void bundleFieldPinned() throws IOException {
        assertTrue(count(src(), "mcpDeviceTools") >= 4);
        assertEquals(1, count(src(), "volatile D59McpToolBundle"));
    }

    @Test
    @DisplayName("k05 零差异承诺源码形：双 null 早退逐字返回 builder().model(effectiveModel)")
    void zeroDiffFallback() throws IOException {
        String s = src();
        assertTrue(s.contains("if (provider == null && bundle == null) {"));
        assertTrue(s.contains("return DeepSeekChatOptions.builder().model(effectiveModel).build();"));
    }

    @Test
    @DisplayName("k06 合并序契约：catalog beginChain 在 bundle 并入之前（单点顺序断言）")
    void mergeOrderPinned() throws IOException {
        String s = src();
        int begin = s.indexOf("provider.beginChain()");
        int merged = s.indexOf("merged.addAll(bundle.callbacks())");
        assertTrue(begin > 0 && merged > begin, "beginChain 必须先于 bundle 并入");
        assertEquals(1, count(src(), "isMcpDeviceMounted"));
    }
}
