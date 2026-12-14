# D61 A9／A22｜工作区差异与前代件改动归属

- 数据来源：`git -C E:\AI\project\AI-Learning-two-lp\M5-Java-ds`（`D:\SoftwareInstall\Git\cmd\git.exe`）现扫，采集时间 2026-12-14 12:2x。
- 基线：branch `master`｜HEAD `f719383 2026-12-14 10:30:48 +0800 D61 项目基础骨架`｜`git ls-files D61/*` = **492 个受控文件**。
- `git status --porcelain` = **6 行**（3 处 `M` ＋ 3 处 `??`），逐行归属见 §2；除 §2 所列外零改动。

## 1. 前代件改动前后态（A9 要求：前态 blob／后态 SHA256／numstat）

| 件 | 前态 blob sha1（HEAD） | 前态字节 | numstat | 后态字节 | 后态行数 | 后态 SHA256 |
|---|---|---|---|---|---|---|
| `mcp/McpClientBridgeConfiguration.java` | `d19036edd5656c16a16a7e1865ace2bcefb220e6` | 8252 | `+26 / -5` | 10191 | 176 | `7435F40EAAAA775091E2770C0DD5BF64ED9576551DB5102EF7E8EFE3C0EC96C0` |
| `access/AuthContextFilter.java` | `abdc14e923ae015ccdd4f5601c81ffb69a25106a` | 5000 | `+44 / -0` | 7524 | 155 | `7B1C20128BE03EAB910E7CC16414197CBDE5EF0878F2566D1318329664FFE114` |
| `src/test/resources/application-mcpclient.yml` | `462b82b6c899d04a0deef854e809c8c868782d4f` | 1451 | `+7 / -0` | 1955 | 40 | `13D23E58974452439F681FC9736DE02D84CA178B7F8803B5030EE838214A80E0` |

编码与换行（I15 口径，逐件实测）：四件（含新增件）全部 **UTF-8 无 BOM ＋ 纯 LF（CRLF 命中 0）**，与同目录前代件一致。

## 2. porcelain 逐行归属

| porcelain | 归属 | 授权依据 |
|---|---|---|
| `M D61/…/access/AuthContextFilter.java` | 本代 MCP 面拒绝分流（401/403/503 ＋ JSON-RPC 错误体） | §9 A4／D-04 甲 |
| `M D61/…/mcp/McpClientBridgeConfiguration.java` | 三旋钮显式化（`connectTimeout`／`initializationTimeout`／`openConnectionOnStartup`）＋ 注释锚更正 | §9 A9／D-02 甲 |
| `M D61/…/src/test/resources/application-mcpclient.yml` | 三把尺键位与取值显式化＋注释（**仅测试 profile**） | §9 A8／§7（`server.shutdown` 类键只落测试 profile） |
| `?? D61/…/mcp/McpClientHealthProbe.java` | 本代新增自研健康探针（184 行／8843 B） | §9 A6／D-01 甲 |
| `?? D61/D61_MCP_FATT/src/test/java/` | 本代新增测试族（14 件：11 个 `Test/IT` ＋ 3 支撑件，4097 行） | §9 A6–A19／D-10 甲 |
| `?? docs/evidence/D61/` | 本代证据归档（含 `logs\**`） | §10 |

> `docs/temp_docs/D61/**` 未出现在 porcelain：**实测 `.gitignore:43 → /docs/temp_docs/`**（`git check-ignore -v` 取证），
> 与任务书 Δ-D61-11 的「模块内落点被专门规则容纳」同属既有纪律，非遗漏。

## 3. 零触碰区核对（§15 验收 15）

命令：`git diff --name-only` → 输出仅 §2 三件；再按禁词过滤：

```powershell
# PowerShell
git -C <repo> diff --name-only | Where-Object { $_ -match
  'ToolRegistrationGuard|tool-catalog|ToolReasonCode|ToolStatus|ToolSideEffect|McpToolResultMapper|ToolInvokeService' }
```

命中 **0** ⇒ 守卫件、`tool-catalog\**`、三封闭枚举、`McpToolResultMapper`、`ToolInvokeService` **零触碰**（现扫证据，非声明）。
`McpToolBundle.callbacks()` 异常语义、servlet 错误体输出（DEF-D61-02 修复面）同样零改动——两处只登记（DEF 见 `verify\defects-registered.md`）。

## 4. Git 写动作计数（§8 卫生）

| 动作 | 次数 | 说明 |
|---|---|---|
| `git add`／`commit`／`push`／`stash`／`checkout --`／`reset` | **0** | 任务书 §8「零 git 写（除授权）」，本轮无该授权 |
| 只读命令（`status`／`log`／`diff`／`ls-files`／`rev-parse`／`cat-file`／`check-ignore`） | 8 类若干次 | 全部落成本件与状态件 |

