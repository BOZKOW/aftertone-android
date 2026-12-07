package io.github.bozkow.vibevisualizer.core
import org.junit.Assert.*
import org.junit.Test
class EventWindowTest {
    @Test fun eventEndsWithoutAnUpdateAndLeaseCannotStayEnabledForever() {
        val now=1_000_000L
        val event=EventWindow.valid(true,now-1000,now+2000,now+5000,now)!!
        assertTrue(event.available(now));assertFalse(event.available(now+2000))
        assertFalse(event.copy(enabled=false).available(now))
        assertFalse(event.copy(startsAt=now+1000).available(now))
        assertFalse(event.copy(endsAt=null).available(now+5000))
        assertNull(EventWindow.valid(true,now-1,null,now+EventWindow.MAX_LEASE_MS+1,now))
        assertNull(EventWindow.valid(true,now-1,null,now-1,now))
    }
    private fun instant(value: String) = java.time.Instant.parse(value).toEpochMilli()

    @Test fun pragueDecemberScheduleIncludesTheWholeLastMinuteButNotJanuary() {
        val start = instant("2026-11-30T23:00:00Z")
        val end = instant("2026-12-31T23:00:00Z")
        val now = end - 60_000
        val event = EventWindow.valid(true, start, end, end, now)!!
        assertFalse(event.available(start - 1))
        assertTrue(event.available(start))
        assertTrue(event.available(end - 60_000))
        assertTrue(event.available(end - 1))
        assertFalse(event.available(end))
        assertFalse(event.available(end + 1))
    }

    @Test fun scheduledStartEndAndLeaseWakeWithoutWaitingForNetworkOrSpinningAfterExpiry() {
        val event = EventWindow(true, 100_000, 200_000, 190_000)
        assertEquals(1L, event.nextCheckDelay(99_999))
        assertEquals(60_000L, event.nextCheckDelay(100_000))
        assertEquals(1L, event.nextCheckDelay(189_999))
        assertFalse(event.available(190_000))
        assertEquals(10_000L, event.nextCheckDelay(190_000))
        assertEquals(60_000L, event.nextCheckDelay(200_000))
        assertFalse(event.available(200_000))
    }

}
