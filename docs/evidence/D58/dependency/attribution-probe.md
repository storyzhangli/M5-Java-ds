# A3 归因数据面探测（D58-R01 实测，三档定档件）

- 手段：JDK21 单文件 launcher + mysql-connector-j-8.0.31（本地仓既有件，零 pom 动作）；脚本 `docs\temp_docs\D58\probe-A3-attribution.java`，输出 `probe-A3-out.txt`。
- 凭据口径：主 yml L21-22 默认值（root / yml 默认开发密码）——**本探测即任务书 A3「单行 SELECT」授权范围**，只读、零 DDL、零写入。
- 结果逐字：
  - `CONN=OK dbver=9.7.0-commercial`（127.0.0.1:3306/ai_db 可达）
  - `KD_COLS=id,document_id,source_system,source,title,version,status,file_name,content_type,file_size,lifecycle_status,content_hash,content_length,error_code,error_message,created_at,updated_at,tenant_id,dept_id,device_id,`
  - `COL tenant_id/dept_id/device_id/lifecycle_status exists=true`（4/4）
  - `KD_ROWS=18`｜`PROMPT_ROWS=26`
- **定档：档①（列存在且 SELECT 通）**。
- 否证登记：①D57 `verify\not-run.md`「MySQL 1045 实证不通」——实为**空密码场景**；yml 默认密码连库通，真库基线自本代起为「可达」；②F18「版本库 DDL 无列」仍真（schema-knowledge-document.sql 未含四列），本机表属**版本库外漂移**——本代不修 DDL（L1 禁），差异登记入文档；③seed-templates 26 行 vs json 8 枚——运行态权威=DB 表（prompt-wiring.md 第 2 条）。
- 执行路径：D-01 未拍板→默认甲（语料 classpath+档②交付形态、归因三态 fixture 臂可证）；**档①能力如实登记但不升档**（升档=乙/丙，须用户授权真连库臂），与 §14「未答复按甲案执行并终报登记」一致。
