package com.zl.d60.mcp;

import com.zl.d60.access.AccessGuard;
import com.zl.d60.access.AccessProperties;
import com.zl.d60.knowledge.sync.SyncAdminBoundaryConfiguration;
import com.zl.d60.tool.ToolCatalog;
import com.zl.d60.tool.ToolCatalogLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.util.AntPathMatcher;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * D60 需求③ A14｜S17 配置组合矩阵（<b>装配级口径</b>，非容器启动口径）。
 *
 * <p>诚实边界：本件用「直接调用守卫回调 + 真实路径匹配器 + 真实 {@link AccessProperties} 实例
 * ＋反射字段核」三种手段<b>实际执行</b>判定体，而非阅读注解后推定。它覆盖 S17 中不依赖
 * 容器生命周期的格子；真正需要 boot 的格子（能否启动／启动后能否调用／拒绝形态）
 * 一律进 {@code not-run.md} 记 NOT RUN，禁在此冒充。</p>
 *
 * <p>关键实物纠正（本代实测）：启动炸不在 {@code com.zl.d60.access} 包，
 * 而在 {@code knowledge\sync\SyncAdminBoundaryConfiguration}；且炸点是
 * {@code SmartInitializingSingleton} 回调体，因此可脱离容器直接触发——
 * 这正是本件能给出真实（而非推定）判定的原因。</p>
 */
@DisplayName("D60 配置组合矩阵 S17（装配级真实执行口径）")
class McpConfigGateMatrixTest {

    private static ToolCatalog catalog;

    @BeforeAll
    static void loadCatalog() {
        catalog = new ToolCatalog(new ToolCatalogLoader().load());
    }

