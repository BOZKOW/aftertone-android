package io.github.bozkow.vibevisualizer.core

import org.junit.Assert.*
import org.junit.Test

class LyricsCooldownTest {
    @Test fun restoringAnExistingDeadlineDoesNotStartANewMinute() {
        var now = 100L
        val gate = LyricsCooldown { now }
        gate.restore(10_000)
        now += 9999
        assertEquals(1L, gate.remainingMs())
        now++
        gate.check()
        gate.restore(0)
        gate.check()
    }
    @Test fun aLongerAuthoritativeRetryAfterCanExtendTheDeadline() {
        var now = 0L
        val gate = LyricsCooldown { now }
        gate.start()
        now = 1000
        gate.start(120_000)
        assertEquals(120_000L, gate.remainingMs())
        now = 60_000
        gate.start()
        assertEquals(61_000L, gate.remainingMs())
    }
    @Test fun warningLastsAnEntireMinuteAtTheExactBoundary() {
        var now = 100L
        val gate = LyricsCooldown { now }
        gate.check()
        gate.start()
        assertEquals(60_000L, gate.remainingMs())
        now += 59_999
        assertEquals(1L, gate.remainingMs())
        assertThrows(LyricsRateLimited::class.java) { gate.check() }
        now++
        gate.check()
        assertEquals(0L, gate.remainingMs())
    }
    @Test fun switchingSongsAndRepeatedRejectionsCannotRestartTheMinute() {
        var now = 0L
        val gate = LyricsCooldown { now }
        gate.start()
        repeat(59) { now += 1000; gate.start(); assertThrows(LyricsRateLimited::class.java) { gate.check() } }
        now = 60_000
        gate.check()
        gate.start()
        assertEquals(60_000L, gate.remainingMs())
    }
    @Test fun longerServerRetryAfterIsRespectedButShorterDoesNotTruncateMinute() {
        var now = 0L
        val gate = LyricsCooldown { now }
        gate.start(2000)
        assertEquals(60_000L, gate.remainingMs())
        now = 60_000
        gate.start(90_000)
        now = 120_000
        assertEquals(30_000L, gate.remainingMs())
    }
}
