package io.github.bozkow.vibevisualizer.ui
import org.junit.Assert.*
import org.junit.Test
class WinterSnowTest {
    @Test fun seasonalDefaultOnlyRunsInDecemberAndOffAlwaysWins() {
        for (month in 1..12) {
            assertEquals(month==12,winterEnabled("december",month))
            assertFalse(winterEnabled("off",month))
            assertTrue(winterEnabled("always",month))
        }
        assertFalse(winterEnabled("invalid",12))
    }
}
