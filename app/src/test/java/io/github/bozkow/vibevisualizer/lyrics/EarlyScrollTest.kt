package io.github.bozkow.vibevisualizer.lyrics

import org.junit.Assert.*
import org.junit.Test

class EarlyScrollTest {
    @Test fun previewCannotMoveTheSungRowUnderTheCoverEvenMidAnimation() {
        for (scroll in listOf(-900f, -300f, -220f, -100f)) {
            assertTrue(previewScrollFloor(scroll, 250f, 50f) + 250f >= 50f)
        }
        assertEquals(-100f, previewScrollFloor(-100f, 250f, 50f), 0f)
        assertEquals(-200f, previewScrollFloor(-900f, 250f, 50f), 0f)
    }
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
