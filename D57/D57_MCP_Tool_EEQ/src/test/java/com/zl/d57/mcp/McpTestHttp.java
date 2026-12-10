package com.zl.d57.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * D57-R01｜代次归属：本代新建测试支撑件（非测试类，不计入例数；I8 注记）。
 * 判据来源：§5 测试六族的 HTTP 帧通道共用件（Assembly/Frame/Identity/Contract 四类）。
 * 与 {@code McpServletAssemblyTest} 内联 helper 同语义的抽取版——streamable 面
 * POST JSON（Accept 双形态）+ Mcp-Session-Id 头 + 可选 Bearer；响应统一经
 * {@link #extractJson} 归一（data: 行或直体）。
 */
final class McpTestHttp {

    static final HttpClient HTTP = HttpClient.newHttpClient();

    private McpTestHttp() {
    }

    static String initializeFrame(ObjectMapper json, int id) throws Exception {
        ObjectNode root = json.createObjectNode();
        root.put("jsonrpc", "2.0");
        root.put("id", id);
        root.put("method", "initialize");
        ObjectNode params = json.createObjectNode();
        params.put("protocolVersion", "2024-11-05");
        params.set("capabilities", json.createObjectNode());
        ObjectNode ci = json.createObjectNode();
        ci.put("name", "d57-p3-client");
        ci.put("version", "1.0.0");
        params.set("clientInfo", ci);
        root.set("params", params);
        return json.writeValueAsString(root);
    }

    static HttpResponse<String> post(int port, String body, String session, String token)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port
                        + McpServerTransportConfiguration.MCP_ENDPOINT))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        if (session != null) {
            b.header("Mcp-Session-Id", session);
        }
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    static String rpc(ObjectMapper json, int id, String method, JsonNode params) throws Exception {
        ObjectNode root = json.createObjectNode();
        root.put("jsonrpc", "2.0");
        root.put("id", id);
        root.put("method", method);
        root.set("params", params);
        return json.writeValueAsString(root);
    }

    static ObjectNode callBody(ObjectMapper json, String toolName, JsonNode arguments) {
        ObjectNode call = json.createObjectNode();
        call.put("name", toolName);
        call.set("arguments", arguments);
        return call;
    }

    /** 完整握手（initialize→取 session→initialized 通知），返回 session 头值。 */
    static String handshake(int port, ObjectMapper json, String token) throws Exception {
        HttpResponse<String> r = post(port, initializeFrame(json, 1), null, token);
        if (r.statusCode() != 200) {
            throw new IllegalStateException("initialize 非 200：" + r.statusCode()
                    + " body=" + extractJson(r.body()));
        }
        String session = r.headers().firstValue("mcp-session-id")
                .orElseGet(() -> r.headers().firstValue("Mcp-Session-Id").orElse(null));
        if (session == null) {
            throw new IllegalStateException("session 头缺席");
        }
        ObjectNode n = json.createObjectNode();
        n.put("jsonrpc", "2.0");
        n.put("method", "notifications/initialized");
        post(port, json.writeValueAsString(n), session, token);
        return session;
    }

    /** streamable 双形态归一：SSE data: 行优先，否则直体。 */
    static String extractJson(String raw) {
        if (raw == null) {
            return "";
        }
        for (String line : raw.split("\n")) {
            String t = line.trim();
            if (t.startsWith("data:")) {
                return t.substring(5).trim();
            }
        }
        return raw;
    }

    /** tools/call 一步取帧内 result 节点。 */
    static JsonNode callResult(int port, ObjectMapper json, String session, String token,
                               int id, String toolName, JsonNode arguments) throws Exception {
        ObjectNode call = callBody(json, toolName, arguments);
        HttpResponse<String> r = post(port, rpc(json, id, "tools/call", call), session, token);
        return json.readTree(extractJson(r.body())).path("result");
    }
}
