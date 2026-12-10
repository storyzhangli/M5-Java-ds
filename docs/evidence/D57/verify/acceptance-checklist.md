# D57 §15 十八条验收清单（R01）

| # | 条目 | 判定 | 件级定位 |
|---|---|---|---|
| 1 | A1/A2 基线+porcelain 全本代+git 写零 | PASS | scan\baseline.md（三时点）；git\porcelain-final.txt（终扫 10 条全本代）；全程零 add/commit |
| 2 | R1-a tools/list 恰一枚 | PASS | McpServletAssemblyTest#toolsList；McpContractAlignTest#C7（catalog 7 ⊃ MCP 1） |
| 3 | R1-b 四哈希一致+静态零直读 | PASS | test\cross-gen-restore.md 段一/段四 SHA 逐字；verify\no-leak-scan.md 代码行零命中 |
| 4 | R2-1/R2-2 缺臂/非法/未知字段三帧+零异常文本 | PASS | Frame F8/F6/F7；Mapper argsInvalid/argsUnknownField；F9 upstream 零堆栈外带 |
| 5 | R2-3/4/5 UNSUPPORTED/EMPTY/TIMEOUT+同形 | PASS | Frame F10/F5/F11；Mapper emptyArm+同形 diff 空断言（§15-5 场景） |
| 6 | R2-6 身份四要件 | PASS | verify\security-boundary-matrix.md；Identity I1~I7+I12 反证；boot-frames-dualtrue.jsonl A1/A2/A4 |
| 7 | I3 三枚举零新码+12 码表全覆盖 | PASS | 跨代 run15/16 复证 hash 不变；D57-01 §3.4 全 12 码（UNKNOWN/DENIED_ROLE 帧臂 NOT RUN 已标） |
| 8 | I6/I7 禁动键零触碰 | PASS | verify\guard-three-arms.md；Contract C8；porcelain 零相关行 |
| 9 | I8 端口零新增+421 取证+无 0.0.0.0 | PASS | boot1b 端口集 {9090}；run6 421 原文（logs）→validator :* 修复→run10 绿 |
| 10 | I10/I11 泄漏扫描 | PASS | verify\no-leak-scan.md（2 命中=javadoc 禁令文本自指，裁定 PASS 注记） |
| 11 | A6 servlet 探针结论 | PASS | startup\servlet-probe.txt：可行（零新依赖）；D56 三选=甲案 |
| 12 | A7/A8 帧件+线程实测回填 | PASS | demo\test-surface-frames.txt（D57SCHEMA/D57THREAD/D57CALLRESULT）；同 servlet 线程实据→D57-01 §2 |
| 13 | 测试执行双口径+命名令 | PASS | test\run-summary.md（surefire 55=@Test 55，零 skip）；类名 McpXxxTest 无 D57 前缀；件头代次注 |
| 14 | A15 跨代+I12 四段还原 | PASS | test\cross-gen-restore.md（D56 57 绿含 6 skip 口径继承；D55 守卫 76 绿；7 件漂移已还原复验 0） |
| 15 | 双文档字节/行/LF 校验 | PASS | D57-01：14648B/169 行；D57-02：8929B/95 行；CRLF=0 BOM=0（批量审计 34 件，3 件 Write 产 CRLF 已转 LF 后复验） |
| 16 | 证据目录九类齐+temp_docs 禁删 | PASS | docs\evidence\D57 19 件（scan/adr/dependency/demo/git/startup/test/verify/iteration_records）；temp_docs\D57 14 件原样 |
| 17 | 台账落位+logs 原件未覆盖 | PASS | iteration_records\ledger-placement.md；logs\D57\D57-access.log 692514B（append 增长非覆盖） |
| 18 | NOT RUN 清单（含四类预期） | PASS | verify\not-run.md 8 项（真库 1045/DENIED_ROLE 实调/SSE/外部客户端/超时竞态等） |

合计：18/18 PASS，零 FAIL；mvn 预算 16/14 超支 2（登记于 run-summary，=A15 两跑）。
