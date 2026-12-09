# ADR-D56-01｜MCP 本地最小链路与传输选型

状态：已采纳（2026-12-09，D56-R01）｜代次：M5-Java-ds D56｜关联：ADR-D55-01（前提被本代推翻）

## 背景

D55 判定"离线仓 spring-ai mcp 构件 0 枚→本地 MCP 不可行"。2026-12-09 15:40 前后 7 枚构件经 aliyun-public 落入本地仓（repo-inventory.txt mtime 实证）→ 前提失效（Δ1）。技术基线钉死 JDK21/Spring Boot 3.5.16/spring-ai 1.1.8（SDK mcp-core 0.18.3 经 spring-ai-mcp pom 实证，Δ2 闭合 D55-U1）。

## 决策

1. 路线=甲案（D-01）：SDK 裸 API 为主实现，starter 装配为最小验证臂（乙臂只验键位与 conditions，不建 HTTP 服务面）。
2. 传输选型：甲-1 内存管道臂（自研 InMemoryPipeTransport，帧级取证主通道——StdioClientTransport ctor 无流注入实测所迫，偏差申报见下）；甲-2 真子进程 OS pipe 臂（D-07 甲，门控 flag 默认关）。
3. 泄漏防线：关断真键 spring.ai.mcp.server.tool-callback-converter=false——**不在 metadata 24 键册**，取自 McpServerAutoConfiguration 条件类常量池 javap -v 实测（A6 先于任何 pom 变更，mtime 序=判据 §15-5）。
4. 协议钉住：SDK ProtocolVersions 四常量取 MCP_2024_11_05（无 MODERN 成员，锁 NoSuchFieldException，Δ+新增事实）；实际协商值以帧件为准（protocol-pin.txt）。
5. 工具面：恰一枚 d56_local_status（D-05 甲命名），内环 catalog 7 枚零暴露（I1 探针闭合）。

## 后果与偏差申报

- 自研 InMemoryPipeTransport 替代 StdioClientTransport（甲-1）：为帧级取证与流注入能力缺口所迫；头注记+测试类 McpInMemoryRoundTripTest 全程 dir 标注原始帧。**甲-2 用真 OS pipe 补外部效度**，双路互补即本 ADR 的验证结构。
- 新增两枚 starter 坐标后实测 spring-ai-starter-mcp-server-webmvc 与 autoconfigure-mcp-server-webmvc **整目录缺位**（DIR_ABSENT，推翻 C04 预言）→ server 侧按 D-02 预授权换显式 autoconfigure-server-common；后果=**乙臂 HTTP/SSE 服务面本代不可达**（enabled=true 仅半装配：server bean 在、transport 无、端点全信封——endpoints.txt 双态实证）。终报呈用户三选：联网补件 / 接受键面+客户端降级 / 顺延 D57。
- 死路清单 3 定性修正："client.toolcallback 默认 true→第二 provider 被炸"前提=app.tool.enabled=true（守卫在役）；基线守卫不装配时 provider 静默驻留（jcmd 实例=1 直证）——守卫网存在装配开关盲区，已登记 D56-01 §8。
- 新发现残留臂：McpClientAnnotationScannerAutoConfiguration 不受 client.enabled 闸（键脱 metadata 册）→ yml 补 client.annotation-scanner.enabled=false 翻转闭合（conditions-dualstate.txt）。
- SDK 0.18 server 端不自动校验 inputSchema → handler 自防 validateArgs（U2 闭合的连带事实）。
- mvn 预算 10→实 12 超支登记（A15 协议+帧件缺陷重生成，surefire-summary.md）。

## 备选方案（否决记录）

- 乙案纯 starter：被 webmvc 缺位+§11 R3-b 禁自造 @Bean 双重阻塞，否决。
- 丙案纯 SDK 零配置：需求③"本地运行配置"失载体，否决（D-01 注记）。
