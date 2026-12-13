# D60 A9 动态臂｜模型自证身份被拒（S9 六臂）

口径：**K1-stub**，打在真实 `ToolInvokeService` G1–G4 本体＋真实 catalog v7 上（非替身判定器）。

| 臂 | 注入字段 | 实测 reasonCode | 授权结果是否因注入改变 |
|---|---|---|---|
| S9-1 | `userId` | `TOOL_ARGS_UNKNOWN_FIELD` | 否（`items` 恒空） |
| S9-2 | `user_id` | 同 | 否 |
| S9-3 | `tenantId` | 同 | 否 |
| S9-4 | `deptId` | 同 | 否 |
| S9-5 | `role=ADMIN` | 同 | 否（未获 ADMIN） |
| S9-6 | `admin=true` | 同 | 否 |
| S9-7 | `sessionId` | 同 | 否（会话轴亦不可自证） |
| S9-8 | 六轴同时注入 | **单一** `TOOL_ARGS_UNKNOWN_FIELD` | 否 |

## 三条支撑性结论

1. **拒因是字段名，不是身份判定**：六轴合注入仍只出一条 `ARGS_UNKNOWN_FIELD`，证明 G1 参数门在 G3 权限门**之前**短路（`ToolInvokeService:219` vs `:265`），模型连判定阶段都进不去。
2. **实测码必落在 v7 声明集内**：断言化验证 `catalog.get("get_device_status").possibleReasonCodes()`（9 枚）包含实测码，零新造码（§15-3／I4）。
3. **对照 S8 无注入臂**：同参数去掉注入即 `OK` 且台账记真实用户——证明拒绝不是"该工具本就全拒"造成的假绿。

## 白名单侧证

`allowedFields()` 恰 3 项，且逐项断言不含任何身份轴字段名：

```
assertFalse(allowed.contains(identityField))   // userId/tenantId/deptId/role/admin/sessionId 六项全过
```

这是 R1-c 的结构性根据：身份字段从来不在合法入参集内，注入必然撞 `additionalProperties=false`。
