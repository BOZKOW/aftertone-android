package io.github.bozkow.vibevisualizer.audio

import org.junit.Assert.*
import org.junit.Test

class CaptureSmoothingTest {
    @Test fun equalElapsedTimeHasEqualDecayAcrossCallbackRates() {
        fun decay(step: Double, count: Int): Float { var v=1f; repeat(count) { v*=captureSmoothing(step) }; return v }
        assertEquals(decay(20.0,5),decay(50.0,2),.00001f)
        assertEquals(.35f,captureSmoothing(20.0),.001f)
    }
    @Test fun callbackDiscontinuityRemainsBounded() {
        assertEquals(1f,captureSmoothing(-20.0),0f)
        assertTrue(captureSmoothing(10000.0) in 0f..1f)
    }
}
