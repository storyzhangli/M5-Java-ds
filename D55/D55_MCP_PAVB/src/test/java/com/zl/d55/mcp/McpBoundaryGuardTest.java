package com.zl.d55.mcp;

import com.zl.d55.tool.callback.CatalogToolCallbackProvider;
import com.zl.d55.tool.config.ToolCallbackConfiguration;
import com.zl.d55.tool.config.ToolRegistrationGuard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D55 常驻边界守卫（T-M1 ~ T-M6）。
 *
 * <p>本类是「MCP 只作对照、不接入」这条裁决的<b>可执行形态</b>：它不测 MCP 行为，
 * 只测边界是否完好。判据全部锚在本轮实测值上（见
 * {@code docs/evidence/D55/scan/baseline.md}），因此每条断言都是「实测 → 锁死」，
 * 而不是先写理想再倒推。</p>
 *
 * <p>关键前提（与任务书 F05/I1 的表述不同，以实测为准）：MCP Java SDK
 * {@code mcp-core:0.18.3} 与 {@code mcp-json-jackson2:0.18.3} <b>已经</b>经
 * {@code spring-ai-client-chat:1.1.8} 传递进入 compile classpath。故本类守护的
 * 不变量被拆成四条，分别由 T-M1/T-M3 覆盖：</p>
 * <ol>
 * <li>零 {@code org.springframework.ai:*-mcp-*} 构件（starter / autoconfigure）；</li>
 * <li>零 MCP 自动装配在路（装配件类不可加载）；</li>
 * <li>零 MCP 代码引用（主源码与测试源码词面 0）；</li>
 * <li>SDK 的 {@code McpSchema} 已在 classpath —— 这是「只差装配件」的实证，
 * 必须显式钉住，不得当作失败。</li>
 * </ol>
 *
 * <p>路径一律由 {@link #repoRoot()} 自 {@code user.dir} 上溯定位，
 * 禁出现任何仓外绝对路径（本代已登记一条同类缺陷 D55-DEF-01，见 T-M6）。</p>
 */
@DisplayName("D55 MCP 边界与版本守卫（T-M1~T-M6）")
class McpBoundaryGuardTest {

    /** 本仓唯一允许的仓名，用于「他仓路径」扫描。 */
    private static final String REPO_DIR_NAME = "M5-Java-ds";

    /** 他仓目录名（出现即为跨仓污染）。 */
    private static final List<String> FOREIGN_REPO = List.of("M3-Java-ds", "M4-Java-ds");

    /** 骨架模块目录名（含大写 MCP，属合法标识，禁词扫描须避开大小写误伤）。 */
    private static final String MODULE_DIR = "D55/D55_MCP_PAVB";

    /** 本类自身：断言里必然出现 mcp 词面，须排除。 */
    private static final String SELF = "McpBoundaryGuardTest.java";

    /** 任务书 §12 允许的引用域名（本代不联网，文档内 URL 只允许这些）。 */
    private static final List<String> ALLOWED_URL_HOSTS = List.of(
            "docs.spring.io",
            "repo.maven.apache.org");

    /** SDK 0.18.3 实装的协议版本字面值（javap 实测，四枚且仅四枚）。 */
    private static final Set<String> SDK_PROTOCOL_VERSIONS = new TreeSet<>(List.of(
            "2024-11-05", "2025-03-26", "2025-06-18", "2025-11-25"));

    /** 本代交付文档的绝对路径基准与必备件。 */
    private static final List<String> REQUIRED_DELIVERABLES = List.of(
            "docs/proj_docs/D55",
            "docs/evidence/D55/scan",
            "docs/evidence/D55/dependency",
            "docs/evidence/D55/adr",
            "docs/evidence/D55/test",
            "docs/evidence/D55/startup",
            "docs/evidence/D55/verify",
            "docs/evidence/D55/git",
            "docs/evidence/D55/iteration_records");

    // ---------------------------------------------------------------- 定位辅助

    /** 自 {@code user.dir}（surefire 下为模块目录）上溯到含 {@code .git} 的仓根。 */
    private static Path repoRoot() {
        Path cursor = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int hop = 0; hop < 8 && cursor != null; hop++) {
            if (Files.isDirectory(cursor.resolve(".git"))) {
                return cursor;
            }
            cursor = cursor.getParent();
        }
        throw new IllegalStateException("未能自 user.dir 上溯定位仓根");
    }

    private static Path module() {
        return repoRoot().resolve(MODULE_DIR);
    }

    private static List<Path> javaSourcesUnder(Path root) {
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path p) {
        try {
            return Files.readString(p, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("读取失败: " + p, e);
        }
    }

    /** 词面命中所在行（排除本类，避免自指）。 */
    private static List<String> wordHits(List<Path> files, String word) {
        List<String> hits = new ArrayList<>();
        for (Path f : files) {
            if (f.getFileName().toString().equals(SELF)) {
                continue;
            }
            String[] lines = read(f).split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].contains(word)) {
                    hits.add(repoRoot().relativize(f) + ":" + (i + 1) + " => " + lines[i].trim());
                }
            }
        }
        return hits;
    }

    /**
     * 只扫本代自撰交付件。{@code docs/temp_docs/D55} 里含用户提供的任务书原文
     * （其中出现「1.1.x/2.x」等外部口径字样），纳入扫描会造成假阴/假阳，故排除。
     */
    private static List<Path> deliverableMarkdowns() {
        List<Path> out = new ArrayList<>();
        for (String d : List.of("docs/proj_docs/D55", "docs/evidence/D55")) {
            Path base = repoRoot().resolve(d);
            if (!Files.isDirectory(base)) {
                continue;
            }
            try (Stream<Path> s = Files.walk(base)) {
                s.filter(p -> p.toString().endsWith(".md")).forEach(out::add);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return out;
    }

    private static String sha256(Path p) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(Files.readAllBytes(p));
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        } catch (IOException e) {
            throw new UncheckedIOException("摘要计算失败: " + p, e);
        }
    }

    // ---------------------------------------------------------------- T-M1 代码与配置边界

    @Test
    @DisplayName("T-M1⓪ 正向桩（防扫描器空转）：同一套扫描 machinery 必须能命中已知词")
    void tM1_positiveControlProvesScannerIsNotIdle() {
        Path testRoot = module().resolve("src/test/java");
        List<Path> files = javaSourcesUnder(testRoot);
        assertFalse(files.isEmpty(), "文件枚举本身失效，后续所有零命中断言均不可信");

        // ① 词面扫描必须能捞到必然存在的词
        List<String> must = wordHits(files, "DisplayName");
        assertTrue(must.size() >= 10, "词面扫描器空转：DisplayName 命中仅 " + must.size() + " 条");

        // ② 他仓路径正则必须能命中构造样本（同一 Pattern 亦用于 T-M6③ 的零命中断言）
        var probe = java.util.regex.Pattern
                .compile("\"[^\"]*(?:" + String.join("|", FOREIGN_REPO) + ")[^\"]*\"");
        assertTrue(probe.matcher("Path.of(\"E:/x/AI-Learning-two-lp/M4-Java-ds/logs\")").find(),
                "跨仓路径探测式失效，T-M6③ 的零命中不可信");
        assertFalse(probe.matcher("// 注释里提一句 M4-Java-ds 而无引号").find(),
                "探测式把注释也算违规，口径过宽");

        // ③ 主源码词面扫描的枚举面必须非空且包含已知类文件（防根路径拼错致全盘空扫）
        List<Path> mains = javaSourcesUnder(module().resolve("src/main/java"));
        assertTrue(mains.size() >= 400, "主源码枚举仅 " + mains.size() + " 件，与基线 440 不符");
        assertTrue(mains.stream().anyMatch(p -> p.getFileName().toString().equals("ToolInvokeService.java")),
                "主源码枚举不含已知件，扫描根路径有误");
    }

    @Test
    @DisplayName("T-M1① 主源码 MCP 词面必须为 0（含注释与字符串）")
    void tM1_mainSourcesCarryNoMcpWord() {
        Path root = module().resolve("src/main/java");
        List<Path> files = javaSourcesUnder(root);
        assertFalse(files.isEmpty(), "主源码枚举为空，扫描口径不可信");
        for (String word : List.of("mcp", "Mcp", "MCP", "modelcontextprotocol")) {
            List<String> hits = wordHits(files, word);
            // 大写 MCP 允许出现在类名/注释中的骨架标识，主源码应全零
            assertTrue(hits.isEmpty(), "主源码出现 " + word + " 词面: " + hits);
        }
    }

    @Test
    @DisplayName("T-M1② 测试源码 MCP 词面必须为 0（本守卫类除外，且须证明只有它在写）")
    void tM1_testSourcesCarryNoMcpWordExceptThisGuard() {
        Path root = module().resolve("src/test/java");
        List<Path> files = javaSourcesUnder(root);
        assertFalse(files.isEmpty(), "测试源码枚举为空，扫描口径不可信");
        for (String word : List.of("mcp", "Mcp", "modelcontextprotocol")) {
            List<String> hits = wordHits(files, word);
            for (String hit : hits) {
                assertTrue(hit.startsWith("D55/D55_MCP_PAVB/src/test/java/com/zl/d55/mcp/"),
                        "非守卫测试件出现 " + word + " 词面: " + hit);
            }
        }
    }

    @Test
    @DisplayName("T-M1③ application.yml 不得出现任何 mcp 键位（含 spring.ai.mcp.*）")
    void tM1_applicationYmlHasNoMcpKeys() {
        String yml = read(module().resolve("src/main/resources/application.yml"));
        for (String word : List.of("mcp", "Mcp", "MCP")) {
            assertFalse(yml.contains(word), "yml 出现 " + word + " 词面，MCP 配置面已被打开");
        }
        // 正样本：yml 确实在被读，且关键工具开关仍在
        assertTrue(yml.contains("app.tool.throw-exception-on-error") || yml.contains("throw-exception-on-error"),
                "yml 锚点缺失，疑读错文件");
    }

    @Test
    @DisplayName("T-M1④ 两级 pom 不得引入 spring-ai 的 mcp starter 坐标")
    void tM1_pomsDeclareNoSpringAiMcpStarter() {
        String parent = read(repoRoot().resolve("D55/pom.xml"));
        String child = read(module().resolve("pom.xml"));
        for (String pom : List.of(parent, child)) {
            assertFalse(pom.contains("spring-ai-starter-mcp"), "pom 引入 MCP starter");
            assertFalse(pom.contains("spring-ai-mcp"), "pom 引入 spring-ai-mcp");
            assertFalse(pom.contains("io.modelcontextprotocol"),
                    "pom 显式声明 MCP SDK 坐标（当前只允许经 spring-ai 传递，禁直挂）");
        }
        // 正样本：两级 pom 确实可读且含 Spring AI 依赖
        assertTrue(child.contains("spring-ai-starter-model-deepseek"), "子 pom 锚点缺失");
    }

    @Test
    @DisplayName("T-M1⑤ yml 必须把工具失败上抛打开，且默认零工具面对模型")
    void tM1_ymlKeepsToolFailureAndModelFacingDefaults() {
        String yml = read(module().resolve("src/main/resources/application.yml"));
        assertTrue(yml.contains("throw-exception-on-error: true"),
                "spring.ai.tools.throw-exception-on-error 未置 true，失败将被静默降级");
        assertTrue(yml.contains("model-facing: ${APP_TOOL_MODEL_FACING:false}"),
                "app.tool.model-facing 默认值不再是 false，工具面已默认对模型开放");
        assertTrue(yml.contains("max-attempts: ${APP_TOOL_MAX_ATTEMPTS:1}"),
                "工具轨 max-attempts 默认值不再是 1");
    }

    @Test
    @DisplayName("T-M1⑥ 守卫必须仍在装配链上（第六方，非仅测试）")
    void tM1_guardStillWiredIntoConfiguration() {
        String cfg = read(module().resolve("src/main/java/com/zl/d55/tool/config/ToolCallbackConfiguration.java"));
        assertTrue(cfg.contains("ToolRegistrationGuard"), "装配类不再引用守卫");
        String guard = read(module().resolve("src/main/java/com/zl/d55/tool/config/ToolRegistrationGuard.java"));
        assertTrue(guard.contains("tool_model_facing_mount"), "守卫挂载日志标记丢失");
        assertTrue(guard.contains("public static void verifyMount"), "守卫公开校验入口丢失（G-05 取证依赖它）");
    }

    // ---------------------------------------------------------------- T-M2 引用与文档形态

    @Test
    @DisplayName("T-M2⓪ 正向桩：URL 切词与 2.x 字样探测必须能命中构造样本")
    void tM2_positiveControlProvesDocScannersWork() {
        // 与 tM2_deliverableUrlsStayInWhitelist 完全同款的切词逻辑，喂一个已知越界 URL
        String sample = "详见 https://example.org/spring-ai 与 https://docs.spring.io/x/y.html";
        List<String> found = new ArrayList<>();
        for (String token : sample.split("[\\s,()\\[\\]\"'<>]+")) {
            if (!token.startsWith("http://") && !token.startsWith("https://")) {
                continue;
            }
            String host = token.replaceFirst("^https?://", "").split("/")[0];
            if (ALLOWED_URL_HOSTS.stream().noneMatch(host::equals)) {
                found.add(token);
            }
        }
        assertEquals(List.of("https://example.org/spring-ai"), found,
                "URL 白名单探测失效，白名单断言不可信");

        // 2.x 断言探测：命中一条、豁免一条规则陈述行
        List<String> bad = new ArrayList<>();
        for (String line : List.of("本仓使用 Spring AI 2.0 起步。",
                "出现 Spring AI 2.0 字样即红，此为禁令原文。")) {
            if (line.contains("禁") || line.contains("即红")) {
                continue;
            }
            for (String word : List.of("Spring AI 2.0", "spring-ai 2.", "Spring AI 1.2",
                    "升级到 Spring AI 2")) {
                if (line.contains(word)) {
                    bad.add(word);
                }
            }
        }
        assertEquals(List.of("Spring AI 2.0"), bad, "2.x 探测或其豁免逻辑失效");
    }

    @Test
    @DisplayName("T-M2① 交付文档内 URL 域名必须全在白名单内")
    void tM2_deliverableUrlsStayInWhitelist() {
        List<Path> docs = deliverableMarkdowns();
        assertFalse(docs.isEmpty(), "D55 交付文档尚未产出");
        List<String> bad = new ArrayList<>();
        for (Path md : docs) {
            for (String token : read(md).split("[\\s,()\\[\\]\"'<>]+")) {
                if (!token.startsWith("http://") && !token.startsWith("https://")) {
                    continue;
                }
                String host = token.replaceFirst("^https?://", "").split("/")[0];
                if (ALLOWED_URL_HOSTS.stream().noneMatch(host::equals)) {
                    bad.add(repoRoot().relativize(md) + " => " + token);
                }
            }
        }
        assertTrue(bad.isEmpty(), "出现白名单外 URL: " + bad);
    }

    @Test
    @DisplayName("T-M2② 交付文档禁把 2.x 版本口径写成本仓事实（禁令原文自身不计入）")
    void tM2_deliverablesMustNotAssertSpringAi2x() {
        List<String> bad = new ArrayList<>();
        for (Path md : deliverableMarkdowns()) {
            String[] lines = read(md).split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i];
                // 本条禁的是「把 2.x 当本仓事实来断言」；
                // 而「禁止出现某字样」这类规则陈述行本身必然要写出被禁字样，须豁免，
                // 否则守卫会拦住它自己的说明文档（本轮首跑即由此误红一次）。
                if (line.contains("禁") || line.contains("不得") || line.contains("即红")
                        || line.contains("须改") || line.contains("豁免")) {
                    continue;
                }
                for (String word : List.of("Spring AI 2.0", "spring-ai 2.", "Spring AI 1.2",
                        "升级到 Spring AI 2")) {
                    if (line.contains(word)) {
                        bad.add(repoRoot().relativize(md) + ":" + (i + 1) + " => " + word);
                    }
                }
            }
        }
        assertTrue(bad.isEmpty(), "文档把高主版本口径写成本仓事实: " + bad);
    }

    @Test
    @DisplayName("T-M2③ 边界对照表每行必须落「本仓落点」或显式写「本仓无此物」（限本节）")
    void tM2_boundaryTableEveryRowHasThisRepoAnchor() {
        Path doc = repoRoot().resolve("docs/proj_docs/D55/D55-01_MCP协议与版本边界核验.md");
        assertTrue(Files.exists(doc), "D55-01 尚未产出: " + doc);
        // 锚点规则只约束「对照表」本节：其它表格（版本对账、三态矩阵）本就无类级落点，
        // 若按全文扫描会把 reactor-core 3.7.0 → 3.7.19 这类正常行判成缺锚（本轮首跑即误红）。
        List<String> rows = new ArrayList<>();
        boolean inTable = false;
        for (String line : read(doc).split("\n", -1)) {
            if (line.startsWith("## ") || line.startsWith("### ")) {
                inTable = line.contains("对照表");
                continue;
            }
            if (inTable && line.startsWith("|") && !line.startsWith("|--") && !line.startsWith("| 能力域")) {
                rows.add(line);
            }
        }
        assertTrue(rows.size() >= 9, "对照表行数为 " + rows.size() + "，未覆盖 9 个能力域");
        for (String row : rows) {
            boolean anchored = row.contains("com.zl.d55") || row.contains("application.yml")
                    || row.contains("本仓无此物") || row.contains("D55/D55_MCP_PAVB");
            assertTrue(anchored, "对照行缺本仓落点: " + row);
        }
    }

    // ---------------------------------------------------------------- T-M3 依赖与装配面

    @Test
    @DisplayName("T-M3① 依赖树里 MCP SDK 必须恰为 0.18.3 两枚且父链可回溯到 client-chat")
    void tM3_dependencyTreeCarriesSdkExactlyAt0183() {
        String tree = read(repoRoot().resolve("docs/temp_docs/D55/dep-tree-before.log"));
        assertTrue(tree.contains("io.modelcontextprotocol.sdk:mcp-core:jar:0.18.3:compile"),
                "mcp-core 0.18.3 不在 compile 树内");
        assertTrue(tree.contains("io.modelcontextprotocol.sdk:mcp-json-jackson2:jar:0.18.3:compile"),
                "mcp-json-jackson2 0.18.3 不在 compile 树内");
        assertTrue(tree.contains("org.springframework.ai:spring-ai-client-chat:jar:1.1.8:compile"),
                "传递父链锚点 spring-ai-client-chat 缺失");
        assertTrue(tree.contains("BUILD SUCCESS"), "依赖树不是成功产物");
    }

    @Test
    @DisplayName("T-M3② 依赖树内不得出现任何 spring-ai 的 mcp 构件（不变量①）")
    void tM3_dependencyTreeHasNoSpringAiMcpArtifact() {
        String tree = read(repoRoot().resolve("docs/temp_docs/D55/dep-tree-before.log"));
        for (String line : tree.split("\n", -1)) {
            if (!line.contains("org.springframework.ai:")) {
                continue;
            }
            assertFalse(line.toLowerCase().contains("mcp"),
                    "树内出现 spring-ai 的 MCP 构件: " + line.trim());
        }
    }

    @Test
    @DisplayName("T-M3③ MCP 自动装配件必须全部不可加载（不变量②）")
    void tM3_mcpAutoConfigurationsAreNotLoadable() {
        List<String> probes = List.of(
                "org.springframework.ai.mcp.client.common.autoconfigure.McpClientAutoConfiguration",
                "org.springframework.ai.mcp.client.common.autoconfigure.McpToolCallbackProviderConfiguration",
                "org.springframework.ai.mcp.server.common.autoconfigure.McpServerAutoConfiguration",
                "org.springaicommunity.mcp.annotation.McpTool");
        List<String> loaded = new ArrayList<>();
        for (String cls : probes) {
            try {
                Class.forName(cls, false, getClass().getClassLoader());
                loaded.add(cls);
            } catch (ClassNotFoundException expected) {
                // 缺席即边界完好
            }
        }
        assertTrue(loaded.isEmpty(), "MCP 装配件已在 classpath 上: " + loaded);
    }

    @Test
    @DisplayName("T-M3④ SDK 的 McpSchema 必须可见——钉住「@ConditionalOnClass 条件已满足」这一实测")
    void tM3_sdkSchemaClassIsAlreadyPresent() throws ClassNotFoundException {
        Class<?> schema = Class.forName("io.modelcontextprotocol.spec.McpSchema",
                false, getClass().getClassLoader());
        assertNotNull(schema);
        assertEquals("mcp-core", jarNameOf(schema).contains("mcp-core") ? "mcp-core" : jarNameOf(schema),
                "McpSchema 取自非预期构件");
    }

    @Test
    @DisplayName("T-M3⑤ SDK 声明版本与 Boot BOM 管理值必须可对账（servlet 落差是主风险点）")
    void tM3_sdkDeclaredVersionsVersusBootBomManaged() {
        Path repoLocal = Path.of(System.getProperty("maven.repo.local",
                "D:/SoftwareInstall/Apache/repository"));
        Path sdkPom = repoLocal.resolve("io/modelcontextprotocol/sdk/mcp-core/0.18.3/mcp-core-0.18.3.pom");
        Path bomPom = repoLocal.resolve("org/springframework/boot/spring-boot-dependencies/3.5.16/"
                + "spring-boot-dependencies-3.5.16.pom");
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.exists(sdkPom) && Files.exists(bomPom),
                "本地仓路径不可用，跳过对账臂");
        String sdk = read(sdkPom);
        String bom = read(bomPom);
        assertTrue(sdk.contains("<artifactId>jakarta.servlet-api</artifactId>"),
                "SDK 已不再声明 servlet API，须重评落差");
        assertTrue(sdk.contains("<version>6.1.0</version>"), "SDK 的 servlet 声明版本已变（实测 6.1.0）");
        assertTrue(sdk.contains("<scope>provided</scope>"),
                "SDK 的 servlet 声明不再是 provided（provided 不传递，故依赖树内无 servlet 命中）");
        assertTrue(bom.contains("<jakarta-servlet.version>6.0.0</jakarta-servlet.version>"),
                "Boot BOM 管理的 servlet 版本已变（实测 6.0.0，与 SDK 的 6.1.0 存在落差）");
        assertTrue(bom.contains("<mysql.version>9.7.0</mysql.version>"),
                "Boot BOM 管理的 mysql 版本已变（D55-R02 起子 pom 不再显式声明版本，一律由本行治理）");
    }

    private static String jarNameOf(Class<?> cls) {
        try {
            return Path.of(cls.getProtectionDomain().getCodeSource().getLocation().toURI())
                    .getFileName().toString();
        } catch (Exception e) {
            return "<unknown>";
        }
    }

    // ---------------------------------------------------------------- T-M6 协议版本边界

    @Test
    @DisplayName("T-M6① ProtocolVersions 必须恰为实测四枚，禁出现 2026-07-28/MODERN")
    void tM6_protocolVersionsAreExactlyTheFourMeasuredLiterals() throws Exception {
        Class<?> pv = Class.forName("io.modelcontextprotocol.spec.ProtocolVersions",
                false, getClass().getClassLoader());
        Set<String> actual = new TreeSet<>();
        for (var field : pv.getFields()) {
            if (field.getType() == String.class) {
                actual.add(String.valueOf(field.get(null)));
            }
        }
        assertEquals(SDK_PROTOCOL_VERSIONS, actual,
                "SDK 0.18.3 的协议版本集合已变，须重评边界结论");
        assertFalse(actual.contains("2026-07-28"), "SDK 已实装 2026-07-28，须重评版本边界");
    }

    @Test
    @DisplayName("T-M6② 版本闸门形态（R02 起为 enforcer 硬闸门）+ 连接器版本交 BOM 治理")
    void tM6_versionsPinnedToProjectBaseline() {
        String parent = read(repoRoot().resolve("D55/pom.xml"));
        assertTrue(parent.contains("<artifactId>spring-boot-starter-parent</artifactId>"), "父 pom 无 Boot 父件");
        assertTrue(parent.contains("<version>3.5.16</version>"), "Boot 父件版本不再是 3.5.16");
        assertTrue(parent.contains("<spring-ai.version>1.1.8</spring-ai.version>"),
                "spring-ai.version 不再是 1.1.8");
        assertTrue(parent.contains("<java.version>21</java.version>"), "java.version 不再是 21");
        assertTrue(parent.contains("<maven.compiler.release>21</maven.compiler.release>"),
                "compiler release 不再是 21");
        // D55-DEF-03 已按用户裁决（P3=主流方案）在 R02 收口：本代补 maven-enforcer-plugin。
        // 断言方向随之翻转——从「钉住无闸门」改为「钉住闸门存在且形态正确」，反向失守同样会红。
        assertTrue(parent.contains("<artifactId>maven-enforcer-plugin</artifactId>"),
                "父 pom 的 enforcer 闸门被移除，DEF-03 复发");
        assertTrue(parent.contains("<goal>enforce</goal>"), "enforcer 未绑定 enforce 目标");
        assertTrue(parent.contains("<phase>validate</phase>"),
                "enforcer 未绑 validate：闸门会推迟到编译后才生效，失去前置拦截意义");
        assertTrue(parent.contains("<fail>true</fail>"),
                "enforcer 未显式 fail=true，可能被降级为警告而不阻断");
        // 注意元素名是小写开头的 XML 形态（<requireJavaVersion>），不是 Java 规则类名 RequireJavaVersion。
        assertTrue(parent.contains("<requireJavaVersion>") && parent.contains("<requireMavenVersion>"),
                "enforcer 规则集缺 JDK 或 Maven 版本规则（按 XML 元素名判定）");
        // 阈值必须保持属性形态：这是本代能做负向验证（-D 覆盖即应 BUILD FAILURE）的前提。
        assertTrue(parent.contains("<version>${enforce.java.range}</version>"),
                "JDK 阈值退回硬编码字面量，负向验证通道被关闭");
        assertTrue(parent.contains("<enforce.java.range>[21,)</enforce.java.range>"),
                "JDK 阈值基线不再是 [21,)");
        assertTrue(parent.contains("<enforce.maven.range>[3.9,)</enforce.maven.range>"),
                "Maven 阈值基线不再是 [3.9,)");

        // D55-DEF-04 已按用户裁决（P4=主流方案）在 R02 收口：新坐标 + 版本交 BOM。
        String child = read(module().resolve("pom.xml"));
        assertTrue(child.contains("<groupId>com.mysql</groupId>"),
                "连接器 groupId 不是 com.mysql，旧坐标的 relocation WARNING 会复发");
        int at = child.indexOf("<artifactId>mysql-connector-j</artifactId>");
        assertTrue(at > 0, "连接器 artifactId 缺失");
        int dStart = child.lastIndexOf("<dependency>", at);
        int dEnd = child.indexOf("</dependency>", at);
        assertTrue(dStart >= 0 && dEnd > at, "连接器依赖块边界定位失败");
        String depBlock = child.substring(dStart, dEnd);
        assertFalse(depBlock.contains("<version>"),
                "连接器依赖块重新出现显式 <version>，将再次覆盖 Boot BOM 的 mysql.version（DEF-04 复发）");
    }

    @Test
    @DisplayName("T-M6③ 测试源码的字符串字面量内禁现他仓绝对路径（D55-DEF-01 防复发）")
    void tM6_noForeignRepoPathsInTestSources() {
        List<Path> files = javaSourcesUnder(module().resolve("src/test/java"));
        List<String> hits = new ArrayList<>();
        for (Path f : files) {
            if (f.getFileName().toString().equals(SELF)) {
                continue; // 本类的白名单常量本身要写出他仓名，须排除
            }
            String[] lines = read(f).split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                // 只拦「引号内的路径」——本代已在注释里如实记录骨架跨仓残留，注释不计入违规
                String quotedPath = "\"[^\"]*(?:" + String.join("|", FOREIGN_REPO) + ")[^\"]*\"";
                var matcher = java.util.regex.Pattern.compile(quotedPath).matcher(lines[i]);
                while (matcher.find()) {
                    hits.add(repoRoot().relativize(f) + ":" + (i + 1) + " => " + matcher.group());
                }
            }
        }
        assertTrue(hits.isEmpty(), "测试源码把路径写死到仓线外（跨仓污染）: " + hits);
    }

    @Test
    @DisplayName("T-M6④ logback 默认日志根必须指本仓；.gitignore 必须有通配行终结逐代补行")
    void tM6_logbackPointsHereAndGitignoreCoversBothDepths() {
        String logback = read(module().resolve("src/main/resources/logback-spring.xml"));
        assertTrue(logback.contains("value=\"${APP_LOG_HOME:-E:/AI/project/AI-Learning-two-lp/"
                        + REPO_DIR_NAME + "/logs}\""),
                "logback 默认 LOG_HOME 未指向本仓 " + REPO_DIR_NAME);
        assertFalse(logback.contains("M3-Java-ds") || logback.contains("M4-Java-ds"),
                "logback 仍把他仓写成默认落点（主源码面零容忍）");

        List<String> lines = new ArrayList<>();
        for (String l : read(repoRoot().resolve(".gitignore")).split("\n", -1)) {
            lines.add(l.trim());
        }
        // 通配行：模块级 temp_docs 一次覆盖后续所有代，替代「每代补一行」的第 8 次复发
        assertTrue(lines.contains("D*/D*/docs/temp_docs/"),
                ".gitignore 缺模块级通配行 D*/D*/docs/temp_docs/");
        // 根级 temp_docs 行必须在位（现网写为 /docs/temp_docs/，根锚定）
        assertTrue(lines.contains("/docs/temp_docs/") || lines.contains("docs/temp_docs/"),
                ".gitignore 的根级 temp_docs 行缺失");
    }

    // ---------------------------------------------------------------- T-M4 守卫与挂载形态

    private static ToolRegistrationGuard.MountFacts facts(List<String> providerImplClasses,
                                                         Set<String> mounted,
                                                         int callbackBeanCount) {
        return new ToolRegistrationGuard.MountFacts(providerImplClasses, mounted, callbackBeanCount);
    }

    private static Set<String> catalogSeven() {
        return new TreeSet<>(List.of("create_ticket_draft", "get_device_status", "get_spare_part_stock",
                "get_ticket_detail", "query_spare_part", "query_ticket", "search_fault_manual"));
    }

    @Test
    @DisplayName("T-M4① 容器内 provider bean 名与类型必须是桥接件（白名单按简名相等判定）")
    void tM4_containerProviderBeanIsTheBridgeOnly() throws Exception {
        var method = Stream.of(ToolCallbackConfiguration.class.getDeclaredMethods())
                .filter(m -> m.getReturnType().equals(CatalogToolCallbackProvider.class))
                .findFirst()
                .orElseThrow(() -> new AssertionError("装配类中找不到桥接 provider 的 @Bean 方法"));
        // Spring 以 @Bean 方法名作为 bean 名 → 容器内 provider 名即该方法名
        assertEquals("catalogToolCallbackProvider", method.getName(),
                "provider bean 名已变，守卫白名单简名判定须同步复核");
        ConditionalOnProperty gate = method.getAnnotation(ConditionalOnProperty.class);
        assertNotNull(gate, "provider bean 失去配置门控");
        assertEquals("app.tool", gate.prefix());
        assertTrue(List.of(gate.name()).containsAll(List.of("enabled", "model-facing")),
                "provider 门控键不再是 enabled + model-facing");
        assertTrue(ToolCallbackProvider.class.isAssignableFrom(CatalogToolCallbackProvider.class),
                "桥接件不再实现 ToolCallbackProvider");
    }

    @Test
    @DisplayName("T-M4② MCP 版 provider 简名不在白名单，进容器必被守卫否决")
    void tM4_mcpProvidedProviderIsRejectedByGuard() {
        var boom = assertThrows(IllegalStateException.class, () -> ToolRegistrationGuard.verifyMount(
                true, catalogSeven(),
                facts(List.of("SyncMcpToolCallbackProvider"), catalogSeven(), 0), List.of()));
        assertTrue(boom.getMessage().contains("非桥接"),
                "否决原因不是「非桥接 provider」，白名单判定形态已变: " + boom.getMessage());
    }

    @Test
    @DisplayName("T-M4③ 登记缺口 G-05：守卫只判空/非空，两枚同类 provider 仍可通过")
    void tM4_gapG05_duplicateBridgeProvidersStillPass() {
        assertDoesNotThrow(() -> ToolRegistrationGuard.verifyMount(
                true, catalogSeven(),
                facts(List.of("CatalogToolCallbackProvider", "CatalogToolCallbackProvider"),
                        catalogSeven(), 0), List.of()));
        List<String> javadocLines = Stream.of(
                        read(module().resolve("src/main/java/com/zl/d55/tool/config/ToolRegistrationGuard.java"))
                                .split("\n", -1))
                .map(String::trim)
                .filter(l -> l.startsWith("*") && l.contains("恰有一枚"))
                .toList();
        assertFalse(javadocLines.isEmpty(), "守卫注释已不再声称「恰有一枚」，G-05 需重评");
    }

    @Test
    @DisplayName("T-M4④ 负样本：ToolCallback 直挂即炸（第一道否决）")
    void tM4_directCallbackBeanFailsFirst() {
        var boom = assertThrows(IllegalStateException.class, () -> ToolRegistrationGuard.verifyMount(
                true, catalogSeven(),
                facts(List.of("CatalogToolCallbackProvider"), catalogSeven(), 1), List.of()));
        assertTrue(boom.getMessage().contains("直挂"));
    }

    @Test
    @DisplayName("T-M4⑤ 负样本：Disabled 名单命中即炸")
    void tM4_disabledAdapterBeanFails() {
        var boom = assertThrows(IllegalStateException.class, () -> ToolRegistrationGuard.verifyMount(
                true, catalogSeven(),
                facts(List.of("CatalogToolCallbackProvider"), catalogSeven(), 0),
                List.of("someToolCallback")));
        assertTrue(boom.getMessage().contains("降级保留件"),
                "否决原因不是「降级保留件抢注」，守卫消息已变: " + boom.getMessage());
    }

    @Test
    @DisplayName("T-M4⑥ 负样本：model-facing=false 时非空 provider 集必须炸")
    void tM4_providersPresentWhileModelFacingOffFails() {
        var boom = assertThrows(IllegalStateException.class, () -> ToolRegistrationGuard.verifyMount(
                false, catalogSeven(),
                facts(List.of("CatalogToolCallbackProvider"), Set.of(), 0), List.of()));
        assertTrue(boom.getMessage().contains("model-facing"));
    }

    @Test
    @DisplayName("T-M4⑦ 负样本：挂载名集与 catalog 权威名集不等必须炸")
    void tM4_mountSetInequalityFails() {
        Set<String> minusOne = new TreeSet<>(catalogSeven());
        minusOne.remove("query_ticket");
        var boom = assertThrows(IllegalStateException.class, () -> ToolRegistrationGuard.verifyMount(
                true, catalogSeven(),
                facts(List.of("CatalogToolCallbackProvider"), minusOne, 0), List.of()));
        assertTrue(boom.getMessage().contains("不等"));
    }

    @Test
    @DisplayName("T-M4⑧ 正样本：model-facing=false + 零 provider 必须放行（默认态零差异）")
    void tM4_defaultShapePasses() {
        assertDoesNotThrow(() -> ToolRegistrationGuard.verifyMount(
                false, catalogSeven(), facts(List.of(), Set.of(), 0), List.of()));
    }

    // ---------------------------------------------------------------- T-M5 交付完整性

    @Test
    @DisplayName("T-M5① 双文档与证据八子目录必须齐备")
    void tM5_deliverySkeletonIsComplete() {
        assertTrue(Files.exists(repoRoot().resolve(
                "docs/proj_docs/D55/D55-01_MCP协议与版本边界核验.md")), "缺 D55-01");
        assertTrue(Files.exists(repoRoot().resolve(
                "docs/proj_docs/D55/D55-02_MCP边界核验说明与实践指南.md")), "缺 D55-02");
        for (String dir : REQUIRED_DELIVERABLES) {
            assertTrue(Files.isDirectory(repoRoot().resolve(dir)), "缺目录 " + dir);
        }
    }

    @Test
    @DisplayName("T-M5② 术语卡不少于 18 条")
    void tM5_glossaryHasAtLeastEighteenEntries() {
        String doc = read(repoRoot().resolve("docs/proj_docs/D55/D55-01_MCP协议与版本边界核验.md"));
        int rows = 0;
        boolean inGlossary = false;
        for (String line : doc.split("\n", -1)) {
            if (line.startsWith("## ")) {
                inGlossary = line.contains("术语");
                continue;
            }
            if (inGlossary && line.startsWith("|") && !line.startsWith("|--")
                    && !line.startsWith("| 术语")) {
                rows++;
            }
        }
        assertTrue(rows >= 18, "术语卡实际 " + rows + " 条，不足 18");
    }

    @Test
    @DisplayName("T-M5③ 架构图必须只含 graph TD，且外环节点显式标未接入、用虚线")
    void tM5_diagramMarksNotIntegratedAndUsesDottedEdges() {
        String doc = read(repoRoot().resolve("docs/proj_docs/D55/D55-02_MCP边界核验说明与实践指南.md"));
        int graphTd = countOccurrences(doc, "graph TD");
        int otherKinds = countOccurrences(doc, "sequenceDiagram") + countOccurrences(doc, "flowchart")
                + countOccurrences(doc, "classDiagram") + countOccurrences(doc, "stateDiagram");
        assertEquals(1, graphTd, "graph TD 出现 " + graphTd + " 次，应为 1");
        assertEquals(0, otherKinds, "出现非 graph TD 的 Mermaid 图类型");
        assertTrue(doc.contains("-.->"), "外环未使用虚线边");
        assertTrue(doc.contains("未接入"), "外环节点未显式标注未接入");
        assertFalse(doc.contains("<br/>") || doc.contains("<div"), "Mermaid 节点含 HTML 标签");
    }

    @Test
    @DisplayName("T-M5④ ADR 必须六段齐备且落证据目录")
    void tM5_adrHasSixSections() {
        Path adr = repoRoot().resolve("docs/evidence/D55/adr/ADR-D55-01_依赖与传输选型.md");
        assertTrue(Files.exists(adr), "缺 ADR: " + adr);
        String text = read(adr);
        for (String section : List.of("背景", "约束", "选项", "决策", "后果", "证据")) {
            assertTrue(text.contains("## ") && text.contains(section), "ADR 缺「" + section + "」段");
        }
    }

    private static int countOccurrences(String haystack, String needle) {
        int n = 0;
        int idx = haystack.indexOf(needle);
        while (idx >= 0) {
            n++;
            idx = haystack.indexOf(needle, idx + needle.length());
        }
        return n;
    }

    // ---------------------------------------------------------------- T-M6⑤ 冻结契约防漂移

    @Test
    @DisplayName("T-M6⑤ catalog 的 schemaRef 必须与 7 份 schema 一一对应且无孤儿件")
    void tM6_catalogSchemaRefsResolveOneToOne() {
        Path tcDir = module().resolve("src/main/resources/tool-catalog");
        String json = read(tcDir.resolve("tool-catalog.json"));
        // 逐枚工具取其 schemaRef，验证 classpath 路径能落到真实文件
        List<String> refs = new ArrayList<>();
        int cursor = 0;
        while (true) {
            int at = json.indexOf("\"schemaRef\"", cursor);
            if (at < 0) {
                break;
            }
            int colon = json.indexOf(':', at);
            int open = json.indexOf('"', colon + 1);
            int close = json.indexOf('"', open + 1);
            refs.add(json.substring(open + 1, close));
            cursor = close;
        }
        assertEquals(catalogSeven().size(), refs.size(),
                "schemaRef 条数与 catalog 权威 7 枚不等: " + refs);
        Set<String> declaredFiles = new LinkedHashSet<>();
        for (String ref : refs) {
            assertTrue(ref.startsWith("classpath:tool-catalog/schema/") && ref.endsWith(".schema.json"),
                    "schemaRef 形态非预期: " + ref);
            String leaf = ref.substring(ref.lastIndexOf('/') + 1);
            Path real = tcDir.resolve("schema/" + leaf);
            assertTrue(Files.exists(real), "schemaRef 指向的件不存在: " + real);
            assertEquals(64, sha256(real).length(), "schema 摘要长度异常: " + real);
            declaredFiles.add(leaf);
        }
        List<String> orphans;
        try (Stream<Path> s = Files.list(tcDir.resolve("schema"))) {
            orphans = s.map(p -> p.getFileName().toString())
                    .filter(n -> !declaredFiles.contains(n)).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertTrue(orphans.isEmpty(), "schema 目录存在未被 catalog 引用的孤儿件: " + orphans);
    }

    @Test
    @DisplayName("T-M6⑥ 台账每行必须 21 键且键序逐行一致（注：matrix 内并无 ledgerColumns 字段）")
    void tM6_ledgerColumnsAreSelfConsistent() {
        Path ledger = module().resolve("docs/temp_docs/D55/tool-ledger.jsonl");
        List<String> lines;
        try (Stream<String> s = Files.lines(ledger, StandardCharsets.UTF_8)) {
            lines = s.filter(l -> !l.isBlank()).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertFalse(lines.isEmpty(), "台账为空，断言不可成立");
        List<String> first = extractTopLevelKeys(lines.get(0));
        assertEquals(21, first.size(), "台账首行键数应为 21，实为 " + first.size());
        for (String must : List.of("ts", "toolName", "catalogVersion", "permissionDecision",
                "status", "reasonCode", "resultCount", "remoteCalled")) {
            assertTrue(first.contains(must), "台账缺必备键 " + must);
        }
        int idx = 0;
        for (String line : lines) {
            idx++;
            assertEquals(first, extractTopLevelKeys(line), "台账第 " + idx + " 行键序与首行不等");
        }
    }

    /** 取 JSONL 单行的顶层键序（本仓台账无嵌套对象，深度计数即可）。 */
    private static List<String> extractTopLevelKeys(String json) {
        List<String> keys = new ArrayList<>();
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        StringBuilder cur = new StringBuilder();
        boolean afterColon = false;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (c == '\\') {
                escaped = true;
                continue;
            }
            if (c == '"') {
                inString = !inString;
                if (!inString && depth == 1 && !afterColon) {
                    keys.add(cur.toString());
                    cur.setLength(0);
                } else if (inString && depth == 1 && !afterColon) {
                    cur.setLength(0);
                }
                continue;
            }
            if (inString) {
                if (depth == 1 && !afterColon) {
                    cur.append(c);
                }
                continue;
            }
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
            } else if (c == ':') {
                afterColon = true;
            } else if (c == ',' || c == '"') {
                afterColon = false;
            }
        }
        return keys;
    }
}
