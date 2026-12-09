# D56 测试族执行台账（surefire 口径）

| run | 命令要点 | 结果 | 备注 |
|---|---|---|---|
| run1-2 | 编译期自纠（asMono/遮蔽 helper） | 未达 test | 死路登记 §13 |
| run3 | 首基线（无 flag） | 18 失败 | 六类根因：catalog 字段/ProtocolVersions/metadata 键位/f14 落点/schema 口径/夹具 |
| run4-5 | 逐类实测修正 | 51 绿（run5） | subprocess 6 例门控未跑 |
| run6 | 带 flag 首跑 subprocess | 5 败 | 根因1 logback stdout 帧污染 |
| run7 | detach 修复后 | 1 败 p6_child_exit | 根因2 closeGracefully 不传导 EOF |
| run8 | EOF 修复后带 flag | 57/57 全绿 | 甲-2 真子进程 6 例首绿（子进程 ~2s 退出） |
| run9 | 同 run8 + 证据路径修正 | 57/57 全绿 | 帧件全部落正仓 docs 目录 |
| run10 | 默认门控（无 flag） | 57 run: 51 绿+6 Skipped | D-07 门控双口径基线成立 |
| run11 | 帧件缺陷修复（E-D56-6/7）后带 flag | 57/57 全绿 | call-tool id 配对+in 帧首字符复原 |

mvn 预算：任务书软限 10；实际 11 次全量 + 1 次 A15 跨守卫 = 12。超支 2 登记原因：
① A15 四段规程本身含跑 D55 单件；② run9 落件后发现帧件质量缺陷（E-D56-6 配对错、E-D56-7 substring(4) 吃字符）必须重生成证据件——证据件不可手工伪造，重跑是唯一合规通道。

类分布（run11 逐类）：
- [INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.400 s -- in com.zl.d56.mcp.McpConfigKeysTest
- [INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.952 s -- in com.zl.d56.mcp.McpInMemoryRoundTripTest
- [INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.040 s -- in com.zl.d56.mcp.McpNoLeakStaticAuditTest
- [INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.059 s -- in com.zl.d56.mcp.McpProtocolPinTest
- [INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.331 s -- in com.zl.d56.mcp.McpStarterKeysBindingTest
- [INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.140 s -- in com.zl.d56.mcp.McpSubprocessRoundTripTest
- [INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.117 s -- in com.zl.d56.mcp.McpToolDiscoveryTest
