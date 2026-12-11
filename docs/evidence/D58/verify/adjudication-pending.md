# D58-R01｜D 表兜底执行登记（12 项，按「甲案」口径执行，供复核）

任务书 D 表用户未拍板项，按既定兜底纪律以甲案执行并集中登记。**无一项改变交付边界**；如需改判，均可在 D59 以最小 diff 返工。

| # | 议题 | 兜底口径（甲案） | 实际落点 | 影响面 |
|---|------|-----------------|---------|--------|
| D-01 | 交付档位 | 甲=档②（fixture 权威链，port 可空带） | 件2 handler port null 放行带 + 测试三态全打 | 生产归因语义不受损（port 在位分支已测） |
| D-02 | Prompt 暴露集 | 甲=恰 1 枚（equipment_technical_engineer） | 件3 EXPOSED_SCENE 单值 | 帧断言 q01/t02 钉死 |
| D-03 | 错误码映射 | 甲=资源面统一 -32002 同形 | 件2 orElseThrow/visible 双路同形 | p01-p09 全绿 |
| D-04 | capabilities 键形态 | 甲=yml 显式四键 | L57-61 四键（resource/prompt/tool/completion） | e08 SnakeYAML 路径断言 |
| D-05 | 值长上限 | 甲=复用 128 口径（注释锚定） | 件4 MAX_VALUE_LENGTH=128 | n06/g 族 |
| D-06 | 显示名语言 | 甲=§6.1 中文显示名逐字 | 件2 NAME_CNC/SERVO/WORKORDER | displayName() 对账 |
| D-07 | uriTemplate 臂取舍 | 甲=保留模板注册（A6b 实测 handler 可达） | 件2 templateSpec 1 枚 | s03/q06 帧证 |
| D-08 | 子进程臂 | 甲=新建门控类（pom L33 键） | McpSubprocessRoundTripTest 6 例双口径 | run-12/13 |
| D-09 | listChanged | 甲=缺省（不启通知） | hello 帧 listChanged=true 为 autoconfig 缺省，harness 面未断言变更通知 | 观察项，非缺陷 |
| D-10 | 容器策略 | 丙=切片容器+纯单测三层基座 | 全量 @SpringBootTest 禁用；e 族 AnnotationConfigApplicationContext | state §二 |
| D-11 | completion 面 | 甲=零面零声明 | yml completion=false + q05 断言 | I7 声明一致 |
| D-12 | 预算口径 | 甲=两级制（mvn 无上限只登记） | 19 轮登记（超 7） | state §五 |

## Δ/E/S 汇总（终报引用源）

- Δ-P2：任务书 InMemoryPromptRepository 注册预期被推翻（@Deprecated 不注册，A4）；工具族表望 equipment_status 在册预期修正为两轨分离（c02 现扫）。
- Δ-I5：boot 默认态信封=200 code 5000（NoResourceFound 兜底，非 JSON-RPC 帧）。
- E-D58：`builder.resources(a,b)` a=subscribe/b=listChanged（javap 反序钉死）。
- E-D59：D56"HTTP/SSE 不可达"结论推翻（autoconfigure-mcp-server-common 在位，initialize 200 实证）。
- S131-S136（前窗已立）+ S137-S141（本窗新增，详见 state_R01 §四）。
- NOT RUN 修正：任务书预告 3 项未跑，本代实际执行——真实语料 maxChars 臂仍未跑（fixture 短语料）；子进程开启态已跑（run-12）；SDK 注册表 miss 线路以 q04/n04/p01 帧证闭合。
