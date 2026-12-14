# D61 A14｜JSON 映射层反证臂（层 2，D-03 甲「仅作反证」）

- 本代**未注入自定义 `McpJsonMapper`**：改 mapper 需替换 transport 构造入参，超出「最小必要修改」；
  改用等价反证形制——**让桩返回非法帧，观察真 client 的解析面行为**（同一问：解析层是否吞错）。
- 该偏差已在 `test\illegal-frames.md` §3 末「A14 说明」登记，属**形制偏差**而非缺项。
- 台账行：**F45、F51、F54、F60**；帧件 `demo\frame-4-client-parse.txt`。

| 反证臂 | 实测 | 结论 |
|---|---|---|
| 截断 JSON | `RuntimeException` | 解析失败上抛，**不洗成成功结果** |
| JSON-RPC error 对象 | `RuntimeException` | 协议错误不被吞 |
| `id` 类型错配 | `RuntimeException`／1506 ms | 失败**有界**，未演化成默认 8 s 阻塞 |
| HTTP 200 ＋ 业务信封 `code:4001` | 传输层成功、解析层失败；910 ms | 在册 S13 形态复证；跨代 Δ 见帧件 4 |

## 若要真做 mapper 注入臂（下代候选）

需先获得授权：在测试内构造 `McpJsonMapper` 装饰器并注入 `HttpClientStreamableHttpTransport.builder(...).jsonMapper(...)`，
观察「序列化异常」是否被 transport 吞成空结果。本代判为**不必要**——四条反证已回答「错误是否被吞」这一核心问，
且不引入新的 transport 构造路径（护 I7／最小改动）。
