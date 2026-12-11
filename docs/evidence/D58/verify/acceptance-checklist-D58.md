# D58-R01｜§15 二十项验收清单（终判）

| # | 验收项 | 判定 | 证据位点 |
|---|--------|------|---------|
| 1 | 主码四件落位且 compile SUCCESS | PASS | src/main/java/com/zl/d58/mcp 四件；mvn-run-02 |
| 2 | 资源面白名单逐字（3+8+1，禁路径映射） | PASS | 件1；b 族 14 例；l05 静态轨 |
| 3 | Prompt 面恰 1 枚+声明集=实体+dv 兜底 | PASS | q/n 族 13 例（帧级） |
| 4 | 同形拒绝 I8（码/文/data 逐字段） | PASS | p01-p04 实测（"Resource not found"逐字钉死） |
| 5 | 归因三态+guard fail-closed | PASS | p05-p08 |
| 6 | 工具面不扩（tools/list 恰 1+面正交） | PASS | t01-t06 |
| 7 | yml 七键落位（缺省全关）+SnakeYAML 路径断言 | PASS | e08；yml 521 行 |
| 8 | 三键闸真值表（切片容器） | PASS | e 族 8 例（e04 修正=显式开启制） |
| 9 | 测试族从零建 11+1 类 92 例全绿 | PASS | surefire-matrix（run-10/12/13） |
| 10 | 子进程臂双口径（门控） | PASS | run-12 92G / run-13 86G+6S |
| 11 | 帧卫生：RTE 零 message+堆栈零入帧 | PASS | r 族/n07/p07/frames 断言 |
| 12 | 泄漏静态审计八轨 | PASS | l 族 8 例（夹具自反串已拼接化） |
| 13 | boot 双臂冒烟（关态信封/开态三面装配+hello 200） | PASS（HTTP 会话链例外） | run-16/17；startup 三件；S137 挂下代 |
| 14 | 跨代回归（D56+D57 全绿） | PASS | run-14 57(51G+6S)/run-15 55G；D56 demo 漂移已复原 |
| 15 | hash-before/after 18 件零漂移 | PASS | verify/hash-after.md（drift=0） |
| 16 | 零 commit/零 add/零 DDL/锚未动 | PASS | git-final.md（HEAD=6c087e4；porcelain=8 全本代） |
| 17 | 证据目录面全落 | PASS | scan/dependency/demo/audit(=startup 探针并入)/git/startup/test/verify/iteration_records/adr（contract 面零新增，见下注记） |
| 18 | 双文档+ADR+state+待裁册 | PASS | proj_docs/D58 两件；adr 一件；iteration_records/state_R01；verify/adjudication-pending |
| 19 | LF 无 BOM 全量核验 | PASS | 收口脚本现扫（本件尾注） |
| 20 | 预算两级制登记（mvn 19 超 7 登记） | PASS | state §五 |

## 卫生与计数（收口现扫）

- 交付文本逐件字节级扫描（主码+test 树+双文档+证据全量）：结果见迭代汇报——CRLF/BOM 违例数以现扫输出为准登记。
- 契约面注记：本代 contract 零新增（catalog module 单行修正含于 catalog 件本体；matrix/schema 六件未触；c01-c06 一致性断言在册）。
- temp_docs：零删除；探针件（ProbeA6*/cp*.txt/opts.txt/probeb-classes）全留。
- 副产物：logs/D58/D58-access.log（boot append 实证）+ 模块 logs/D58/subprocess-stderr.log（子进程日志接管）。

## NOT RUN（如实）

- 真实语料 maxChars 截断臂（fixture 短语料未覆盖截断路径；挂 D59）。
- HTTP streamable 会话级端到端（S137 根因未修，非本代任务边界）。
