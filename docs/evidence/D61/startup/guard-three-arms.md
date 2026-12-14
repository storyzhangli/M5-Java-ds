# D61 守卫三值与 bundle 语义（A20 之已授权部分）

> 边界：任务书 A20＝"守卫三值与 `tool-callback-converter` **开态反证**（若授权）复证 I6"。**开态反证未获授权 → NOT RUN**（见 §4），本件只交付**守卫三值的现扫＋运行期在位证据**，不越面。
> 禁改面：`ToolRegistrationGuard`（21454 B）属 §3.2 未授权，本代**零触碰**（`git diff --name-only` 3 件不含它）。

## 1. 守卫三值（源面现扫，行号为**本代实测**）

| 组件 | 实测锚点 | 内容 | 计数口径 |
|---|---|---|---|
| `mountedNames` | `ToolRegistrationGuard.java:69` | `private volatile Set<String> mountedNames = Set.of();` | 1 处字段声明 |
| 三值采集 | L149–L151 | `MountFacts facts = collectMountFacts();` → `this.mountedNames = facts.mounted();` → `this.providerBeanCount = facts.providerImplClasses().size();` | 3 行赋值链 |
| 三组件契约 | L213 | `public record MountFacts(List<String> providerImplClasses, Set<String> mounted, …directCallbacks)` | record 三成员 |
| 越预算硬失败 | L130 | `throw new IllegalStateException("TOOL_CONFIG_INVALID: 逐工具最坏链时越出链预算"…)` | 1 处 |
| 采集入口 | L181／L209 | `private MountFacts collectMountFacts()` → `return new MountFacts(List.copyOf(implClasses), Set.copyOf(mounted), directCallbacks);` | 1 方法／1 返回 |
| 对外读数 | L166／L172 | `modelFacing, facts.providerImplClasses().size(), facts.mounted(),`／`return mountedNames;` | 2 处 |

**文件度量**：21454 B／**387 行**（`[IO.File]::ReadAllLines` 口径）。任务书 F26 记为"21454 B/388 行"→ **字节一致、行数差 1**，归因已查明：本文件**以 LF 结尾且末尾含换行**，`Split([char]10)` 口径得 **388**（多出一个末空元素），`ReadAllLines` 口径得 **387**。**非内容差异**，属统计口径差异 → 依 AGENTS §1.2 双列登记。

## 2. 运行期在位证据（本代实测，非源码推定）

| 锚点 | 判据 | 实测 | 与 I6 关系 |
|---|---|---|---|
| **F13**（drill01） | 真 boot 装配计数：**client 恰 1、server 恰 1、bundle 在位** | `1/1/1` | bundle 存在但**不额外引入 `ToolCallbackProvider` 实现 bean**，守卫计数不被本代改动抬高 |
| **F30** | 微型上下文 `enabled=true` → **恰好 1 枚** client bean（无第二源） | `bean=d61McpSyncClient initialized=false` | 装配无双源，`initialized=false` 复证 E-D61 键被读（`dependency\initialized-probe.md`） |
| **F66** | bundle **首用补握手**（惰性保险丝） | `isInitialized=true names=[get_device_status]` | 未 `initialize` 的 client 经 bundle 首用完成握手，工具面可见且**只有在册 1 枚工具** |
| **F70** | 断连后 bundle 行为 | `connected=true / state=HANDED_BUT_DEAD / callbacks=1` | `callbacks()` **不升级为业务异常**（与 F34/F68 的"初始化期不可用即抛"分列，共同界定 DEF-D61-01 边界） |
| **F26**（台账） | `LocalStatusTool` 正向面 | `view=summary/catalog` 两值合法且零 error 键（`summary` 含 `mcpToolCount`／`catalog` 含 `catalogToolCount`） | 工具计数经只读工具外露，为守卫三值提供**黑盒侧**读数 |
| **F25** | stdio 面工具声明 | `name=d61_local_status`，恰 1 枚、注解按在册值（只读/非破坏/闭世界） | 三封闭枚举零触碰（`git diff` 复证） |

## 3. 结论

1. **守卫面未被本代改动波及**：三处主源码改动（bridge 三旋钮／filter 分流／健康探针新增）均不在 `ToolRegistrationGuard` 调用链的守卫判定输入上；F13 的 `1/1/1` 计数在真 boot 内成立即为其证。
2. **bundle 非 bean 语义保持**：F30（微型上下文仅 1 枚 client bean）＋F13（bundle 在位而不抬高 provider 计数）两径分立取证。
3. **`connected()` 不可作健康判据**已由 F36/F70 双重实证，故 ADR-D61-03 采自研探针；该结论与守卫面无冲突。

## 4. NOT RUN（不得描述为通过）

| 项 | 状态 | 原因 | 影响 |
|---|---|---|---|
| `tool-callback-converter` **开态反证** | **NOT RUN** | 任务书 A20 括注"若授权"；§3.2 未列入授权面，开启会触及工具注册链，与 D-08"零新增门控键"取向冲突 | 只证明关态下守卫成立；**不得**据此断言开态行为 |
| 守卫三值的**故障注入下表现**（如 tool-catalog 缺项时的 `TOOL_CONFIG_INVALID` 触发） | **NOT RUN** | 需改 `tool-catalog\**`（§3.2 未授权，属封闭契约） | L130 硬失败路径仅源码证据，无运行期触发样本 |
| 逐线程清单抓栈以确认 fork 退出延迟归属 | **NOT RUN** | 属观察项，非交付必需；且需 `-XX:+ThreadDumpOnExit` 类外部手段 | 见 `verify\not-run.md` §3.1 |

## 5. 复扫

```powershell
$g = "E:\AI\project\AI-Learning-two-lp\M5-Java-ds\D61\D61_MCP_FATT\src\main\java\com\zl\d61\tool\config\ToolRegistrationGuard.java"
Select-String -Path $g -Pattern 'mountedNames|providerImplClasses|MountFacts|TOOL_CONFIG_INVALID'
# 行数双口径（差 1 即末换行所致）
([IO.File]::ReadAllLines($g)).Count
([IO.File]::ReadAllText($g).Split([char]10)).Count
```
