# boot 实测记录（真容器·真双开·真库）

- 日期：2026-12-16｜闸：`@EnabledIfEnvironmentVariable(named="D63_BOOT_RUN", words="true")`
- 结果：**PASS**（boot 两族 24＋7＝31 例；全量 `mvn-23` 198／0F／0E／0skip）

## 一、两个上下文（同 JVM 分端口）

| 上下文 | 端口 | profiles | 用途 | 载体类 |
| --- | --- | --- | --- | --- |
| 主（server＋client） | **9090** | `{tool, mcpclient}` | 连接／发现／调用／断连／越权／未声明面 | `McpTransportCallFlowTest`（B/D 族，24 例，1099 行） |
| 写面 | **9091** | `{tool, mcpclient}` ＋ 覆盖键 | 写面正向、重放幂等、MCP 面零写暴露 | `McpV5WriteFaceBootTest`（C 族，7 例，604 行） |

关键配置（写面上下文）：

```properties
server.port=9091
app.tool.enabled=true
app.tool.allow-write=true
app.tool.write-allowed-tools=create_ticket_draft
app.tool.ledger-path=target/d63-boot-write-ledger.jsonl
app.access.enabled=true
spring.ai.mcp.server.enabled=true
spring.ai.mcp.client.enabled=true
app.ai.mode=mock        # 由模块 POM surefire systemPropertyVariables 强制注入
```

## 二、为什么必须分端口

两个上下文都以 `DEFINED_PORT` 启动，共用 9090 会争抢监听套接字（实测第二轮起 `PortInUseException`
形态，归入 `mvn-17` 之前的排障记录）。选 9091 而非 `=0` 的理由见 ADR-D63-02 §2.2：
MCP 端点 URL 需在测试内拼接并与 `MCP_ENDPOINT` 常量做单源对账，随机端口会让该断言失去意义。

## 三、启动序列与自证日志

```mermaid
graph TD
  A["SpringApplication.run"] --> B["AuthContextFilter 注册 order 2"]
  B --> C["McpServerTransportConfiguration 条件命中"]
  C --> D["能力键注入 + 四 bean 产出"]
  D --> E["自证日志 d63_mcp_write_tool_excluded"]
  D --> F["d63McpToolBundle 惰性首用"]
  F --> G["裸 initialize 取会话号"]
  G --> H["tools/list 恒 6 枚"]
```

实测日志锚（`logs/D63/mvn-23-final-boot.txt`）：

| 日志键 | 含义 | 观测 |
| --- | --- | --- |
| `d63_mcp_write_tool_excluded` | 写面在装配期被风险档闸排除 | 两上下文各一条，工具名 `create_ticket_draft` |
| `d63_mcp_undeclared_method_intercepted` | 未声明能力面被截击 | 带 `method` 与三能力键值，共 3 类方法命中 |
| `d63_model_facing_duplicate_dropped` | 同名双投去重（单源态不出现） | 仅 S34-a 构造的双源臂出现 |

## 四、真库交互（DEC-02 边界内）

| 阶段 | 动作 | 实测 |
| --- | --- | --- |
| 跑批前 | 只读探针 `docs/temp_docs/D63/db/D63DbProbe.java` | 55 表；`two_auth_principal` 0 行；`two_ticket_draft` 0 行 |
| 运行中 | 写面首投→重放 | 行数 0→1→1；`frames/49/50` |
| 运行中 | 身份面读取 | 仅 `SELECT ... FROM two_auth_principal WHERE token_sha256 = ?`（夹具令牌，sha8 `d5e815fd`） |
| 跑批后 | 当代清理（测试内 DELETE，`two-fixture-` 前缀） | 行数 1→0；`frames/55-cleanup.json {"before":1,"after":0}` |
| 跑批后 | 复探针 | 除时间戳外逐指标与前置等值（`verify/db-probe-after.txt`） |

未触碰任何既有表；`role` 列 `enum('USER','ADMIN')` 等形制只读回比，未 ALTER。

## 五、默认轮与 boot 轮的配对关系

| 轮 | 环境 | 结果 | 用途 |
| --- | --- | --- | --- |
| `mvn-23` | `D63_BOOT_RUN=true` ＋ `MYSQL_PASSWORD` | 198／0F／0E／**0skip** | 验收主判据（真链路） |
| `mvn-24` | 未设闸 | 198／0F／0E／**31skip** | 交付态复现（无 DB 环境也能跑） |

skip 构成校验：31 ＝ B/D 类 24 ＋ C 类 7，恰等于两枚 boot 类的 `@Test` 数，
无"假 skip"（若出现 assumption 失败会另有 skip 数，本轮为零）。

## 六、跑批前自检清单

1. 9090／9091 是否空闲（`Get-NetTCPConnection -LocalPort 9090,9091 -State Listen`）。
2. `MYSQL_PASSWORD` 是否在 User 作用域存在（本轮长度 6；值不写入任何证据）。
3. 编码前置：`[Console]::OutputEncoding=UTF8` ＋ `MAVEN_OPTS` 三枚 encoding 参数。
4. 帧目录：确认 `docs/evidence/D63/demo/frames/` 无陈旧裸文本件（H 族 G7 会拒）。
5. 清理进程前读完整命令行（WMI），只清理本轮启动对象，禁按进程名或时间清理。
