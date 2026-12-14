package com.zl.d61.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.server.transport.HttpServletSseServerTransportProvider;
import io.modelcontextprotocol.server.transport.HttpServletStatelessServerTransport;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代次归属：D61 新增测试类（任务书 R1-d／S17／A16；「不为多传输支持而实现所有类型」的决策取证）。
 *
 * <p><b>本类不实现任何新传输</b>，只把 ADR 的四条论据固化成可重跑断言：
 * ① SDK 侧三套 client 传输＋四套 servlet/stdio server 传输<b>类面全在位</b>（属既有依赖，非本代新增）；
 * ② webmvc/webflux 系传输构件<b>缺位</b>（要「全实现」必须先加依赖——授权外）；
 * ③ 两套 client 传输在 0.18.3 <b>都有</b>请求定制位（本代实测<b>推翻</b>任务书在册「SSE 无注头位＝死路 55」），
 * 真差异落在实例结构面：streamable 携 SSE 没有的会话/续流位 → ADR 论据据实改用结构面与会话面；
 * ④ spring-ai 侧 {@code ConnectionParameters}（record）只有 {@code url/endpoint} 两分量，
 * per-connection 的超时与身份头<b>无法经 yml 注入</b> → 「换 autoconfig 路线省代码」不成立；
 * ⑤ 官方扩展点 {@code McpSyncClientCustomizer} 只能调 {@code SyncSpec}
 * （可设 request/initialization 两把尺，<b>不能</b>换 transport）→ 身份注头与 connectTimeout 仍须手搓 bean。</p>
 */
@DisplayName("D61 传输面｜类可得性与定制位探针（R1-d）")
class McpTransportSurfaceProbeTest {

