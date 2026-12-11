# A4 Prompt bean 装配点核对（D58-R01 实测，推翻两处在册口径）

1. **`InMemoryPromptTemplateRepository` = `@Deprecated` 且不注册为 Spring bean**（类注释原文：「D15_PLUS 起权威存储迁移至 MySQL（MybatisPromptTemplateRepository）……本类不再注册为 Spring Bean……禁止在新代码中注入使用」）。
   → 否证任务书 F16/C21「由配置件装配」——**无任何配置件装配它**（全仓 grep 仅命中自身）；死路 15 的警示在装配细节上为真且更严重。
2. 运行态权威链（prompt 包内无条件组件扫描）：
   - `MybatisPromptTemplateRepository` @Repository（prompt\po\）→ 依赖 PromptTemplateMapper → **依赖 DataSource/真库**；
   - `PromptTemplateService` @Service，ctor=(repository, validator, versionService) 全 public 可测侧直构；
   - `PromptSeedInitializer` @Component implements ApplicationRunner（@Transactional 写库，seed-templates.json 为其输入而非运行时读源）；
   - `PromptTemplateValidator`/`PromptTemplateVersionInitializer` @Component；`PromptTemplateVersionService` @Service。
3. 结论（本代设计约束）：
   - Prompt handler 注入 `ObjectProvider<PromptTemplateService>`（恒在装配，但**运行态读路径触库**）；
   - 单元测试=直构 `PromptTemplateService`（fixture `PromptTemplateRepository` 4 方法实现，零 DB）——I6 单点权威不破坏（仍走真 service.render/resolveEnabledRoleTemplate）；
   - boot 端到端 prompts/get 若执行即属「真连库」（L1）→ 本代登记 NOT RUN，解锁条件=用户授权连库臂（D58/R59 候选）。
4. `resolveEnabledRoleTemplate` 闸链（逐字 L153-166）：scene ∈ CHAT_ROLE_SCENES（8 枚全量在册，含设备两枚）→ findAllActive 取 scene 匹配 → status==ENABLED 否则抛 IAE；`render`（L176+）**自带**未声明键拒绝（「传入了模板未声明的变量: 」+key）/required 无默认值拒绝/defaultValue 兜底——本代件 4 预过滤为此纪律的**前置稳定词层**，非第二权威（不做替换渲染）。
5. seed `equipment_technical_engineer` 实测：description=「制造业设备技术工程师角色：整理故障现象、识别信息缺口和可能排查方向，只生成候选判断，不替代现场确认。」；content.Length=510（F15 一致）；3 变量全 required=False 且各有 defaultValue（§6.2 一致）→「缺必填」负例按任务书改用未声明键+arguments=null 两臂。
