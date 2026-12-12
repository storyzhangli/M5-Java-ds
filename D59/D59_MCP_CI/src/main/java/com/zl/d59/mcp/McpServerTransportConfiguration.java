package com.zl.d59.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;

import com.zl.d59.mcp.EquipmentStatusMcpTool;
import com.zl.d59.mcp.McpAuthContextBridge;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.transport.DefaultServerTransportSecurityValidator;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import com.zl.d59.tool.ToolCatalog;
import com.zl.d59.tool.ToolInvokeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * R01｜代次归属：本代新增主源码件（I8；§6.2 件4，D-02 甲 ≤4 件之一；run6 实测修订形态）。
 * 判据来源：§4 裁决一（SDK Servlet 流式面自注册，零新增依赖）/ 裁决六 D-01 甲 /
 * D-03 甲（端点 /api/v1/mcp 落 AuthContextFilter 的 /api/v1/* fail-closed 面，F09）。
 * 关联实物锚：HttpServletStreamableServerTransportProvider extends HttpServlet（F13，A4 javap 复证）；
 * ServletRegistrationBean(T,String...) ctor；McpServerAutoConfiguration#mcpSyncServer
 * 的 ObjectProvider&lt;List&lt;SyncToolSpecification&gt;&gt; 收集口（javap -p 实测，run6 双 server
 * 根因件）——故 server 权威归 autoconfig，本件不再手搓 McpSyncServer。
 *
 * <p><b>run6 两项实测修订（登记 Δ）</b>：
 * ① 手搓 server 与 starter 的 server-common autoconfig 撞出双 {@code McpSyncServer}
 * （它检测到本 transport bean 即自建一枚）→ 本件改注册
 * {@link McpServerFeatures.SyncToolSpecification} bean，装配权交 autoconfig，全上下文
 * server 恒恰 1 枚（测试断言源）。serverInfo 名取 spring.ai.mcp.server.name（yml L48，
 * D-10 甲三处双锁的键位面）。
 * ② securityValidator 对 Host 头做精确比对（DefaultServerTransportSecurityValidator
 * 常量池含 ":*" 通配 token，javap 实测）——非固定端口下 Host 带随机端口，纯 IP/域名
 * 白名单致 421 Misdirected Request → 白名单同列无端口与 ":*" 两种形态。</p>
 *
 * <p>诚实降级态（S1 兼容）：{@code app.tool.enabled=false} 时工具规格 bean 缺席
 * （内层双键闸），autoconfig 仍装配零工具 server——tools/list 空集，拒绝伪造工具面。
 * 正向臂一律双 true 取证（裁决五）。</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "spring.ai.mcp.server.enabled", havingValue = "true")
public class McpServerTransportConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(McpServerTransportConfiguration.class);

    /** 端点与 ServletRegistration urlMapping 及 provider mcpEndpoint 三处一致性判据源（U2）。 */
    public static final String MCP_ENDPOINT = "/api/v1/mcp";

    @Bean
    public HttpServletStreamableServerTransportProvider d59McpServletTransport(
            ObjectMapper objectMapper) {
        McpJsonMapper mapper = new JacksonMcpJsonMapper(objectMapper);
        return HttpServletStreamableServerTransportProvider.builder()
                .jsonMapper(mapper)
                .mcpEndpoint(MCP_ENDPOINT)
                .contextExtractor(new McpAuthContextBridge())
                .securityValidator(DefaultServerTransportSecurityValidator.builder()
                        // 本机白名单：无端口形态 + ":*" 端口通配形态（run6 实测 421 根因修订）
                        .allowedHost("127.0.0.1")
                        .allowedHost("localhost")
                        .allowedHost("127.0.0.1:*")
                        .allowedHost("localhost:*")
                        .allowedOrigin("http://127.0.0.1:9090")
                        .allowedOrigin("http://localhost:9090")
                        .build())
                .build();
    }

    @Bean
    public ServletRegistrationBean<HttpServletStreamableServerTransportProvider>
            d59McpServletRegistration(HttpServletStreamableServerTransportProvider transport) {
        // urlMapping 与 mcpEndpoint 同值（MCP_ENDPOINT 单源）。
        return new ServletRegistrationBean<>(transport, MCP_ENDPOINT);
    }

    /**
     * 工具规格装配层：双键闸（server.enabled ∧ app.tool.enabled）——委托对象缺席时
     * 本 bean 不注册，autoconfig 装配零工具 server（诚实降级，非错误态）。
     *
     * <p><b>run8 实测形态修正（登记 Δ）</b>：autoconfig 收集口为
     * {@code ObjectProvider<List<SyncToolSpecification>>.getIfAvailable()}，其装配范式
     * （同 jar 内 {@code McpServerSpecificationFactoryAutoConfiguration#syncServerTools}
     * 与 {@code ToolCallbackConverterAutoConfiguration#syncTools} 先例）要求 <b>声明类型恰为
     * List&lt;SyncToolSpecification&gt; 的 bean</b>；单枚 record 类型 bean 不被该收集口取到
     * （run8：toolSpec bean 在册而 tools/list=0 实证）。故本 bean 返回 List 包装。</p>
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = {"spring.ai.mcp.server.enabled", "app.tool.enabled"},
            havingValue = "true")
    static class McpToolRegistrationConfiguration {

        @Bean
        public List<McpServerFeatures.SyncToolSpecification> d59EquipmentToolSpecs(
                ToolCatalog catalog, ToolInvokeService service, ObjectMapper objectMapper) {
            McpJsonMapper mapper = new JacksonMcpJsonMapper(objectMapper);
            EquipmentStatusMcpTool tool = new EquipmentStatusMcpTool(catalog, service, mapper);
            LOG.info("d59_mcp_tool_spec_registered endpoint={} tool={}", MCP_ENDPOINT,
                    EquipmentStatusMcpTool.TOOL_NAME);
            return List.of(new McpServerFeatures.SyncToolSpecification(tool.spec(), tool::handle));
        }
    }
}
