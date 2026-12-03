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
    @Test fun fallbackFanoutCannotStarvePreferredLyricsAndCanvas() {
        val gate = RequestGate(120, 60_000)
        val speculative = RequestPriority.select(true, true, "canvas")
        val fallback = RequestPriority.select(false, false, "lrclib")
        val preferred = RequestPriority.select(false, true, "lrclib")
        val canvas = RequestPriority.select(false, false, "canvas")
        repeat(60) { assertEquals(0L, gate.waitMs(0, reserve = speculative.globalReserve)) }
        assertEquals(60_000L, gate.waitMs(0, reserve = speculative.globalReserve))
        // Ten fallback sources making two requests each exhaust only their own share.
        repeat(20) { assertEquals(0L, gate.waitMs(0, reserve = fallback.globalReserve)) }
        repeat(10) { assertEquals(60_000L, gate.waitMs(0, reserve = fallback.globalReserve)) }
        repeat(20) {
            assertEquals(0L, gate.waitMs(0, reserve = preferred.globalReserve))
            assertEquals(0L, gate.waitMs(0, reserve = canvas.globalReserve))
        }
        assertEquals(120, gate.count(0))
        assertEquals(60_000L, gate.waitMs(0, reserve = preferred.globalReserve))
    }
    @Test fun fallbackTrafficCannotSpendPrimaryHostReserve() {
        val gate = RequestGate(30, 10_000)
        repeat(20) { assertEquals(0L, gate.waitMs(0, reserve = RequestPriority.FALLBACK.hostReserve)) }
        assertEquals(10_000L, gate.waitMs(0, reserve = RequestPriority.FALLBACK.hostReserve))
        repeat(10) { assertEquals(0L, gate.waitMs(0, reserve = RequestPriority.PRIMARY.hostReserve)) }
        assertEquals(10_000L, gate.waitMs(0))
    }
    @Test fun visibleAvatarsLoadAfterFallbackSaturationWithoutSpendingLastPrimarySlots() {
        val gate = RequestGate(120, 60_000)
        repeat(80) { assertEquals(0L, gate.waitMs(0, reserve = RequestPriority.FALLBACK.globalReserve)) }
        val avatar = RequestPriority.select(false, false, "avatar")
        repeat(20) { assertEquals(0L, gate.waitMs(0, reserve = avatar.globalReserve)) }
        assertEquals(60_000L, gate.waitMs(0, reserve = avatar.globalReserve))
        repeat(20) { assertEquals(0L, gate.waitMs(0, reserve = RequestPriority.PRIMARY.globalReserve)) }
        assertEquals(60_000L, gate.waitMs(0))
    }
    @Test fun longIdleResetsWindow() {
        val gate = RequestGate(1, 1000)
        assertEquals(0L, gate.waitMs(0))
        assertEquals(0L, gate.waitMs(99999))
    }
}