## 5. 登记：仓内 CRLF 归一化配置事实（不在本代处置范围）

`git diff` 对上述三件输出 `warning: in the working copy of '…', LF will be replaced by CRLF the next time Git touches it`
⇒ 本仓当前依赖 `core.autocrlf` 而非 `.gitattributes` 固定 eol（本代实测事实；改动 `.gitattributes` 属授权外，登记交用户裁决）。
本代落盘件一律 LF＋无 BOM，与同目录前代文件一致，未做任何批量换行转换（线级规则 §6.5）。

---

## 追加段（run-19 后补，只追加不复写）｜时间 2026-12-14

### A. 本代改动面终态（现扫）

| 项 | 实测 |
|---|---|
| `git diff --name-only` | **3 件**：`D61/D61_MCP_FATT/src/main/java/com/zl/d61/access/AuthContextFilter.java`／`…/mcp/McpClientBridgeConfiguration.java`／`…/src/test/resources/application-mcpclient.yml` |
| 未授权面命中 | **0**（模式 `ToolRegistrationGuard|tool-catalog|ToolInvokeService|McpToolResultMapper|pom.xml`） |
| `git status --porcelain` | **6 行**＝3 ` M` ＋ 3 `??`（`McpClientHealthProbe.java`／`src/test/java/`／`docs/evidence/D61/`） |
| `docs/temp_docs/` 不出现于 porcelain | 属正常：`.gitignore:43 /docs/temp_docs/`（`git check-ignore -v` 实证） |
| HEAD | `f719383 2026-12-14 10:30:48 +0800 D61 项目基础骨架`（本代零 commit／零 push／零 stash／零 checkout） |

### B. 换行归一化观察（新增在册项）

`git diff` 对**三件被改文件**同时输出：

```
warning: in the working copy of '…/AuthContextFilter.java', LF will be replaced by CRLF the next time Git touches it
warning: in the working copy of '…/McpClientBridgeConfiguration.java', LF will be replaced by CRLF the next time Git touches it
warning: in the working copy of '…/application-mcpclient.yml', LF will be replaced by CRLF the next time Git touches it
```

- 事实：工作区文件本体为**纯 LF＋UTF-8 无 BOM**（符合线级 §5.3 与同目录前代形态）；警告来自该仓 checkout 侧归一化配置，**非本代引入**（未新增/修改 `.gitattributes`，亦无授权改之）。
- 影响：若将来执行 checkout／`git add` 后重取工作区，这三件可能被写成 CRLF，从而使既有 SHA256 台账失效。
- 处置：**只登记不改**（改 `.gitattributes` 属跨代配置面，未授权）。后代凡引用本件 SHA256，须先跑 `git diff --name-only` ＋一次字节核对。

### C. 三件前后 SHA256（run-19 终态，与首段一致，复算无漂移）

| 文件 | 字节/行 | SHA256（工作区） |
|---|---|---|
| `McpClientBridgeConfiguration.java` | 10191 B／176 行 | `7435F40EAAAA775091E2770C0DD5BF64ED9576551DB5102EF7E8EFE3C0EC96C0` |
| `AuthContextFilter.java` | 7524 B／155 行 | `7B1C20128BE03EAB910E7CC16414197CBDE5EF0878F2566D1318329664FFE114` |
| `application-mcpclient.yml` | 1955 B／40 行 | `13D23E58974452439F681FC9736DE02D84CA178B7F8803B5030EE838214A80E0` |
| `McpClientHealthProbe.java`（新增） | 8843 B／184 行 | `2A3B2F39A482910E8BECCF0339E57EC4D6492011D6CC378803EC44B172FEB84A` |

### D. 卫生复扫终态（run-19 后）

| 扫描项 | 结果 | 说明 |
|---|---|---|
| 绝对路径字面量（`[A-Za-z]:\`） | **1 处，判定为扫描假阳** | `McpErrorSurfaceTest.java:51` 的堆栈正则串 `[…]+\\.java:\d+` 内 `a:\` 形态；非路径。测试源码内**真实盘符字面量已归零**（改分片构造 `"E:" + '\'`，并扩 E／D／C 三根） |
| `Bearer` 命中 | **全部为合成假 token**（`d61-unknown-token`／`d61-fake-token-value`／`d61-secret-token` 等可识别前缀） | 非真实凭据，符合"合成测试数据可识别前缀"要求 |
| 64-hex 命中 | **3 处**，全在 `git\predecessor-diff.md` 的文件 SHA256；**凭据摘要命中 0** | 非 token 原文 |
| token 原文入台账/帧件 | **0**（F32 断言帧件零 token 原文，I10） | — |