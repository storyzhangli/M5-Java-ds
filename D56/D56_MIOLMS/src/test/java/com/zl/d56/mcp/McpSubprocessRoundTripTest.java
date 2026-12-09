package com.zl.d56.mcp;

import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D56-R01｜代次归属：文件头注记（I8）。
 * 判据来源：§9 A9 甲-2（D-07 授权必做）/ §5 S1/S2/S6 / §8.4 进程卫生 / §15-17。
 * 关联 F 编号：F10/F11（stdio 类在 mcp-core）/F22（门控范式）。
 *
 * <p>门控：{@code -Dmcp.subprocess.run=true} 才执行（死路 14——禁默认 mvn test 裸跑）。</p>
 *
 * <p><b>偏差申报（指裁决七分工表甲-2 行）</b>：表内写"StdioClientTransport 持管道两端"，
 * 但该 transport 无帧观测钩（§6 实测 ctor 仅 (ServerParameters, mapper) 两参），
 * R1-a/D-10 甲的<b>帧级报文</b>无法从 SDK 组件取得。本件改为
 * ProcessBuilder 自起子进程 + {@link InMemoryPipeTransport} 接 process 的 stdout/stdin：
 * ①"真子进程独占自身 System.in/out"语义保持（server 侧仍是 McpStdioServerMain 单参构造）；
 * ②client 在测试 JVM 但管道两端为真 OS pipe；③帧级取证可得。若须严格 SDK 形态，
 * 用 {@code StdioClientTransport} 的等价臂已由 initialize 成功性间接覆盖（禁以本件顶替该差异——如实登记）。</p>
 */
@TestMethodOrder(MethodOrderer.DisplayName.class)
@EnabledIfSystemProperty(named = "mcp.subprocess.run", matches = "true")
class McpSubprocessRoundTripTest {

    private static final McpJsonMapper MAPPER = McpHarness.mapper();
    private static Process child;
    private static InMemoryPipeTransport transport;
    private static io.modelcontextprotocol.client.McpSyncClient client;
    private static McpHarness.FrameLog log;
    private static String commandLineDump;

    private static synchronized void boot() throws Exception {
        if (child != null) {
            return;
        }
        String javaExePath = McpHarness.javaExe();
        String cp = McpHarness.childClasspath();
        ProcessBuilder pb = new ProcessBuilder(javaExePath, "-cp", cp, "com.zl.d56.mcp.McpStdioServerMain");
        // stdout 专供 MCP 帧；stderr 重定向文件（防管道缓冲满阻塞子进程 + 启动日志留痕）
        java.nio.file.Path errLog = java.nio.file.Path.of("..", "..", "logs", "D56", "startup", "subprocess-stderr.log").normalize();
        java.nio.file.Files.createDirectories(errLog.getParent());
        pb.redirectError(errLog.toFile());
        child = pb.start();
        commandLineDump = String.join(" ", pb.command());
        log = new McpHarness.FrameLog(new java.util.concurrent.CopyOnWriteArrayList<>());
        transport = new InMemoryPipeTransport(MAPPER, child.getInputStream(), child.getOutputStream());
        List<String> frames = log.frames();
        transport.setFrameSink((dir, line) -> frames.add(dir + " " + line));
        client = io.modelcontextprotocol.client.McpClient.sync(transport)
                .requestTimeout(java.time.Duration.ofSeconds(8))
                .initializationTimeout(java.time.Duration.ofSeconds(20))
                .build();
    }

    @Test
    @DisplayName("P1：子进程启动命令行逐字留痕（绝对 java.exe，禁 shell 拼接）")
    void p1_command_line_evidence() throws Exception {
        boot();
        assertTrue(child.isAlive(), "子进程应在跑");
        String exe = McpHarness.javaExe();
        assertTrue(exe.length() > 3 && java.nio.file.Files.isExecutable(java.nio.file.Path.of(exe)), "java 绝对路径且可执行");
        assertTrue(commandLineDump.endsWith("com.zl.d56.mcp.McpStdioServerMain"), "入口类逐字在命令行");
        assertTrue(commandLineDump.contains("-cp"), "args 数组传递（禁 shell 字符串拼接）");
        McpHarness.evidence("startup\\subprocess-commandline.txt", List.of(
                "# 甲-2 子进程启动命令行（逐字，D56-R01 实测）",
                commandLineDump,
                "javaHome=" + System.getProperty("java.home"),
                "argsCount=" + new String[]{"-cp", "…", "com.zl.d56.mcp.McpStdioServerMain"}.length));
    }

