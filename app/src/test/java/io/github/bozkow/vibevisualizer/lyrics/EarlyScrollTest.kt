package io.github.bozkow.vibevisualizer.lyrics

import org.junit.Assert.*
import org.junit.Test

class EarlyScrollTest {
    @Test fun previewKeepsTheSingerThroughItsLastWord() {
        assertTrue(holdSingerDuringPreview(9.8, 10.0, 9.95))
        assertTrue(holdSingerDuringPreview(9.949, 10.0, 9.95))
        assertFalse(holdSingerDuringPreview(9.95, 10.0, 9.95))
    }
    @Test fun normalOverlapAndMissingTimingKeepTheirExistingRules() {
        assertFalse(holdSingerDuringPreview(10.0, 10.0, 12.0))
        assertFalse(holdSingerDuringPreview(10.1, 10.0, 12.0))
        assertFalse(holdSingerDuringPreview(9.8, null, 10.0))
        assertFalse(holdSingerDuringPreview(9.8, 10.0, null))
    }
}
