package com.zl.d58.mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.TypeRef;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures.SyncPromptSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceTemplateSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * R01｜D58 测试基座（非 @Test 类，不计入 §6.6 冻结类表）。
 * 判据来源：§4 裁决五（实测定稿禁凭猜——本件即探针定稿形态的可复用化）；
 * sdk-probe P9 教训（client reader 与裸帧抢同一流会互吃 → client 模式与 raw 模式
 * 必须使用独立 server 实例，禁在同一实例上混用两种通道）。
 * 关联实物锚：docs\temp_docs\D58\ProbeA6.java（PipeTransport 实现原样移植，
 * 编译与十臂往返均已实测）；D56 InMemoryPipeTransport 同构先例。
 *
 * <p>内存 stdio 管道 MCP 基座：真实 SDK server + 真实行协议帧往返（零子进程零 HTTP）。
 * 帧记录面 {@link #frames()} 保留全部进出 JSON 行——运行时泄漏断言（I5 零路径零堆栈）
 * 与错误同形断言（I8 逐帧比对）一律从帧取证，禁只断言异常对象。</p>
 */
final class McpPipeHarness implements AutoCloseable {

    static final ObjectMapper OM = new ObjectMapper()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    static final McpJsonMapper JM = new JacksonMcpJsonMapper(OM);

    /** 注册面快照（与 autoconfig mcpSyncServer 消费形一致：四个 List 槽位 + capability）。 */
    record Spec(List<SyncResourceSpecification> resources,
                List<SyncResourceTemplateSpecification> templates,
                List<SyncPromptSpecification> prompts,
                List<SyncToolSpecification> tools,
                McpSchema.ServerCapabilities caps) {

        static Spec of(List<SyncResourceSpecification> r, List<SyncResourceTemplateSpecification> rt,
                       List<SyncPromptSpecification> p, List<SyncToolSpecification> tl,
                       McpSchema.ServerCapabilities c) {
            return new Spec(List.copyOf(r), List.copyOf(rt), List.copyOf(p), List.copyOf(tl), c);
        }
    }

    private final McpSyncServer server;
    private final McpSyncClient client;
    private final PipeTransport transport;

    private McpPipeHarness(McpSyncServer server, McpSyncClient client, PipeTransport transport) {
        this.server = server;
        this.client = client;
        this.transport = transport;
    }


    static Builder builder() {
        return new Builder();
    }

    static final class Builder {
        private Spec spec;

        Builder spec(Spec s) {
            this.spec = s;
            return this;
        }

        McpPipeHarness build() {
            java.io.PipedOutputStream c2sOut = new java.io.PipedOutputStream();
            java.io.PipedOutputStream s2cOut = new java.io.PipedOutputStream();
            InputStream c2sIn;
            InputStream s2cIn;
            try {
                c2sIn = new java.io.PipedInputStream(c2sOut, 1 << 20);
                s2cIn = new java.io.PipedInputStream(s2cOut, 1 << 20);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            StdioServerTransportProvider provider = new StdioServerTransportProvider(JM, c2sIn, s2cOut);
            McpServer.SyncSpecification<?> b = McpServer.sync(provider)
                    .serverInfo("d58-test-server", "1.0.0")
                    .capabilities(spec.caps());
            if (!spec.resources().isEmpty()) {
                b = b.resources(spec.resources());
            }
            if (!spec.templates().isEmpty()) {
                b = b.resourceTemplates(spec.templates());
            }
            if (!spec.prompts().isEmpty()) {
                b = b.prompts(spec.prompts());
            }
            if (!spec.tools().isEmpty()) {
                b = b.tools(spec.tools());
            }
            McpSyncServer server = b.build();
            List<String> frames = new CopyOnWriteArrayList<>();
            PipeTransport ct = new PipeTransport(JM, OM, s2cIn, c2sOut, frames);
            McpSyncClient client = McpClient.sync(ct)
                    .clientInfo(new McpSchema.Implementation("d58-test-client", "1.0.0"))
                    .requestTimeout(Duration.ofSeconds(10))
                    .build();
            client.initialize();
            return new McpPipeHarness(server, client, ct);
        }
    }

    final List<String> frames0 = new CopyOnWriteArrayList<>();

    McpSyncClient client() {
        return client;
    }

    /** 全部进出帧 JSON 行（"in|"/"out|" 前缀），运行时断言取证面。 */
    List<String> frames() {
        List<String> all = new java.util.ArrayList<>(frames0);
        all.addAll(transport.lines);
        return List.copyOf(all);
    }

    /** 最近一条含 marker 的出帧（server→client 方向），无则 null。 */
    String lastInFrameContaining(String marker) {
        List<String> f = frames();
        for (int i = f.size() - 1; i >= 0; i--) {
            if (f.get(i).startsWith("in|") && f.get(i).contains(marker)) {
                return f.get(i).substring(3);
            }
        }
        return null;
    }

    @Override
    public void close() {
        try {
            client.close();
        } catch (Exception ignored) {
        }
        try {
            server.closeGracefully();
        } catch (Exception ignored) {
        }
        transport.close();
    }

    // ================= 裸帧模式（独立 server，禁与 client 模式共流——P9 抢流教训） =================

    /** 裸帧通道：只启 server，逐行直写直读（capability 关态 -32601 取证专用）。 */
    static final class Raw implements AutoCloseable {
        private final BufferedWriter writer;
        private final BufferedReader reader;
        private final McpSyncServer server;
        final List<String> frames = new CopyOnWriteArrayList<>();

        Raw(Spec spec) {
            java.io.PipedOutputStream c2sOut = new java.io.PipedOutputStream();
            java.io.PipedOutputStream s2cOut = new java.io.PipedOutputStream();
            InputStream c2sIn;
            InputStream s2cIn;
            try {
                c2sIn = new java.io.PipedInputStream(c2sOut, 1 << 20);
                s2cIn = new java.io.PipedInputStream(s2cOut, 1 << 20);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            StdioServerTransportProvider provider = new StdioServerTransportProvider(JM, c2sIn, s2cOut);
            McpServer.SyncSpecification<?> b = McpServer.sync(provider)
                    .serverInfo("d58-raw-server", "1.0.0")
                    .capabilities(spec.caps());
            if (!spec.resources().isEmpty()) {
                b = b.resources(spec.resources());
            }
            if (!spec.templates().isEmpty()) {
                b = b.resourceTemplates(spec.templates());
            }
            if (!spec.prompts().isEmpty()) {
                b = b.prompts(spec.prompts());
            }
            if (!spec.tools().isEmpty()) {
                b = b.tools(spec.tools());
            }
            this.server = b.build();
            this.writer = new BufferedWriter(new OutputStreamWriter(c2sOut, StandardCharsets.UTF_8));
            this.reader = new BufferedReader(new InputStreamReader(s2cIn, StandardCharsets.UTF_8));
        }

        /** 标准握手（initialize + initialized 通知）。 */
        void initialize() throws Exception {
            String resp = sendRecv("{\"jsonrpc\":\"2.0\",\"id\":0,\"method\":\"initialize\",\"params\":"
                    + "{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":"
                    + "{\"name\":\"d58-raw\",\"version\":\"1.0\"}}}");
            frames.add("init|" + resp);
            send("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}");
        }

        void send(String json) throws Exception {
            synchronized (writer) {
                writer.write(json);
                writer.write('\n');
                writer.flush();
            }
            frames.add("out|" + json);
        }

        String sendRecv(String json) throws Exception {
            send(json);
            String line = timedReadLine();
            frames.add("in|" + line);
            return line;
        }

        String timedReadLine() throws Exception {
            AtomicReference<String> ref = new AtomicReference<>("<TIMEOUT>");
            Thread th = new Thread(() -> {
                try {
                    ref.set(reader.readLine());
                } catch (Exception ignored) {
                }
            });
            th.setDaemon(true);
            th.start();
            th.join(4000);
            return ref.get();
        }

        /** 取帧内 error.code（无则 null）。 */
        static Integer errorCodeOf(String frame) {
            try {
                JsonNode n = OM.readTree(frame);
                return n.has("error") && !n.get("error").isNull() ? n.get("error").get("code").intValue() : null;
            } catch (Exception e) {
                return null;
            }
        }

        @Override
        public void close() {
            try {
                server.closeGracefully();
            } catch (Exception ignored) {
            }
            try {
                writer.close();
                reader.close();
            } catch (Exception ignored) {
            }
        }
    }

    // ================= PipeTransport（ProbeA6 已实测实现原样移植） =================

    static final class PipeTransport implements McpClientTransport {
        final McpJsonMapper mapper;
        final ObjectMapper om;
        final InputStream fromServer;
        final OutputStream toServer;
        final Object writeLock = new Object();
        final List<String> lines;
        volatile boolean closed;
        volatile Consumer<? super Throwable> errorHandler;

        PipeTransport(McpJsonMapper m, ObjectMapper o, InputStream in, OutputStream out, List<String> lines) {
            this.mapper = m;
            this.om = o;
            this.fromServer = in;
            this.toServer = out;
            this.lines = lines;
        }

        @Override
        public Mono<Void> connect(Function<Mono<McpSchema.JSONRPCMessage>, Mono<McpSchema.JSONRPCMessage>> handler) {
            Sinks.Many<McpSchema.JSONRPCMessage> inbound = Sinks.many().unicast().onBackpressureBuffer();
            inbound.asFlux().flatMap(m -> handler.apply(Mono.just(m)))
                    .subscribe(out -> { }, err -> {
                        if (errorHandler != null) {
                            errorHandler.accept(err);
                        }
                    });
            Thread t = new Thread(() -> readLoop(inbound), "d58-harness-reader");
            t.setDaemon(true);
            t.start();
            return Mono.empty();
        }

        private void readLoop(Sinks.Many<McpSchema.JSONRPCMessage> sink) {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(fromServer, StandardCharsets.UTF_8))) {
                String line;
                while (!closed && (line = r.readLine()) != null) {
                    if (line.isBlank()) {
                        continue;
                    }
                    lines.add("in|" + line);
                    JsonNode n = om.readTree(line);
                    boolean hasId = n.has("id") && !n.get("id").isNull();
                    boolean hasMethod = n.has("method") && !n.get("method").isNull();
                    Object id = !hasId ? null
                            : (n.get("id").isNumber() ? (Object) n.get("id").intValue() : (Object) n.get("id").asText());
                    Object params = n.has("params") ? om.convertValue(n.get("params"), Object.class) : null;
                    if (hasMethod && hasId) {
                        sink.tryEmitNext(new McpSchema.JSONRPCRequest("2.0", n.get("method").asText(), params, id));
                        continue;
                    }
                    if (hasMethod) {
                        sink.tryEmitNext(new McpSchema.JSONRPCNotification("2.0", n.get("method").asText(), params));
                        continue;
                    }
                    Object result = n.has("result") ? om.convertValue(n.get("result"), Object.class) : null;
                    McpSchema.JSONRPCResponse.JSONRPCError err = null;
                    if (n.has("error") && !n.get("error").isNull()) {
                        JsonNode e = n.get("error");
                        err = new McpSchema.JSONRPCResponse.JSONRPCError(e.get("code").intValue(),
                                e.hasNonNull("message") ? e.get("message").asText() : null,
                                e.has("data") ? om.convertValue(e.get("data"), Object.class) : null);
                    }
                    sink.tryEmitNext(new McpSchema.JSONRPCResponse("2.0", id, result, err));
                }
            } catch (Exception e) {
                if (!closed && errorHandler != null) {
                    errorHandler.accept(e);
                }
            } finally {
                sink.tryEmitComplete();
            }
        }

        @Override
        public Mono<Void> sendMessage(McpSchema.JSONRPCMessage message) {
            if (closed) {
                return Mono.error(new IllegalStateException("transport closed"));
            }
            try {
                String json = mapper.writeValueAsString(message);
                lines.add("out|" + json);
                synchronized (writeLock) {
                    BufferedWriter w = new BufferedWriter(new OutputStreamWriter(toServer, StandardCharsets.UTF_8));
                    w.write(json);
                    w.write('\n');
                    w.flush();
                }
                return Mono.empty();
            } catch (Exception e) {
                return Mono.error(e);
            }
        }

        @Override
        public <T2> T2 unmarshalFrom(Object value, TypeRef<T2> typeRef) {
            return mapper.convertValue(value, typeRef);
        }

        @Override
        public void setExceptionHandler(Consumer<Throwable> handler) {
            this.errorHandler = handler;
        }

        @Override
        public Mono<Void> closeGracefully() {
            close();
            return Mono.empty();
        }

        public void close() {
            closed = true;
            try {
                synchronized (writeLock) {
                    toServer.close();
                }
            } catch (Exception ignored) {
            }
            try {
                fromServer.close();
            } catch (Exception ignored) {
            }
        }
    }
}
