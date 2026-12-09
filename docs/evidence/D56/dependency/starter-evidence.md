# A4 · starter/autoconfigure pom 逐字读（本地仓实物，2026-12-09 17:53:05）

== spring-ai-starter-mcp-server ==
org.springframework.boot:spring-boot-starter v=3.5.15 scope=compile
org.springframework.ai:spring-ai-autoconfigure-mcp-server-common v=1.1.8 scope=compile
org.springframework.ai:spring-ai-mcp v=1.1.8 scope=compile
org.springframework.ai:spring-ai-mcp-annotations v=1.1.8 scope=compile

== spring-ai-starter-mcp-client ==
org.springframework.boot:spring-boot-starter v=3.5.15 scope=compile
org.springframework.ai:spring-ai-autoconfigure-mcp-client-httpclient v=1.1.8 scope=compile
org.springframework.ai:spring-ai-mcp v=1.1.8 scope=compile
org.springframework.ai:spring-ai-mcp-annotations v=1.1.8 scope=compile

== spring-ai-mcp ==
io.modelcontextprotocol.sdk:mcp v=0.18.3 scope=compile
io.modelcontextprotocol.sdk:mcp-spring-webflux v=0.18.3 scope=compile optional=true
io.modelcontextprotocol.sdk:mcp-spring-webmvc v=0.18.3 scope=compile optional=true
org.springframework.ai:spring-ai-model v=1.1.8 scope=compile

**判读**：starter-server/client 的 version 交 spring-ai-bom（1.1.8 域）治理，本仓 pom 增补时不写 <version>（D-02 约束）；spring.ai 锚 Boot 版本见 autoconfigure pom parent 段（下附）。

<?xml version="1.0" encoding="UTF-8"?>
<modelVersion>4.0.0</modelVersion>
<version>1.1.8</version>
<artifactId>spring-boot-starter</artifactId>
<version>3.5.15</version>
<version>1.1.8</version>
<version>1.1.8</version>
<version>6.2.19</version>
<artifactId>spring-boot-configuration-processor</artifactId>
<version>3.5.15</version>
<artifactId>spring-boot-autoconfigure-processor</artifactId>
<version>3.5.15</version>

## 追记（A10 实测后终态，D56-R01 执行轮）

- 离线仓实测（DIR 级）：
  - `spring-ai-starter-mcp-server-webmvc/1.1.8` → **DIR_ABSENT**
  - `spring-ai-autoconfigure-mcp-server-webmvc/1.1.8` → **DIR_ABSENT**
  - `spring-ai-starter-mcp-client/1.1.8` → jar=1 pom=1（在位）
  - `spring-ai-autoconfigure-mcp-server-common/1.1.8` → jar=1 pom=1（在位，8 autoconfig imports 实读）
  - `spring-ai-autoconfigure-mcp-client-{common,httpclient}/1.1.8` → jar=1（在位）
- mvn -o 对甲案两 starter 组合实测解析失败（logs\D56\mvn-buildcp2.log，"has not been downloaded before" 三条）
- 终态坐标（D-02 乙案适用范围=仅缺位的 server-webmvc 侧）：
  server 侧 `spring-ai-autoconfigure-mcp-server-common` + client 侧 `spring-ai-starter-mcp-client`（甲案原样）
- 树判据（tree-after2，logs\D56\mvn-tree-after2.log exit=0）：
  SDK 三枚全 0.18.3、无第四版本混入；spring-ai mcp 族四枚全 1.1.8；starter-mcp-client 壳 jar 依赖 autoconfigure 三件 ✓
- 后果：乙臂 HTTP/SSE 服务面（servlet transport bean）本代不可达——server-common 的
  McpServerAutoConfiguration 仅含 stdioServerTransport bean（javap 实测），HttpServlet* provider
  装配件在缺位的 webmvc jar；SDK mcp-core 虽含 HttpServletSse/Streamable/Stateless transport 类
  （zip 枚举实测），但无 Spring 装配入口（禁自造 @Bean=§11 R3-b）。→ 用户三选见终报。
