# D60 A9｜静态臂：授权链无一处从帧体取身份

范围：`src\main\java\com\zl\d60\**`（15 个身份消费文件在其中）｜扫描方式：逐行正则，跳过注释行（`*`／`//` 起始）。

## 一、帧体读身份共现扫描

读取面模式：`arguments`／`.get(`／`meta`／`content`／`exchange`
身份字段模式：`userId`／`tenantId`／`deptId`／`role`／`admin`
命中数：**1**（共现）

| 位置 | 原文 | 定性 |
|---|---|---|
| `McpPromptRegistrationConfiguration.java:101` | `new PromptMessage(Role.USER, new TextContent(rendered))` | **假阳性**——`Role` 是 MCP 协议的消息角色枚举（USER/ASSISTANT），描述"这句话是谁说的"，与服务端授权身份无关 |

结论：**0 处真实命中**。且该假阳性未被悄悄删除，而是逐字登记（死路 20/21 要求）。

## 二、身份写入点全量清点（这才是 R1-c 的硬证据）

主源码内对两个载体的写入调用**共 4 行**：

| 位置 | 语句 | 来源 |
|---|---|---|
| `access\AuthContextFilter.java:88` | `AuthContextHolder.set(established);` | `Authorization` 头经仓储校验后的产物 |
| `access\AuthContextFilter.java:90` | `McpBearerContext.set(token);` | 同上（本代新增，紧邻 set） |
| `mcp\McpAuthContextBridge.java:86` | `AuthContextHolder.restore(ac);` | 从 `McpTransportContext` 取，而该 context 由**服务端**在册 L57→L63 自行创建 |
| `tool\ToolInvokeService.java:416` | `AuthContextHolder.restore(snapshot);` | 跨线程快照恢复，快照取自服务端载体（F08 在册） |

**`AuthContextHolder.set` 全仓唯一**＝`AuthContextFilter:88`，即 F12 L88 单点承诺在本代改造后仍成立（§15-3 第③项）。

## 三、桥的两端闭环证明（为何 `restore` 不构成第二身份入口）

```
写侧 L57  AuthContext ac = AuthContextHolder.get();          // 从服务端载体取
        L63  return McpTransportContext.create(Map.of(CTX_KEY, ac));
读侧 L74  Object v = ctx == null ? null : ctx.get(CTX_KEY);   // 只认在册键
```

`CTX_KEY = "d60.mcp.auth.context"`（F22 L35，本代**禁改键名**，未改）。链上没有任何一环读取 `arguments`／`meta`／帧 `content`——桥的输入域只有服务端载体与 `McpTransportContext` 的在册键。

## 四、附带结论

`McpBearerContext` 的 `set`/`restore` 为**包私有**（javap 实测），因此跨包无法直接写身份载体——这条静态收口在编译期即生效，被 `McpClientIdentityFrameTest.writeSurfaceIsPackagePrivate()` 断言化（只检修饰符，不调 `setAccessible`）。
