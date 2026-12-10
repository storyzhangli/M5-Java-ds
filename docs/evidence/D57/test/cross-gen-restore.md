# D57 cross-gen-restore（A15 × I12 规程四段）

## 段1 跑前清单

- 前代测试区文件全为 tracked（HEAD b9df0ee 内），本代跑测对 D55/D56 源码零写入。
- R1-b 四件前态 SHA（2026-12-10 16:1x）：
  - EquipmentQueryPort.java a0155c523887da4ab50a366075c0c1d76e0d350233fe6c52634dfe457c5dd797
  - SessionDerivedEquipmentAdapter.java 76bf70529348ed406aec531b6a746eae2dc1f7cf9c4e473d3ee348e5f8831d51
  - HistorySessionEquipmentFactReader.java a4c2aeff7064c60a3c41201986a2d878639fd4556cc9949f7bbc200eab8bb2d1
  - EquipmentInformationExtractor.java dad4392e57e63248f795225909370738ef51dffff577c228c65633698c4df25b

## 段2 执行

- run15：D56 全量 `-pl D56_MIOLMS` → exit=0，**57 例（Skipped 6=子进程门控臂，前代口径原样继承）**（mvn-crossgen-d56-run15.log）。
- run16：D55 守卫 `-Dtest=McpBoundaryGuardTest,MountSetGuardTest` → exit=0，**76 例全绿**（=42 边界+34 挂载集；比在册「34 例」口径多出 McpBoundaryGuardTest 42 例，按实登记）。

## 段3 跑后漂移与还原

- 漂移：**docs/evidence/D56/demo/*.jsonl 7 件 M**——D56 测试自身运行期重写证据帧（I9 红线场景，正是 I12「跑后还原」条款对象）。
- 还原：`git checkout -- docs/evidence/D56/` → exit=0，7 件回退。
- 复验：porcelain 16→**10 条，全部为本代自产**（3 M：LocalStatusTool/application.yml/application-tool.yml + 7 ??：本代主码 4 件+test 树+evidence\D57）；D55/D56 区 porcelain=0。
- 零 git add / commit / push（终态由用户处置，任务书硬约束）。

## 段4 R1-b 后态

- 四件后态 SHA 与段1 逐字一致（跨代跑+boot 全程零触碰）。
