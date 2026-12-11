# D58-01｜MCP 资源与 Prompt 暴露面：白名单边界实现（技术实现与学习文档）

> 定位：把"净新增 MCP 暴露面怎样设计成**不可越界的静态声明**"讲透——是什么→为什么→原理→流程→核心代码→常见问题→工程实践。适用基线：Spring AI 1.1.8 / MCP Java SDK 0.18.3 / JDK 21 / Spring Boot 3.5.x。

## 一、核心概述（是什么）

D58 在 D57 工具面（MCP `tools/list` 恰 1 枚）之外净新增两个 MCP 标准面：

- **Resources（资源面）**：把设备故障手册的 3 份文档与 8 个片段以 `d58://fault-manual/...` 自定义 scheme 暴露，另含 1 枚 uriTemplate 声明；读取**白名单枚举**驱动，无任何路径映射。
- **Prompts（提示面）**：暴露 1 枚场景模板 `equipment_technical_engineer`（渲染走既有 `PromptTemplateService.render` 唯一通道）。
- **工具边界守卫**：三面并注后 `tools/list` 仍恰 1 枚、面间帧正交（不扩声明）。

层级树：

```text
D58 暴露面
├── 资源面（件1 边界 + 件2 装配）
│   ├── McpResourceBoundary        白名单唯一个体：DOCUMENT_IDS×3 / CHUNK_IDS×8 / parse / uri 组装
│   └── McpResourceRegistrationConfiguration
│       ├── 3× exact spec（文档级） + 1× uriTemplate spec（片段级）
│       └── readResource：归因三态 → AccessGuard → KnowledgeCorpus 正文（同形拒绝）
├── Prompt 面（件3 装配 + 件4 参数策略）
│   ├── McpPromptRegistrationConfiguration（EXPOSED_SCENE 唯一枚 + renderPrompt）
│   └── McpPromptArgumentPolicy（filterDeclared 纯函数 + 128 值长上限）
└── 边界守卫
    ├── tools/list 恰 1 枚（ToolBoundary 6 例）
    └── 三键闸真值表（server.enabled × capabilities × exposure）
```

## 二、为什么这样设计

1. **白名单枚举 vs 路径映射**：路径映射把授权降格为"字符串清洗"，`..`、编码穿越、绝对路径注入都是攻防面；枚举白名单使"可寻址集合"在编译期封闭——攻击者可达集=声明集，帧断言即可对账。
2. **同形拒绝（I8）**：越权回"存在但未授权"会泄露资源存在性（枚举预言机）；统一 `-32002 "Resource not found"` + `data={uri}` 后协议层不可辨。
3. **声明集单源**：Prompt 的 arguments 若 spec 侧再维护一份清单，改库即漂移；从实体 `variables` 一次解析，帧对账天然一致。
4. **fail-fast 装配**：白名单与语料错配若放运行时才炸，故障形态=线上首读报错；放 `@Bean` 构造期，带病启动不可能。

## 三、底层原理与执行流程

```mermaid
graph TD
    A["client tools/resources/prompts 请求帧"] --> B{"三键闸装配期判定"}
    B -->|"server.enabled=false 或 exposure 关"| Z["面不装配（关态 -32601/信封兜底）"]
    B -->|"全开"| C["SDK 注册表路由"]
    C -->|"未注册 uri"| P1["SDK 兜底 -32002 Resource not found（data.uri）"]
    C -->|"命中 exact/template"| D["handler：restoreFrom 上下文"]
    D --> E{"boundary.parse 成功?"}
    E -->|"否（scheme/宿主/点段/query）"| Q1["orElseThrow → 同形 -32002"]
    E -->|"是"| F{"归因三态（port）"}
    F -->|"UNKNOWN"| Q1
    F -->|"ATTRIBUTED"| G{"AccessGuard 在位且可见?"}
    G -->|"缺席/拒"| Q1
    G -->|"放行"| H["KnowledgeCorpus 正文"]
    F -->|"PUBLIC"| H
    F -->|"port=null（档②fixture 带）"| H
    H --> R["200 result：TextResourceContents"]
    Q1 --> R2["error 帧：码/文/data 三字段同形"]
```

Prompt 通道要点：`getPrompt(name, args)` → 未声明 name=SDK 注册表先挡（-32602 "Invalid prompt name"）→ handler 内 `filterDeclared`（未声明键/超 128 值 → 稳定词 `PROMPT_ARGS_UNKNOWN_FIELD`，data 只回键名）→ `service.render(entity, inputs)`（占位符 ST4 消解、缺省走 defaultValue）→ 单条 USER TextContent。

## 四、核心代码（关键位点）

```java
// 件2：同形拒绝的唯一出口（节选）
Optional<Parsed> parsed = McpResourceBoundary.parse(uri);
if (parsed.isEmpty()) {
    throw McpError.RESOURCE_NOT_FOUND.apply(uri);      // 与 SDK 兜底逐字段同形
}
if (!visible(parsed.get(), port, guard)) {             // UNKNOWN 拒 / ATTRIBUTED 交 guard / 缺席 fail-closed
    RESOURCE_READ_DENIED_COUNT.incrementAndGet();
    throw McpError.RESOURCE_NOT_FOUND.apply(uri);      // 越权与不存在协议层不可辨（I8）
}
// RTE 一律收敛为零 message 稳定词——异常原文禁入帧（P5b 红线）
} catch (McpError e) {
    throw e;
} catch (RuntimeException e) {
    throw new McpError(new McpSchema.JSONRPCResponse.JSONRPCError(
            ErrorCodes.INTERNAL_ERROR, "Resource read unavailable", null));
} finally {
    AuthContextHolder.clear();
}
```

```java
// 件4：未声明键拒绝只回键名（值零外泄）
public record Outcome(List<TemplateVariable> kept, List<String> rejected) {}
// rejected 非空 → 件3 抛 -32602 "Invalid prompt arguments: PROMPT_ARGS_UNKNOWN_FIELD" data=rejected
```

## 五、常见问题（本代实测坑）

1. **capability 参数序**：`builder.resources(a,b)` 是 `(subscribe, listChanged)`——javap 展示名与直觉反序（E-D58），断言前先核字节码。
2. **uriTemplate 不进 list 帧**：模板只在注册表参与路由；`resources/list` 只回 exact 枚（A6b 实测）——别拿 list 帧断言模板存在。
3. **裸 RTE 原文入帧**：SDK 对非 McpError 的 handler 异常直接把 message 写进 error.message（P5b）——**必须 catch 收敛**，否则 tenant/路径/堆栈全量泄漏。
4. **PipedInputStream 双参构造带 checked IOException**：测试基座里 `new PipedInputStream(out, size)` 需 try/catch 包装。
5. **`TemplateVariable` 构造序**：`(name, required, description, defaultValue)`——required 在第二位（原始 boolean）。

## 六、工程实践清单

- 新增文档枚：改 `McpResourceBoundary.DOCUMENT_IDS` + 语料夹具 + §6.1 表显示名，三处同批；错配由装配期 fail-fast 与 c02/q01 族拦截。
- 拒绝语义变更必须先过 I8 同形对账（p04 双臂逐字段比较是回归锁）。
- 主 yml 七键缺省全关：开启走部署面覆盖（-D/profile），测试以切片容器表达真值表（e 族 8 例），禁改缺省语义。
- HTTP 服务面（streamable）与 stdio 面能力值映射不同源（autoconfig 缺省 subscribe=false），两轨断言禁互洗。
