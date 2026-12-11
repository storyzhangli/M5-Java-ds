# A6 SDK 零上下文探针定稿（§6.4 错误形态回填源，D58-R01）

- 手段：JDK21 单文件 launcher + D58 全量 test classpath（`docs\temp_docs\D58\cp.txt`，run-01=mvn dependency:build-classpath）；探针源 `docs\temp_docs\D58\ProbeA6.java`，原始输出 `probe-A6-out.txt`，帧件 `PROBE_A6_FRAMES.txt`。
- 传输：`StdioServerTransportProvider(jm, in, out)` 内存管道版（零 Spring 零子进程）；client 走 `McpClient.sync`；裸帧臂自写 initialize+method 直发。

## 十臂实测（D58 定版，禁沿用他仓记忆）

| 臂 | 场景 | 实测 code | 实测 message/data | 本代定稿含义 |
|---|---|---|---|---|
| P0 | initialize | — | result.capabilities={logging,prompt,listChanged,resources,subscribe} | capability 声明源自 ServerCapabilities builder |
| P1 | readResource 未注册 uri | **-32002** | "Resource not found"，data={uri=…} | SDK 注册表**先于 handler** 兜底；白名单外穿越 uri 天然不可达 handler |
| P2 | getPrompt 未注册 name | **-32602**（INVALID_PARAMS） | "Invalid prompt name"，data="Prompt not found: nope" | **推翻**任务书 §6.4「METHOD_NOT_FOUND/…三选一」猜测——实测=INVALID_PARAMS；与未在册 uri 非同一码族 |
| P3 | 在册 uri 正读 | 无 error | contents[0] type=**TextResourceContents**，text 透传 | 正读形态冻结 |
| P4/P5 | handler 抛错但 uri **未注册** | -32002 | "Resource not found" | 与 P1 同（uri 不在注册表→handler 未执行，印证注册表先挡） |
| **P4b** | **在册 uri** handler 抛 McpError(-32002,自定义) | -32002 | message **逐字透传**（data=null） | 注册件 handler 可抛可控稳定词；I8 同形经 `McpError.RESOURCE_NOT_FOUND.apply(uri)` 构造（apply 形态待测试族二次核） |
| **P5b** | **在册 uri** handler 抛裸 IllegalStateException | **-32603** | msg="C:\\\\fake\\\\secret internal" data="IllegalStateException: …" | **I5 泄漏红线根因**：RTE message 原样入帧→handler 必须 catch 全 RTE 转稳定词，禁让原始异常逃逸 |
| P6 | 在册 prompt 正取 | 无 error | messages=1 role=USER | prompts/get 单条 user 形态冻结（裁决三对齐） |
| P8 | readResource(Resource) 便捷重载 | 无 error | contents=1 | 与 P3 等价 |
| P7a-c | capability 未声明 resources（已注册件）+ 标准 client | — | client 侧 IllegalStateException "Server does not provide the resources capability" | 合规客户端**本地拦截**不发请求 |
| **P9** | **裸帧** resources/list 对 capability 未声明 server | **-32601**（METHOD_NOT_FOUND） | "Method not found: resources/list" | **server 侧也不路由**——I7 关态真拒实证（非仅客户端挡） |
| **P10** | **裸帧** resources/read 对在册 uri 但 capability 未声明 | **-32601** | "Method not found: resources/read" | 印证 P9：capability.resources==null → McpServer.sync 不装 resources 路由 |

## 回填 §6.4 错误形态表（定稿）

| 情形 | 协议层 code | 来源 |
|---|---|---|
| uri 词法非法/未在册（文档级 exact uri） | **-32002** | SDK 注册表兜底（P1），本代无需自抛 |
| 模板 uri 展开后标识非法（D-07 甲 template） | handler 内抛 **-32002**（Boundary.parse 失败→McpError.RESOURCE_NOT_FOUND.apply(uri)，与未在册**同形**） | P4b 透传实证 |
| uri 在册但越权 / UNKNOWN 归因 | handler 内抛 **与上行同形** -32002（I8） | P4b |
| 归因回读故障（DB down，若真连） | 本代 fixture 臂：handler catch→**稳定词**，禁 -32603 携路径（P5b 教训） | I5/I6 |
| prompt name 未在册 | **-32602** SDK 兜底（P2），**非** -32601 | 推翻任务书预测 |
| prompt 含未声明键 | handler 前置拒绝→稳定词 `PROMPT_ARGS_UNKNOWN_FIELD`；协议层落 -32602（对齐 P2 SDK 缺省族） | 裁决三/S9 |
| capability 关态调用 | **-32601**（P9/P10，server 侧不路由） | I7 双臂 |
| handler 逃逸 RTE | -32603 + **原 message**（P5b，泄漏风险，必须 catch 拦截） | I5 红线 |

## 三处推翻任务书预测（登记 Δ，§12）
1. **Δ-P2**：未知 prompt 实测 **-32602 INVALID_PARAMS**，非 §6.4 列的 METHOD_NOT_FOUND 三选猜测。
2. **Δ-I8**：越权/不存在的同形锚点是 `McpError.RESOURCE_NOT_FOUND`（-32002）静态 Function，message 可控透传（P4b 证），非只能靠 SDK 兜底。
3. **Δ-I5**：I5「零堆栈」判据升级为**运行时**——P5b 证明裸 RTE 会把路径塞进 -32603 message，故 handler 的 `catch(Exception)→稳定词 McpError` 是硬要求（不只是静态词轨）。

## 设计输入（喂给 P2 主码）
- 件 1 Boundary.parse：文档级走 exact uri 白名单（SDK 已兜底非法），模板级**必须**在 handler 内 parse+校验+越界抛 RESOURCE_NOT_FOUND.apply。
- 件 2/3 handler：统一 `try { restoreFrom → 校验 → 权威取正文 → 返回 } catch (McpError){throw} catch (Exception){throw 稳定词 McpError} finally { clear() }`——**McpError 单独放行，其余全收敛**（防 P5b 泄漏）。
- capability 关态 = server 不路由（P9/P10），故 autoconfig `capabilities.resource=false` 的关态臂可断言 -32601（I7/S2）。
