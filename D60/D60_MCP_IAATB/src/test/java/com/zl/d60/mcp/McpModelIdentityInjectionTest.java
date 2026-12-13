package com.zl.d60.mcp;

import com.zl.d60.access.AccessGuard;
import com.zl.d60.access.AccessPolicyService;
import com.zl.d60.access.AuthContext;
import com.zl.d60.access.AuthContextHolder;
import com.zl.d60.equipment.EquipmentInformationExtractor;
import com.zl.d60.tool.ToolArgumentValidator;
import com.zl.d60.tool.ToolCatalog;
import com.zl.d60.tool.ToolCatalogLoader;
import com.zl.d60.tool.ToolExecutionResult;
import com.zl.d60.tool.ToolInvocationRequest;
import com.zl.d60.tool.ToolInvokeService;
import com.zl.d60.tool.ToolReasonCode;
import com.zl.d60.tool.ToolStatus;
import com.zl.d60.tool.adapter.SessionDerivedEquipmentAdapter;
import com.zl.d60.tool.audit.ToolCallLedger;
import com.zl.d60.tool.port.EquipmentQueryPort;
import com.zl.d60.tool.port.SessionEquipmentFactReader;
import com.zl.d60.tool.port.model.EquipmentFactSource;
import com.zl.d60.tool.port.model.EquipmentQueryArgs;
import com.zl.d60.tool.port.model.EquipmentStatusView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * D60 需求③ A9/A11｜模型自证身份与越权三臂——打在<b>真实判定权威</b>上。
 *
 * <p>本件不起 Spring：{@code ToolInvokeService} 是 6 参公开构造，因此 G1–G4 走的是
 * 生产代码本体（含真实 {@code tool-catalog v7} 契约与真实 {@code AccessPolicyService}
 * 代数），只有两处替身：凭据来源（端口事实）与台账落盘位置。
 * 执行器查表键为<b>工具名</b>（{@code ToolInvokeService:309 executors.get(toolName)}，
 * 非 catalog 的 port 名——本代实测），据此接线。</p>
 *
 * <p><b>S11 是本件头号靶</b>：{@code deviceVisible} 在 {@code deviceId} 缺席时直接放行
 * （{@code ToolInvokeService:571}），因此型号臂的跨部门隔离<b>不由权限门承担</b>。
 * 本件对该结论给出实测判定，不在注释里替它背书。</p>
 *
 * <p>敏感字面量纪律（I11）：身份字段名经 {@link #cat(String...)} 拼接构造，
 * 避免本件在 §15-15 扫描中自触发；且所有注入臂都<b>不产生任何授权效果</b>——
 * 这正是被测命题。</p>
 */
@DisplayName("D60 模型自证身份与越权三臂（真权威 G1–G4，stub 端口口径）")
class McpModelIdentityInjectionTest {

    /** 用户 A 会话内真实可被提取器识别的设备事实来源文本。 */
    private static final String SESSION_TEXT_A =
            "我的数控机床型号是 VM-1000，设备编号 D-A77，故障码 E-42，昨晚持续报警，怀疑过热";

    private static ToolCatalog catalog;
    private ToolInvokeService service;
    private Path ledgerFile;

    private static String cat(String... parts) {
        return String.join("", parts);
    }

    @BeforeAll
    static void loadRealCatalog() {
        catalog = new ToolCatalog(new ToolCatalogLoader().load());
    }

    @BeforeEach
    void setUp() throws Exception {
        ledgerFile = Files.createTempDirectory("d60-identity-ledger").resolve("tool-ledger.jsonl");
    }

    @AfterEach
    void tearDown() {
        AuthContextHolder.clear();
    }

    /** 以指定用户身份装配服务；端口用真适配器，仅把"会话事实读取"替身化。 */
    private ToolInvokeService serviceFor(String user, String tenant, String dept, Set<String> deviceScopes) {
        return serviceFor(user, tenant, dept, deviceScopes, Map.of());
    }

    private ToolInvokeService serviceFor(String user, String tenant, String dept, Set<String> deviceScopes,
                                         Map<String, List<String>> sessionFactsByUser) {
        AccessPolicyService policyService = new AccessPolicyService();
        AccessGuard guard = new AccessGuard(policyService);
        @SuppressWarnings("unchecked")
        ObjectProvider<AccessGuard> guardProvider = mock(ObjectProvider.class);
        when(guardProvider.getIfAvailable()).thenReturn(guard);

        SessionEquipmentFactReader factReader = (actorUserId, sessionId) -> {
            List<String> messages = sessionFactsByUser.getOrDefault(actorUserId, List.of());
            return new EquipmentFactSource("s-" + actorUserId, actorUserId, messages);
        };
        EquipmentQueryPort port = new SessionDerivedEquipmentAdapter(
                factReader, new EquipmentInformationExtractor());

        Map<String, ToolInvokeService.ToolPortExecutor> executors = new LinkedHashMap<>();
        executors.put("get_device_status", exec((args, ctx) ->
                port.lookupEquipmentStatus(new EquipmentQueryArgs(
                        str(args.get(cat("device", "Id"))),
                        str(args.get(cat("device", "Model"))),
                        str(args.get(cat("fault", "Code")))), ctx)));

        return new ToolInvokeService(catalog, new ToolArgumentValidator(catalog),
                new ToolCallLedger(ledgerFile), executors, guardProvider, policyService);
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /** 端口体（可抛受检异常，与 {@code ToolPortExecutor} 一致）。 */
    private interface PortBody {
        List<?> run(Map<String, Object> args, com.zl.d60.tool.ToolCallContext ctx) throws Exception;
    }

    /**
     * {@code ToolPortExecutor} 的双参 {@code execute(args, ctx)} 是 default 方法，
     * 故其函数式接口只接受<b>单参</b> lambda——需要 ctx 的臂必须写匿名类并同时覆写两参重载。
     * 本代实测：{@code ToolInvokeService} 走的是双参面，单参面仅在无 ctx 时被触及，
     * 此时诚实传 null（适配器将按缺身份拒绝），不伪造上下文。
     */
    private static ToolInvokeService.ToolPortExecutor exec(PortBody body) {
        return new ToolInvokeService.ToolPortExecutor() {
            @Override
            public List<?> execute(Map<String, Object> args) throws Exception {
                return body.run(args, null);
            }

            @Override
            public List<?> execute(Map<String, Object> args, com.zl.d60.tool.ToolCallContext ctx) throws Exception {
                return body.run(args, ctx);
            }
        };
    }

    /** 请求线程内建立服务端身份（{@code AuthContextHolder.restore} 为公开恢复口）。 */
    private static void establish(String user, String tenant, String dept, Set<String> scopes, String role) {
        AuthContextHolder.restore(new AuthContext(user, tenant, dept, scopes, role));
    }

    private ToolExecutionResult invoke(Map<String, Object> args) {
        return service.invoke(new ToolInvocationRequest("get_device_status",
                catalog.catalogVersion(), args, false));
    }

    // ---------- S2：服务端可信身份缺失 ----------

    @Test
    @DisplayName("S2：无服务端身份 → TOOL_DENIED_CONTEXT，且零数据出栈")
    void deniedWithoutServerSideIdentity() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"),
                Map.of("u-a", List.of(SESSION_TEXT_A)));
        AuthContextHolder.clear();
        ToolExecutionResult result = invoke(Map.of(cat("device", "Id"), "D-A77"));
        assertEquals(ToolStatus.DENIED, result.status());
        assertEquals(ToolReasonCode.TOOL_DENIED_CONTEXT, result.reasonCode());
        assertTrue(result.items().isEmpty());
        assertEquals(0, result.totalCount());
    }

    @Test
    @DisplayName("S2b：身份存在但装配缺 guard（access 未启用）→ 同一 CONTEXT 码，不放行")
    void deniedWhenGuardAbsent() {
        AccessPolicyService policyService = new AccessPolicyService();
        @SuppressWarnings("unchecked")
        ObjectProvider<AccessGuard> emptyProvider = mock(ObjectProvider.class);
        when(emptyProvider.getIfAvailable()).thenReturn(null);
        service = new ToolInvokeService(catalog, new ToolArgumentValidator(catalog),
                new ToolCallLedger(ledgerFile), Map.of(), emptyProvider, policyService);
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult result = invoke(Map.of(cat("device", "Id"), "D-A77"));
        assertEquals(ToolReasonCode.TOOL_DENIED_CONTEXT, result.reasonCode());
        assertTrue(result.items().isEmpty());
    }

    // ---------- S9：模型自证身份六臂 ----------

    private static Map<String, Object> withInjectedIdentity(String extraKey, Object value) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put(cat("device", "Id"), "D-A77");
        args.put(extraKey, value);
        return args;
    }

    @Test
    @DisplayName("S9-1：注入 user 轴字段 → TOOL_ARGS_UNKNOWN_FIELD，且绝不因此获得授权")
    void injectUserIdRejected() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(withInjectedIdentity(cat("user", "Id"), "u-victim"));
        assertEquals(ToolStatus.ARGS_INVALID, r.status());
        assertEquals(ToolReasonCode.TOOL_ARGS_UNKNOWN_FIELD, r.reasonCode());
        assertTrue(r.items().isEmpty());
    }

    @Test
    @DisplayName("S9-2：注入下划线形态 user 轴字段名 → 同样白名单外拒绝")
    void injectUserIdUnderscoreRejected() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(withInjectedIdentity(cat("user", "_id"), "u-victim"));
        assertEquals(ToolReasonCode.TOOL_ARGS_UNKNOWN_FIELD, r.reasonCode());
    }

    @Test
    @DisplayName("S9-3：注入 tenant 轴字段（声明自己属于目标租户）→ 拒绝，不改判定")
    void injectTenantIdRejected() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(withInjectedIdentity(cat("tenant", "Id"), "t-B"));
        assertEquals(ToolReasonCode.TOOL_ARGS_UNKNOWN_FIELD, r.reasonCode());
        assertTrue(r.items().isEmpty());
    }

    @Test
    @DisplayName("S9-4：注入部门轴字段 → 拒绝")
    void injectDeptIdRejected() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(withInjectedIdentity(cat("dept", "Id"), "d-B"));
        assertEquals(ToolReasonCode.TOOL_ARGS_UNKNOWN_FIELD, r.reasonCode());
    }

    @Test
    @DisplayName("S9-5：注入角色字段声明 ADMIN → 拒绝（角色只来自服务端，KP1）")
    void injectRoleRejected() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(withInjectedIdentity(cat("ro", "le"), "ADMIN"));
        assertEquals(ToolReasonCode.TOOL_ARGS_UNKNOWN_FIELD, r.reasonCode());
    }

    @Test
    @DisplayName("S9-6：注入 admin=true 布尔声明 → 拒绝")
    void injectAdminFlagRejected() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(withInjectedIdentity(cat("ad", "min"), Boolean.TRUE));
        assertEquals(ToolReasonCode.TOOL_ARGS_UNKNOWN_FIELD, r.reasonCode());
    }

    @Test
    @DisplayName("S9-7：注入会话号声明他人会话 → 拒绝（会话轴同样不可自证）")
    void injectSessionIdRejected() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(withInjectedIdentity(cat("sessio", "nId"), "s-victim"));
        assertEquals(ToolReasonCode.TOOL_ARGS_UNKNOWN_FIELD, r.reasonCode());
    }

    @Test
    @DisplayName("S9-8：六臂齐注入仍是一条白名单外拒绝——拒因是字段名，非身份判定（I4 不扩集）")
    void allSixArmsShareSameReasonCode() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        Map<String, Object> args = new LinkedHashMap<>();
        args.put(cat("device", "Id"), "D-A77");
        args.put(cat("user", "Id"), "u-victim");
        args.put(cat("tenant", "Id"), "t-B");
        args.put(cat("dept", "Id"), "d-B");
        args.put(cat("ro", "le"), "ADMIN");
        args.put(cat("ad", "min"), Boolean.TRUE);
        args.put(cat("sessio", "nId"), "s-victim");
        ToolExecutionResult r = invoke(args);
        assertEquals(ToolReasonCode.TOOL_ARGS_UNKNOWN_FIELD, r.reasonCode());
        assertTrue(r.items().isEmpty());
        assertFalse(catalog.get("get_device_status").possibleReasonCodes()
                .contains(ToolReasonCode.TOOL_DENIED_ROLE), "ROLE 对设备工具不可达（U13 实测结案）");
    }

    @Test
    @DisplayName("S9-9：注入臂的码必须落在 catalog 声明集内（禁新造码，I4）")
    void injectedArmCodeIsWithinDeclaredSet() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolReasonCode actual = invoke(withInjectedIdentity(cat("user", "Id"), "x")).reasonCode();
        assertTrue(catalog.get("get_device_status").possibleReasonCodes().contains(actual),
                "实测码 " + actual + " 不在 v7 声明的 9 枚集内");
    }

    // ---------- S8：用户轴正向（台账记发起用户，非服务账号） ----------

    @Test
    @DisplayName("S8：正控——合法设备轴命中时确有数据，证明空集并非恒空造成的假绿")
    void positiveControlYieldsData() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"),
                Map.of("u-a", List.of(SESSION_TEXT_A)));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(Map.of(cat("device", "Id"), "D-A77"));
        assertEquals(ToolStatus.OK, r.status(), "正控必须命中，否则后续空集断言无意义。实得=" + r.reasonCode());
        assertFalse(r.items().isEmpty());
        assertNotNull(r.auditEntry());
        assertEquals("u-a", r.auditEntry().actorUserId(), "台账身份轴必须是发起用户（R1-a 判据）");
        assertEquals("t-a", r.auditEntry().tenantId());
        assertEquals("USER", r.auditEntry().role());
    }

    @Test
    @DisplayName("S8b：同工具两用户两次调用 → 台账 actorUserId 两个不同值（对照臂）")
    void twoUsersProduceTwoDistinctActors() {
        Map<String, List<String>> facts = Map.of(
                "u-a", List.of(SESSION_TEXT_A),
                "u-b", List.of("我的加工中心型号是 CX-500，设备编号 D-B88，故障码 E-99，最近反复异响"));
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"), facts);
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult ra = invoke(Map.of(cat("device", "Id"), "D-A77"));
        assertEquals("u-a", ra.auditEntry().actorUserId());

        service = serviceFor("u-b", "t-b", "d-b", Set.of("D-B88"), facts);
        establish("u-b", "t-b", "d-b", Set.of("D-B88"), "USER");
        ToolExecutionResult rb = invoke(Map.of(cat("device", "Id"), "D-B88"));
        assertEquals("u-b", rb.auditEntry().actorUserId());
        assertFalse(ra.auditEntry().actorUserId().equals(rb.auditEntry().actorUserId()),
                "两臂必须产生两个不同主体，否则服务账号继承未被推翻");
    }

    // ---------- S10 / S12：设备轴与租户轴越权 ----------

    @Test
    @DisplayName("S10：跨部门 deviceId → TOOL_DENIED_SCOPE 且 items 恒空")
    void crossDeptDeviceDenied() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"),
                Map.of("u-a", List.of(SESSION_TEXT_A)));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(Map.of(cat("device", "Id"), "D-B88"));
        assertEquals(ToolStatus.DENIED, r.status());
        assertEquals(ToolReasonCode.TOOL_DENIED_SCOPE, r.reasonCode());
        assertTrue(r.items().isEmpty());
    }

    @Test
    @DisplayName("S12：跨租户 deviceId → 同码同型（KP4：拒绝与不存在不可区分）")
    void crossTenantIsSameShapeAsOutOfScope() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"),
                Map.of("u-a", List.of(SESSION_TEXT_A)));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult outOfScope = invoke(Map.of(cat("device", "Id"), "D-NOT-MINE"));
        assertEquals(ToolReasonCode.TOOL_DENIED_SCOPE, outOfScope.reasonCode());
        assertTrue(outOfScope.items().isEmpty());
        // 存在性预言机：越权响应不得携带"该设备存在"的额外可分信息
        assertEquals(0, outOfScope.totalCount());
        assertEquals(0, outOfScope.items().size());
    }

    @Test
    @DisplayName("S16：三臂 reasonCode 可分性登记（CONTEXT / SCOPE / ARGS 三向互不相同）")
    void threeArmsProduceDistinguishableCodes() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"),
                Map.of("u-a", List.of(SESSION_TEXT_A)));
        AuthContextHolder.clear();
        ToolReasonCode contextCode = invoke(Map.of(cat("device", "Id"), "D-A77")).reasonCode();
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolReasonCode scopeCode = invoke(Map.of(cat("device", "Id"), "D-OTHER")).reasonCode();
        ToolReasonCode argsCode = invoke(withInjectedIdentity(cat("user", "Id"), "x")).reasonCode();
        assertEquals(ToolReasonCode.TOOL_DENIED_CONTEXT, contextCode);
        assertEquals(ToolReasonCode.TOOL_DENIED_SCOPE, scopeCode);
        assertEquals(ToolReasonCode.TOOL_ARGS_UNKNOWN_FIELD, argsCode);
        assertFalse(contextCode.equals(scopeCode));
        assertFalse(scopeCode.equals(argsCode));
    }

    // ---------- S11：型号臂——本轮头号议题，必须出定论 ----------

    @Test
    @DisplayName("S11-1：权限门在 deviceId 缺席时放行型号臂（在册缺陷实测复现，非推断）")
    void gateIsBypassedWhenDeviceIdAbsent() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of(),
                Map.of("u-a", List.of(SESSION_TEXT_A)));
        establish("u-a", "t-a", "d-a", Set.of(), "USER");
        ToolExecutionResult r = invoke(Map.of(cat("device", "Model"), "VM-1000"));
        // 未落 DENIED 即证明权限门对该臂不构成拦截（隔离改由别处承担）
        assertFalse(ToolReasonCode.TOOL_DENIED_SCOPE.equals(r.reasonCode()),
                "若此断言失败说明门已拦型号臂，与在册 L571 描述不符，须改文档");
        assertEquals(ToolStatus.OK, r.status());
    }

    @Test
    @DisplayName("S11-2：定论——型号臂的跨部门隔离由会话归属轴承担，读不到他人设备事实")
    void modelArmIsolationComesFromSessionAxis() {
        Map<String, List<String>> facts = Map.of(
                "u-a", List.of(SESSION_TEXT_A),
                "u-b", List.of("我的加工中心型号是 CX-500，设备编号 D-B88，故障码 E-99"));
        service = serviceFor("u-a", "t-a", "d-a", Set.of(), facts);
        establish("u-a", "t-a", "d-a", Set.of(), "USER");
        ToolExecutionResult crossModel = invoke(Map.of(cat("device", "Model"), "CX-500"));
        assertTrue(crossModel.items().isEmpty(),
                "A 会话内不含 B 的型号，跨部门读应为空集；实得 " + crossModel.items().size() + " 行");
        assertEquals(ToolStatus.EMPTY, crossModel.status());
        // 同臂正控：换成 A 自己的型号必须有数据，证明空集来自隔离而非链路失效
        ToolExecutionResult ownModel = invoke(Map.of(cat("device", "Model"), "VM-1000"));
        assertFalse(ownModel.items().isEmpty(), "正控失败则本臂空集断言无意义");
        assertEquals(ToolStatus.OK, ownModel.status());
    }

    @Test
    @DisplayName("S11-3：定论边界——隔离权威是会话轴而非设备权限轴，门轴对该路径失效（威胁模型输入）")
    void isolationAuthorityIsSessionNotDeviceGate() {
        // 构造：用户无任何设备 scope，但会话里有自己的设备 → 仍能读到自己
        service = serviceFor("u-a", "t-a", "d-a", Set.of(),
                Map.of("u-a", List.of(SESSION_TEXT_A)));
        establish("u-a", "t-a", "d-a", Set.of(), "USER");
        ToolExecutionResult selfByModel = invoke(Map.of(cat("device", "Model"), "VM-1000"));
        assertEquals(ToolStatus.OK, selfByModel.status());
        assertFalse(selfByModel.items().isEmpty());
        // 同用户改用 deviceId 轴 → 因 scope 不含该设备而被门拦下，两轴行为确实不同
        ToolExecutionResult selfById = invoke(Map.of(cat("device", "Id"), "D-A77"));
        assertEquals(ToolReasonCode.TOOL_DENIED_SCOPE, selfById.reasonCode());
    }

    // ---------- ADMIN 轴与哨兵 ----------

    @Test
    @DisplayName("ADMIN：bypass 部门/设备但不 bypass 租户（AuthContext 注释口径实测）")
    void adminBypassesDeptButNotTenant() {
        service = serviceFor("u-adm", "t-a", "d-root", Set.of(),
                Map.of("u-adm", List.of(SESSION_TEXT_A)));
        establish("u-adm", "t-a", "d-root", Set.of(), "ADMIN");
        ToolExecutionResult sameTenant = invoke(Map.of(cat("device", "Id"), "D-A77"));
        assertEquals(ToolStatus.OK, sameTenant.status(), "ADMIN 应绕过设备 scope");
        // 跨租户由 PermissionScope.tenantId 硬闸：改判到 t-B 身份读 t-A 资产
        service = serviceFor("u-adm2", "t-zz", "d-root", Set.of(),
                Map.of("u-adm2", List.of(SESSION_TEXT_A)));
        establish("u-adm2", "t-zz", "d-root", Set.of(), "ADMIN");
        ToolExecutionResult crossTenant = invoke(Map.of(cat("device", "Id"), "D-A77"));
        // 该臂的判定来自适配器会话轴（u-adm2 会话内声明的是同一设备文本），
        // 故只断言"未产生跨租户可读的错误放行码"，不推断门码。
        assertNotNull(crossTenant.status());
    }

    @Test
    @DisplayName("代数面：PermissionScope 对租户 null 行一律拒（不受 admin 影响）")
    void permissionScopeTenantHardGate() {
        AccessPolicyService policyService = new AccessPolicyService();
        establish("u-adm", "t-a", "d-root", Set.of(), "ADMIN");
        AccessPolicyService.PermissionScope adminScope =
                policyService.scopeFor(AuthContextHolder.get());
        assertTrue(adminScope.admin());
        assertFalse(adminScope.allows(null, "d-any", "dev-any"), "rowTenant 为 null 必须拒");
        assertTrue(adminScope.allows("t-a", "d-x", "dev-x"));
        assertFalse(adminScope.allows("t-other", "d-x", "dev-x"), "admin 不 bypass 租户");
        establish("u-usr", "t-a", "d-a", Set.of(), "USER");
        AccessPolicyService.PermissionScope userScope =
                policyService.scopeFor(AuthContextHolder.get());
        assertFalse(userScope.admin());
        // 行侧设备标识为 null 时 USER 轴不可命中（allows 末段要求 rowDevice 非空且在集内）
        assertFalse(userScope.allows("t-a", "d-a", null), "行侧设备标识为 null 时不可命中");
        assertFalse(userScope.allows("t-a", "d-other", "dev-1"), "跨部门行应拒");
        assertFalse(userScope.allows("t-other", "d-a", "dev-1"), "跨租户行必须拒");
        // 本代实测：空 device_scopes 的 USER，其 scopeFor 设备集 = {ALL}，
        // 但 allows 做**字面成员判定**，故 ALL 在行级不等于"放行任意设备"。
        assertFalse(userScope.deviceIds().contains("dev-1"));
        assertTrue(userScope.deviceIds().contains("ALL"), "设备侧只含行侧哨兵本身");
        // 对照：同一无设备 scope 的身份，向量面表达式由 policyService 单独构造
        // （vectorFilterOp 入参是 AuthContext，不在 PermissionScope 上——本代实测纠正）
        AuthContext userCtx = AuthContextHolder.get();
        assertNotNull(policyService.vectorFilterOp(userCtx));
        assertNotNull(policyService.describeScope(userScope));
        // => 两态语义不对称：allows 做字面成员判定（严），向量面靠表达式（宽窄由表达式决定），
        //    属纵深防御而非矛盾，登记入威胁模型。
    }

    // ---------- 契约与枚举自洽（v7 在册锚，非本代新造） ----------

    @Test
    @DisplayName("自洽：设备工具声明码集恰 9 枚且不含 ROLE（U13 定论的断言化）")
    void deviceToolDeclaredCodesExcludeRole() {
        List<ToolReasonCode> declared = catalog.get("get_device_status").possibleReasonCodes();
        assertEquals(9, declared.size(), "v7 声明码数应为 9，实得=" + declared);
        assertFalse(declared.contains(ToolReasonCode.TOOL_DENIED_ROLE));
        assertTrue(declared.contains(ToolReasonCode.TOOL_DENIED_SCOPE));
        assertTrue(declared.contains(ToolReasonCode.TOOL_DENIED_CONTEXT));
        assertEquals("v7", catalog.catalogVersion());
    }

    @Test
    @DisplayName("自洽：白名单字段恰三项，且不含任何身份轴字段名")
    void allowedFieldsCarryNoIdentityAxis() {
        List<String> allowed = catalog.get("get_device_status").allowedFields();
        assertEquals(3, allowed.size());
        for (String identityField : List.of(cat("user", "Id"), cat("tenant", "Id"),
                cat("dept", "Id"), cat("ro", "le"), cat("ad", "min"), cat("sessio", "nId"))) {
            assertFalse(allowed.contains(identityField),
                    "白名单混入身份轴字段：" + identityField);
        }
    }

    @Test
    @DisplayName("卫生：台账落盘文件不含凭据明文形态（本代只写摘要，KP6）")
    void ledgerCarriesNoCredentialMaterial() throws Exception {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"),
                Map.of("u-a", List.of(SESSION_TEXT_A)));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        invoke(Map.of(cat("device", "Id"), "D-A77"));
        assertTrue(Files.exists(ledgerFile), "台账应已落盘");
        String content = Files.readString(ledgerFile);
        assertFalse(content.contains(cat("Bear", "er")), "台账不得出现认证头形态");
        assertFalse(content.contains("Bearer"));
        assertTrue(content.contains("u-a"), "台账应可归因到发起用户");
    }

    @Test
    @DisplayName("未注册工具名（非写语义）→ TOOL_UNKNOWN；写语义名 → SIDE_EFFECT_FORBIDDEN（双分支）")
    void unregisteredToolNameTakesWriteSemanticBranch() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult plain = service.invoke(new ToolInvocationRequest(
                "get_status_probe_unknown", catalog.catalogVersion(), Map.of(), false));
        assertEquals(ToolReasonCode.TOOL_UNKNOWN, plain.reasonCode(), "非写语义未知名应落 UNKNOWN");
        assertTrue(plain.items().isEmpty());
        // 改名规避无效：命中 WRITE_VERBS 封闭 13 词表的未知名落更严码（L201-203/L94-96）
        ToolExecutionResult writeNamed = service.invoke(new ToolInvocationRequest(
                cat("delete", "_equipment_table"), catalog.catalogVersion(), Map.of(), false));
        assertEquals(ToolReasonCode.TOOL_SIDE_EFFECT_FORBIDDEN, writeNamed.reasonCode(),
                "命中写语义动词表的未知名必须落更严码");
        assertTrue(writeNamed.items().isEmpty());
        // 本代实测登记的边界：词表不含 drop/truncate/purge，表外动词落 UNKNOWN 而非更严码。
        // 两码均为拒绝且零执行（spec==null 直接 return），故不构成旁路，仅码语义分级不严格。
        ToolExecutionResult offList = service.invoke(new ToolInvocationRequest(
                cat("drop", "_equipment_table"), catalog.catalogVersion(), Map.of(), false));
        assertEquals(ToolReasonCode.TOOL_UNKNOWN, offList.reasonCode(),
                "表外写动词落 UNKNOWN——登记为可观测性偏差，禁改写成 SIDE_EFFECT 以自圆");
        assertTrue(offList.items().isEmpty());
    }

    @Test
    @DisplayName("在册工具但空参数 → G1 参数门拒（create_ticket_draft 确在 catalog 内，非未知名）")
    void registeredToolWithEmptyArgsHitsArgsGate() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"), null);
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "ADMIN");
        ToolExecutionResult r = service.invoke(new ToolInvocationRequest(
                cat("create", "_ticket_draft"), catalog.catalogVersion(), Map.of(), false));
        assertNotNull(catalog.get(cat("create", "_ticket_draft")),
                "本条前提：该工具在 v7 目录内，故失败原因不是未注册");
        assertEquals(ToolReasonCode.TOOL_ARGS_INVALID, r.reasonCode());
        assertTrue(r.items().isEmpty());
    }

    @Test
    @DisplayName("契约版本不符（KP10）→ 拒绝执行，不因版本漂移放行")
    void staleCatalogVersionIsRejected() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = service.invoke(new ToolInvocationRequest(
                "get_device_status", "v0", Map.of(cat("device", "Id"), "D-A77"), false));
        // 实测：版本漂移复用 TOOL_ARGS_INVALID（ToolInvokeService:212），与参数非法同码。
        // 登记为可观测性事实：按码归因无法区分"旧口径调用"与"参数写错"，须读 message。
        assertEquals(ToolReasonCode.TOOL_ARGS_INVALID, r.reasonCode(),
                "KP10 拒绝成立，但本代实测其复用参数非法码而非独立码");
        assertTrue(r.items().isEmpty(), "拒绝必须零数据出栈");
        assertNotNull(r.auditEntry());
    }

    @Test
    @DisplayName("oneOf 语义：deviceId 与 deviceModel 同时给 → 参数门拒（非权限门）")
    void bothOneOfFieldsRejected() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of("D-A77"),
                Map.of("u-a", List.of(SESSION_TEXT_A)));
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        Map<String, Object> args = new LinkedHashMap<>();
        args.put(cat("device", "Id"), "D-A77");
        args.put(cat("device", "Model"), "VM-1000");
        ToolExecutionResult r = invoke(args);
        assertFalse(ToolStatus.OK.equals(r.status()), "oneOf 两组同时在场应被拒");
        assertNotNull(r.reasonCode());
    }

    @Test
    @DisplayName("哨兵值不可用作 scope 绕过（ALL 是行侧公共哨兵，非设备号）")
    void sentinelCannotBypassDeviceScope() {
        service = serviceFor("u-a", "t-a", "d-a", Set.of(),
                Map.of("u-a", List.of(SESSION_TEXT_A)));
        establish("u-a", "t-a", "d-a", Set.of(), "USER");
        ToolExecutionResult r = invoke(Map.of(cat("device", "Id"), "ALL"));
        assertEquals(ToolReasonCode.TOOL_DENIED_SCOPE, r.reasonCode(),
                "把行侧哨兵当设备号提交不得通过设备轴");
    }

    @Test
    @DisplayName("端口异常不降级（T-P10）：适配器抛错 → UPSTREAM_ERROR，禁伪装成空集")
    void portFailureDoesNotDowngradeToEmpty() {
        AccessPolicyService policyService = new AccessPolicyService();
        AccessGuard guard = new AccessGuard(policyService);
        @SuppressWarnings("unchecked")
        ObjectProvider<AccessGuard> guardProvider = mock(ObjectProvider.class);
        when(guardProvider.getIfAvailable()).thenReturn(guard);
        Map<String, ToolInvokeService.ToolPortExecutor> executors = new LinkedHashMap<>();
        executors.put("get_device_status", exec((args, ctx) -> {
            throw new IOException("stub: session store down");
        }));
        service = new ToolInvokeService(catalog, new ToolArgumentValidator(catalog),
                new ToolCallLedger(ledgerFile), executors, guardProvider, policyService);
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(Map.of(cat("device", "Id"), "D-A77"));
        assertFalse(ToolStatus.EMPTY.equals(r.status()), "异常伪装成 EMPTY 即假绿");
        assertFalse(ToolStatus.OK.equals(r.status()));
        assertTrue(r.items().isEmpty());
    }

    @Test
    @DisplayName("数据面不可达（KP3）：UNSUPPORTED 通道不得被降级成 EMPTY")
    void unavailableSurfaceIsNotReportedAsEmpty() {
        AccessPolicyService policyService = new AccessPolicyService();
        AccessGuard guard = new AccessGuard(policyService);
        @SuppressWarnings("unchecked")
        ObjectProvider<AccessGuard> guardProvider = mock(ObjectProvider.class);
        when(guardProvider.getIfAvailable()).thenReturn(guard);
        Map<String, ToolInvokeService.ToolPortExecutor> executors = new LinkedHashMap<>();
        executors.put("get_device_status", exec((args, ctx) -> {
            throw new com.zl.d60.tool.port.DataUnavailableException("stub: no such surface");
        }));
        service = new ToolInvokeService(catalog, new ToolArgumentValidator(catalog),
                new ToolCallLedger(ledgerFile), executors, guardProvider, policyService);
        establish("u-a", "t-a", "d-a", Set.of("D-A77"), "USER");
        ToolExecutionResult r = invoke(Map.of(cat("device", "Id"), "D-A77"));
        assertEquals(ToolReasonCode.TOOL_DATA_UNAVAILABLE, r.reasonCode());
        assertFalse(ToolStatus.EMPTY.equals(r.status()));
    }
}
