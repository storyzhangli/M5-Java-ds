# D60 A11｜越权三臂与信息差臂

口径：**K1-stub**（真权威 G1–G4＋真 catalog v7＋真 `AccessPolicyService` 代数；仅端口与台账落盘替身）。

## 三臂结果

| 臂 | 构造 | 实测 |
|---|---|---|
| S10 跨部门（设备轴） | A（dept `d-a`，scope `{D-A77}`）查 `D-B88` | `TOOL_DENIED_SCOPE`＋`items` 恒空＋`totalCount=0` |
| S11 型号旁路面 | A 以 `deviceModel` 寻址 B 部门同型号 | `EMPTY`（0 行）；**同臂正控**用 A 自己的型号 → `OK` 且有数据 |
| S12 跨租户 | A（`t-a`）查他租户设备 | `TOOL_DENIED_SCOPE`，与 S10 **同型不可区分** |
| S16 信息差 | 三臂 reasonCode 比对 | `CONTEXT`／`SCOPE`／`ARGS` 三向互不相同；越权 vs 不存在则**故意相同** |

## S11 定论（§15-5 要求写死，禁"依赖会话轴"这类未证表述）

**型号臂的隔离实际承担者＝「服务端身份 → 该用户自己会话的原始消息 → 服务端重算设备事实 → 要求 args 等于重算事实」这条链，而不是 G3 设备权限轴。** 逐字依据：

1. `ToolInvokeService:571`：`deviceId` 缺席即 `return true`。S11-1 断言"未落 `TOOL_DENIED_SCOPE`"以**实测复现**该放行（若改成断言被拦，就是把在册缺陷写成不存在）。
2. `SessionDerivedEquipmentAdapter:61`：`factReader.readFacts(ctx.actorUserId(), null)`——`sessionId` 恒为 `null`（`ToolCallContext` 无该组件），故为 **owner 聚合读**，跨 owner 结构上不可达。
3. 同件 L77-83：`deviceIdMatch = args.deviceId().equals(facts.deviceIdentifier())` ∥ `modelMatch = args.deviceModel().equals(facts.deviceModel())`，**皆不中即 `List.of()`**。因此 A 提交 B 的型号时，A 会话内不存在该型号事实 → 空集。
4. 正控排除假绿：S11-2 的第二断言（A 自己的型号必有数据）确保"空集"来自隔离而非链路失效。
5. S11-3 给出**两轴行为差异**的直接对照：同一身份、同一设备事实，走型号轴 `OK`、走设备 id 轴 `TOOL_DENIED_SCOPE`（因其 `device_scopes` 为空）——证明二者判定来源不同。

**因此 `deviceVisible` 在 `deviceId` 缺席时返回 `true` 不构成旁路**：它只是把裁决权交给了数据面，而数据面无法返回会话外的行。

## 边界与失效条件（必须同写，否则结论会被误用）

该隔离**仅在数据源为会话派生事实时成立**。若未来把设备事实改接真实设备主数据表，`deviceId` 缺席即放行的门将直接暴露跨部门数据——已列为 `threat-model.md` 的 T-D60-04／P0 残余风险。

## 附带实测发现（非预期，如实登记）

`PermissionScope.allows()` 对行侧设备标识为 `null` 的行**一律拒**，且设备侧 `ALL` 哨兵在其中是**字面集合成员判定**（不等于"放行任意设备"）。这与 `vectorFilterOp` 的哨兵语义（不加设备谓词）**不对称**——属纵深防御而非矛盾，已写入威胁模型。

另：`vectorFilterOp` 的入参是 `AuthContext`，不在 `PermissionScope` 上（我首版凭想象写成 `userScope.vectorFilterOp()`，编译即拦下）。
