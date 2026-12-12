# D59 R01｜待裁/已裁册（A20）

## D 表执行回执（11 项全甲案默认，无改道悬空）

| 项 | 甲案 | 执行回执 |
|---|---|---|
| D-01 双臂并立 | 甲 | **完成**：A 臂 HTTP streamable 自环（boot 8 例）+ B 臂 stdio 跨进程（子进程 6 例）双口径全绿 |
| D-02 customizer 通道 | 甲 | **完成（Δ-D59-8 换形）**：autoconfig customizer 路线被 S146 结构性证伪 → 手搓 transport.httpRequestCustomizer 等价注头（P2 探针同形态先例）；A5 javap 结论保留档案 |
| D-03 端点 /api/v1/mcp | 甲 | 完成（三处一致：MCP_ENDPOINT 常量/urlMapping/provider mcpEndpoint 单源） |
| D-04 model-facing=false | 甲 | 完成：bundle 单源注入，守卫 L266 return 面零触；tool profile 零动 |
| D-05 零真库 | 甲 | 完成：boot 全走 @Primary stub（repo+port）；DB 复测 two-fixture=0 |
| D-06 差集+invalidateCache | 甲（+丙取证臂） | 完成：refresh 双向差集 c01–c03 + 缓存窗口 c04 + 通知可达 c06（U05 实证） |
| D-07 基座重建 | 甲 | 完成：三件全部 D59 包内重建，文件头注记代际归属 |
| D-08 门控键复用 | 甲 | 完成：复用 `d59.mcp.subprocess.run`→桥 `mcp.subprocess.run`（pom 骨架在册键，零新增） |
| D-09 测试从零 ≥45 | 甲 | 完成：**60 例**双口径 |
| D-10 时序图双轨 | 甲 | 完成：verify/sequence.md（graph TD + 帧序八步 + 失败臂三段） |
| D-11 本仓 only | 甲 | 完成：跨代回归只跑本仓 D57/D58 模块；one 线残留进程 4 枚归属外部会话未触碰 |

## Δ 汇总（本窗新增登记）

- Δ-D59-7（承 P2）：access-on 无身份三段异常链（U04 结案形态）
- Δ-D59-8：bridge autoconfig→手搓 transport（S146 所迫，见 test/regression.md）
- Δ-D59-9：McpSyncServer.closeGracefully() 实测 void
- Δ-D59-10：mcpclient.yml exclude 脱册键申报

## 教训册增补

S146（autoconfig client 即初始化→同 JVM 自环拒起 fuse 法）、S147（tool profile 全 false 组合 + 三垫块唯一可行形）、S148（EMPTY/DENIED 构造分野 + SyncMcpToolCallback 对 isError=true 抛 ToolExecutionException）。沿册 S142–S145 无再犯。

## E 表增补

- E-D60（承 P2）：S137 结案=探针未回 Mcp-Session-Id 头（服务面零缺陷）
- E-D61（新立，待用户确认口径）：`spring.ai.mcp.client.*` autoconfig 路线在本仓同 JVM 自环场景**结构性不可用**（S146），后续代若需 autoconfig 原生面须引入随机端口占位解析或两段式启动——建议 D60 议题裁决。

## 遗留候选（D60）

装配位议题（A17 在册）｜PG 凭据｜D205 裁尺（new File 全限定名尺盲区）｜模型真实外呼臂（not-run #1）｜真库会话事实 S4 臂（not-run #4）
