# D57 NOT RUN 显式清单（§15-18）

| 项 | 原因 | 替代证据 |
|---|---|---|
| 真实模型外呼 | AI_MODE=mock 硬约束（模型键 absent，任务书锁定） | 无（本代与模型面无交集） |
| 外部 MCP 客户端真连（Inspector/Claude 类） | 本机无外部 MCP 客户端；禁联网 | 测试轨 JDK HttpClient 真 HTTP 帧（run10+）+ boot1b 生产进程臂 |
| webmvc starter 服务面 | 两构件 DIR_ABSENT（D56 在册）+ 禁联网；本代甲案不需要 | ADR §6 备选弃置理由 |
| SSE 长连接稳定性 | servlet 面 GET SSE 臂未开（协议 POST 主链已闭环）；长连接治理属 D58 候选 | ARM4 GET 404 形态留 boot-frames（关态）——开态 GET 流未取 |
| d57_auth_principal 真表正向臂（D-05 甲） | mysql CLI root 空密码 1045 实证拒绝（scan/baseline.md 五），未获连库授权 | D-05 乙 fixture 六臂（filter 全门序真执行）+ boot1b AUTH_STORE_UNAVAILABLE（生产态诚实降级实据） |
| DENIED_ROLE 设备工具实调臂 | ToolInvokeService.java:897-906 该码仅 query_ticket 通道可达（D57 实扫） | Mapper 族 deniedRoleArm（映射层覆盖）+ S 表按实登记 |
| 子进程 stdio 双通道并存 | 死路 15 同 JVM 禁开；D-06 甲不重建基座 | stdio=false 键位断言（C8） |
| 超时三源竞态定位（Δ7） | 三处 3000 谁先触发未做归因实验（预算轮次） | F11 仅证 TOOL_TIMEOUT 出栈（elapsed≥2900 实测） |
