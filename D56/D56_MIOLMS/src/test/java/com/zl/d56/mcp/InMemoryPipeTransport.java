package com.zl.d56.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.TypeRef;
import io.modelcontextprotocol.spec.McpClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * D56-R01｜代次归属：文件头注记（I8）；测试基座件（src/test 下无 Spring）。
 * 判据来源：任务书 §10 Ruling-7 分工表·甲-1（内存管道臂）。
 * 关联实测：StdioClientTransport <b>无流注入构造</b>（javap 仅 (ServerParameters, mapper)）
 * 且 SDK 主包无 InMemory 传输（jar 条目实测）→ 甲-1 由本件实现 McpClientTransport
 * 的最小行协议桥（与 stdio 帧格式同构：每行一条 JSON，\n 分帧）。
 *
 * <p>方向约定：{@code fromServer}=读端（server 写出的帧），{@code toServer}=写端
 * （client 发往 server 的帧）。消息分派按字段探测（method+id=request；method 无 id=notification；
 * id+result/error=response），不依赖 Jackson 多态注解（JSONRPCMessage 接口实测无 @JsonTypeInfo）。</p>
 */
public final class InMemoryPipeTransport implements McpClientTransport {

    private final McpJsonMapper mapper;
    private final ObjectMapper om;
    private final InputStream fromServer;
    private final OutputStream toServer;
    private final Object writeLock = new Object();
    private volatile boolean closed;
    private volatile Consumer<? super Throwable> errorHandler;
    private Thread readerThread;
    /** 帧观测钩（R1-a 报文取证 + 诊断用）：方向标签 → 原始行。 */
    private volatile java.util.function.BiConsumer<String, String> frameSink;

    /** 挂载帧观测：dir="out"（client→server）/"in"（server→client）。 */
    public void setFrameSink(java.util.function.BiConsumer<String, String> sink) {
        this.frameSink = sink;
    }

    public InMemoryPipeTransport(McpJsonMapper mapper, InputStream fromServer, OutputStream toServer) {
        this.mapper = mapper;
        this.om = ((io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper) mapper).getObjectMapper();
        this.fromServer = fromServer;
        this.toServer = toServer;
    }

    @Override
    public Mono<Void> connect(Function<Mono<McpSchema.JSONRPCMessage>, Mono<McpSchema.JSONRPCMessage>> handler) {
        // SDK 0.18 惯用法（StdioClientTransport 字节码实证）：handler 为**逐消息**组合——
        // inboundSink.asFlux().flatMap(m -> Mono.just(m).flatMap(handler)) → 输出逐条回写。
        // 非"整条流"语义；asMono() 亦不存在于 Sinks.Many（首轮编译实证）。
        Sinks.Many<McpSchema.JSONRPCMessage> inbound = Sinks.many().unicast().onBackpressureBuffer();
        // 实测（帧序取证）：SDK 0.18 客户端 session 处理 response 时 handler 输出=原帧透传回声；
        // 本 client 无 roots/sampling/elicitation 能力（capabilities 空），server 不会向 client 发 request，
        // 故 handler 链输出**一律丢弃**——合法外发全部走 sendMessage（request/notification），杜绝回声。
        // 若未来声明 server→client 请求能力，须改为「仅回写 JSONRPCResponse 且能关联入站 request」再评审。
        inbound.asFlux()
                .flatMap(msg -> handler.apply(Mono.just(msg)))
                .subscribe(
                        out -> { /* 丢弃：见上注释；副作用（pending 完成）已在 handler 链内发生 */ },
                        err -> {
                            if (errorHandler != null) {
                                errorHandler.accept(err);
                            }
                        });
        readerThread = new Thread(() -> readLoop(inbound), "d56-mcp-pipe-reader");
        readerThread.setDaemon(true);
        readerThread.start();
        return Mono.empty();
    }

