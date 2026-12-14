package com.zl.d61.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 代次归属：D61 新增测试支撑件（任务书 §8 卫生条款／D-05 甲；非 @Test 类，不计入例数）。
 *
 * <p><b>形制</b>JDK 自带 {@link HttpServer} 真监听环回口（随机端口，零新依赖、零 pom 动作），
 * 按 {@link Mode} 可编程地答复 MCP streamable-HTTP 帧，用于把「连接超时／断连／服务重启／
 * 非法协议消息／错误输出」五类故障做成可复现臂。命名不带代际前缀（2026-12-08 新规）。</p>
 *
 * <p><b>零仓外绝对路径</b>（L0）：只绑 {@code 127.0.0.1} 与 OS 分配端口；不读写仓外文件；
 * 不外呼（全部本地环回）。</p>
 *
 * <p><b>帧卫生</b>：{@link #frames()} 只保留 method／path／会话头<b>有无</b>／请求体长度
 * 与响应状态，<b>不保留任何请求头值</b>——认证头原文一旦入帧件即违 I10。</p>
 */
final class McpLoopbackStub implements AutoCloseable {

    static final ObjectMapper JSON = new ObjectMapper();

    /** 桩行为模式（每模式对应任务书一个 S 臂）。 */
    enum Mode {
        /** 正常 MCP 面：握手成功、tools/list 恰 1 枚、ping 通、tools/call 返 OK 帧。 */
        HEALTHY,
        /** 接受 TCP 但永不回帧（测 initializationTimeout；靠延迟近似：睡到远超预算）。 */
        HANG_FOREVER,
        /** 回帧但延迟（测 requestTimeout 尺）。 */
        SLOW_RESPONSE,
        /** HTTP 200 + 业务 4001 信封（在册「身份拒绝不可判别」形态复现，S13）。 */
        ENVELOPE_4001,
        /** HTTP 200 + 非法 JSON 体（S10）。 */
        MALFORMED_JSON,
        /** HTTP 200 + 合法 JSON 但缺 {@code jsonrpc} 字段（S11）。 */
        MISSING_JSONRPC,
        /** 正常结构 + 未知 method 答复（错 id 类型，S11 变体）。 */
        BAD_ID_TYPE,
        /** 会话失效：除 initialize 外一律 404（服务重启臂，S8）。 */
        SESSION_EXPIRED_404,
        /** 405 臂（在册静态码之一）。 */
        METHOD_NOT_ALLOWED,
        /** 工具面错误：isError=true + 六键帧（S14）。 */
        TOOL_ERROR,
        /** JSON-RPC error 对象（协议层错误，S10 变体）。 */
        JSONRPC_ERROR
    }

    /** 单帧观测记录（零凭据值）。 */
    record ObservedFrame(String method, String path, boolean hasAuthHeader,
                         boolean hasSessionHeader, int status, long bodyBytes, String protocolHeader) {
    }

    private final HttpServer server;
    private final AtomicReference<Mode> mode = new AtomicReference<>(Mode.HEALTHY);
    private final AtomicLong delayMillis = new AtomicLong(0);
    private final List<ObservedFrame> frames = Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger requestCount = new AtomicInteger();
    private final AtomicInteger postInitializeRequests = new AtomicInteger();
    private final AtomicReference<String> sessionId = new AtomicReference<>("d61-stub-session-1");
    private final AtomicReference<String> lastRequestBody = new AtomicReference<>("");
    private final AtomicReference<String> toolResultText = new AtomicReference<>("{}");
    private final AtomicReference<Boolean> toolIsError = new AtomicReference<>(Boolean.FALSE);
    /** 期望路径：非该路径的请求一律 404（错 endpoint 臂需要真实路径语义，桩不能对任意路径都答）。 */
    private final AtomicReference<String> expectedPath = new AtomicReference<>("/api/v1/mcp");

    McpLoopbackStub() throws IOException {
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        this.server.createContext("/", this::handle);
        this.server.setExecutor(null);
        this.server.start();
    }

    void expectedPath(String path) {
        this.expectedPath.set(path);
    }

    static McpLoopbackStub start() {
        try {
            return new McpLoopbackStub();
        } catch (IOException e) {
            throw new IllegalStateException("STUB_START_FAILED: " + e.getClass().getSimpleName(), e);
        }
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    int port() {
        return server.getAddress().getPort();
    }

    void mode(Mode next) {
        mode.set(next);
    }

    Mode mode() {
        return mode.get();
    }

    void delay(long millis) {
        delayMillis.set(millis);
    }

    /** 模拟服务重启：会话号换新（旧号此后一律 404）。 */
    void rotateSession() {
        sessionId.set("d61-stub-session-2");
    }

    String currentSession() {
        return sessionId.get();
    }

    void toolFrame(String text, boolean isError) {
        toolResultText.set(text);
        toolIsError.set(Boolean.valueOf(isError));
    }

    List<ObservedFrame> frames() {
        synchronized (frames) {
            return new ArrayList<>(frames);
        }
    }

    void clearFrames() {
        frames.clear();
        requestCount.set(0);
        postInitializeRequests.set(0);
    }

    int requestCount() {
        return requestCount.get();
    }

    int postInitializeCount() {
        return postInitializeRequests.get();
    }

    String lastRequestBody() {
        return lastRequestBody.get();
    }

    /** 最近一次 initialize 请求里客户端声明的协议版本（ADR 传输协商证据用）。 */
    String clientProtocolVersion() {
        String body = lastRequestBody.get();
        try {
            JsonNode root = JSON.readTree(body);
            return root.path("params").path("protocolVersion").asText("");
        } catch (Exception e) {
            return "unparseable";
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }

    /** 立刻停监听但保留对象（模拟进程消失；端口随 stop 释放）。 */
    void stopListening() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String requestedPath = exchange.getRequestURI().getPath();
        if (!expectedPath.get().equals(requestedPath)) {
            // 路径不匹配＝endpoint 配错臂：真服务端在此必 404，桩不得照答，否则该臂假通过。
            byte[] missing = "{\"error\":\"not found\"}".getBytes(StandardCharsets.UTF_8);
            frames.add(new ObservedFrame(null, requestedPath, false, false, 404, missing.length, null));
            exchange.sendResponseHeaders(404, missing.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(missing);
            }
            exchange.close();
            return;
        }
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String method = readMethod(body);
        int reqCount = requestCount.incrementAndGet();
        if ("initialize".equals(method)) {
            postInitializeRequests.set(0);
        } else {
            postInitializeRequests.incrementAndGet();
        }
        lastRequestBody.set(body.length() > 4000 ? body.substring(0, 4000) : body);
        Mode current = mode.get();
        long sleep = delayMillis.get();
        if (sleep > 0) {
            try {
                Thread.sleep(sleep);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
        }
        if (current == Mode.HANG_FOREVER) {
            // 不回应、不关闭：让客户端自己撞到 initializationTimeout。
            try {
                Thread.sleep(Math.max(sleep, 20_000L));
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
            return;
        }

        String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
        String sessionHeader = exchange.getRequestHeaders().getFirst("Mcp-Session-Id");
        String protocolHeader = exchange.getRequestHeaders().getFirst("MCP-Protocol-Version");

        int status;
        byte[] payload;
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");

        switch (current) {
            case ENVELOPE_4001 -> {
                status = 200;
                payload = "{\"code\":4001,\"msg\":\"身份凭据无效或缺失，拒绝访问：AUTH_INVALID\"}"
                        .getBytes(StandardCharsets.UTF_8);
            }
            case MALFORMED_JSON -> {
                status = 200;
                payload = "{\"jsonrpc\":\"2.0\",\"id\":0,\"result\":{".getBytes(StandardCharsets.UTF_8);
            }
            case MISSING_JSONRPC -> {
                status = 200;
                payload = "{\"id\":0,\"result\":{\"tools\":[]}}".getBytes(StandardCharsets.UTF_8);
            }
            case BAD_ID_TYPE -> {
                status = 200;
                payload = "{\"jsonrpc\":\"2.0\",\"id\":\"not-a-number\",\"result\":{}}"
                        .getBytes(StandardCharsets.UTF_8);
            }
            case SESSION_EXPIRED_404 -> {
                boolean isInitialize = "initialize".equals(method);
                boolean sessionFresh = sessionHeader != null && sessionHeader.equals(sessionId.get());
                if (isInitialize) {
                    status = 200;
                    payload = initializeResult(body).getBytes(StandardCharsets.UTF_8);
                    headers.put("Mcp-Session-Id", sessionId.get());
                } else if (!sessionFresh) {
                    status = 404;
                    payload = "{\"error\":\"session not found\"}".getBytes(StandardCharsets.UTF_8);
                } else {
                    status = 200;
                    payload = replyFor(method, body).getBytes(StandardCharsets.UTF_8);
                }
            }
            case METHOD_NOT_ALLOWED -> {
                status = 405;
                payload = "{\"error\":\"method not allowed\"}".getBytes(StandardCharsets.UTF_8);
            }
            case JSONRPC_ERROR -> {
                status = 200;
                payload = ("{\"jsonrpc\":\"2.0\",\"id\":" + idOf(body) + ",\"error\":{\"code\":-32601,"
                        + "\"message\":\"stub-method-not-found\"}}").getBytes(StandardCharsets.UTF_8);
            }
            default -> {
                status = "initialize".equals(method) ? 200 : 200;
                if (method != null && method.startsWith("notifications/")) {
                    status = 202;
                    payload = new byte[0];
                } else {
                    payload = replyFor(method, body).getBytes(StandardCharsets.UTF_8);
                }
                if ("initialize".equals(method)) {
                    headers.put("Mcp-Session-Id", sessionId.get());
                }
            }
        }
        frames.add(new ObservedFrame(method, exchange.getRequestURI().getPath(),
                authHeader != null, sessionHeader != null, status, payload.length, protocolHeader));
        exchange.getResponseHeaders().putAll(toHttpHeaders(headers));
        exchange.sendResponseHeaders(status, payload.length == 0 ? -1L : (long) payload.length);
        if (payload.length > 0) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(payload);
            }
        }
        exchange.close();
        if (reqCount < 0) {
            throw new IOException("unreachable");
        }
    }

    private static com.sun.net.httpserver.Headers toHttpHeaders(Map<String, String> in) {
        com.sun.net.httpserver.Headers h = new com.sun.net.httpserver.Headers();
        in.forEach(h::set);
        return h;
    }

    private String replyFor(String method, String body) {
        String id = idOf(body);
        if (method == null) {
            return "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"result\":{}}";
        }
        return switch (method) {
            case "initialize" -> initializeResult(body);
            case "ping" -> "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"result\":{}}";
            case "tools/list" -> "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"result\":{\"tools\":["
                    + "{\"name\":\"get_device_status\",\"description\":\"stub device status\","
                    + "\"inputSchema\":{\"type\":\"object\",\"properties\":{}}}],"
                    + "\"nextCursor\":null}}";
            case "tools/call" -> "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"result\":{\"content\":["
                    + "{\"type\":\"text\",\"text\":\"" + escape(toolResultText.get()) + "\"}],"
                    + "\"isError\":" + toolIsError.get().toString() + "}}";
            default -> "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"result\":{}}";
        };
    }

    private String initializeResult(String body) {
        String requested = "";
        try {
            requested = JSON.readTree(body).path("params").path("protocolVersion").asText("");
        } catch (Exception ignored) {
            // 解析失败即回落到最新在册版本，不影响握手形状。
        }
        String negotiated = List.of("2024-11-05", "2025-03-26", "2025-06-18", "2025-11-25")
                .contains(requested) ? requested : "2025-06-18";
        return "{\"jsonrpc\":\"2.0\",\"id\":" + idOf(body) + ",\"result\":{\"protocolVersion\":\""
                + negotiated + "\",\"capabilities\":{\"tools\":{\"listChanged\":true}},"
                + "\"serverInfo\":{\"name\":\"d61-fault-stub\",\"version\":\"1.0.0\"}}}";
    }

    private static String readMethod(String body) {
        try {
            JsonNode root = JSON.readTree(body);
            JsonNode node = root.isArray() ? root.get(0) : root;
            return node == null ? null : node.path("method").asText(null);
        } catch (Exception e) {
            return null;
        }
    }

    private static String idOf(String body) {
        try {
            JsonNode root = JSON.readTree(body);
            JsonNode node = root.isArray() ? root.get(0) : root;
            JsonNode id = node == null ? null : node.path("id");
            if (id == null || id.isMissingNode() || id.isNull()) {
                return "null";
            }
            return id.isTextual() ? "\"" + id.asText() + "\"" : id.asText();
        } catch (Exception e) {
            return "null";
        }
    }

    private static String escape(String raw) {
        return JSON.valueToTree(raw).asText().replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
