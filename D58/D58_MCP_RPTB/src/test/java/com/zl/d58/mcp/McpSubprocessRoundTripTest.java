package com.zl.d58.mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 6 例）｜D-08 甲｜门控：-Dmcp.subprocess.run=true 才执行
 * （pom L33 缺省 false；surefire 注入 JVM 键同名——死路 14 禁默认裸跑）。
 * 判据：真子进程（独立 OS 进程独占自身 stdin/stdout）上完成资源/Prompt/工具三面端到端 +
 * D172 进程卫生终判（WMI 命令行口径，非 ProcessHandle——S123：Windows 下
 * ProcessHandle.info().commandLine() 恒空=假清白，JDK-812988）。
 * 教训内置：S124=Java→PS 必须 -EncodedCommand UTF-16LE 且 powershell.exe 绝对路径
 * （surefire fork 的 PATH 不含 WindowsPowerShell）；子进程 stderr redirectError 落盘留痕。
 */
@TestMethodOrder(MethodOrderer.DisplayName.class)
@EnabledIfSystemProperty(named = "mcp.subprocess.run", matches = "true")
@DisplayName("D58 真子进程臂（stdio 三面端到端+零残留）")
class McpSubprocessRoundTripTest {

    static Process child;
    static McpPipeHarness.PipeTransport transport;
    static McpSyncClient client;
    static final List<String> FRAMES = new CopyOnWriteArrayList<>();
    static String commandLineDump = "";

    /** stub 工具与 ToolBoundary 同形（子进程侧注册面恰一枚守卫）。 */
    static List<SyncToolSpecification> stubToolList() {
        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("equipment_status")
                .description("stub for subprocess arm")
                .inputSchema(McpPipeHarness.JM, "{\"type\":\"object\",\"properties\":{},\"required\":[]}")
                .build();
        return List.of(new SyncToolSpecification(tool, (ex, a) ->
                new McpSchema.CallToolResult("SUB-OK", Boolean.FALSE)));
    }

    static synchronized void boot() throws Exception {
        if (child != null) {
            return;
        }
        String javaExe = InputStream.class.getProtectionDomain() != null
                ? java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java.exe").toString()
                : "java";
        String cp = System.getProperty("surefire.test.class.path", "");
        if (cp.isBlank()) {
            cp = System.getProperty("java.class.path", "");
        }
        assertFalse(cp.isBlank(), "子进程 classpath 不可得");
        ProcessBuilder pb = new ProcessBuilder(javaExe, "-Dfile.encoding=UTF-8", "-cp", cp,
                "com.zl.d58.mcp.D58McpStdioServerMain");
        var errLog = java.nio.file.Path.of("logs", "D58", "subprocess-stderr.log");
        java.nio.file.Files.createDirectories(errLog.getParent());
        pb.redirectError(errLog.toFile());
        child = pb.start();
        commandLineDump = String.join(" ", pb.command());
        transport = new McpPipeHarness.PipeTransport(McpPipeHarness.JM, McpPipeHarness.OM,
                child.getInputStream(), child.getOutputStream(), FRAMES);
        client = McpClient.sync(transport)
                .clientInfo(new McpSchema.Implementation("d58-sp-client", "1.0.0"))
                .requestTimeout(java.time.Duration.ofSeconds(15))
                .initializationTimeout(java.time.Duration.ofSeconds(30))
                .build();
    }

    @Test
    @DisplayName("s01 命令行逐字留痕：绝对 java.exe + 入口类 + args 数组（禁 shell 拼接）")
    void s01CommandLine() throws Exception {
        boot();
        assertTrue(child.isAlive());
        assertTrue(commandLineDump.endsWith("com.zl.d58.mcp.D58McpStdioServerMain"), commandLineDump);
        assertTrue(java.nio.file.Files.isExecutable(java.nio.file.Path.of(
                System.getProperty("java.home"), "bin", "java.exe")), "java.exe 绝对路径可执行");
    }

    @Test
    @DisplayName("s02 真子进程 initialize 成功且 hello 三面声明（resources/prompts/tools）")
    void s02HelloThreeFaces() throws Exception {
        boot();
        var r = client.initialize();
        assertNotNull(r);
        assertEquals("d58-subprocess-server", r.serverInfo().name());
        assertNotNull(r.capabilities().resources());
        assertNotNull(r.capabilities().prompts());
        assertNotNull(r.capabilities().tools());
    }

