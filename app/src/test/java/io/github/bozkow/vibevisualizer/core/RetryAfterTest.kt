package io.github.bozkow.vibevisualizer.core
import org.junit.Assert.*
import org.junit.Test
class RetryAfterTest {
    @Test fun secondsAndHttpDatesAreEquivalentAndInvalidHeadersDontInventCooldowns() {
        val now=java.time.Instant.parse("2026-12-06T18:00:00Z").toEpochMilli()
        assertEquals(60_000L,retryAfterMs("60",now))
        assertEquals(60_000L,retryAfterMs("Sun, 6 Dec 2026 18:01:00 GMT",now))
        assertNull(retryAfterMs("not a deadline",now))
        assertNull(retryAfterMs(null,now))
        assertEquals(1000L,retryAfterMs("0",now))
    }
}
