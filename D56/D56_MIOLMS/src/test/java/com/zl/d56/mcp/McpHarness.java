package com.zl.d56.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;

import java.io.IOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * D56-R01｜代次归属：文件头注记（I8）。测试基座：甲-1 内存管道装配 / 甲-2 子进程参数 / 证据落件。
 * 判据来源：§4 裁决四甲案 + 裁决七分工表；关联 F10/F11（stdio 类在 mcp-core 离线可跑）。
 * 合规点：测试源码零仓外绝对路径（L0）——java 可执行取 {@code java.home} 运行值；
 * 子进程 classpath 取 surefire 注入属性（{@code surefire.test.class.path}，fallback {@code java.class.path}）。
 */
public final class McpHarness {

    /** 帧序记录（方向 空格 原文），R1-a 报文证据的唯一生成路径。 */
    public record FrameLog(List<String> frames) {
        public List<String> byDir(String dir) {
            // run9 帧件自检缺陷 E-D56-7：曾固定 substring(4)，"in " 前缀仅 3 字符致
            // 全部 in 帧丢首字符 '{'——按前缀实际长度剥离，保证 JSON 原文完整。
            String prefix = dir + " ";
            return frames.stream().filter(f -> f.startsWith(prefix)).map(f -> f.substring(prefix.length())).toList();
        }
    }

    /** 甲-1 装配对（同 JVM，私有管道，不碰 System.in/out——裁决七甲-1 行）。 */
    public record InMemoryPair(StdioServerTransportProvider provider, McpSyncServer server,
                               InMemoryPipeTransport transport, McpSyncClient client, FrameLog log) {
        public void closeAll() {
            try {
                client.closeGracefully();
            } catch (Exception ignored) {
                // 关闭链断言由测试本体负责，基座仅保证资源释放
            }
            try {
                server.close();
            } catch (Exception ignored) {
            }
        }
    }

    private McpHarness() {
    }

    public static McpJsonMapper mapper() {
        return new JacksonMcpJsonMapper(new ObjectMapper());
    }

    /** 构建甲-1 完整往返对（server 恰 1 工具注册；客户端无能力声明）。 */
    public static InMemoryPair inMemoryPair(McpJsonMapper mapper, Duration reqTimeout) throws IOException {
        PipedOutputStream toS = new PipedOutputStream();
        PipedInputStream toSIn = new PipedInputStream(toS);
        PipedOutputStream fromS = new PipedOutputStream();
        PipedInputStream fromSIn = new PipedInputStream(fromS);
        StdioServerTransportProvider provider = new StdioServerTransportProvider(mapper, toSIn, fromS);
        McpSyncServer server = McpServer.sync(provider)
                .serverInfo(LocalStatusTool.SERVER_NAME, LocalStatusTool.SERVER_VERSION)
                .instructions(LocalStatusTool.SERVER_INSTRUCTIONS)
                .tool(LocalStatusTool.tool(mapper), (ex, args) -> LocalStatusTool.handle(mapper, args))
                .strictToolNameValidation(true)
                .build();
        InMemoryPipeTransport t = new InMemoryPipeTransport(mapper, fromSIn, toS);
        List<String> frames = new CopyOnWriteArrayList<>();
        t.setFrameSink((dir, line) -> frames.add(dir + " " + line));
        McpSyncClient client = McpClient.sync(t)
                .requestTimeout(reqTimeout)
                .initializationTimeout(Duration.ofSeconds(10))
                .build();
        return new InMemoryPair(provider, server, t, client, new FrameLog(frames));
    }

    /** 本 JDK 的 java.exe 绝对路径（运行值，非硬编码——L0 合规）。 */
    public static String javaExe() {
        String sep = System.getProperty("file.separator");
        return Path.of(System.getProperty("java.home"), "bin", "java" + (System.getProperty("os.name", "").toLowerCase().contains("win") ? ".exe" : "")).toString();
    }

    /** 子进程 classpath：surefire 注入属性优先（booter jar 模式下 java.class.path 只有引导件）。 */
    public static String childClasspath() {
        String cp = System.getProperty("surefire.test.class.path", "");
        if (cp.isBlank()) {
            cp = System.getProperty("java.class.path", "");
        }
        if (cp.isBlank()) {
            throw new IllegalStateException("无法取得测试类路径以拉起 MCP 子进程");
        }
        return cp;
    }

    /** 甲-2 ServerParameters（command=绝对 java，args 数组传递——禁 shell 字符串拼接，§8.4）。 */
    public static ServerParameters childServerParameters() {
        return ServerParameters.builder(javaExe())
                .args("-cp", childClasspath(), "com.zl.d56.mcp.McpStdioServerMain")
                .build();
    }

    /** 证据落件（追加式；run8 漂移修正：surefire workingdir=模块根 D56_MIOLMS，两级上跳=仓根）。 */
    public static Path evidence(String relUnderD56, List<String> lines) throws IOException {
        Path p = Path.of("..", "..", "docs", "evidence", "D56").resolve(relUnderD56).normalize();
        Files.createDirectories(p.getParent());
        Files.write(p, lines, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        return p;
    }

    /** 帧序导出（JSONL 行=原始帧；附方向头注释行，供 demo\*.jsonl 交付）。 */
    public static List<String> frameLines(FrameLog log, String dirTag, String caption) {
        List<String> out = new java.util.ArrayList<>();
        out.add("# " + caption + "（帧序生成于测试实测，方向=" + dirTag + "，D56-R01）");
        out.addAll(log.byDir(dirTag));
        return out;
    }

    /** 单帧提取（按 method 关键字命中首个，用于 initialize/tools/call 各落一件）。 */
    public static String firstFrameWith(FrameLog log, String dirTag, String... mustContain) {
        for (String f : log.byDir(dirTag)) {
            boolean all = true;
            for (String m : mustContain) {
                if (!f.contains(m)) {
                    all = false;
                    break;
                }
            }
            if (all) {
                return f;
            }
        }
        return null;
    }

    /** 空入参安全（Map.of 不允许 null 值，显式 null 臂需可变 map）。 */
    public static java.util.Map<String, Object> mapWithNullValue() {
        java.util.Map<String, Object> m = new java.util.HashMap<>();
        m.put("view", null);
        return Collections.unmodifiableMap(m);
    }
}
