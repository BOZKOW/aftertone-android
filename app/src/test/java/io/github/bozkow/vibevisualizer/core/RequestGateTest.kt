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
    @Test fun longIdleResetsWindow() {
        val gate = RequestGate(1, 1000)
        assertEquals(0L, gate.waitMs(0))
        assertEquals(0L, gate.waitMs(99999))
    }
}