    @Test
    @DisplayName("s03 资源面端到端：list=3 枚 + exact 正文 + 模板展开态可读（真 OS 管道）")
    void s03ResourceEndToEnd() throws Exception {
        boot();
        client.initialize();
        assertEquals(3, client.listResources().resources().size());
        var doc = client.readResource(new McpSchema.ReadResourceRequest(
                McpResourceBoundary.documentUri("DOC-CNC-COOLING-001")));
        assertTrue(((McpSchema.TextResourceContents) doc.contents().get(0)).text().length() > 20);
        var chunk = client.readResource(new McpSchema.ReadResourceRequest(
                "d58://fault-manual/DOC-CNC-COOLING-001/chunks/DOC-CNC-COOLING-001-C01"));
        assertEquals(1, chunk.contents().size());
    }

    @Test
    @DisplayName("s04 负例同形：白名单外 uri → -32002 Resource not found（子进程 handler 通道）")
    void s04NegativeSameShape() throws Exception {
        boot();
        client.initialize();
        var e = org.junit.jupiter.api.Assertions.assertThrows(io.modelcontextprotocol.spec.McpError.class,
                () -> client.readResource(new McpSchema.ReadResourceRequest("d58://fault-manual/DOC-SP-NOPE")));
        assertEquals(-32002, e.getJsonRpcError().code());
        assertEquals("Resource not found", e.getJsonRpcError().message());
    }

    @Test
    @DisplayName("s05 Prompt 端到端：get(null) 单条 USER + dv 兜底入正文（子进程真库零依赖）")
    void s05PromptEndToEnd() throws Exception {
        boot();
        client.initialize();
        var gp = client.getPrompt(new McpSchema.GetPromptRequest("equipment_technical_engineer", null));
        assertEquals(1, gp.messages().size());
        String body = ((McpSchema.TextContent) gp.messages().get(0).content()).text();
        assertTrue(body.contains("当前尚无已归纳的设备信息"), body);
    }

    @Test
    @DisplayName("s06 进程卫生 D172 终判：closeGracefully+waitFor 退出；WMI 命令行口径零残留")
    void s06ZeroStrayResidue() throws Exception {
        boot();
        long pid = child.pid();
        client.closeGracefully();
        assertTrue(child.waitFor(20, TimeUnit.SECONDS), "子进程须在 20s 内终结（stdin EOF 传导）");
        if (child.isAlive()) {
            child.destroyForcibly();
        }
        assertFalse(child.isAlive());
        List<String> strays = strayPidsViaWmi();
        assertFalse(strays.contains(String.valueOf(pid)), "本臂 PID 仍以 java 进程存活（残留）: " + strays);
        assertTrue(strays.isEmpty(), "WMI 口径 D58 子进程零残留，实得: " + strays);
    }

    /** S123+S124：ProcessHandle 命令行在 Windows 恒空=假清白；必须 WMI 且 -EncodedCommand。 */
    static List<String> strayPidsViaWmi() throws Exception {
        String ps = "$ErrorActionPreference='Stop';Get-CimInstance Win32_Process -Filter \"Name='java.exe'\""
                + " | Where-Object { $_.CommandLine -match 'D58McpStdioServerMain' }"
                + " | ForEach-Object { [string]$_.ProcessId }";
        String encoded = Base64.getEncoder().encodeToString(ps.getBytes(StandardCharsets.UTF_16LE));
        String shell = System.getenv("SystemRoot")
                + "\\System32\\WindowsPowerShell\\v1.0\\powershell.exe";
        Process q = new ProcessBuilder(shell, "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded)
                .redirectErrorStream(true).start();
        String out = new String(q.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        assertTrue(q.waitFor(30, TimeUnit.SECONDS), "WMI 查询超时");
        if (out.isEmpty()) {
            return List.of();
        }
        // 卫生修正：powershell 进度流经 redirectErrorStream 以 CLIXML 形态混入 stdout，
        // 残留判定只认纯数字 PID 行（非数字行=通道噪声，丢弃）——run-11 实证教训。
        List<String> pids = new java.util.ArrayList<>();
        for (String line : out.split("\\R")) {
            if (line.trim().matches("\\d+")) {
                pids.add(line.trim());
            }
        }
        return pids;
    }

    @AfterAll
    static void tearDown() {
        try {
            if (client != null) {
                client.closeGracefully();
            }
        } catch (Exception ignored) {
        }
        if (child != null && child.isAlive()) {
            child.destroyForcibly();
        }
    }
}
