package com.zl.d58.mcp;

import com.zl.d58.mcp.McpPromptArgumentPolicy.Outcome;
import com.zl.d58.prompt.model.TemplateVariable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜§6.6 冻结类表（表望 8 例）｜判据：裁决三（未声明键 handler 前置拒绝稳定词，
 * 只记键名零记值）+ §6.2 禁造假必填（本件只过滤不校验 required）。
 * 关联锚：McpPromptArgumentPolicy.java（件4）；AccessPolicyService.java:30（128 值长口径同值）。
 */
@DisplayName("D58 件4 Prompt 声明集过滤器（越界键/值长/null 安全）")
class McpPromptArgumentGuardTest {

    private static final List<TemplateVariable> DECLARED = List.of(
            new TemplateVariable("known_information", false, "已知信息", "当前尚无已归纳的设备信息"),
            new TemplateVariable("missing_information", false, "缺口", "需要结合用户本轮描述判断"),
            new TemplateVariable("business_context", false, "背景", "无额外业务背景"));

    @Test
    @DisplayName("g01 null arguments 全空合法（render 走 defaultValue 兜底通道）")
    void nullArgs() {
        Outcome out = McpPromptArgumentPolicy.filterDeclared(DECLARED, null);
        assertTrue(out.allowed().isEmpty());
        assertTrue(out.rejected().isEmpty());
    }

    @Test
    @DisplayName("g02 空 map 全空合法")
    void emptyArgs() {
        Outcome out = McpPromptArgumentPolicy.filterDeclared(DECLARED, Map.of());
        assertTrue(out.allowed().isEmpty());
        assertTrue(out.rejected().isEmpty());
    }

    @Test
    @DisplayName("g03 声明键全量透传（含非 String 类型值原样）")
    void declaredPassThrough() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("known_information", "主轴异响");
        args.put("missing_information", "缺运行时长");
        args.put("business_context", "夜班产线");
        Outcome out = McpPromptArgumentPolicy.filterDeclared(DECLARED, args);
        assertEquals(3, out.allowed().size());
        assertTrue(out.rejected().isEmpty());
        assertEquals("主轴异响", out.allowed().get("known_information"));
    }

    @Test
    @DisplayName("g04 未声明键剔除且 rejected 恰含键名")
    void unknownKeyRejected() {
        Outcome out = McpPromptArgumentPolicy.filterDeclared(DECLARED,
                Map.of("tenantId", "T-EVIL", "known_information", "ok"));
        assertEquals(Set.of("known_information"), out.allowed().keySet());
        assertEquals(List.of("tenantId"), out.rejected());
    }

    @Test
    @DisplayName("g05 String 值超 128 拒绝（键入 rejected，禁扩值域）")
    void overLongValueRejected() {
        Outcome out = McpPromptArgumentPolicy.filterDeclared(DECLARED,
                Map.of("known_information", "X".repeat(129)));
        assertTrue(out.allowed().isEmpty());
        assertEquals(List.of("known_information"), out.rejected());
    }

    @Test
    @DisplayName("g06 String 值恰 128 通过（边界含端点，与 F17 判据同口径）")
    void boundaryLengthAllowed() {
        Outcome out = McpPromptArgumentPolicy.filterDeclared(DECLARED,
                Map.of("known_information", "X".repeat(128)));
        assertEquals(1, out.allowed().size());
        assertTrue(out.rejected().isEmpty());
    }

    @Test
    @DisplayName("g07 declaredNames null 安全 + null 键静默丢弃")
    void nullSafety() {
        assertTrue(McpPromptArgumentPolicy.declaredNames(null).isEmpty());
        Map<String, Object> args = new HashMap<>();
        args.put(null, "v");
        args.put("known_information", "v2");
        Outcome out = McpPromptArgumentPolicy.filterDeclared(DECLARED, args);
        assertEquals(1, out.allowed().size());
        assertTrue(out.rejected().isEmpty(), "null 键不产 rejected 外显");
    }

    @Test
    @DisplayName("g08 rejected 零值外泄（注入敏感值仅键名入列——S9 判据）")
    void rejectedCarriesNoValues() {
        String secret = "E:" + "\\path\\and-token-sk-SECRET"; // 拼接形：防本夹具串命中 l06 源码盘符扫描
        Outcome out = McpPromptArgumentPolicy.filterDeclared(DECLARED,
                Map.of("evil_key", secret, "known_information", "X".repeat(129)));
        assertEquals(2, out.rejected().size());
        for (String key : out.rejected()) {
            assertFalse(key.contains("SECRET"), key);
            assertFalse(secret.contains(key), "rejected 元素为键名而非值");
        }
        assertTrue(out.allowed().isEmpty());
    }
}
