package com.zl.d59.mcp;

import com.zl.d59.access.AuthPrincipal;
import com.zl.d59.access.AuthTokenHasher;
import com.zl.d59.access.PrincipalRepository;
import com.zl.d59.tool.ToolCallContext;
import com.zl.d59.tool.port.EquipmentQueryPort;
import com.zl.d59.tool.port.model.EquipmentQueryArgs;
import com.zl.d59.tool.port.model.EquipmentStatusView;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.server.McpSyncServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R01｜D59｜boot 端到端臂（A 臂 HTTP streamable 自环，同 JVM 双 role——§13 死路 2 合规形态）。
 * 判据：§15-2/3（装配计数、真实 HTTP 帧往返）、S4/S6/S7（身份链/无身份形态/EMPTY）、
 * D-05 甲（stub repo + 测试 token，零真库写面）。
 * 垫块纪律（E-D57-1 沿袭）：知识链三 service @Primary Mockito 垫块（D57
 * McpContractAlignTest.ContractFixture 原版形态，pgvector=false 组合下 controller 依赖位）。
 * 端口口径：DEFINED_PORT 9090（mcpclient.yml url 占位符缺省值；RANDOM_PORT 的先有鸡先有蛋
 * 不可行性登记至 not-run）。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles({"tool", "mcpclient"})
@TestPropertySource(properties = {
        "server.port=9090",
        "spring.ai.mcp.server.enabled=true",
        "app.tool.enabled=true",
        "app.access.enabled=true",
        "app.ai.mode=deepseek",
        "D59_MCP_CLIENT_TOKEN=tk-d59-boot-e2e",
})
@Import(McpClientBootTest.BootFixture.class)
class McpClientBootTest {

    static final String TOKEN = "tk-d59-boot-e2e";
    static final String DEVICE = "EQ-D59-1";

    /** 身份/端口/stub 垫块（tool 轨知识链缺席三件 + D-05 甲两 stub，均为测试位非主码）。 */
    @TestConfiguration
    static class BootFixture {

        @Bean
        @Primary
        com.zl.d59.knowledge.retrieval.service.SimilarityRetrievalService stubSimilarity() {
            return org.mockito.Mockito.mock(
                    com.zl.d59.knowledge.retrieval.service.SimilarityRetrievalService.class);
        }

        @Bean
        @Primary
        com.zl.d59.knowledge.vectorindex.service.VectorReconciliationService stubRecon() {
            return org.mockito.Mockito.mock(
                    com.zl.d59.knowledge.vectorindex.service.VectorReconciliationService.class);
        }

        @Bean
        @Primary
        com.zl.d59.knowledge.vectorindex.service.DocumentVectorIndexService stubDocIndex() {
            return org.mockito.Mockito.mock(
                    com.zl.d59.knowledge.vectorindex.service.DocumentVectorIndexService.class);
        }

        @Bean
        @Primary
        EquipmentQueryPort bootPort() {
            return new EquipmentQueryPort() {
                @Override
                public List<EquipmentStatusView> lookupEquipmentStatus(EquipmentQueryArgs args) {
                    if (!DEVICE.equals(args.deviceId())) {
                        return List.of(); // S7：范围外设备=无事实（EMPTY 语义源）
                    }
                    return List.of(new EquipmentStatusView(DEVICE, "MX-900", "CNC", "F-E1",
                            "RUNNING", "2026-12-01", "occasional", false, List.of("vibration")));
                }

                @Override
                public List<EquipmentStatusView> lookupEquipmentStatus(EquipmentQueryArgs args,
                                                                       ToolCallContext ctx) {
                    return lookupEquipmentStatus(args);
                }
            };
        }

        @Bean
        @Primary
        PrincipalRepository bootRepo() {
            PrincipalRepository mock = org.mockito.Mockito.mock(PrincipalRepository.class);
            String hash = AuthTokenHasher.sha256Hex(TOKEN);
            org.mockito.Mockito.when(mock.findByTokenHash(hash)).thenReturn(List.of(
                    new AuthPrincipal(hash, "u-mcp", "t-mcp", "d-mcp",
                            List.of(DEVICE), "USER", true, LocalDateTime.now().plusHours(1))));
            return mock;
        }
    }

