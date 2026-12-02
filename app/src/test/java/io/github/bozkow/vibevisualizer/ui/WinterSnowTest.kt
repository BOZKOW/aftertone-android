package io.github.bozkow.vibevisualizer.ui
import org.junit.Assert.*
import org.junit.Test
class WinterSnowTest {
    @Test fun winterTitlesMatchAcrossLanguagesAndRejectSimilarNames() {
        val winter = io.github.bozkow.vibevisualizer.engine.Winter
        assertTrue(winter.matches("Last Christmas", ""))
        assertTrue(winter.matches("Silent Night", ""))
        assertTrue(winter.matches("Track", "Feliz Navidad"))
        assertFalse(winter.matches("Notchristmas", ""))
        assertFalse(winter.matches("Noël Gallagher", ""))
        assertFalse(winter.matches("After Dark", "Mr.Kitty"))
    }
    @Test fun seasonalDefaultOnlyRunsInDecemberAndOffAlwaysWins() {
        for (month in 1..12) {
            assertEquals(month==12,winterEnabled("december",month))
            assertFalse(winterEnabled("off",month))
            assertTrue(winterEnabled("always",month))
        }
        assertFalse(winterEnabled("invalid",12))
    }
}