    private void readLoop(Sinks.Many<McpSchema.JSONRPCMessage> sink) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(fromServer, StandardCharsets.UTF_8))) {
            String line;
            while (!closed && (line = r.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                McpSchema.JSONRPCMessage msg = parseLine(line);
                java.util.function.BiConsumer<String, String> fs = frameSink;
                if (fs != null) {
                    fs.accept("in", line);
                }
                if (msg != null) {
                    sink.tryEmitNext(msg);
                }
            }
        } catch (Exception e) {
            if (!closed && errorHandler != null) {
                errorHandler.accept(e);
            }
        } finally {
            sink.tryEmitComplete();
        }
    }

    /** 行 → JSONRPC 三型分派（无多态注解依赖）。 */
    McpSchema.JSONRPCMessage parseLine(String line) throws Exception {
        JsonNode n = om.readTree(line);
        boolean hasId = n.has("id") && !n.get("id").isNull();
        boolean hasMethod = n.has("method") && !n.get("method").isNull();
        Object id = !hasId ? null : (n.get("id").isNumber() ? (Object) n.get("id").intValue() : (Object) n.get("id").asText());
        Object params = n.has("params") ? om.convertValue(n.get("params"), Object.class) : null;
        if (hasMethod && hasId) {
            return new McpSchema.JSONRPCRequest("2.0", n.get("method").asText(), params, id);
        }
        if (hasMethod) {
            return new McpSchema.JSONRPCNotification("2.0", n.get("method").asText(), params);
        }
        Object result = n.has("result") ? om.convertValue(n.get("result"), Object.class) : null;
        McpSchema.JSONRPCResponse.JSONRPCError err = null;
        if (n.has("error") && !n.get("error").isNull()) {
            JsonNode e = n.get("error");
            err = new McpSchema.JSONRPCResponse.JSONRPCError(
                    e.get("code").intValue(),
                    e.hasNonNull("message") ? e.get("message").asText() : null,
                    e.has("data") ? om.convertValue(e.get("data"), Object.class) : null);
        }
        return new McpSchema.JSONRPCResponse("2.0", id, result, err);
    }

    private void writeLine(String json) throws Exception {
        java.util.function.BiConsumer<String, String> fs = frameSink;
        if (fs != null) {
            fs.accept("out", json);
        }
        synchronized (writeLock) {
            BufferedWriter w = new BufferedWriter(new OutputStreamWriter(toServer, StandardCharsets.UTF_8));
            w.write(json);
            w.write('\n');
            w.flush(); // 每次自建行 writer：避免相互关闭共享流
        }
    }

    @Override
    public Mono<Void> sendMessage(McpSchema.JSONRPCMessage message) {
        if (closed) {
            return Mono.error(new IllegalStateException("transport closed"));
        }
        try {
            writeLine(mapper.writeValueAsString(message));
            return Mono.empty();
        } catch (Exception e) {
            return Mono.error(e);
        }
    }

    @Override
    public <T> T unmarshalFrom(Object value, TypeRef<T> typeRef) {
        return mapper.convertValue(value, typeRef);
    }

    @Override
    public void setExceptionHandler(Consumer<Throwable> handler) {
        this.errorHandler = handler;
    }

    @Override
    public Mono<Void> closeGracefully() {
        closed = true;
        // 关闭必须传导 EOF（run7 实测：仅 interrupt 不关流 → 子进程 stdin 无 EOF 永挂）：
        // 写端 close → 对端（server/子进程）readLine=null 会话终结；读端 close → 本侧循环退出。
        try {
            synchronized (writeLock) {
                toServer.close();
            }
        } catch (Exception ignored) {
            // 流可能已由上层链路关闭，EOF 语义达成即可
        }
        try {
            fromServer.close();
        } catch (Exception ignored) {
        }
        if (readerThread != null) {
            readerThread.interrupt();
        }
        return Mono.empty();
    }

    /** 读侧线程是否在跑（S6 断言"无悬挂读线程"用）。 */
    public boolean readerAlive() {
        return readerThread != null && readerThread.isAlive();
    }
}