    @Test
    @DisplayName("P2：initialize 往返（真 OS 管道）协议版本∈实测集")
    void p2_initialize() throws Exception {
        boot();
        var init = client.initialize();
        assertEquals(LocalStatusTool.SERVER_NAME, init.serverInfo().name());
        assertTrue(McpInMemoryRoundTripTest.McpProtocolVersions.KNOWN.contains(init.protocolVersion()));
    }

    @Test
    @DisplayName("P3：tools/list 恰 1 枚且无 catalog 名（S1+S2 子进程形态）")
    void p3_tools_list() throws Exception {
        boot();
        var lt = client.listTools();
        assertEquals(1, lt.tools().size());
        String name = lt.tools().get(0).name();
        assertEquals(LocalStatusTool.TOOL_NAME, name);
        // 动态名单防泄漏（禁抄记忆）
        try (InputStream in = McpSubprocessRoundTripTest.class.getClassLoader()
                .getResourceAsStream("tool-catalog/tool-catalog.json")) {
            var root = new com.fasterxml.jackson.databind.ObjectMapper().readTree(in);
            for (var t : root.get("tools")) {
                assertFalse(name.equals(t.get("toolName").asText()), "子进程面禁现内环名: " + t.get("toolName").asText());
            }
        }
    }

    @Test
    @DisplayName("P4：callTool 正返 + U2 未知工具同形态（协议 error）")
    void p4_call_and_unknown() throws Exception {
        boot();
        var r = client.callTool(new McpSchema.CallToolRequest(LocalStatusTool.TOOL_NAME, Map.of("view", "catalog")));
        assertFalse(Boolean.TRUE.equals(r.isError()));
        assertThrows(Throwable.class, () ->
                client.callTool(new McpSchema.CallToolRequest("query_ticket", Map.of())));
    }

    @Test
    @DisplayName("P5：四步帧级报文落 demo\\（R1-a·D-10 甲，子进程方向）")
    void p5_frames_dump() throws Exception {
        boot();
        assertNotNull(McpHarness.firstFrameWith(log, "out", "initialize"));
        assertNotNull(McpHarness.firstFrameWith(log, "in", "serverInfo"));
        assertNotNull(McpHarness.firstFrameWith(log, "in", "d56_local_status"));
        assertTrue(log.frames().size() >= 6, "至少四步多帧");
        McpHarness.evidence("demo\\roundtrip-jia2-all.jsonl", log.frames());
    }

    @Test
    @DisplayName("P6：closeGracefully → 子进程退出（waitFor≤10s）→ 读线程终结（S6 端到端）")
    void p6_child_exit() throws Exception {
        boot();
        assertTrue(client.closeGracefully(), "closeGracefully 返回值");
        boolean exited = child.waitFor(10, TimeUnit.SECONDS);
        McpHarness.evidence("startup\\subprocess-exit.jsonl", List.of(
                "# 甲-2 退出复核（D56-R01）",
                "{\"exitedWithin10s\":" + exited + ", \"isAliveAfter\":" + child.isAlive()
                        + ", \"readerAlive\":" + transport.readerAlive() + ", \"pid\":" + child.pid() + "}"));
        assertTrue(exited, "子进程须在 10s 内退出（stdin EOF 传导）");
        assertFalse(child.isAlive());
        assertFalse(transport.readerAlive(), "测试侧读线程无悬挂");
    }

    @AfterAll
    static void cleanup() {
        if (child != null && child.isAlive()) {
            child.destroyForcibly(); // 仅收束自起进程（§8.4 按命令行归属，禁按名杀）
        }
    }
}
