# D55 传递依赖与版本落差靶点（A5/A6 留痕）

迭代号：D55　日期：2026-12-08
载体：`docs/temp_docs/D55/dep-tree-before.log`（20489 B / 286 行 / 240 树行 / 23 个一级依赖 / BUILD SUCCESS）

## 1. MCP SDK 的进入路径（本轮最重要事实）

```
com.zl:D55_MCP_PAVB:jar:1.0-SNAPSHOT
 └─ org.springframework.ai:spring-ai-starter-model-deepseek:jar:1.1.8:compile
     └─ org.springframework.ai:spring-ai-autoconfigure-model-chat-client:jar:1.1.8:compile
         └─ org.springframework.ai:spring-ai-client-chat:jar:1.1.8:compile
             └─ io.modelcontextprotocol.sdk:mcp-json-jackson2:jar:0.18.3:compile
                 ├─ io.modelcontextprotocol.sdk:mcp-core:jar:0.18.3:compile
                 ├─ com.networknt:json-schema-validator:jar:2.0.0:compile
                 │   └─ com.ethlo.time:itu:jar:1.14.0:compile
                 └─ com.fasterxml.jackson.dataformat:jackson-dataformat-yaml:jar:2.21.4:compile
```

（原始行号：`dep-tree-before.log` L218-224 起，L226 之后转 reactor-netty 子树）

三条结论：

1. **SDK 不是可选件**：它挂在 compile 上，随骨架一同编译可见，任何本仓源码都能 `import` 到它。
2. **它不是「历史拉取件」**：拉取时间戳与 `spring-ai-client-chat-1.1.8.pom` 仅差 1 秒
   （18:54:56 / 18:54:57），是同一次解析的产物。任务书 F07 的定性已翻案。
3. **`mcp-json-jackson2` 还额外带入 `json-schema-validator` 与 `jackson-dataformat-yaml`**
   两枚任务书 F08 未列的构件（后者被 Boot BOM 上抬到 2.21.4）。

## 2. 版本对账靶点表

| 靶点 | SDK 声明 | BOM 管理 | 树内解析结果 | 冲突判定 |
|---|---|---|---|---|
| slf4j-api | 2.0.16 | 2.0.18 | **2.0.18** | 无冲突（BOM 上抬生效） |
| jackson-annotations | 2.20 | 2.21.4（jackson-bom） | **2.21** | 无冲突 |
| jackson-databind | 2.20.1 | 2.21.4 | **2.21.4** | 无冲突 |
| jackson-dataformat-yaml | （随 jackson-bom） | 2.21.4 | **2.21.4** | 无冲突 |
| reactor-core | 3.7.0 | 2024.0.18 → 3.7.19 | **3.7.19** | 无冲突 |
| **jakarta.servlet-api** | **6.1.0（provided）** | **6.0.0** | **树内 0 命中** | **落差实证，见 §3** |
| json-schema-validator | 2.0.0 | 不管理 | 2.0.0（含 `com.ethlo.time:itu:1.14.0`） | 未受管，脱钩风险登记 |
| mcp-core | 0.18.3 | 不管理（spring-ai BOM 内 `modelcontextprotocol` 0 命中） | 0.18.3 | 版本由 spring-ai-client-chat 的 pom 单点决定 |

其余树内锚点（与本主题相邻，一并留痕）：
`tomcat-embed-core 10.1.55`、`com.mysql:mysql-connector-j 8.0.33`（relocation，见 §4）、
`reactor-netty-http 1.2.18`、`spring-security-crypto 6.5.11`、`postgresql 42.7.11`、
`lombok 1.18.46`、`spring-retry 2.0.13`、`spring-messaging/spring-webflux 6.2.19`、
`swagger-annotations-jakarta 2.2.38`、`ST4 4.3.4`、`antlr4-runtime 4.13.1`、
`dashscope-sdk-java 2.23.6`、`openai-java 4.107.0`、`mybatis-plus-* 3.5.17`、
`velocity-engine-core 2.3`、`pdfbox 3.0.7`。

## 3. Servlet 落差：为什么它是本轮的头号版本风险

链条逐环（全部 A/B 级）：

1. `mcp-core-0.18.3.pom` L54-57 声明 `jakarta.servlet:jakarta.servlet-api:6.1.0` 且 `<scope>provided</scope>`。
2. provided **不参与传递** → 依赖树内 `jakarta.servlet` 命中 **0**（`dep-tree-before.log` 实测）。
3. Boot 3.5.16 BOM L89 管理 `jakarta-servlet.version=6.0.0`。
4. 本地仓 `jakarta/servlet/jakarta.servlet-api` 只有 4.0.3 / 4.0.4 / 5.0.0 / 6.0.0 四个目录，
   **无 6.1.0**；且四个目录的 jar **全部不在场**（只有 pom）→ 本仓运行时根本没有独立 servlet-api jar。
5. 运行时 Servlet API 实际由 `tomcat-embed-core:10.1.55` 提供，Tomcat 10.1 对应 **Servlet 6.0**。

可执行后果：若后续接入 MCP 并使用 Servlet 形态的 server 端传输，SDK 按 6.1.0 基线编译的调用
可能命中 6.0.0 运行时中不存在的方法/签名 → `NoSuchMethodError` 或 `AbstractMethodError`。
当前**不接入即不触发**，属「未爆雷」而非「无雷」，因此本件把链条五环逐环留证。

反向澄清：任务书设想的 jackson / reactor 冲突经实测**不存在**——两侧都被 Boot BOM 统一上抬，
且 SDK 声明值低于管理值（低声明 + 高运行时是安全方向）。把核验重点放在 jackson 上是错靶。

## 4. 顺带实测到的依赖面缺陷（只登记，不改）

`dep-tree-before.log` 内 2 条 WARNING 原文（mysql relocation）：

```
[WARNING] The artifact mysql:mysql-connector-java:jar:8.0.33 has been relocated to com.mysql:mysql-connector-j:jar:8.0.33
```

三点冲突：

1. 子 pom L80-82 硬编码 `mysql:mysql-connector-java` + `8.0.33` → 违反父 pom L40 自述红线
   「禁散落硬编码版本」。
2. Boot 3.5.16 BOM L150 管理 `mysql.version=9.7.0` → 本仓实际运行驱动停在 8.0.33。
3. 旧坐标已被 relocation，属废弃 GA。

定级 **DEF-04（中）**。不修理由：改 pom 属另一条目授权范围，本轮需求是「核验边界」，
按相关性闸门只登记。外仓曾把驱动升到 9.7.0 —— **该数字只作对照，不作本仓事实**（跨仓禁词纪律）。

## 5. 与验收项的映射

| 验收/判据 | 本件支撑 |
|---|---|
| 验收项 1（不变量在终态仍成立） | §1 三条结论 + T-M3①② |
| 验收项 2（SDK 版本结案且离线可证） | §1 结论 2 + `scan/doc-evidence.md` §1 表 #4 |
| R2-a 依赖版本边界 | §2 全表 |
| R2-b 版本口径不漂移 | §3 链条 + T-M6① |
| 遗留事项 DEF-04 | §4 |
