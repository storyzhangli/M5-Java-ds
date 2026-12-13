# D60 U15｜MCP 相关构件矩阵（本代现扫，禁沿用 D55 结论）

本地仓：`D:\SoftwareInstall\Apache\repository`

## `io.modelcontextprotocol.sdk`

| 构件 | 版本 | 备注 |
|---|---|---|
| `mcp` | **0.18.3** | jar＋pom 在册 |
| `mcp-core` | **0.18.3** | jar `508609 B`（＝F35 一致） |
| `mcp-json-jackson2` | **0.18.3** | — |

## `org.springframework.ai`（目录共 **30** 枚）

名称含 mcp 的 **7 枚**：

```
spring-ai-autoconfigure-mcp-client-common
spring-ai-autoconfigure-mcp-client-httpclient
spring-ai-autoconfigure-mcp-server-common
spring-ai-mcp
spring-ai-mcp-annotations
spring-ai-starter-mcp-client
spring-ai-starter-mcp-server
```

> **U15 结案要点**：D55 时代该组为"0 枚"，本代为 7 枚——**完全不同，D55 结论不可沿用**。这正是任务书把"不把 2.x 指南照搬 1.1.x"列为质量项的现实版本：同一坐标下的构件存在性本身会随代次变化，任何"上次没有"的记忆都必须重扫。

## 缺位构件（§8 末条，禁触碰）

7 枚 webmvc/webflux 系 ＋ `mcp-spring-webmvc` 处于缺位态，本代未引入、未升级、未改 pom。

## 版本基线核对

| 项 | 值 | 来源 |
|---|---|---|
| JDK | 21（`D:\SoftwareInstall\JDK\JDK21`） | 实测 |
| Maven | 3.9.16（`D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16`） | 实测 |
| Spring Boot | 3.5.16 | POM/在册 |
| Spring AI | **1.1.8** | POM/在册 |
| MCP Java SDK | **0.18.3** | 现扫 |
| enforcer | 3.3.0（`enforce-build-baseline`） | 构建日志实测（本代发现父 POM 已带该闸门） |

零依赖升级、零新增依赖（`mvn -o` 全程离线）。