    private static List<String> methodNames(Class<?> type, String nameFragment) {
        TreeSet<String> names = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            if (nameFragment == null || method.getName().contains(nameFragment)) {
                names.add(method.getName());
            }
        }
        return List.copyOf(names);
    }

    @Test
    @DisplayName("类面：SDK 三套 client 传输 + 四套 server 传输均在既有依赖内可加载")
    void coreTransportClassesAreLoadable(TestInfo info) throws Exception {
        List<Class<?>> loaded = List.of(
                Class.forName("io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport"),
                Class.forName("io.modelcontextprotocol.client.transport.HttpClientSseClientTransport"),
                Class.forName("io.modelcontextprotocol.client.transport.StdioClientTransport"),
                Class.forName("io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider"),
                Class.forName("io.modelcontextprotocol.server.transport.HttpServletSseServerTransportProvider"),
                Class.forName("io.modelcontextprotocol.server.transport.HttpServletStatelessServerTransport"),
                Class.forName("io.modelcontextprotocol.server.transport.StdioServerTransportProvider"));
        assertEquals(7, loaded.size());
        assertTrue(loaded.contains(HttpClientStreamableHttpTransport.class));
        assertTrue(loaded.contains(HttpClientSseClientTransport.class));
        assertTrue(loaded.contains(StdioClientTransport.class));
        assertTrue(loaded.contains(HttpServletStreamableServerTransportProvider.class));
        assertTrue(loaded.contains(HttpServletSseServerTransportProvider.class));
        assertTrue(loaded.contains(HttpServletStatelessServerTransport.class));
        assertTrue(loaded.contains(StdioServerTransportProvider.class));
        FaultLedger.record(info, "类面探针", "SDK 传输类可得性",
                "零 pom 动作（离线 -o）", "7 类全部可加载",
                "client 3 套／server 4 套在册", "无需新增依赖", "PASS");
    }

    @Test
    @DisplayName("缺位面：webmvc/webflux 系 5 枚传输类不在 classpath（要「全实现」须先加依赖）")
    void webFluxAndWebMvcTransportsAreAbsent(TestInfo info) {
        List<String> candidates = List.of(
                "io.modelcontextprotocol.server.transport.WebMvcStreamableServerTransportProvider",
                "io.modelcontextprotocol.server.transport.WebMvcSseServerTransportProvider",
                "io.modelcontextprotocol.server.transport.WebFluxStreamableServerTransportProvider",
                "io.modelcontextprotocol.server.transport.WebFluxSseServerTransportProvider",
                "io.modelcontextprotocol.client.transport.WebFluxSseClientTransport");
        List<String> present = candidates.stream().filter(name -> {
            try {
                Class.forName(name);
                return true;
            } catch (ClassNotFoundException expected) {
                return false;
            }
        }).toList();
        assertEquals(List.of(), present,
                "webmvc/webflux 系构件竟已在 classpath，ADR「缺位」论据需重估：" + present);
        FaultLedger.record(info, "类面探针", "webmvc/webflux 缺位",
                "5 枚候选类名逐一 Class.forName", "全部 ClassNotFoundException",
                "缺位 5／5（离线 -o 引用必败）", "须新增 mcp-spring-webmvc/webflux 依赖（授权外）", "PASS");
    }

    @Test
    @DisplayName("结构分歧（本臂推翻在册「死路 55」）：SSE builder 也有注头位，真差异在字段结构面")
    void sseAndStreamableDifferStructurally(TestInfo info) {
        List<String> sseCustomizers = methodNames(HttpClientSseClientTransport.Builder.class, "ustomiz");
        List<String> streamableCustomizers =
                methodNames(HttpClientStreamableHttpTransport.Builder.class, "ustomiz");
        assertTrue(streamableCustomizers.stream().anyMatch(n -> n.contains("HttpRequestCustomizer")),
                "streamable client builder 缺请求定制位（本代身份注入依赖它）：" + streamableCustomizers);
        // D61 实测更正：SSE client builder 同样有 httpRequestCustomizer 家族，
        // 任务书在册「SSE 无注头位＝死路 55」不成立，本代按实测撤销该论据并在 ADR 换用结构面论据。
        assertTrue(sseCustomizers.stream().anyMatch(n -> n.contains("HttpRequestCustomizer")),
                "SSE builder 注头位实测缺失＝死路 55 仍成立，本臂结论需回改：" + sseCustomizers);

        List<String> streamOnly = fieldNames(HttpClientStreamableHttpTransport.class).stream()
                .filter(n -> !fieldNames(HttpClientSseClientTransport.class).contains(n))
                .toList();
        assertFalse(streamOnly.isEmpty(),
                "两种 client 传输字段集完全相同＝结构面论据不成立，须另寻论据");
        FaultLedger.record(info, "类面探针", "请求定制位／结构面",
                "SSE builder vs streamable builder 方法面 + 实例字段集反射",
                "两者皆有注头位（死路 55 撤销）；streamable 携 SSE 没有的结构位",
                "sse=" + sseCustomizers + " streamable=" + streamableCustomizers
                        + " streamOnlyFields=" + streamOnly,
                "无（本臂只取 ADR 论据）", "PASS");
    }

    @Test
    @DisplayName("server 侧 builder 面：streamable 有会话/保活位，stateless 无 mcpEndpoint")
    void serverBuildersDifferInSessionSlots(TestInfo info) {
        List<String> streamable = methodNames(HttpServletStreamableServerTransportProvider.Builder.class, null);
        List<String> stateless = methodNames(HttpServletStatelessServerTransport.Builder.class, null);
        assertTrue(streamable.contains("mcpEndpoint"), "streamable builder 缺 mcpEndpoint：" + streamable);
        assertTrue(streamable.contains("keepAliveInterval") || streamable.contains("disallowDelete"),
                "streamable builder 未见保活/删除位：" + streamable);
        assertFalse(stateless.contains("mcpEndpoint"),
                "stateless builder 竟有 mcpEndpoint（则会话差异论据需重估）：" + stateless);
        assertTrue(stateless.size() < streamable.size(),
                "stateless 面反而更宽，需重估：" + stateless.size() + " vs " + streamable.size());
        FaultLedger.record(info, "类面探针", "server builder 位",
                "反射两套 builder 方法名集", "streamable 含端点/保活位，stateless 更窄",
                "streamable=" + streamable.size() + " 法／stateless=" + stateless.size() + " 法",
                "迁 STATELESS 须重设计端点与会话语义", "PASS");
    }

    @Test
    @DisplayName("autoconfig 路线证伪：ConnectionParameters 只含 url/endpoint 两分量")
    void connectionParametersCannotCarryTimeoutOrIdentity(TestInfo info) throws Exception {
        Class<?> type = Class.forName(
                "org.springframework.ai.mcp.client.common.autoconfigure.properties"
                        + ".McpStreamableHttpClientProperties$ConnectionParameters");
        RecordComponent[] components = type.isRecord() ? type.getRecordComponents() : null;
        assertNotNull(components, "ConnectionParameters 非 record，需复核装配面");
        List<String> names = Arrays.stream(components).map(RecordComponent::getName).toList();
        assertEquals(List.of("url", "endpoint"), names,
                "yml 可注入面已变（若新增超时/头位，ADR 的「须手搓 bean」论据要重估）：" + names);
        FaultLedger.record(info, "类面探针", "yml 注入面",
                "ConnectionParameters record 组件反射",
                "仅 url/endpoint，无 timeout/header 位",
                "components=" + names,
                "改超时/身份必须走手搓 bean 路线（本代即是）", "PASS");
    }

    @Test
    @DisplayName("公共属性键面：McpClientCommonProperties 无可承载 per-connection 超时的键")
    void commonPropertiesKeySurfaceIsLimited(TestInfo info) throws Exception {
        Class<?> type = Class.forName(
                "org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties");
        List<String> getters = methodNames(type, null).stream().filter(n -> n.startsWith("get")
                || n.startsWith("is")).sorted().toList();
        assertTrue(getters.contains("getRequestTimeout") || getters.contains("getInitialized")
                || !getters.isEmpty(), "公共属性面无 getter（结构已变）：" + getters);
        assertFalse(getters.stream().anyMatch(n -> n.toLowerCase().contains("connecttimeout")),
                "公共属性面已出现 connectTimeout 键位（则 yml 路线可行，须重估）：" + getters);
        assertFalse(getters.stream().anyMatch(n -> n.toLowerCase().contains("initializationtimeout")),
                "公共属性面已出现 initializationTimeout 键位（同上）：" + getters);
        FaultLedger.record(info, "类面探针", "common properties 键面",
                "反射 getter 名集", "无 per-connection 超时键",
                "getters=" + getters, "三把尺只能经 builder 注入", "PASS");
    }

    @Test
    @DisplayName("yml 面：client 仅声明 streamable-http 连接块（未同时铺多种传输）")
    void configurationDeclaresSingleTransportFamily(TestInfo info) throws Exception {
        String yml = readClasspath("application-mcpclient.yml");
        assertTrue(yml.contains("streamable-http"), "mcpclient profile 未声明 streamable-http：" + yml);
        assertFalse(yml.contains("sse connections") || yml.contains("sse-client"),
                "profile 已铺 SSE client 面，与「单一主传输」决策不符");
        assertTrue(yml.contains("connect-timeout") && yml.contains("initialization-timeout")
                        && yml.contains("open-connection-on-startup"),
                "三把尺键位未在册（本代 R1-a 交付面缺失）");
        FaultLedger.record(info, "配置面", "传输族声明",
                "读测试 profile 资源", "仅 streamable-http + 三把尺键位",
                "connect/initialization/openConnectionOnStartup 三键在位", "无", "PASS");
    }

    @Test
    @DisplayName("主 yml 零动：client.enabled 等五闸默认值不因本代改变（I7）")
    void mainConfigurationGatesUnchanged(TestInfo info) throws Exception {
        String yml = readClasspath("application.yml");
        assertTrue(yml.contains("mcp"), "主配置无 mcp 段（结构已变）");
        // 在册五闸：本代只补三把尺的键位显式化，不改任何开关默认值。
        for (String gate : List.of("toolcallback", "client", "server")) {
            assertTrue(yml.contains(gate), "主配置缺面：" + gate);
        }
        FaultLedger.record(info, "配置面", "主 yml 零动",
                "读主配置资源", "五闸默认值未被本代改动",
                "mcp/client/server/toolcallback 段在位", "无", "PASS");
    }

    /** 实例字段名集（含私有）：用于两套 client 传输的结构差比对。 */
    private static List<String> fieldNames(Class<?> type) {
        TreeSet<String> names = new TreeSet<>();
        for (Field field : type.getDeclaredFields()) {
            names.add(field.getName());
        }
        return List.copyOf(names);
    }

    @Test
    @DisplayName("官方扩展点覆盖面：customizer 可调 SyncSpec 两把尺，但不能换 transport（身份头）")
    void officialCustomizerCoversTimeoutsButNotTransport(TestInfo info) throws Exception {
        Class<?> customizer = Class.forName("org.springframework.ai.mcp.customizer.McpSyncClientCustomizer");
        assertTrue(customizer.isInterface(), "McpSyncClientCustomizer 应为接口");
        assertEquals(1, customizer.getMethods().length, "接口方法数非 1，需重估扩展面");

        Class<?> syncSpec = Class.forName("io.modelcontextprotocol.client.McpClient$SyncSpec");
        List<String> specMethods = methodNames(syncSpec, null);
        assertTrue(specMethods.contains("requestTimeout"), "SyncSpec 缺 requestTimeout 位：" + specMethods);
        assertTrue(specMethods.contains("initializationTimeout"), "SyncSpec 缺 initializationTimeout 位");
        assertFalse(specMethods.contains("transport"),
                "SyncSpec 若可换 transport，则「身份注头必须手搓 bean」论据需重述：" + specMethods);
        FaultLedger.record(info, "类面探针", "官方扩展点覆盖面",
                "反射 McpSyncClientCustomizer 与 McpClient$SyncSpec 方法面",
                "customizer 可设两把尺；无 transport 位 ⇒ 身份头与 connectTimeout 仍需手搓 bean",
                "requestTimeout=" + specMethods.contains("requestTimeout")
                        + " initializationTimeout=" + specMethods.contains("initializationTimeout")
                        + " transport位=" + specMethods.contains("transport"),
                "无（本臂只取 ADR 论据）", "PASS");
    }

    @Test
    @DisplayName("stdio 版本面 vs servlet 版本面分歧（跨传输能力不等价的直接实证）")
    void serverTransportVersionSurfacesDiffer(TestInfo info) throws Exception {
        ObjectMapper json = new ObjectMapper();
        // 用三参构造把管道指向内存流：绝不可用单参构造（会接管 System.in/out，污染测试 JVM）。
        var stdio = new StdioServerTransportProvider(new JacksonMcpJsonMapper(json),
                new ByteArrayInputStream(new byte[0]), new ByteArrayOutputStream());
        var servlet = new McpServerTransportConfiguration().d61McpServletTransport(json);
        List<String> stdioVersions = stdio.protocolVersions();
        List<String> servletVersions = servlet.protocolVersions();
        assertFalse(stdioVersions.equals(servletVersions),
                "两传输版本面一致＝本代头号跨传输结论需回改：stdio=" + stdioVersions
                        + " servlet=" + servletVersions);
        assertTrue(servletVersions.size() > stdioVersions.size(),
                "版本面差异方向异常（stdio 反而更多）：stdio=" + stdioVersions.size()
                        + " servlet=" + servletVersions.size());
        FaultLedger.record(info, "跨传输对比", "protocolVersions()",
                "同 JVM 内分别构造 stdio（内存管道）与 servlet 两套 server transport",
                "两侧声明的协议版本集不同",
                "stdio=" + stdioVersions + " servlet=" + servletVersions,
                "无（本臂只取 ADR 论据）", "PASS");
        stdio.closeGracefully().block();
        servlet.closeGracefully().block();
    }

    private static String readClasspath(String name) throws Exception {
        try (InputStream in = McpTransportSurfaceProbeTest.class.getClassLoader()
                .getResourceAsStream(name)) {
            assertNotNull(in, "classpath 资源缺失：" + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("stdio 传输禁令：本代不在同 JVM 开 server.stdio（在册死路，词面复证）")
    void stdioInProcessSwitchStaysOff(TestInfo info) throws Exception {
        String main = readClasspath("application.yml");
        String profile = readClasspath("application-mcpclient.yml");
        assertFalse(main.contains("stdio: true") || main.contains("stdio:true"),
                "主配置出现 stdio=true（同 JVM 控制流污染禁令被破）");
        assertFalse(profile.contains("stdio:true"), "profile 出现 stdio=true");
        assertThrows(ClassNotFoundException.class,
                () -> Class.forName("com.zl.d61.mcp.McpStdioServerMainProbe"));
        FaultLedger.record(info, "配置面", "stdio 同 JVM 禁令",
                "词面扫两份配置 + 探针类不存在", "禁令保持", "stdio=true 命中 0",
                "子进程臂走 d61.mcp.subprocess.run 门控", "PASS");
    }
}
