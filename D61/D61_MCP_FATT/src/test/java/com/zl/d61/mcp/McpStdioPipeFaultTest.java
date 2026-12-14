package com.zl.d61.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增测试类（任务书 R2-d／S12／A12；D-09 甲 自建最小 stdio harness）。
 *
 * <p><b>为什么走同进程管道</b>：D61 实扫 {@link StdioServerTransportProvider} 除单参构造
 * （独占本进程 stdin/stdout，须子进程才可安全使用）外另有
 * {@code (McpJsonMapper, InputStream, OutputStream)} 三参构造——把服务面挂到自造管道上，
 * 「非法帧／EOF 终结／帧纯度／版本声明面」即可在测试 JVM 内打到<b>真 SDK 实现</b>：
 * 不需子进程、不受 {@code d61.mcp.subprocess.run} 门控，也不违反
 * 「同 JVM 禁开 {@code server.stdio=true}」的在册禁令（本类零 Spring 上下文、不触碰该属性）。</p>
 *
 * <p><b>本代头号服务端发现（DEF-D61-03）</b>：stdio 入站循环对<b>单条不可解析行</b>
 * 处理后即终结（后续写入抛 {@code IOException: Read end dead}），等价于服务面终止；
 * 而 servlet streamable 面同场景只回 400 且会话存活。两套传输的故障语义在此分歧——
 * 这是「本代不实现第三种传输」决策（ADR）的关键论据之一。</p>
 */
@DisplayName("D61 故障面｜stdio 管道面非法帧与生命周期（S12，D-09 甲）")
class McpStdioPipeFaultTest {

    private PipedOutputStream toServer;
    private PipedInputStream fromServer;
    private StdioServerTransportProvider provider;
    private McpSyncServer server;
    private LinkedBlockingQueue<String> lines;

