# D59-A3｜双 pom 工作区/index/HEAD 三向对账（2026-12-12 12:32）

| 文件 | 工作区 blob | index blob | HEAD blob | 判定 |
|---|---|---|---|---|
| D59/pom.xml | work-object=04b000b9b691b8add32baf3b4b594514e4bb012c | index=04b000b9b691b8add32baf3b4b594514e4bb012c | HEAD=04b000b9b691b8add32baf3b4b594514e4bb012c | EQ(三向一致) |
| D59/D59_MCP_CI/pom.xml | work-object=a5e71c754d41303da22df62a00546639477bfaf5 | index=a5e71c754d41303da22df62a00546639477bfaf5 | HEAD=a5e71c754d41303da22df62a00546639477bfaf5 | EQ(三向一致) |

- 口径：git hash-object（工作区实算）vs ls-files --stage vs rev-parse HEAD:path；porcelain=0 与之吻合。
- 结论：双 pom 三向一致，无 D57 轮曾出现的 index 漂移。
