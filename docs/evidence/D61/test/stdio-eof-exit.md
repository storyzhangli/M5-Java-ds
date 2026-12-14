# D61 A16｜stdio 面重建与 EOF/退出结案（F15 L51-53 申报，D-09 甲）

- 测试件：`McpStdioPipeFaultTest`（15 例全绿，8.5 s）；探针件 `docs\temp_docs\D61\D61ProbeStdio.java`（可复跑）；台账行 **F79、F82–F84、F89–F92**。
- 基座来源：**本代自建最小 harness**（D60/D59 测试族与基座三件未带入骨架，Δ-D61-2 复证），命名无代际前缀（2026-12-08 新规）。

## 1. harness 形制（与在册死路的对应）

| 设计点 | 本代做法 | 规避的在册死路 |
|---|---|---|
| 传输构造 | `new StdioServerTransportProvider(mapper, in, out)` **三参同进程管道** | 同 JVM 禁开 `server.stdio=true`（控制流污染） |
| 帧读写 | 逐行写／逐行读，超时 `takeLine(ms)` 有界 | 无界读阻塞拖死测试轮 |
| 日志 | 根 appender 摘除 | **死路 59**：ConsoleAppender 与帧同流致解析失败 |
| 进程臂 | 子进程真跑走 `d61.mcp.subprocess.run` 门控，默认 false | 零进程残留风险（本代未启进程臂） |

## 2. 三条结案结论

1. **appender 与帧同流不可分离**（F89）：`hasRootAppender=true` 且重定向 `System.setOut` 后**仍捕获不到**——
   证明 `McpStdioServerMain` 必须显式摘 appender，不能靠换流兜底（前代根因申报**结案成立**）。
2. **EOF 终结语义**（F90）：关管道后读循环以 `<<READ_ERROR:IOException>>` 尾帧终结，
   **无新增可辨名线程**，读线程随 EOF 退出 ⇒ F15 L51-53「守护线程」申报**结案**（不是常驻泄漏）。
3. **单条不可解析行即死流**（F91＋空行 F82）：坏帧与空行同走 `readValue` 异常路径，
   入站循环终结后写入抛 `IOException: Read end dead` ⇒ 登记 **DEF-D61-03**（判据含空行）。

## 3. 跨传输版本面（本代头号发现之一）

| 面 | `protocolVersions()` 实测 | 客户端声明 2025-06-18 的结果 |
|---|---|---|
| stdio provider | **[2024-11-05]**（仅 1 版，F84） | **被降级到 2024-11-05 并打 WARN**（F83） |
| servlet streamable | **[2024-11-05, 2025-03-26, 2025-06-18, 2025-11-25]**（4 版，F48） | 原样协商 |

⇒ 「同一套 server 代码换传输即可等价」不成立；ADR-01 以本项为一级论据。

## 4. 结果层错误面（stdio 干净，servlet 不干净）

`tools/call` 非法枚举返回 `{"error":"invalid_view"}` ＋ `isError=true`，**零堆栈/零绝对路径/零表名**（F80、F19 命中 0）；
与 servlet 面 400 错误体含 `stackTrace`＋请求原文（F56）形成同代对照 ⇒ 缺陷定位在**传输错误面**而非工具结果面。
