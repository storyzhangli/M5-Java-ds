package com.zl.d57.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d57.access.AuthPrincipal;
import com.zl.d57.access.AuthTokenHasher;
import com.zl.d57.access.PrincipalRepository;
import com.zl.d57.tool.port.EquipmentQueryPort;
import com.zl.d57.tool.port.model.EquipmentQueryArgs;
import com.zl.d57.tool.port.model.EquipmentStatusView;
import io.modelcontextprotocol.server.McpSyncServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D57-R01｜代次归属：本代新建测试件（§9 A6/A7/A8 探针族；类名新规无代际前缀）。
 * 判据来源：§4 裁决一/二、§5 S1 真态+S2、D-09 甲（写面 MCP 不可达）、D-05 乙（fixture）。
 * 取证纪律：本件同时回答三个「待实测」——
 *   A6 servlet 自注册面能否完成 initialize（裁决一成立性，直接回答 D56-U12）；
 *   A7 AuthContextFilter 对 /api/v1/mcp 的覆盖双臂（无 Bearer=拒 / 有 Bearer=放行）；
 *   A8 contextExtractor/handler 线程模型（ThreadLocal 传播成立性，裁决二回填判据）。
 *
 * <p>fixture 形态（D-05 乙，禁假绿声明）：仅替换两个<b>数据面</b> bean
 * （{@code EquipmentQueryPort} 假视图、{@code PrincipalRepository} 假凭据行）；
 * filter→Bearer→sha256→ThreadLocal→contextExtractor→restore→G0–G4 四闸的<b>机制面
 * 全部真实</b>。真实凭据表 d57_auth_principal 的 CLI 连接已被 1045 实证阻断
 * （scan/baseline.md 五），真库臂 NOT RUN 登记。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.hikari.initialization-fail-timeout=-1" // 懒池：启动不触库（DB 缺席与断言无关）
        })
@ActiveProfiles("tool") // tool 轨已含 spring.ai.mcp.server.enabled=true（A11）
class McpServletAssemblyTest {

    static final String TOKEN = "d57-mcp-probe-token-a";
    static final String DEVICE_IN_SCOPE = "DEV-A100";
    static final AtomicReference<String> PORT_MODE = new AtomicReference<>("ok");

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @Autowired
    ApplicationContext context;

    @Autowired
    ObjectMapper json;

    @org.springframework.boot.test.web.server.LocalServerPort
    int port;

    @TestConfiguration
    static class FixtureConfig {

        /**
         * 装配垫块（非业务假绿）：tool 轨刻意 pgvector=false（application-tool.yml L21-23，
         * 避 O-07 组合），而三个前代无条件组件仍直注这三个 gated 服务
         * （RagRetrievalService.java:25 / AiSyncController.java:42 /
         * KnowledgeDocumentLifecycleController 构造位）→ 全量 boot 缺 bean 炸。
         * 本代不触前代 RAG 主链（最小改动），以 @Primary mock 垫装配；三者与 D57
         * 设备 MCP 面断言零交集，Mockito 经 Objenesis 旁路构造器，容器语义仅为
         * 「bean 存在」，任何调用都不属于本件取证面。缺陷登记 E-D57-1（骨架装配缺口）。
         */
        @Bean
        @Primary
        com.zl.d57.knowledge.retrieval.service.SimilarityRetrievalService stubSimilarity() {
            return org.mockito.Mockito.mock(
                    com.zl.d57.knowledge.retrieval.service.SimilarityRetrievalService.class);
        }

        @Bean
        @Primary
        com.zl.d57.knowledge.vectorindex.service.VectorReconciliationService stubRecon() {
            return org.mockito.Mockito.mock(
                    com.zl.d57.knowledge.vectorindex.service.VectorReconciliationService.class);
        }

        @Bean
        @Primary
        com.zl.d57.knowledge.vectorindex.service.DocumentVectorIndexService stubDocIndex() {
            return org.mockito.Mockito.mock(
                    com.zl.d57.knowledge.vectorindex.service.DocumentVectorIndexService.class);
        }

