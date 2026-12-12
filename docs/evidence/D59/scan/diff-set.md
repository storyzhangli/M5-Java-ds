# D59-A2｜tracked vs worktree 差集（F30/U08 结案）

- 计数：tracked(D59)=487；worktree=489；差 2 件（tracked 少于 worktree）。
- 差集逐件与 gitignore 判定（git check-ignore -v）：

| worktree 未入库件 | 命中规则 |
|---|---|
| D59/D59_MCP_CI/docs/temp_docs/D59/tool-exec-record.jsonl | .gitignore:82 `D*/D*/docs/temp_docs/` |
| D59/D59_MCP_CI/docs/temp_docs/D59/tool-ledger.jsonl | .gitignore:82 同上 |

- 反向差集（tracked 不在 worktree）= 0 件。
- 结论：差 2 件全部为 gitignore 命中的账本副产物（骨架制定轮 test profile 实跑所生，ledger-path 指模块内 docs/temp_docs/D59/，见 F13），非丢失。判定 PASS，推定排除。
