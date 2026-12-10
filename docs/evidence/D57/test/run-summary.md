# D57 mvn/test-run-summary（A12–A14 执行链，含软上限超支登记）

| run | 命令形态 | 结果 | 关键事件 |
|---|---|---|---|
| run3 | -Dtest=McpServletAssemblyTest | 编译炸 | SERVER_INSTRUCTIONS 拼接漏 +（修） |
| run4 | 同上 | 测试编译炸 | Jackson put 返回值链式（修，逐语句） |
| run5 | 同上 | context 炸 | **E-D57-1 现形**：tool 轨 pgvector=false vs RAG 链硬依赖 → 3 垫块 |
| run6 | 同上 | 1/7 绿 | context 起；noAuthRejected PASS（A7-1 首实据）；5×421 + 双 server（ADR §3/§4 两偏差源） |
| run7 | 同上 | 6/8 绿 | validator :* + server 收敛 List-bean 首形态→tools/list=0（单 record 型不被收集） |
| run8 | 同上 | 6/8 绿 | D57PROBE 键面/bean 面定根因（bean 在册而 server 未收） |
| run9 | 同上 | 7/8 绿 | List 声明形态生效：tools/call 达 handler（A8 两臂出值）；toolsList schema 断言按 §6.1 旧口径 FAIL |
| run10 | 同上 | 8/8 绿 | E-D57-2 定版（JsonSchema 六槽 javap 实证）；发现 E-D57-3（OK 帧 isError=true） |
| run11 | 同上 | 8/8 绿 | isError 修正复验：OK 帧 isError=false + DEV-A100 数据逐字 |
| run12 | 五类定向 | 编译炸 | Frame L195 List<?>() 空类型参数笔误（修） |
| run13 | 五类定向 | 编译炸 | 三类漏 import Bean（批量补） |
| run14 | **全量** | **BUILD SUCCESS** | **55/55 全绿零 skip**（Assembly 8+Contract 8+Frame 12+Identity 12+Mapper 15） |
| run15 | D56 跨代 | exit 0 | 57 例（6 skip 前代口径） |
| run16 | D55 守卫 | exit 0 | 76 例全绿 |
| run1~2 | P0 现扫/tree | — | baseline.md（本表前史，scan 件在册） |

- mvn 用量：16 轮/软上限 14 → **超支 2 登记**（超支点=A15 跨代两跑，D56 先例同型；本代测试族从 0 建 55 例为首基线，无迁移轮）。
- surefire 实跑数=55=（8+8+12+12+15）@Test 注解数（零参数化/零嵌套/零 skip，两口径等值，§16-11 条款按实给出）。
- boot 用量：2/10（boot1 关态留档 + boot1b 双真态取证；boot1 兼作 enabled=false 的 conditions did-not-match 负态件源）。
- 联网 0；DDL 0；git 写 0（含 add）；mysql 连接尝试 1（1045 实证，登记于 scan/baseline.md 五）。
