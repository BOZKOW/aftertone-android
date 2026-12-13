package io.github.bozkow.vibevisualizer.core
import org.junit.Assert.*
import org.junit.Test
class RetryAfterTest {
    @org.junit.Test fun providerOutagesStaySeparateWhileRateLimitsKeepTheirScope() {
        org.junit.Assert.assertTrue(providerScopedCooldown(503, "/api/spotify-lyrics"))
        org.junit.Assert.assertTrue(providerScopedCooldown(503, "/api/lyrics"))
        org.junit.Assert.assertTrue(providerScopedCooldown(503, "/api/canvas"))
        org.junit.Assert.assertFalse(providerScopedCooldown(429, "/api/canvas"))
        org.junit.Assert.assertFalse(providerScopedCooldown(503, "/v1/app-config"))
    }

    @Test fun secondsAndHttpDatesAreEquivalentAndInvalidHeadersDontInventCooldowns() {
        val now=java.time.Instant.parse("2026-12-06T18:00:00Z").toEpochMilli()
        assertEquals(60_000L,retryAfterMs("60",now))
        assertEquals(60_000L,retryAfterMs("Sun, 6 Dec 2026 18:01:00 GMT",now))
        assertNull(retryAfterMs("not a deadline",now))
        assertNull(retryAfterMs(null,now))
        assertEquals(1000L,retryAfterMs("0",now))
    }
}
