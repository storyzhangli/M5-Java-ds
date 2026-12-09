package com.zl.d56.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D56-R01｜代次归属：文件头注记（I8）。
 * 判据来源：§9 A11（泄漏探针，S2 静态面）/ I1 隔离令 / I4 零改动不变量。
 * 关联 F 编号：F15/F19；动态名单（catalog 7 名运行期解析，禁抄记忆——D52 教训）。
 *
 * <p>静态泄漏审计=运行探针之前的第一道锁；A11 运行臂在 P4 双态冒烟（容器内 bean 名扫描）。</p>
 */
class McpNoLeakStaticAuditTest {

    private static final ObjectMapper OM = new ObjectMapper();

    private static List<String> mcpMainSources() throws Exception {
        // surefire workingdir=模块根
        Path dir = Path.of("src", "main", "java", "com", "zl", "d56", "mcp");
        assertTrue(Files.isDirectory(dir), "mcp 包目录在位");
        List<String> texts = new ArrayList<>();
        try (var s = Files.list(dir)) {
            s.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
                try {
                    texts.add("/* " + p.getFileName() + " */\n" + Files.readString(p, StandardCharsets.UTF_8));
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        assertTrue(texts.size() >= 2, "主码至少 2 件（LocalStatusTool/McpStdioServerMain）");
        return texts;
    }

    private static List<String> catalogNames() throws Exception {
        try (InputStream in = McpNoLeakStaticAuditTest.class.getClassLoader()
                .getResourceAsStream("tool-catalog/tool-catalog.json")) {
            assertNotNull(in);
            List<String> names = new ArrayList<>();
            for (JsonNode t : OM.readTree(in).get("tools")) {
                names.add(t.get("toolName").asText());
            }
            assertEquals(7, names.size(), "catalog 7 名（F19 动态取）");
            return names;
        }
    }

    @Test
    @DisplayName("I1：mcp 包主码源文件零出现 catalog 7 名（动态名单比对）")
    void i1_no_inner_tool_names_in_sources() throws Exception {
        List<String> names = catalogNames();
        for (String src : mcpMainSources()) {
            for (String n : names) {
                assertFalse(src.contains("\"" + n + "\"") || src.contains(" " + n + " "),
                        "源文件禁内环工具名字面量: " + n + " in " + src.substring(0, src.indexOf('\n')));
            }
        }
    }

    @Test
    @DisplayName("I1：mcp 包源文件零引用内环装配类（TicketToolFacade/ChatClient）")
    void i1_no_inner_class_refs() throws Exception {
        for (String src : mcpMainSources()) {
            assertFalse(src.contains("TicketToolFacade"), "禁引 D52 工具门面");
            assertFalse(src.contains("ChatClient"), "禁触模型面");
            assertFalse(src.contains("com.zl.d56.tool"), "禁 import 内环 tool 包");
        }
    }

    @Test
    @DisplayName("I1：mcp 包零 DB 面（精确词表——Jackson JsonMapper 族属 JSON 件非 MyBatis，实测豁免）")
    void i1_no_db_surface() throws Exception {
        for (String src : mcpMainSources()) {
            assertFalse(src.contains("javax.sql"), "禁 JDBC 数据源面");
            assertFalse(src.contains("java.sql."), "禁 SQL API 面");
            assertFalse(src.contains("org.apache.ibatis"), "禁 MyBatis 面");
            assertFalse(src.contains("MapperScan"), "禁 mapper 扫描注解");
            assertFalse(src.contains("SELECT "), "禁内嵌 SQL");
        }
    }

    @Test
    @DisplayName("I4：契约文件本代零触碰——classpath 实读 catalogVersion 锚（v7 基线）")
    void i4_contract_untouched() throws Exception {
        try (InputStream in = McpNoLeakStaticAuditTest.class.getClassLoader()
                .getResourceAsStream("tool-catalog/tool-catalog.json")) {
            assertNotNull(in, "catalog 在 classpath（target/classes 与 src 同源）");
            var root = OM.readTree(in);
            // 实测字段：catalogVersion 为字符串 "v7"（run5 修正——D52 教训同款：按实物非按假设）
            assertEquals("v7", root.get("catalogVersion").asText(), "catalog v7 版本锚未动（I4）");
            assertEquals(7, root.get("tools").size(), "7 工具条目未动（I4）");
        }
    }

    @Test
    @DisplayName("A11 静态臂：McpStdioServerMain 仅注册 1 工具且 handler 无 catalog 调用链")
    void a11_main_registers_one() throws Exception {
        String main = mcpMainSources().stream().filter(s -> s.contains("McpStdioServerMain")).findFirst().orElseThrow();
        assertTrue(main.contains(".tool(LocalStatusTool.tool("), "唯一注册位");
        assertFalse(main.contains(".tools("), "禁批量注册入口（恰 1 枚结构性保证）");
        assertFalse(main.contains("ToolCallbackProvider"), "禁接内环 provider（D-02 边界）");
    }

    @Test
    @DisplayName("I8：本代测试类文件名零 D56 前缀（自审）")
    void i8_test_names() throws Exception {
        Path dir = Path.of("src", "test", "java", "com", "zl", "d56", "mcp");
        try (var s = Files.list(dir)) {
            s.forEach(p -> assertFalse(p.getFileName().toString().startsWith("D56"),
                    "测试类名禁代际前缀: " + p.getFileName()));
        }
    }

    @Test
    @DisplayName("S4 静态：LocalStatusTool 文本键白名单封闭（无 message/error/reason 键位写入源）")
    void s4_text_keys_static() throws Exception {
        String src = mcpMainSources().stream().filter(s -> s.contains("class LocalStatusTool")).findFirst().orElseThrow();
        assertFalse(src.contains("\"message\""), "S4 文本键白名单：禁 message 键");
        assertFalse(src.contains("\"reason\""), "禁 reason 键");
        assertFalse(src.contains("toString() +"), "禁异常对象拼接回显");
    }

}
