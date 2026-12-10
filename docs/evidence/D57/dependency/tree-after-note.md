# D57 tree-after 声明（A20）

- 本代零 pom 动作（裁决一零新增依赖成立：A5 实测 servlet-api 经 tomcat-embed-core:10.1.55 compile 面传递在位），
  §11「补 jakarta.servlet-api」触发条件未满足→未触发。
- 证据：porcelain 清单零 pom 条目（git/porcelain-final.txt）；工作区双 pom 与 HEAD blob 逐字节一致（scan/baseline.md A2 件复扫值 9066/14319 不变）。
- 故 **dependency:tree 前态件（logs/D57/mvn-tree-before-02.log，20752B）即后态权威**，不另跑（mvn 软上限已满）。
- 后态要点复述：mcp-core:0.18.3 + spring-ai-autoconfigure-mcp-server-common:1.1.8 双在册；webmvc 系两枚仍 DIR_ABSENT（本代未触碰不新增）；spring-webmvc:6.2.x 经 boot starter-web 在 compile 面（Servlet 注册依赖）。
