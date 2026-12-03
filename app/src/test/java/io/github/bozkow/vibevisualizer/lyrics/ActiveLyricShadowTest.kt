package io.github.bozkow.vibevisualizer.lyrics

import org.junit.Assert.*
import org.junit.Test

class ActiveLyricShadowTest {
    @Test fun upcomingAndFinishedLinesNeverGetTheShadow() {
        val line = Line(10.0, 12.0, "A line")
        assertFalse(activeLyricShadow(line, 9.8, 15.0))
        assertTrue(activeLyricShadow(line, 10.0, 15.0))
        assertTrue(activeLyricShadow(line, 11.9, 15.0))
        assertFalse(activeLyricShadow(line, 12.0, 15.0))
    }
    @Test fun dotsAndUntimedTextHaveNoActiveShadow() {
        assertFalse(activeLyricShadow(Line(10.0, 12.0, "", dots = true), 11.0, null))
        assertFalse(activeLyricShadow(Line(null, null, "Untimed"), 11.0, null))
    }
    @Test fun linesWithoutAnEndStopAtTheNextLine() {
        val line = Line(10.0, null, "A line")
        assertTrue(activeLyricShadow(line, 11.0, 12.0))
        assertFalse(activeLyricShadow(line, 12.0, 12.0))
    }
}
