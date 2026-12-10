package io.github.bozkow.vibevisualizer.engine

import org.junit.Assert.*
import org.junit.Test

class MotionFrameCadenceTest {
    @Test fun followsArtworkWithinUserPerformanceLimit() {
        assertEquals(1000.0/30,motionFrameIntervalMs(30f,60,true),.001)
        assertEquals(1000.0/60,motionFrameIntervalMs(60f,60,true),.001)
        assertEquals(1000.0/30,motionFrameIntervalMs(60f,30,true),.001)
        assertEquals(1000.0/24,motionFrameIntervalMs(24f,60,true),.001)
        assertEquals(200.0,motionFrameIntervalMs(60f,60,false),.001)
    }
    @Test fun unknownMetadataCannotCreateAnUnboundedOrOneFpsCaptureLoop() {
        assertEquals(1000.0/30,motionFrameIntervalMs(Float.NaN,60,true),.001)
        assertEquals(1000.0/30,motionFrameIntervalMs(0f,60,true),.001)
        assertEquals(1000.0/60,motionFrameIntervalMs(60f,0,true),.001)
        assertEquals(1000.0/120,motionFrameIntervalMs(240f,120,true),.001)
    }
}
