package com.zl.d58.mcp;

import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;

/**
 * R01｜D-08 甲｜真子进程臂 server 入口（test 树夹具件，禁完整 Spring Boot——D56 裁决七分工表
 * 同纪律：boot 双臂另有 A15 冒烟轨；本件仅 SDK+Jackson 三面最小装配）。
 * 关联锚：McpSubprocessRoundTripTest（客户端侧）；D56 McpStdioServerMain 范式。
 *
 * <p>帧卫生第一动作=摘除 root 全部 appender（D56 run6 实测根因：logback ConsoleAppender
 * 默认 target=SYSTEM_OUT 与 JSON-RPC 帧同流致解析失败；stderr 由测试侧接管留痕）。</p>
 * <p>生命周期：单参构造独占本进程 stdin/stdout；stdin EOF（客户端关管）→ 读线程终结 →
 * JVM 自然退出（D57 A-55 ServerMain EOF 根治形态，本件按同纪律实现）。</p>
 */
public final class D58McpStdioServerMain {

    private D58McpStdioServerMain() {
    }

    public static void main(String[] args) throws Exception {
        org.slf4j.ILoggerFactory factory = org.slf4j.LoggerFactory.getILoggerFactory();
        if (factory instanceof ch.qos.logback.classic.LoggerContext lc) {
            lc.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).detachAndStopAllAppenders();
        }
        var corpus = McpTestFixtures.corpus();
        var provider = new StdioServerTransportProvider(McpPipeHarness.JM);
        McpSyncServer server = McpServer.sync(provider)
                .serverInfo("d58-subprocess-server", "1.0.0")
                .capabilities(McpTestFixtures.full())
                .resources(McpTestFixtures.resourceSpecs(corpus, null, null))
                .resourceTemplates(McpTestFixtures.templateSpecs(corpus, null, null))
                .prompts(McpTestFixtures.promptSpecs(McpTestFixtures.promptService()))
                .tools(McpSubprocessRoundTripTest.stubToolList())
                .build();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> server.close()));
        // 保活：provider stdin 读线程非守护持命；EOF 终结后 JVM 自然退出，禁显式 sleep 轮询。
    }
}
