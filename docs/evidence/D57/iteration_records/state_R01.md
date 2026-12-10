# D57 state_R01（迭代记录）

- 代次：D57-R01｜完成时间：2026-12-10｜锚 HEAD b9df0ee｜终态：未 commit（porcelain 10 条本代自产）
- 交付：主码 4 件（com.zl.d57.mcp）+ 测试 5 类 55 例全绿 + 键位 3 处动作 + 证据 15 件 + 双文档 + ADR
- 关键实测（D57 口径）：extract/handler 同 servlet 线程；4001 信封=身份面唯一拒绝形态（MCP 端点共用 REST fail-closed 面）；双 server 撞装配→List-bean 收敛；oneOf SDK 六槽剥离；isError 参位反已修；DENIED_ROLE 设备臂实调不可达；expired 臂 fixture 可证（前判撤销）；生产 yml 保持 enabled=false（双 true 常开留用户授权位）
- 缺陷：E-D57-1（前代骨架，测试垫块+修复建议 D58）/E-D57-2（SDK 所限，口径登记）/E-D57-3（本代已修+断言锁）
- 预算终账：mvn 16/14（超支 2 登记）；boot 2/10；联网 0；DDL 0；git 写 0
- D58 候选：SSE 开态流、超时三源竞态归因、E-D57-1 前代修复（需授权）、生产常开决策、第二 R2 工具复用桥（零新件）
