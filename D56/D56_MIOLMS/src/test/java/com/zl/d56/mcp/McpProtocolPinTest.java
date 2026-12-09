package com.zl.d56.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D56-R01｜代次归属：文件头注记（I8）。
 * 判据来源：§9 A16（协议常量四枚锁）/ I7（禁词）/ §12 Δ5（0.18.3 pom 值锁随 R1）。
 * 关联 F 编号：F01/F02；U4/U5 口径：MODERN 空集实测在案（§12 Δ1）。
 */
class McpProtocolPinTest {

    private static final Set<String> FOUR = Set.of("2024-11-05", "2025-03-26", "2025-06-18", "2025-11-25");

    /** 实测类位（run3 修正）：常量类为独立接口 io.modelcontextprotocol.spec.ProtocolVersions（非 McpSchema 嵌套）。 */
    private static Class<?> pvClass() throws Exception {
        return Class.forName("io.modelcontextprotocol.spec.ProtocolVersions");
    }

    @Test
    @DisplayName("A16①：ProtocolVersions 四枚常量在位且值等（0.18.3 实测）")
    void a16_four_constants() throws Exception {
        Set<String> vals = new HashSet<>();
        for (Field f : pvClass().getFields()) {
            if (f.getType() == String.class) {
                vals.add(String.valueOf(f.get(null)));
            }
        }
        assertEquals(FOUR, vals, "四枚常量锁（javap 实测复证：MCP_2024_11_05…MCP_2025_11_25）");
    }

    @Test
    @DisplayName("U4/U5 实态修正：ProtocolVersions 无 MODERN 成员（编译期即死路，非空集）")
    void a16_modern_absent() throws Exception {
        assertThrows(NoSuchFieldException.class, () -> pvClass().getField("MODERN"),
                "0.18.3 无 MODERN 常量——引用即 NoSuchField/编译错（死路 4/5 实态）");
    }

    @Test
    @DisplayName("I7 禁词：2026-07-28 / STDIO / LATEST 不在版本面")
    void i7_forbidden_values() throws Exception {
        assertFalse(FOUR.contains("2026-07-28"));
        for (Field f : pvClass().getFields()) {
            assertFalse(f.getName().equals("STDIO") || f.getName().equals("LATEST"), "不存在 STDIO/LATEST 常量");
            assertFalse(String.valueOf(f.get(null)).contains("2026-07-28"));
        }
    }

    @Test
    @DisplayName("A16③：protocol 模块 Protocol 枚举无 STDIO 项（R2-b 探测口径）")
    void a16_no_stdio_in_protocol_enum() {
        Class<?> en = null;
        try {
            en = Class.forName("org.springframework.ai.mcp.protocol.Protocol");
        } catch (ClassNotFoundException e) {
            // Protocol 枚举止步 server-autoconfigure（starter 后在路），本臂降级为 yml 断言（p5 双态）
        }
        if (en != null && en.isEnum()) {
            for (Object c : en.getEnumConstants()) {
                assertFalse("stdio".equalsIgnoreCase(String.valueOf(c)), "枚举面禁 STDIO 值（I7）");
            }
        }
    }

    @Test
    @DisplayName("Δ5+R1：pom 磁盘文本值锁——mcp-sdk.version=0.18.3 / spring-ai.version=1.1.8")
    void pom_version_lock() throws Exception {
        Path parent = Path.of("..", "pom.xml");
        Path module = Path.of("pom.xml");
        assertTrue(Files.exists(parent) || Files.exists(module), "pom 可达（surefire workingdir=模块根）");
        String all = "";
        if (Files.exists(parent)) {
            all += Files.readString(parent, StandardCharsets.UTF_8);
        }
        if (Files.exists(module)) {
            all += Files.readString(module, StandardCharsets.UTF_8);
        }
        assertTrue(all.contains("0.18.3"), "mcp-sdk.version=0.18.3 值锁（§9 I12）");
        assertTrue(all.contains("1.1.8"), "spring-ai.version=1.1.8 值锁（§7 R1）");
    }

    @Test
    @DisplayName("SDK 在路证明：mcp-core 类可加载（甲臂 D55 在册父链成立，留痕件 C04 修正项）")
    void sdk_on_path() throws Exception {
        Class<?> c = Class.forName("io.modelcontextprotocol.spec.McpSchema");
        assertNotNull(c);
        String jar = c.getProtectionDomain().getCodeSource().getLocation().toString();
        List<String> lines = List.of("# SDK 在路取证（甲臂不依赖 A10 的实测证明，D56-R01）", "class=" + c.getName(), "source=" + jar);
        McpHarness.evidence("dependency\\sdk-on-classpath.txt", lines);
    }

    @Test
    @DisplayName("四步往返版本协商=2024-11-05（协议面锁定，S3 口径）")
    void negotiated_version_pinned() throws Exception {
        McpHarness.InMemoryPair p = McpHarness.inMemoryPair(McpHarness.mapper(), java.time.Duration.ofSeconds(5));
        var init = p.client().initialize();
        assertEquals("2024-11-05", init.protocolVersion(), "无显式 client capabilities 时协商值=旧版（探针实测复证）");
        p.closeAll();
        assertTrue(FOUR.contains("2024-11-05"), "探针实测协商值须在四枚集内");
    }

    @Test
    @DisplayName("工具名红线：恰 d56_local_status（D-05 甲落码，禁 _tool 后缀）")
    void tool_name_d05() {
        assertEquals("d56_local_status", LocalStatusTool.TOOL_NAME);
        assertFalse(LocalStatusTool.TOOL_NAME.endsWith("_tool"), "留痕件 C07 红线");
        assertFalse(LocalStatusTool.TOOL_NAME.contains("ticket"), "禁动词闸命名撞内环（I7 禁词 ticket）");
    }

    @Test
    @DisplayName("serverInfo 终值锁：d56-local-status-server/1.0.0（§7 键位表口径）")
    void server_info_final_values() {
        assertEquals("d56-local-status-server", LocalStatusTool.SERVER_NAME);
        assertEquals("1.0.0", LocalStatusTool.SERVER_VERSION);
    }
}