    @Autowired
    private D59McpToolBundle bundle;
    @Autowired
    private List<McpSyncClient> clients;
    @Autowired
    private org.springframework.context.ApplicationContext ctx;
    @Autowired
    private com.zl.d59.service.DeepSeekAiChatService chatService;

    @Test
    @DisplayName("bt01 装配计数：手搓 client bean 在册且 autoconfig server 恰 1（run-06 S146 防线）")
    void assemblyCounts() {
        assertFalse(clients.isEmpty(), "开态 client bean 缺席");
        assertEquals(1, ctx.getBeanNamesForType(McpSyncServer.class).length);
        assertNotNull(bundle);
    }

    @Test
    @DisplayName("bt02 bundle 真实 HTTP 自环发现：可见集恰设备枚 1（R1-a/R1-c 端到端）")
    void bundleOverHttp() {
        assertTrue(bundle.connected());
        assertEquals(java.util.Set.of("get_device_status"), bundle.visibleToolNames());
    }

    @Test
    @DisplayName("bt03 S4 正臂：经 options 唯一产地链的回调真实调用达服并回显（stub 身份 USER）")
    void positiveCallRoundTrip() {
        String out = bundle.callbacks().get(0).call("{\"deviceId\":\"" + DEVICE + "\"}");
        assertNotNull(out);
        assertTrue(out.contains(DEVICE), "回显缺失: " + out);
        assertTrue(out.contains("OK"), "OK 语义缺失: " + out);
    }

    @Test
    @DisplayName("bt04 S7 EMPTY：范围内可寻址但无事实→status=EMPTY（G3 scope 门先行形）")
    void emptySemantics() {
        // run-09 实测登记：deviceId=EQ-NONE 走 G3 TOOL_DENIED_SCOPE（DENIED 非 EMPTY——
        // scope 门先于空结果）；EMPTY 臂正确构造=deviceId 缺席（deviceModel 寻址，deviceVisible
        // 恒 true）+ port 无匹配行。两形语义差已在证据件注明。
        String out = bundle.callbacks().get(0).call("{\"deviceModel\":\"MX-404\"}");
        assertTrue(out.contains("EMPTY"), "EMPTY 语义缺失: " + out);
    }

    @Test
    @DisplayName("bt05 S6 无身份信封：裸 POST 无 Authorization 走 filter 4001 稳定词（HTTP 面直证）")
    void noAuthEnvelope() throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL("http://127.0.0.1:9090/api/v1/mcp")
                .openConnection();
        con.setRequestMethod("POST");
        con.setDoOutput(true);
        con.setRequestProperty("Content-Type", "application/json");
        con.setRequestProperty("Accept", "application/json, text/event-stream");
        con.getOutputStream().write(("{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"initialize\","
                + "\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},"
                + "\"clientInfo\":{\"name\":\"raw\",\"version\":\"1\"}}}").getBytes(StandardCharsets.UTF_8));
        int code = con.getResponseCode();
        InputStream in = code >= 400 ? con.getErrorStream() : con.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        assertNotNull(in);
        in.transferTo(bo);
        String body = bo.toString(StandardCharsets.UTF_8);
        // 4001 信封（HTTP 层状态码形态按实测登记：filter 短路=200 信封或 401 均入证据）
        assertTrue(body.contains("4001") || code == 401, "无身份形态异常: code=" + code + " body=" + body);
    }

    @Test
    @DisplayName("bt06 挂载面契约：DeepSeekAiChatService 经第二可选 setter 挂载 bundle")
    void chatMountSurface() {
        assertTrue(chatService.isMcpDeviceMounted());
    }

    @Test
    @DisplayName("bt07 refresh 幂等：真实 HTTP 面差集重取集合不变")
    void refreshIdempotent() {
        var before = bundle.visibleToolNames();
        bundle.refresh();
        bundle.refresh();
        assertEquals(before, bundle.visibleToolNames());
    }

    @Test
    @DisplayName("bt08 帧卫生：真实 HTTP 往返结果零堆栈零驱动字样")
    void noStackLeakOverHttp() {
        String out = bundle.callbacks().get(0).call("{\"deviceId\":\"" + DEVICE + "\"}");
        assertFalse(out.contains("at com.zl"), "堆栈外泄: " + out);
        assertFalse(out.contains("jdbc"), "驱动细节外泄: " + out);
    }
}
