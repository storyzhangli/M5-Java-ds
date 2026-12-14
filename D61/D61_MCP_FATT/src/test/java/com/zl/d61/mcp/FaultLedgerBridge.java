package com.zl.d61.mcp;

import org.junit.jupiter.api.TestInfo;

/**
 * 代次归属：D61 新增测试支撑件（非 @Test 类）——{@link FaultLedger} 的跨包写入口。
 *
 * <p>{@code FaultLedger} 为包私有（测试件不外泄到 main 面），而 {@code access} 包的
 * 分流臂也要落同一份故障行；本件只做转发，不加判据、不做汇总。</p>
 */
public final class FaultLedgerBridge {

    private FaultLedgerBridge() {
    }

    public static void record(TestInfo info, String transport, String injectionPoint, String precondition,
                              String expectation, String observed, String recoveryCost, String verdict) {
        FaultLedger.record(info, transport, injectionPoint, precondition, expectation, observed,
                recoveryCost, verdict);
    }
}
