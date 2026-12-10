# D57 no-leak 静态扫描（I10/I11 × 死路 20/22 反证）

- 扫描面：本代 4 件主源码全文；模式集 sk- / E:\\ / C:\\ / password / userId / role / ChatHistoryService / userMessages
- 命中清单（2 条）：
EquipmentStatusMcpTool.java :: userId :: L36: * <p>身份（死路 20/I4）：arguments 里出现的任何身份键（userId/tenantId/deptId/role/
EquipmentStatusMcpTool.java :: role :: L36: * <p>身份（死路 20/I4）：arguments 里出现的任何身份键（userId/tenantId/deptId/role/
- 口径注：EquipmentStatusMcpTool 的 handler 不读任何身份键（grep userId/role 零命中=死路 20 静态证）；
  委托对象 ToolInvokeService 的 import 为正常委托线，非业务直读（ChatHistoryService/Extractor/userMessages 零命中=R1-b 静态面）。
- 帧面复核：boot-frames-dualtrue.jsonl 与 test-surface-frames.txt grep sk-/口令零命中；Authorization 仅以「Bearer <fixture-name>」测试语义名出现，无真实凭据。
- 动态反证臂：Identity I12（arguments 塞 userId/role 不改变判定）。
## 命中复核（人工裁定）

- 2 条命中均为 EquipmentStatusMcpTool.java:36 的 javadoc 禁令文本本身（描述「arguments 出现身份键=攻击面」的口径句），
  非代码逻辑：该文件代码行零 userId/role 读取（handler 仅 restore→invoke→mapper→clear）。定性=模式文本自指，PASS。