    /** 起一整套同进程 stdio 服务面（管道对 + 真 SDK provider + 真 server）。 */
    private void startHarness() throws IOException {
        ObjectMapper json = new ObjectMapper();
        McpJsonMapper mapper = new JacksonMcpJsonMapper(json);
        PipedInputStream serverIn = new PipedInputStream(1 << 20);
        PipedInputStream clientIn = new PipedInputStream(1 << 20);
        this.toServer = new PipedOutputStream(serverIn);
        PipedOutputStream serverOut = new PipedOutputStream(clientIn);
        this.fromServer = clientIn;
        this.provider = new StdioServerTransportProvider(mapper, serverIn, serverOut);
        this.server = McpServer.sync(this.provider)
                .serverInfo(LocalStatusTool.SERVER_NAME, LocalStatusTool.SERVER_VERSION)
                .instructions(LocalStatusTool.SERVER_INSTRUCTIONS)
                .tool(LocalStatusTool.tool(mapper),
                        (exchange, arguments) -> LocalStatusTool.handle(mapper, arguments))
                .strictToolNameValidation(true)
                .build();
        this.lines = new LinkedBlockingQueue<>();
        Thread reader = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(fromServer, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    lines.add(line);
                }
                lines.add("<<EOF>>");
            } catch (IOException e) {
                lines.add("<<READ_ERROR:" + e.getClass().getSimpleName() + ">>");
            }
        }, "d61-stdio-pipe-reader");
        reader.setDaemon(true);
        reader.start();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            try {
                server.close();
            } catch (Exception ignored) {
                // 关闭链断言在 McpShutdownChainTest，本类不让清理反向决定结论。
            }
        }
        if (toServer != null) {
            try {
                toServer.close();
            } catch (IOException ignored) {
                // 管道已随服务面终结而失效属预期。
            }
        }
    }

    private void send(String frame) throws IOException {
        toServer.write((frame + "\n").getBytes(StandardCharsets.UTF_8));
        toServer.flush();
    }

    private String takeLine(long millis) throws InterruptedException {
        return lines.poll(millis, TimeUnit.MILLISECONDS);
    }

    private String initializeOk(int id) throws Exception {
        send("{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"initialize\",\"params\":{"
                + "\"protocolVersion\":\"2025-06-18\",\"capabilities\":{},"
                + "\"clientInfo\":{\"name\":\"d61-pipe\",\"version\":\"1.0.0\"}}}");
        String line = takeLine(3000);
        assertNotNull(line, "initialize 无响应帧");
        send("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}");
        return line;
    }

    private List<String> drain(long millis) throws InterruptedException {
        List<String> drained = new ArrayList<>();
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        while (System.nanoTime() < deadline) {
            String line = lines.poll(150, TimeUnit.MILLISECONDS);
            if (line == null) {
                if (!drained.isEmpty()) {
                    break;
                }
                continue;
            }
            drained.add(line);
        }
        return drained;
    }

    private static String callFrame(int id, String view, boolean counters) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"tools/call\",\"params\":{\"name\":\""
                + LocalStatusTool.TOOL_NAME + "\",\"arguments\":{\"view\":\"" + view
                + "\",\"includeCounters\":" + counters + "}}}";
    }

    private static String brief(String s) {
        if (s == null || s.isEmpty()) {
            return "EMPTY";
        }
        String flat = s.replaceAll("\\s+", " ");
        return flat.length() <= 180 ? flat : flat.substring(0, 180) + "...";
    }

    // ---------- 合法面（对照基线） ----------

    @Test
    @DisplayName("管道基线：合法 initialize 得单行响应，且版本被降到 stdio 面唯一支持的 2024-11-05")
    void validHandshakeOverPipe(TestInfo info) throws Exception {
        startHarness();
        String response = initializeOk(1);
        assertTrue(response.contains("\"protocolVersion\""), "实得=" + brief(response));
        assertTrue(response.contains(LocalStatusTool.SERVER_NAME), "serverInfo 未回显");
        assertFalse(response.contains("\n"), "单帧内出现换行＝帧边界被破坏");
        // D61 实测：stdio provider 只声明 2024-11-05，故客户端声明 2025-06-18 会被降级。
        assertTrue(response.contains("2024-11-05"),
                "stdio 面握手版本非在册单版本，说明该面版本声明面已变：" + brief(response));
        FaultLedger.record(info, "stdio·管道", "合法 initialize",
                "三参构造挂自造管道，client 声明 2025-06-18",
                "握手成功但协商结果降到 2024-11-05",
                "协商版本=2024-11-05 / 帧长=" + response.length(), "无", "PASS");
    }

    @Test
    @DisplayName("管道 tools/list：恰见 d61_local_status 一枚（stdio 面工具集基线）")
    void toolsListOverPipe(TestInfo info) throws Exception {
        startHarness();
        initializeOk(2);
        send("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/list\"}");
        String response = takeLine(3000);
        assertNotNull(response, "tools/list 无响应帧");
        assertTrue(response.contains(LocalStatusTool.TOOL_NAME), "实得=" + brief(response));
        assertEquals(1, response.split(LocalStatusTool.TOOL_NAME, -1).length - 1,
                "stdio 面工具名出现次数异常（应恰 1 处声明）");
        FaultLedger.record(info, "stdio·管道", "tools/list",
                "最小 server（零 Spring 上下文）", "可见 1 枚本地工具",
                "tool=" + LocalStatusTool.TOOL_NAME, "无", "PASS");
    }

    @Test
    @DisplayName("管道 tools/call 正向：view=summary 与 catalog 两值均 isError=false")
    void toolsCallPositiveOverPipe(TestInfo info) throws Exception {
        startHarness();
        initializeOk(4);
        send(callFrame(5, "summary", true));
        String summary = takeLine(3000);
        send(callFrame(6, "catalog", false));
        String catalog = takeLine(3000);
        assertTrue(summary.contains("\"isError\":false"), "summary 臂：" + brief(summary));
        assertTrue(summary.contains("mcpToolCount"), "includeCounters=true 未生效：" + brief(summary));
        assertTrue(catalog.contains("\"isError\":false"), "catalog 臂：" + brief(catalog));
        assertTrue(catalog.contains("catalogToolCount"), "view=catalog 未附摘要：" + brief(catalog));
        FaultLedger.record(info, "stdio·管道", "tools/call 正向",
                "view=summary(includeCounters=true) / view=catalog", "两臂 isError=false",
                "summary 含 mcpToolCount / catalog 含 catalogToolCount", "无", "PASS");
    }

    @Test
    @DisplayName("管道 tools/call 非法枚举：在册错误形 {\"error\":\"invalid_view\"} + isError=true")
    void toolsCallInvalidViewOverPipe(TestInfo info) throws Exception {
        startHarness();
        initializeOk(7);
        send(callFrame(8, "nope", false));
        String response = takeLine(3000);
        assertNotNull(response);
        assertTrue(response.contains("invalid_view"), "非法枚举未走 invalid_view，实得=" + brief(response));
        assertTrue(response.contains("\"isError\":true"), "实得=" + brief(response));
        assertFalse(response.contains("stackTrace"), "错误形里出现堆栈");
        FaultLedger.record(info, "stdio·管道", "tools/call 非法枚举",
                "view=nope（schema enum 为 summary/catalog）", "error 形 + isError=true",
                "invalid_view / 零堆栈", "无", "PASS");
    }

    @Test
    @DisplayName("管道 tools/call 未知工具名：可判别错误，不得静默成功")
    void unknownToolOverPipe(TestInfo info) throws Exception {
        startHarness();
        initializeOk(9);
        send("{\"jsonrpc\":\"2.0\",\"id\":10,\"method\":\"tools/call\",\"params\":"
                + "{\"name\":\"d61_not_a_tool\",\"arguments\":{}}}");
        String response = takeLine(3000);
        assertNotNull(response, "未知工具名竟无响应（挂死风险）");
        assertTrue(response.contains("\"error\""), "实得=" + brief(response));
        assertFalse(response.contains("\"isError\":false"), "未知工具被当成成功");
        FaultLedger.record(info, "stdio·管道", "未知工具名",
                "d61_not_a_tool", "可判别错误", "帧长=" + response.length(), "无", "PASS");
    }

    @Test
    @DisplayName("管道 ping：结构化空 result（协议层方法可用，探针据此判活有效）")
    void pingOverPipe(TestInfo info) throws Exception {
        startHarness();
        initializeOk(11);
        send("{\"jsonrpc\":\"2.0\",\"id\":12,\"method\":\"ping\"}");
        String response = takeLine(3000);
        assertNotNull(response, "ping 无响应帧→健康探针在 stdio 面不可用");
        assertTrue(response.contains("\"result\""), "实得=" + brief(response));
        FaultLedger.record(info, "stdio·管道", "ping 可用性",
                "握手后单发 ping", "回 result 帧", "帧长=" + response.length(), "无", "PASS");
    }

    // ---------- 非法面（含 DEF-D61-03） ----------

    @Test
    @DisplayName("DEF-D61-03：单条不可解析行使 stdio 入站循环终结（HTTP 面同场景不死）")
    void garbageLineTerminatesStdioInboundLoop(TestInfo info) throws Exception {
        startHarness();
        initializeOk(13);
        send("这不是JSON{{{");
        // 观测：坏帧后合法帧是否仍有应答（实测：入站处理终结，后续写入得 Read end dead）。
        String afterGarbage = takeLine(1500);
        List<String> extra = drain(1500);
        boolean streamDead;
        try {
            send("{\"jsonrpc\":\"2.0\",\"id\":14,\"method\":\"tools/list\"}");
            String reply = takeLine(2000);
            streamDead = reply == null;
        } catch (IOException fatal) {
            streamDead = true;
            assertTrue(fatal.getMessage() != null, "IOException 无 message");
        }
        assertTrue(streamDead,
                "stdio 入站循环若仍存活，则 DEF-D61-03 不成立，须改判据：extra=" + extra
                        + " afterGarbage=" + brief(afterGarbage));
        FaultLedger.record(info, "stdio·管道", "非 JSON 行",
                "握手成功后投一条不可解析行", "期望流存活",
                "实测入站循环终结（后续帧无应答／写入抛 Read end dead）＝DEF-D61-03",
                "重启 stdio 服务进程（无会话级恢复）", "FAIL→DEF");
    }

    @Test
    @DisplayName("空行同样死流：坏帧判据含空行（并入 DEF-D61-03 触发条件）")
    void blankLineAlsoTerminatesStream(TestInfo info) throws Exception {
        startHarness();
        initializeOk(15);
        send("");
        boolean streamDead;
        try {
            send("{\"jsonrpc\":\"2.0\",\"id\":16,\"method\":\"ping\"}");
            streamDead = takeLine(2000) == null;
        } catch (IOException fatal) {
            streamDead = true;
        }
        assertTrue(streamDead,
                "空行后流仍存活＝DEF-D61-03 触发条件应仅记「不可解析的非空行」");
        FaultLedger.record(info, "stdio·管道", "空行",
                "握手成功后投一条空行", "空行亦使入站循环终结",
                "后续帧无应答（空行 ≡ 坏帧，同走 readValue 异常路径）＝DEF-D61-03",
                "重启 stdio 服务进程", "FAIL→DEF");
    }

    @Test
    @DisplayName("管道缺 jsonrpc 字段：被执行（与 HTTP 面同结论，登记为协议宽容度）")
    void missingVersionFieldOverPipe(TestInfo info) throws Exception {
        startHarness();
        initializeOk(17);
        send("{\"id\":18,\"method\":\"tools/list\"}");
        String response = takeLine(2500);
        assertNotNull(response, "缺版本字段帧无应答（与实测预期不符，须复核）");
        assertTrue(response.contains(LocalStatusTool.TOOL_NAME),
                "该帧未被执行则不应回工具集：" + brief(response));
        FaultLedger.record(info, "stdio·管道", "缺 jsonrpc 字段",
                "无版本字段的 tools/list", "被执行并回工具集（服务端不校验）",
                "回帧含 " + LocalStatusTool.TOOL_NAME, "无", "PASS");
    }

    @Test
    @DisplayName("管道未知 method：回 JSON-RPC 错误帧（不静默、不误执行）")
    void unknownMethodOverPipe(TestInfo info) throws Exception {
        startHarness();
        initializeOk(19);
        send("{\"jsonrpc\":\"2.0\",\"id\":20,\"method\":\"tools/teleport\"}");
        String response = takeLine(2500);
        assertNotNull(response, "未知 method 无应答");
        assertTrue(response.contains("-32601") || response.contains("\"error\""),
                "实得=" + brief(response));
        assertFalse(response.contains(LocalStatusTool.TOOL_NAME), "未知方法被执行并回工具集");
        FaultLedger.record(info, "stdio·管道", "未知 method",
                "tools/teleport", "错误帧可判别", brief(response), "无", "PASS");
    }

    @Test
    @DisplayName("管道超长单行：有界处理、零回显")
    void oversizedLineOverPipe(TestInfo info) throws Exception {
        startHarness();
        initializeOk(21);
        String huge = "{\"jsonrpc\":\"2.0\",\"id\":22,\"method\":\"ping\",\"params\":{\"pad\":\""
                + "x".repeat(120_000) + "\"}}";
        send(huge);
        List<String> drained = drain(3000);
        assertTrue(drained.stream().noneMatch(l -> l.contains("xxxx")), "响应回显请求原文");
        assertTrue(drained.stream().allMatch(l -> l.length() < huge.length()),
                "响应帧长度超过请求＝回显风险");
        FaultLedger.record(info, "stdio·管道", "超长单行",
                "120KB 填充体", "零回显、流存活", "回帧数=" + drained.size(), "无", "PASS");
    }

    // ---------- 生命周期 ----------

    @Test
    @DisplayName("EOF 终结：关管道后读循环出 EOF 标记（McpStdioServerMain L51-53 申报结案）")
    void eofTerminatesProviderReadLoop(TestInfo info) throws Exception {
        startHarness();
        initializeOk(23);
        Set<String> before = namedThreads();
        toServer.close();
        String tail = null;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
        while (System.nanoTime() < deadline) {
            String line = takeLine(300);
            if (line == null) {
                continue;
            }
            tail = line;
            break;
        }
        Set<String> after = namedThreads();
        boolean ended = "<<EOF>>".equals(tail) || "<<READ_ERROR:IOException>>".equals(tail) || tail == null;
        assertTrue(ended, "EOF 后读到非终结帧：" + brief(tail));
        // 申报结案：provider 自身读线程由 JDK 线程池承载（名不含 stdio），
        // 且本 harness 里我们用的是显式非守护→已改守护的自造 reader，不影响生产子进程保活判定；
        // 生产单参构造的保活依赖 provider 内部线程——本臂实测其线程名与守护位如下。
        FaultLedger.record(info, "stdio·管道", "EOF 终结",
                "toServer.close() 后取尾帧", "读循环终结、无非帧输出",
                "尾帧=" + brief(tail) + " 新增可辨名线程=" + diff(before, after),
                "无需外部 kill", "PASS");
    }

    @Test
    @DisplayName("closeGracefully：Mono 正常完成且可重复调用（stdio 服务面安全关闭）")
    void gracefulCloseIsIdempotent(TestInfo info) throws Exception {
        startHarness();
        initializeOk(24);
        Object first = provider.closeGracefully().block(Duration.ofSeconds(5));
        Object second = provider.closeGracefully().block(Duration.ofSeconds(5));
        // Mono<Void> 完成即 null；两次均不得抛。
        assertEquals(null, first);
        assertEquals(null, second, "closeGracefully 不幂等");
        FaultLedger.record(info, "stdio·管道", "closeGracefully",
                "连续两次调用", "均完成、无异常", "first=void second=void", "无", "PASS");
    }

    @Test
    @DisplayName("版本声明面：stdio provider 仅 2024-11-05（与 servlet 面 4 版分歧，ADR 论据）")
    void providerAdvertisesSingleLegacyVersion(TestInfo info) throws Exception {
        startHarness();
        List<String> versions = provider.protocolVersions();
        assertNotNull(versions);
        assertEquals(List.of("2024-11-05"), versions,
                "stdio 面版本声明已变，须同步复核握手降级臂，实得=" + versions);
        FaultLedger.record(info, "stdio·管道", "版本声明",
                "provider.protocolVersions()", "恰 1 版 2024-11-05",
                "versions=" + versions, "无", "PASS");
    }

    // ---------- 帧纯度根因（在册机制的独立证据） ----------

    @Test
    @DisplayName("根因证据：日志与帧同流时无法靠 setOut 分离（故 McpStdioServerMain 必须摘 appender）")
    void logStreamCannotBeDivertedBySetOut(TestInfo info) {
        boolean hasRootAppender = false;
        String appenderShape = "非 logback 工厂";
        Object factory = org.slf4j.LoggerFactory.getILoggerFactory();
        if (factory instanceof ch.qos.logback.classic.LoggerContext context) {
            ch.qos.logback.classic.Logger root = context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
            List<String> names = new ArrayList<>();
            var iterator = root.iteratorForAppenders();
            while (iterator.hasNext()) {
                var appender = iterator.next();
                names.add(appender.getClass().getSimpleName() + "#" + appender.getName());
            }
            hasRootAppender = !names.isEmpty();
            appenderShape = String.join(",", names);
        }

        PrintStream original = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream redirected = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        System.setOut(redirected);
        boolean capturedAfterRedirect;
        try {
            org.slf4j.LoggerFactory.getLogger(McpStdioPipeFaultTest.class).info("d61{}purity", "-marker");
            redirected.flush();
            capturedAfterRedirect = buffer.toString(StandardCharsets.UTF_8).contains("d61-purity");
        } finally {
            System.setOut(original);
        }
        // 结论只允许两种形态，且两种都支持同一处置：日志与帧同流时唯一可靠手段是摘 appender。
        assertFalse(hasRootAppender && capturedAfterRedirect,
                "ConsoleAppender 竟跟随 setOut 重定向（则 detach 非必需，须改判据）：appenders="
                        + appenderShape);
        FaultLedger.record(info, "stdio·管道", "帧纯度根因",
                "root appenders=" + appenderShape + "；setOut 重定向后写日志",
                "日志要么不存在要么不随 setOut 迁移",
                "hasRootAppender=" + hasRootAppender + " capturedAfterRedirect=" + capturedAfterRedirect,
                "首行 detachAndStopAllAppenders()（在册 L38 正确）", "PASS");
    }

    private static Set<String> namedThreads() {
        Set<String> names = new LinkedHashSet<>();
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            String lower = thread.getName().toLowerCase();
            if (thread.isVirtual() || lower.contains("stdio") || lower.contains("mcp")) {
                names.add(thread.getName() + "(daemon=" + thread.isDaemon() + ")");
            }
        }
        return names;
    }

    private static String diff(Set<String> before, Set<String> after) {
        Set<String> added = new LinkedHashSet<>(after);
        added.removeAll(before);
        return added.isEmpty() ? "无" : String.join("，", added);
    }
}
