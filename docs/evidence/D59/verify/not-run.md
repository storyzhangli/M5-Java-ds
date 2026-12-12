# D59 R01｜NOT RUN 清单（如实登记，禁冒充）

| 项 | 状态 | 原因与替代证据 |
|---|---|---|
| 模型真实外呼端到端（DeepSeek API 收到 toolCallbacks 后自主发起 tools/call） | NOT RUN | 离线纪律（凭据 env 注入 + 禁真实外呼）。替代=裁决六备选臂：callback.call 组件级全链（d04/bt03 真帧到服）+ k01-k06 源码契约 + U06 前缀实取值。挂 D60 联网臂候选。 |
| buildModelOptions 返回对象的模型侧行为（tool_choice/自动环回） | NOT RUN | 同上——options 合并数组本身未直接断言（private 方法），经 isMcpDeviceMounted + 源码契约 + 组件级 call 三面合围。 |
| client 侧 streamable autoconfig 双路并存态（不 exclude 时 transports bean 与手搓 bean 共存计数） | NOT RUN | run-06 已证该形态不可用（S146 拒起），exclude 为唯一合规开态。 |
| 真实会话事实链（HistorySessionEquipmentFactReader→聊天历史表）S4 正臂 | NOT RUN（boot 用 @Primary port stub 替代） | 需预置聊天历史夹具行（真库写面，D-05 甲禁）。语义等价性：ToolInvokeService 对 port 的消费面无差别（bt04 S148 即 port 空形直证）。挂 D60。 |
| HTTP 臂 server 挂 tools 动态变更（addTool→client 通知→bundle 差集全链 HTTP 形） | NOT RUN（管道基座 c 族 + 通知臂 c06 已证语义） | 同 JVM servlet 面的运行时 addTool 需触碰 autoconfig server bean 持有链（§13 死路 22 bean 即权威区）。 |
| DEFINED_PORT 9090 与用户本机占用冲突预检 | 已检 | 测试窗口 9090 无监听（收口复测=0）；若未来环境占用则 boot 臂需换端口重锚（风险登记）。 |
| mvn 总耗口径 | 登记 | 本窗 mvn=compile×2 + dependency:build-classpath×2 + test×8（run-04~11 含修环）+ 跨代×2（D57/D58）+ 废轮 run-03 = 15 次调用记录；boot 直 java 探针另计 3 次（非 mvn 口径）。 |
