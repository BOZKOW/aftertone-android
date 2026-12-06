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
}
