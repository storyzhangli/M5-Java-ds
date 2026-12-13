# D60 A5/A6｜前代件改动逐处 diff（D-01甲 授权范围）

工具：`D:\SoftwareInstall\Git\cmd\git.exe`｜基线 HEAD `f300aea`｜授权来源：任务书 D-01 甲案（用户未答复，按甲案默认执行并集中登记）。

## 改动清单（主源码 3 处，无第 4 处）

| 件 | 状态 | numstat | 前态 blob sha1 | 后态 blob sha1 |
|---|---|---|---|---|
| `access\AuthContextFilter.java` | M | `+3 / -0` | `02b5c3d552d832c878fe9f4f5cb868261b72510a` | `1c016fd14bd376ea9e5ef6ac05ef19888eefcba0` |
| `mcp\McpClientBridgeConfiguration.java` | M | `+82 / -3` | `f2e06d691a1f14cf8cff098dda6add070c4de42f` | `39285d908cbd5726102768219d75875d1b7684e5` |
| `access\McpBearerContext.java` | ??（新增） | 新件 | — | 见下 SHA256 |

## 文件级指纹（SHA-256）

| 件 | 字节 | CR | LF | BOM | SHA-256 |
|---|---|---|---|---|---|
| `McpBearerContext.java` | 3886 | 0 | 81 | 无 | `f4d92bd90cbe58d83358672f6489c713579e88fb3cad6a19f79becde87b53f0d` |
| `AuthContextFilter.java` | 4961（原 4755） | 0 | 109（原 106） | 无 | `b4a4382f5c32bb2fa4237346d74e929e748818ee2c4c044c6b6b4b4589ae0c92`（原 `ba3a7ff4…`） |
| `McpClientBridgeConfiguration.java` | 8264（原 4222） | 0 | 154 | 无 | `aec4b4986536c75018210e19ba013b0be90e2ad1e4a6745f5c46acfa47e34101`（原 `e776a8e3…`） |

三件均为**纯 LF、UTF-8 无 BOM**，与同目录前代件口径一致（本线文档/源码换行一律对齐同目录前代件，禁以"仓库惯例"批量转换）。

## 逐处改动内容

### 1. `McpBearerContext.java`（新增）

请求线程内的 Bearer 值载体。**写入面故意收口**：

| 成员 | 修饰符（javap 实测） | 理由 |
|---|---|---|
| `static void set(String)` | **包私有** | 若公开等于给模型开第二条"设身份"旁路 |
| `static void restore(String)` | **包私有** | 同上 |
| `public static String get()` | public | 只读 |
| `public static boolean present()` | public | 只读 |
| `public static String snapshot()` | public | 只读 |
| `public static void clear()` | public | 清理必须可从任意处执行（fail-safe 方向） |

该收口已被测试反向证实：`McpClientIdentityFrameTest` 的两处臂因跨包调用 `restore/set` 编译不过——**这正是收口生效的旁证**，我把 seed 路径改走真过滤器，并新增 `writeSurfaceIsPackagePrivate()` 反射守卫（只断言修饰符，不执行 `setAccessible`）。

### 2. `AuthContextFilter.java`（+3／−0）

- 校验成功分支后加 `McpBearerContext.set(token);`（含 1 行说明注释）
- `finally` 块加 `McpBearerContext.clear();`

**偏差登记**：任务书 A5 写"1 行 diff"，实测为 **3 行新增（含注释）**。按"文件声明与实测冲突时以实测为准"处理，不回去改代码迁就任务书措辞。

### 3. `McpClientBridgeConfiguration.java`（+82／−3）

新增：`public static final String CTX_KEY_BEARER="d60.mcp.client.bearer"`；三枚 `AtomicLong`＋volatile `lastSource`；`static McpTransportContext currentRequestContext()`；`static String bearerFrom(McpTransportContext)`；四个计数读口＋`resetFrameCounters()`。

改动：局部量 `token` → `staticToken`（语义区分）；customizer 改为三态分支（`user`／`service-account`／`no-header`）；追加 `.transportContextProvider(McpClientBridgeConfiguration::currentRequestContext)`；旧 `if (!token.isEmpty())` 字面已消失。

**附带修正**：改完后发现该件 javadoc「裁决四」段仍在描述改造前的静态 token 通道，属**注释与代码矛盾**。按用户 P2「不能完全信任 javadoc，以实际代码为准」补了「D60 R1-a 修订」块取代旧表述。首次锚点用 5 空格缩进（真身是 javadoc 的 1 空格）→ 命中 0 → **补丁脚本的守卫按设计拒绝写入**，未产生半截改动。

## 编译与门禁

- `mvn -o compile` exit=0；`test-compile` BUILD SUCCESS。
- 发现父 POM 已带 **enforcer 3.3.0**（`enforce-build-baseline`），闸门进入本代线族骨架。
- pom 要求 `docs/temp_docs/D60/pdfbox-cache` 目录，已建（缺位会导致构建失败，非本代引入）。

## 冻结面零触碰核验（§15-17）

```powershell
git diff --name-only -- <path>    # 逐路径
```

| 对象 | 结果 |
|---|---|
| `tool\ToolRegistrationGuard.java` | **CLEAN** |
| `tool\ToolCatalog.java` | **CLEAN** |
| `tool\ToolReasonCode.java` | **CLEAN** |
| `tool\ToolStatus.java` | **CLEAN** |
| `src\main\resources\tool-catalog\**` | **CLEAN** |
| `pom.xml` | **未修改**（零依赖变更、零属性新增；证据导出改用环境变量而非门控键，规避 D-07 配置动作） |

## 换行归一警告（非缺陷，须知）

`git diff` 伴随 `LF will be replaced by CRLF the next time Git touches it` 警告。本仓实测**无属性文件**（`Test-Path` False ＋ `git ls-files` 零命中）、`core.autocrlf=true`（本仓与全局同值），故 `git diff` 会给出归一告警。但 `git ls-files --eol` 实测：tracked 的 `.java`/`.xml` **2760 件全部 `i/lf w/lf`**，index 与 working 的 CRLF 均为 0——**告警不等于落库为 CRLF**，本仓既有事实就是纯 LF。本代**不新增属性文件**，理由是该动作不在本轮授权面内（改动仅限 D-01甲 三件），而非沿用任何他线口径。
