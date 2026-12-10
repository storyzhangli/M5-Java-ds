# D57 守卫三臂承接登记（§15-8）

- 本代零动守卫件（ToolRegistrationGuard.java L247-266 前代区只读）；三臂证据=跨代复跑承接：
  - 对照绿臂 / 第二 provider 炸臂 / 基线静默臂均在 D56 测试族（McpToolDiscoveryTest 等 7 类），
    run15 全绿复证（57 例，Skipped 6=子进程门控臂前代口径），日志 mvn-crossgen-d56-run15.log。
- I6/I7 键位未动：Contract C8 断言 tool-callback-converter=false + stdio=false；
  model-facing=false 主 yml L511 未在 porcelain diff 中（application.yml 的 M 仅 L48 注释行与注释块——逐键 diff 见 A10 件）。
- boot1b 生产态旁证：ToolCallbackConverterAutoConfiguration did-not-match（converter 闸生效，7 枚未投放，
  conditions-dualtrue.txt 原文）；servlet 面 tools/list 恰 1 枚（C7）。
