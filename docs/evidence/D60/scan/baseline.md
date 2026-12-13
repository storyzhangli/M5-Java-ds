# D60 A1｜基线复测与 F 表对账

现扫时间 2026-12-13｜工具 `D:\SoftwareInstall\Git\cmd\git.exe`（PATH 内无 git）｜只读，零写操作。

| 项 | 本代实测 | F 锚 | 对账 |
|---|---|---|---|
| 分支 | `master` | F01 | 一致 |
| HEAD | `f300aea 2026-12-13 14:28:09 +0800 D60 项目基础骨架` | F01 | 一致 |
| porcelain（复测前） | `0` | F02 | 一致 |
| tracked 文件数 | `3117` | F03 | 一致 |
| main java | `452` | F02 | 一致 |
| test java（复测前） | `0` | F03 | 一致（本代新增 5 件后为 5，见状态件） |
| main 内 `@Test` | `0` | F02 | 一致（无"主源码夹测试"形态） |
| main resources | `30` | F04 | 一致 |
| test resources | `6` | F04 | 一致（`application-{draft1522,e2e1213,experiment1123,mcpclient1451,test1336,tool3088}.yml`） |
| `target` 目录 | 复测前不存在 | — | **U10 结案** |

近 6 次提交（log-6）：`f300aea D60骨架`／`93f7cca D59文档归档整理`／`c3b577c D59项目迭代`／`1b645fa D59骨架`／`2bdb12e D58迭代`／`6c087e4 D58骨架`。

## 口径

数字全部由命令现算，未照抄任务书 F 表；F01/F02/F03/F36 逐条比对后无漂移，故本代**不产生 Δ 登记项**。

## 顺带结案

- U10：`target` 当时确不存在（任务书留问）。
- F36 日志件：`logs\D60\D60-access.log` = **12122 B／52 行**／mtime `2026-12-13 12:52:30`，与在册一致无漂移。**注意**：字节数须用 `[IO.File]::ReadAllBytes().Length`，我首用字符串 `.Length` 得 11314（字符数），差点误报漂移。