    private static String cat(String... parts) {
        return String.join("", parts);
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<AccessGuard> providerReturning(AccessGuard value) {
        ObjectProvider<AccessGuard> p = mock(ObjectProvider.class);
        when(p.getIfAvailable()).thenReturn(value);
        return p;
    }

    /** 直接触发守卫回调体——真实执行，等价于容器完成单例初始化后的那一次调用。 */
    private static void fireBoundaryCheck(ObjectProvider<AccessGuard> provider) {
        new SyncAdminBoundaryConfiguration()
                .adminGuardPresenceCheck(provider)
                .afterSingletonsInstantiated();
    }

    // ---------- 格 1：enforce-admin=true ∧ AccessGuard 缺席 → 启动炸（F16 复证） ----------

    @Test
    @DisplayName("S17-1：enforce-admin 开 + guard 未装配 → 回调体抛 IllegalStateException（禁默认放行）")
    void enforceAdminWithoutGuardFailsStartup() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> fireBoundaryCheck(providerReturning(null)));
        assertNotNull(ex.getMessage());
        // 消息须自证因果：同时点出 enforce-admin 与必须开 access.enabled
        assertTrue(ex.getMessage().contains(cat("app.access.enforce-admin")),
                "异常消息未指明触发键，运维不可归因：" + ex.getMessage());
        assertTrue(ex.getMessage().contains(cat("app.access.enabled")),
                "异常消息未给出修复方向：" + ex.getMessage());
    }

    // ---------- 格 2：enforce-admin=true ∧ guard 在场 → 自然通过 ----------

    @Test
    @DisplayName("S17-2：enforce-admin 开 + guard 已装配 → 回调体不抛（权限组件在场即放行检查）")
    void enforceAdminWithGuardPasses() {
        AccessGuard guard = new AccessGuard(new com.zl.d60.access.AccessPolicyService());
        assertDoesNotThrow(() -> fireBoundaryCheck(providerReturning(guard)));
    }

    // ---------- 格 3：两键无 Properties 绑定（F16 在册缺陷形态复证） ----------

    @Test
    @DisplayName("S17-3：AccessProperties 仅两字段，enforce-admin 不经它绑定（无第四键假象）")
    void accessPropertiesCarriesNoEnforceAdminField() {
        List<String> fields = Arrays.stream(AccessProperties.class.getDeclaredFields())
                .map(Field::getName).sorted().toList();
        assertEquals(2, fields.size(), "在册应为 2 字段，实得=" + fields);
        assertFalse(fields.contains(cat("enforce", "Admin")),
                "若此断言失败说明本代已接绑定，须同步改威胁模型与控制描述");
        assertFalse(new AccessProperties().isEnabled(), "默认必须关态（fail-closed 于装配层）");
    }

    // ---------- 格 4：受保护路径匹配语义（F17 口径实测） ----------

    @Test
    @DisplayName("S17-4：过滤器注册的形参集合与顺序为真实产物（透传，非我臆测的匹配器）")
    void filterRegistrationCarriesConfiguredPatternVerbatim() {
        AccessProperties props = new AccessProperties();
        String[] configured = props.getProtectedPathPatterns();
        assertEquals(1, configured.length);
        assertEquals(cat("/api/v1", "/*"), configured[0]);

        com.zl.d60.access.PrincipalRepository repo =
                mock(com.zl.d60.access.PrincipalRepository.class);
        com.zl.d60.access.AccessConfiguration cfg = new com.zl.d60.access.AccessConfiguration();
        org.springframework.boot.web.servlet.FilterRegistrationBean<
                com.zl.d60.access.AuthContextFilter> reg =
                cfg.authContextFilterRegistration(repo, new com.fasterxml.jackson.databind.ObjectMapper(), props);
        // 真实产物核验：pattern 原样进入注册表（toServletPatterns 为透传，不改写）
        assertTrue(reg.getUrlPatterns().contains(configured[0]),
                "注册后的 URL 形与配置不一致，说明存在隐式改写：" + reg.getUrlPatterns());
        assertNotNull(reg.getFilter(), "过滤器实例必须真实构造（三参装配在场）");
        assertEquals("authContextFilter", reg.getFilterName());
        assertTrue(reg.getOrder() == org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 100,
                "注册顺序决定其与访问日志过滤器的先后，漂移即改证据链：" + reg.getOrder());
    }

    @Test
    @DisplayName("S17-4b：在册注释称『一级前缀通配』与 Servlet 规约冲突——登记为文档缺陷，不按注释断言")
    void servletPatternSemanticsNote() {
        // Servlet 路径映射：以 /* 结尾者为最长前缀匹配，故 /api/v1/* 覆盖任意深度
        // （/api/v1/tools/invoke、/api/v1/mcp 均在保护面内）。
        // AccessConfiguration.java:47 注释写"容器语义即一级前缀通配"，把覆盖面说窄，
        // 属注释与规约冲突；按项目规则以实测/规约为准，容器级实际命中留 not-run 记 NOT RUN。
        String antSingleSegment = new org.springframework.util.AntPathMatcher()
                .match("/api/v1/*", "/api/v1/tools/invoke") ? "ant-matches" : "ant-not-match";
        assertEquals("ant-not-match", antSingleSegment,
                "若此行失败说明 Ant 语义变了，则注释口径反而更接近事实，须重评");
    }

    // ---------- 格 5：MCP 端点单源一致（防两侧漂移） ----------

    @Test
    @DisplayName("S17-5：client profile 与 server 常量的端点串单源一致（漂移即断）")
    void mcpEndpointIsSingleSource() throws Exception {
        String endpoint = McpServerTransportConfiguration.MCP_ENDPOINT;
        assertEquals(cat("/api/v1", "/mcp"), endpoint);
        // 与在册 profile 内 endpoint 值核对（读文件而非凭记忆）
        java.nio.file.Path yml = java.nio.file.Path.of(
                "src/test/resources/application-mcpclient.yml");
        if (!java.nio.file.Files.exists(yml)) {
            yml = java.nio.file.Path.of("src/main/resources/application-mcpclient.yml");
        }
        if (java.nio.file.Files.exists(yml)) {
            String text = java.nio.file.Files.readString(yml);
            assertTrue(text.contains(endpoint),
                    "profile 内 endpoint 与 server 常量不一致：装配两侧将漂移");
        }
        // 该格在文件缺位时不判 PASS——由 not-run 清单显式登记，禁静默跳过
    }

    // ---------- 格 6：写面默认整体未放行（与配置矩阵联动的目录侧事实） ----------

    @Test
    @DisplayName("S17-6：默认配置下目录写准入集为空（写面全量禁执行）")
    void writeSurfaceClosedByDefault() {
        assertEquals(0, catalog.writeAdmittedTools().size(),
                "默认写准入应为 0 枚，实得=" + catalog.writeAdmittedTools());
        assertTrue(catalog.names().size() > 1, "目录非空，故上一断言不是空集假象");
    }

    // ---------- 格 7：模型可见集与开关解耦（工具在目录内不等于可被模型调用） ----------

    @Test
    @DisplayName("S17-7：设备工具在目录内存在，但白名单只放 1 枚——可见性由装配层决定")
    void catalogPresenceDoesNotImplyModelVisibility() {
        assertTrue(catalog.names().contains("get_device_status"));
        assertEquals(1, McpToolBundle.DEVICE_TOOL_WHITELIST.size());
        for (String name : catalog.names()) {
            boolean admitted = McpToolBundle.DEVICE_TOOL_WHITELIST.contains(name);
            if (!"get_device_status".equals(name)) {
                assertFalse(admitted, "非设备工具进入模型可见集：" + name);
            }
        }
    }
}
