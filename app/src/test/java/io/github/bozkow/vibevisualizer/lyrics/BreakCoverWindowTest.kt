package io.github.bozkow.vibevisualizer.lyrics
import org.junit.Assert.*
import org.junit.Test
class BreakCoverWindowTest {
    @Test fun coverReturnsBeforeFocusPrerollAndNeverCoversNextSungLine() {
        assertFalse(breakCoverWindow(4.0,5.0,15.0,true))
        assertTrue(breakCoverWindow(10.0,5.0,15.0,true))
        assertFalse(breakCoverWindow(14.2,5.0,15.0,true))
        for (frame in 0..30) assertFalse(breakCoverWindow(14.8+frame/60.0,5.0,15.0,true))
        assertFalse(breakCoverWindow(7.0,5.0,9.0,true))
    }
}
