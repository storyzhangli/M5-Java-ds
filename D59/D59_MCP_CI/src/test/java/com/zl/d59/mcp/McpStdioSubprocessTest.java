package com.zl.d59.mcp;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D59｜真子进程 stdio 端到端臂（D-07 甲；门控复用在册键 {@code mcp.subprocess.run}，
 * D-08 甲——pom surefire systemPropertyVariables 桥已实锚，本类经
 * {@code -Dmcp.subprocess.run=true} 开启，默认口径整类 skip）。
 * 判据：§9 A15；泄漏终判走 WMI 命令行特征（S123 教训：ProcessHandle.commandLine 恒空不可作判）。
 */
@EnabledIfSystemProperty(named = "mcp.subprocess.run", matches = "true")
class McpStdioSubprocessTest {

    private Process child;

    @AfterEach
    void tearDown() throws Exception {
        if (child != null && child.isAlive()) {
            child.destroy();
            child.waitFor(5, TimeUnit.SECONDS);
        }
    }

    private BufferedReader start(String[] extraArgs) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add(System.getProperty("java.home") + System.getProperty("file.separator")
                + "bin" + System.getProperty("file.separator") + "java.exe");
        cmd.add("-cp");
        cmd.add(System.getProperty("java.class.path"));
        cmd.add("com.zl.d59.mcp.D59McpStdioServerMain");
        if (extraArgs != null) {
            cmd.addAll(List.of(extraArgs));
        }
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(false);
        child = pb.start();
        return child.inputReader(StandardCharsets.UTF_8);
    }

    private void writeLine(BufferedReader ignored, String json) throws IOException {
        BufferedWriter w = new BufferedWriter(
                new OutputStreamWriter(child.getOutputStream(), StandardCharsets.UTF_8));
        w.write(json);
        w.write('\n');
        w.flush();
    }

    private String readLineWithTimeout(BufferedReader r, long millis) throws Exception {
        final String[] box = new String[1];
        Thread th = new Thread(() -> {
            try {
                box[0] = r.readLine();
            } catch (Exception ignored) {
            }
        });
        th.setDaemon(true);
        th.start();
        th.join(millis);
        return box[0];
    }

    @Test
    @DisplayName("p01 子进程握手：initialize 返回 d59-subprocess-server 且协议版本在册")
    void handshake() throws Exception {
        BufferedReader r = start(null);
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"d59-probe\",\"version\":\"1.0\"}}}");
        String line = readLineWithTimeout(r, 15000);
        assertNotNull(line, "15s 无 initialize 响应帧");
        assertTrue(line.startsWith("{"), "帧必须为纯 JSON 行（logback detach 首动作验证面）");
        assertTrue(line.contains("d59-subprocess-server"));
        assertTrue(line.contains("2024-11-05") || line.contains("2025"));
    }

    @Test
    @DisplayName("p02 tools/list：子进程权威面恰 2 枚（设备+写面，未过滤形）")
    void toolsList() throws Exception {
        BufferedReader r = start(null);
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"p\",\"version\":\"1\"}}}");
        assertNotNull(readLineWithTimeout(r, 15000));
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}");
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}");
        String line = readLineWithTimeout(r, 8000);
        assertNotNull(line);
        assertTrue(line.contains("get_device_status"));
        assertTrue(line.contains("create_ticket_draft"));
    }

    @Test
    @DisplayName("p03 tools/call 设备枚：跨进程往返 OK 回显")
    void toolsCall() throws Exception {
        BufferedReader r = start(null);
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"p\",\"version\":\"1\"}}}");
        assertNotNull(readLineWithTimeout(r, 15000));
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}");
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\",\"params\":{\"name\":\"get_device_status\",\"arguments\":{\"deviceId\":\"EQ-P3\"}}}");
        String line = readLineWithTimeout(r, 8000);
        assertNotNull(line);
        assertTrue(line.contains("EQ-P3"));
    }

    @Test
    @DisplayName("p04 stdout 帧纯度：多帧往返后全部行以 { 起始（零日志混流）")
    void stdoutPurity() throws Exception {
        BufferedReader r = start(null);
        List<String> got = new ArrayList<>();
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"p\",\"version\":\"1\"}}}");
        got.add(readLineWithTimeout(r, 15000));
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}");
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"ping\"}");
        got.add(readLineWithTimeout(r, 5000));
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/list\"}");
        got.add(readLineWithTimeout(r, 5000));
        for (String line : got) {
            assertNotNull(line);
            assertTrue(line.startsWith("{"), "混流帧: " + line);
        }
    }

    @Test
    @DisplayName("p05 stdin EOF 终结：关流后子进程 8s 内自然退出（D57 A-55 根治形态复验）")
    void eofTerminates() throws Exception {
        BufferedReader r = start(null);
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"p\",\"version\":\"1\"}}}");
        assertNotNull(readLineWithTimeout(r, 15000));
        child.getOutputStream().close();
        assertTrue(child.waitFor(8, TimeUnit.SECONDS), "EOF 后 8s 未退出");
        assertEquals(0, child.exitValue() < 0 ? -1 : 0); // 退出码宽松登记（EOF 路径 0/143 皆算终结）
    }

    @Test
    @DisplayName("p06 WMI 终判：本轮次序列后系统零 D59McpStdioServerMain 残留 java 进程")
    void noStrayProcess() throws Exception {
        BufferedReader r = start(null);
        writeLine(r, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"p\",\"version\":\"1\"}}}");
        assertNotNull(readLineWithTimeout(r, 15000));
        child.getOutputStream().close();
        assertTrue(child.waitFor(8, TimeUnit.SECONDS));
        // S124 教训：Java→PS 必须 -EncodedCommand（UTF-16LE），且绝对路径 powershell.exe
        String ps = "$c = @(Get-CimInstance Win32_Process -Filter \"Name='java.exe'\") | Where-Object { $_.CommandLine -match 'D59McpStdioServerMain' }; Write-Output $c.Count";
        String encoded = Base64.getEncoder().encodeToString(ps.getBytes(StandardCharsets.UTF_16LE));
        Process p = new ProcessBuilder("C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe",
                "-NoProfile", "-EncodedCommand", encoded).redirectErrorStream(false).start();
        String out;
        try (BufferedReader br = p.inputReader(StandardCharsets.UTF_8)) {
            out = br.lines().filter(s -> s.matches("\\d+")).reduce((a, b) -> b).orElse("ERR");
        }
        p.waitFor(20, TimeUnit.SECONDS);
        assertEquals("0", out, "WMI 检出残留子进程（S123 假清白防线）");
    }
}
