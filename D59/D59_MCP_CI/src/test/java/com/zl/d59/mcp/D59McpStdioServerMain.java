package com.zl.d59.mcp;

import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;

/**
 * R01｜代际归属：D59 重建（D-07 甲，D58 D58McpStdioServerMain 同责件——工具面聚焦）。
 * 判据来源：任务书 §4 裁决一通道 B / §9 A15 / D-07（用户原话「跑真子进程端到端臂」沿 D-07 在册）。
 *
 * <p>真子进程臂 server 入口（test 树夹具件，禁完整 Spring Boot——D56 裁决七分工表同纪律）。
 * 帧卫生第一动作=摘除 root 全部 appender（D56 run6 实测根因：logback ConsoleAppender 与
 * JSON-RPC 帧同流致解析失败；stderr 由测试侧接管留痕）。</p>
 *
 * <p>生命周期：单参构造独占本进程 stdin/stdout；stdin EOF（客户端关管）→ 读线程终结 →
 * JVM 自然退出（D57 A-55 ServerMain EOF 根治形态）。</p>
 */
public final class D59McpStdioServerMain {

    private D59McpStdioServerMain() {
    }

    public static void main(String[] args) throws Exception {
        org.slf4j.ILoggerFactory factory = org.slf4j.LoggerFactory.getILoggerFactory();
        if (factory instanceof ch.qos.logback.classic.LoggerContext lc) {
            lc.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).detachAndStopAllAppenders();
        }
        var provider = new StdioServerTransportProvider(McpPipeHarness.JM);
        McpSyncServer server = McpServer.sync(provider)
                .serverInfo("d59-subprocess-server", "1.0.0")
                .capabilities(McpTestFixtures.toolsOnly())
                .tools(McpTestFixtures.devicePair())
                .build();
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
        // 保活：provider stdin 读线程非守护持命；EOF 终结后 JVM 自然退出，禁显式 sleep 轮询。
    }
}