        /** 数据面 fixture：模式开关驱动 port 面（ok/empty/upstream/unavailable/timeout）。 */
        @Bean
        @Primary
        EquipmentQueryPort fixtureEquipmentPort() {
            return new EquipmentQueryPort() {
                @Override
                public List<EquipmentStatusView> lookupEquipmentStatus(EquipmentQueryArgs args) {
                    String mode = PORT_MODE.get();
                    switch (mode) {
                        case "empty":
                            return List.of();
                        case "upstream":
                            throw new IllegalStateException("synthetic upstream fault (fixture)");
                        case "unavailable":
                            throw new com.zl.d57.tool.port.DataUnavailableException(
                                    "synthetic data unavailable (fixture)");
                        case "timeout":
                            try {
                                Thread.sleep(3400); // > catalog per-tool timeoutMillis=3000
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                            return List.of();
                        default:
                            return List.of(new EquipmentStatusView(
                                    DEVICE_IN_SCOPE, "X-200", "CNC", "E-441", "FAULT",
                                    "2026-12-01T08:00:00Z", "recurring", true,
                                    List.of("vibration", "overheat")));
                    }
                }
            };
        }

        /** 凭据面 fixture：Bearer→sha256→行映射真实执行，仅行数据为假（filter 零旁路）。 */
        @Bean
        @Primary
        PrincipalRepository fixturePrincipalRepository() {
            PrincipalRepository mock = org.mockito.Mockito.mock(PrincipalRepository.class);
            String hash = AuthTokenHasher.sha256Hex(TOKEN);
            org.mockito.Mockito.when(mock.findByTokenHash(hash)).thenReturn(List.of(
                    new AuthPrincipal(hash, "u-mcp-1", "t-a", "d-1",
                            List.of(DEVICE_IN_SCOPE), "USER", true, null)));
            return mock;
        }
    }

    // ===================== A6：装配面与握手 =====================

    @Test
    @DisplayName("A6-1 servlet 三 bean 在位：transport/registration/server 各 1 枚")
    void servletBeansMounted() {
        String[] providers = context.getBeanNamesForType(
                io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider.class);
        assertEquals(1, providers.length, "servlet transport provider 应恰 1 枚");
        String[] servers = context.getBeanNamesForType(McpSyncServer.class);
        assertEquals(1, servers.length, "McpSyncServer 应恰 1 枚（starter 半装配不产 server）");
        String[] regs = context.getBeanNamesForType(ServletRegistrationBean.class);
        assertTrue(regs.length >= 1, "ServletRegistrationBean 至少本代 1 枚");
    }

    @Test
    @DisplayName("A6-2 initialize 握手完成：200 + protocolVersion + session 头")
    void initializeHandshake() throws Exception {
        HttpResponse<String> r = postInitialize();
        assertEquals(200, r.statusCode(), "initialize 必须 200（400 族=securityValidator/头校验拦截，如实登记）");
        JsonNode body = json.readTree(extractJson(r.body()));
        assertNotNull(body.path("result").path("protocolVersion").asText(null));
        assertNotNull(r.headers().firstValue("mcp-session-id").orElse(
                r.headers().firstValue("Mcp-Session-Id").orElse(null)), "响应须携带 session 头");
        assertEquals("d57-equipment-status-server",
                body.path("result").path("serverInfo").path("name").asText(),
                "serverInfo.name 与 §7 设备语义名一致（D-10 甲）");
    }

    @Test
    @DisplayName("S2 tools/list 恰含 get_device_status，不含其余 6 枚与 d57_local_status")
    void toolsListExactlyOne() throws Exception {
        String session = doHandshake();
        HttpResponse<String> r = postRpc(session, 2, "tools/list", json.createObjectNode());
        assertEquals(200, r.statusCode());
        JsonNode tools = json.readTree(extractJson(r.body())).path("result").path("tools");
        assertEquals(1, tools.size(), "MCP 面名集恰 1（R1-a）");
        assertEquals("get_device_status", tools.get(0).path("name").asText());
        assertFalse(tools.toString().contains("create_ticket_draft"), "写面禁入 MCP 名集");
        assertFalse(tools.toString().contains("d57_local_status"), "对照臂工具禁入 servlet 面");
        // §6.1 冻结形态抽查——run9 实测口径修订（E-D57-2 登记）：SDK 0.18
        // McpSchema$JsonSchema record 仅 6 固定槽（type/properties/required/
        // additionalProperties/defs/definitions，javap 实证），inputSchema(mapper,String)
        // 解析必经该 record → catalog 原文的 oneOf 在 MCP 声明面被结构性剥离（非本代缺陷，
        // SDK 通道所限）。oneOf 的强制权威=服务端 G1 validateArgs（原文摘要装配期已对账，
        // EquipmentStatusMcpTool.readSchemaOriginal fail-fast），声明面按实测断言：
        String schema = tools.get(0).path("inputSchema").toString();
        System.out.println("D57SCHEMA " + schema);
        assertTrue(schema.contains("additionalProperties\":false"), schema);
        assertTrue(schema.contains("^[A-Za-z0-9._:-]{1,128}$"), "pattern 原文须透传（properties 槽自由 Map）");
        assertTrue(schema.contains("\"required\":[]"), "required 空数组语义须保持");
        assertFalse(schema.contains("oneOf"),
                "E-D57-2：SDK JsonSchema 六槽无 oneOf 位，声明面结构性剥离（实测定版，禁静默）");
    }

