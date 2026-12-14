package com.zl.d61.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.TestInfo;

/**
 * 代次归属：D61 新增测试支撑件（非 @Test 类）——故障测试报告的行采集器。
 *
 * <p><b>为什么需要它</b>：交付物①《MCP 故障测试报告》要求每行都能指回真实执行证据。
 * 本件在每臂内 {@link #record} 一行，运行结束（JVM 关闭钩子）时若环境位
 * {@code D61_EVIDENCE_DIR} 已给定，则把全量行以 JSONL 落到该目录——
 * 与 D60 的 {@code D60_EVIDENCE_DIR} 同一零 pom、零门控键机制（任务书 D-08 甲）。</p>
 *
 * <p>列序固定为九列（任务书 §6.5）：用例／传输面／注入点／前置配置／期望／实测／恢复代价／判定／时间戳。
 * 值内禁现凭据原文或其摘要（I10），禁现仓外绝对路径（L0）。</p>
 */
final class FaultLedger {

    static final ObjectMapper MAPPER = new ObjectMapper();
    private static final List<Map<String, Object>> ROWS = Collections.synchronizedList(new ArrayList<>());
    private static final int[] SEQ = {0};

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(FaultLedger::dump, "d61-fault-ledger-dump"));
    }

    private FaultLedger() {
    }

    static void record(TestInfo info, String transport, String injectionPoint, String precondition,
                       String expectation, String observed, String recoveryCost, String verdict) {
        synchronized (SEQ) {
            SEQ[0]++;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("caseId", "F" + String.format("%02d", SEQ[0]));
        row.put("testMethod", info == null ? "-" : info.getDisplayName());
        row.put("transport", transport);
        row.put("injectionPoint", injectionPoint);
        row.put("precondition", precondition);
        row.put("expectation", expectation);
        row.put("observed", observed);
        row.put("recoveryCost", recoveryCost);
        row.put("verdict", verdict);
        row.put("recordedAt", java.time.OffsetDateTime.now().toString());
        ROWS.add(row);
    }

    static List<Map<String, Object>> rows() {
        synchronized (ROWS) {
            return new ArrayList<>(ROWS);
        }
    }

    static int size() {
        return ROWS.size();
    }

    /** 仅当环境位给定目录时导出（不改 pom、不加门控键）。 */
    static void dump() {
        String dir = System.getenv("D61_EVIDENCE_DIR");
        if (dir == null || dir.isBlank() || ROWS.isEmpty()) {
            return;
        }
        try {
            Path target = Path.of(dir);
            Files.createDirectories(target);
            StringBuilder sb = new StringBuilder();
            for (Map<String, Object> row : rows()) {
                sb.append(MAPPER.writeValueAsString(row)).append('\n');
            }
            Files.write(target.resolve("fault-drill-rows.jsonl"),
                    sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // 导出失败不得影响测试结论（证据件缺失由状态件登记）。
        }
    }
}
