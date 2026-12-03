package io.github.bozkow.vibevisualizer.core

import org.junit.Assert.*
import org.junit.Test

class RequestGateTest {
    @Test fun burstIsBoundedAndRejectedRequestsDoNotExtendCooldown() {
        val gate = RequestGate(2, 1000)
        assertEquals(0L, gate.waitMs(100))
        assertEquals(0L, gate.waitMs(200))
        assertEquals(800L, gate.waitMs(300))
        assertEquals(100L, gate.waitMs(1000))
        assertEquals(0L, gate.waitMs(1100))
        assertEquals(100L, gate.waitMs(1100))
        assertEquals(0L, gate.waitMs(1200))
    }
    @Test fun speculativeTrafficCannotSpendForegroundReserve() {
        val gate = RequestGate(120, 60_000)
        repeat(80) { assertEquals(0L, gate.waitMs(0, reserve = 40)) }
        assertEquals(60_000L, gate.waitMs(0, reserve = 40))
        repeat(40) { assertEquals(0L, gate.waitMs(0)) }
        assertEquals(60_000L, gate.waitMs(0))
        // Rejected speculative requests neither extend the window nor consume future slots.
        assertEquals(1L, gate.waitMs(59_999, reserve = 40))
        assertEquals(0L, gate.waitMs(60_000, reserve = 40))
    }
    @Test fun probingBothGatesDoesNotSpendAnAllowance() {
        val global = RequestGate(3, 1000)
        val host = RequestGate(2, 1000)
        repeat(2) { global.waitMs(0); host.waitMs(0) }
        assertEquals(0L, global.waitMs(0, record = false))
        assertEquals(1000L, host.waitMs(0, record = false))
        assertEquals(0L, global.waitMs(0))
    }
    @Test fun longIdleResetsWindow() {
        val gate = RequestGate(1, 1000)
        assertEquals(0L, gate.waitMs(0))
        assertEquals(0L, gate.waitMs(99999))
    }
}