    // ===================== A7：filter 覆盖双臂 =====================

    @Test
    @DisplayName("A7-1 无 Authorization：端点被拒且零工具执行（R2-6④ fail-closed 实据）")
    void noAuthRejected() throws Exception {
        HttpResponse<String> r = rawPost(initializeFrame(99), null, false);
        // 判据：非 200 的协议响应，或 200 但为 JSON-RPC error/HTTP 信封拒绝体——均须零 initialize 成功面
        boolean protocolOk = r.statusCode() == 200 && extractJson(r.body()).contains("protocolVersion");
        assertFalse(protocolOk, "无凭据不得完成 initialize（匿名门=直撞 R2-6）");
    }

    @Test
    @DisplayName("A7-2 有 Bearer：握手+tools/list 全程 200（filter→servlet 链通）")
    void bearerPasses() throws Exception {
        String session = doHandshake();
        assertNotNull(session);
        HttpResponse<String> r = postRpc(session, 3, "tools/list", json.createObjectNode());
        assertEquals(200, r.statusCode());
    }

    // ===================== A8：线程模型观测 =====================

    @Test
    @DisplayName("A8 handler 线程观测：extract/handler 线程名与上下文命中留痕")
    void threadModelProbe() throws Exception {
        String session = doHandshake();
        HttpResponse<String> resp = postRpc(session, 4, "tools/call", callBody("get_device_status",
                json.createObjectNode().put("deviceId", DEVICE_IN_SCOPE)));
        // 观测位取值留痕（A8 证据源，run9 起随测试 stdout 落 mvn 日志）
        System.out.println("D57THREAD extract=" + McpAuthContextBridge.lastExtractThreadName
                + " handler=" + McpAuthContextBridge.lastHandlerThreadName
                + " extractHadCtx=" + McpAuthContextBridge.lastExtractHadContext
                + " restoreHit=" + McpAuthContextBridge.lastRestoreHitContext
                + " extractCount=" + McpAuthContextBridge.EXTRACT_COUNT.get()
                + " ctxPresentExtracts=" + McpAuthContextBridge.CONTEXT_PRESENT_EXTRACTS.get());
        System.out.println("D57CALLRESULT " + extractJson(resp.body()));
        assertNotNull(McpAuthContextBridge.lastExtractThreadName, "extract 必须在 handler 前发生");
        assertNotNull(McpAuthContextBridge.lastHandlerThreadName, "handler 观测位必须被写");
        assertTrue(McpAuthContextBridge.lastExtractHadContext,
                "filter 后 servlet 线程 extract 时 ThreadLocal 应非空（fixture Bearer）");
        assertTrue(McpAuthContextBridge.lastRestoreHitContext,
                "handler 侧 transportContext 读取应命中 AuthContext");
        // E-D57-3 修正后的正向臂断言：fixture 身份+域内设备 → OK 帧 isError=false
        JsonNode cr = json.readTree(extractJson(resp.body())).path("result");
        assertFalse(cr.path("isError").asBoolean(true),
                "OK 臂协议层 isError 必须 false（isError=success 反值，run10 修正复验）：" + cr);
        assertTrue(cr.path("content").get(0).path("text").asText().contains("\"status\":\"OK\""),
                cr.toString());
    }

