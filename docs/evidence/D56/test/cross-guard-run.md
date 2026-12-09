# D56 A15 跨守卫回归（D55 McpBoundaryGuardTest 单件）四段证据

## 段1 跑前 porcelain 基线（git status --porcelain，M5-Java-ds 仓，HEAD eaf7da1）：
 M D56/D56_MIOLMS/pom.xml
 M D56/D56_MIOLMS/src/main/resources/application.yml
?? D56/D56_MIOLMS/src/main/java/com/zl/d56/mcp/
?? D56/D56_MIOLMS/src/test/java/
?? docs/evidence/D56/
→ D55 区零漂移（跑前基线=本代 D56 交付件 5 条）。

## 段2 执行：cd D55 && mvn -o -pl D55_MCP_PAVB test -Dtest=McpBoundaryGuardTest → exit=0
实测（surefire 逐字）：Tests run: 34, Failures: 0, Errors: 0, Skipped: 0（logs/D56/mvn-crossguard-A15.log）
注：任务书 summary 记忆"35 方法"，实跑计数 34（含 @Test 方法+参数化展开后 surefire 口径）——按实物登记。

## 段3 跑后 porcelain：与段1 完全同集（D55 区改动件数=0）→ 逐件 SHA 清单为空集（无被刷件）。
落件：test/cross-guard-run-shas-before-restore.txt（空集声明件）。

## 段4 checkout 还原：NO-OP（无漂移可还原）；还原后 diff=0 天然成立。

结论：前代守卫 34 例全绿且 D55 tracked 证据件零被刷——"D56 未击穿 D55 守卫"成立（A15 判据 §15-12 满足，含四段）。