    @Test
    @DisplayName("D57PROBE 键面与 bean 面诊断（run7 tools/list=0 根因采集）")
    void keySurfaceProbe() {
        var env = context.getEnvironment();
        System.out.println("D57PROBE profiles=" + String.join(",", env.getActiveProfiles()));
        System.out.println("D57PROBE server.enabled=" + env.getProperty("spring.ai.mcp.server.enabled"));
        System.out.println("D57PROBE server.name=" + env.getProperty("spring.ai.mcp.server.name"));
        System.out.println("D57PROBE server.protocol=" + env.getProperty("spring.ai.mcp.server.protocol"));
        System.out.println("D57PROBE server.stdio=" + env.getProperty("spring.ai.mcp.server.stdio"));
        System.out.println("D57PROBE tool.enabled=" + env.getProperty("app.tool.enabled"));
        System.out.println("D57PROBE access.enabled=" + env.getProperty("app.access.enabled"));
        System.out.println("D57PROBE toolSpecBeans=" + String.join(",",
                context.getBeanNamesForType(io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification.class)));
        System.out.println("D57PROBE syncServerBeans=" + String.join(",",
                context.getBeanNamesForType(McpSyncServer.class)));
        System.out.println("D57PROBE catalogBean=" + String.join(",",
                context.getBeanNamesForType(com.zl.d57.tool.ToolCatalog.class)));
        System.out.println("D57PROBE invokeServiceBeans=" + String.join(",",
                context.getBeanNamesForType(com.zl.d57.tool.ToolInvokeService.class)));
        System.out.println("D57PROBE servletRegs=" + context.getBeanNamesForType(ServletRegistrationBean.class).length);
    }

    // ===================== D-09 甲：写面 MCP 不可达 =====================

    @Test
    @DisplayName("S9 MCP 面调 create_ticket_draft 落协议层 -32602（名集外=不可寻址）")
    void writeToolUnreachable() throws Exception {
        String session = doHandshake();
        HttpResponse<String> r = postRpc(session, 5, "tools/call", callBody("create_ticket_draft",
                json.createObjectNode().put("title", "x")));
        String body = extractJson(r.body());
        assertTrue(body.contains("-32602") || body.contains("Tool not found"),
                "未注册工具须协议层拒（非 isError 语义）：" + body);
    }

    // ===================== helper =====================

    private String doHandshake() throws Exception {
        HttpResponse<String> r = postInitialize();
        assertEquals(200, r.statusCode(), r.body());
        String session = r.headers().firstValue("mcp-session-id")
                .orElseGet(() -> r.headers().firstValue("Mcp-Session-Id").orElse(null));
        assertNotNull(session, "session 头缺席=servlet 面会话装配异常");
        // initialized 通知（协议要求 initialize 后必发）
        com.fasterxml.jackson.databind.node.ObjectNode n0 = json.createObjectNode();
        n0.put("jsonrpc", "2.0");
        n0.put("method", "notifications/initialized");
        HttpResponse<String> n = postRaw(session, json.writeValueAsString(n0));
        assertTrue(n.statusCode() == 202 || n.statusCode() == 200,
                "initialized 通知应 202/200，实得 " + n.statusCode());
        return session;
    }

    private String initializeFrame(int id) throws Exception {
        com.fasterxml.jackson.databind.node.ObjectNode root = json.createObjectNode();
        root.put("jsonrpc", "2.0");
        root.put("id", id);
        root.put("method", "initialize");
        com.fasterxml.jackson.databind.node.ObjectNode params = json.createObjectNode();
        params.put("protocolVersion", "2024-11-05");
        params.set("capabilities", json.createObjectNode());
        com.fasterxml.jackson.databind.node.ObjectNode ci = json.createObjectNode();
        ci.put("name", "d57-probe-client");
        ci.put("version", "1.0.0");
        params.set("clientInfo", ci);
        root.set("params", params);
        return json.writeValueAsString(root);
    }

    private HttpResponse<String> postInitialize() throws Exception {
        return postRaw(null, initializeFrame(1));
    }

    private HttpResponse<String> postRpc(String session, int id, String method, JsonNode params)
            throws Exception {
        com.fasterxml.jackson.databind.node.ObjectNode root = json.createObjectNode();
        root.put("jsonrpc", "2.0");
        root.put("id", id);
        root.put("method", method);
        root.set("params", params);
        return postRaw(session, json.writeValueAsString(root));
    }

    private JsonNode callBody(String toolName, JsonNode arguments) {
        com.fasterxml.jackson.databind.node.ObjectNode call = json.createObjectNode();
        call.put("name", toolName);
        call.set("arguments", arguments);
        return call;
    }

    private HttpResponse<String> postRaw(String session, String body) throws Exception {
        return rawPost(body, session, true);
    }

    private HttpResponse<String> rawPost(String body, String session, boolean withBearer)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + McpServerTransportConfiguration.MCP_ENDPOINT))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (withBearer) {
            b.header("Authorization", "Bearer " + TOKEN);
        }
        if (session != null) {
            b.header("Mcp-Session-Id", session);
        }
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** streamable 面响应双形态：application/json 直体 或 SSE data: 行，统一抽 JSON。 */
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
}
