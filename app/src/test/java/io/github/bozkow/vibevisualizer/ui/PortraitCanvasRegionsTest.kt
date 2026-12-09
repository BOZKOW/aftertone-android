package io.github.bozkow.vibevisualizer.ui

import org.junit.Assert.*
import org.junit.Test

class PortraitCanvasRegionsTest {
    @Test fun zonesFollowLayoutAndHaveSoftBoundaries() {
        assertEquals(1f,canvasRegionMask(50f,100f,null,40f),0f)
        assertEquals(.5f,canvasRegionMask(120f,100f,null,40f),.001f)
        assertEquals(0f,canvasRegionMask(150f,100f,null,40f),0f)
        assertEquals(.5f,canvasRegionMask(680f,null,700f,40f),.001f)
        assertEquals(1f,canvasRegionMask(720f,null,700f,40f),0f)
        assertEquals(0f,canvasRegionMask(400f,100f,700f,40f),0f)
        assertEquals(0f,canvasRegionMask(400f,null,null,40f),0f)
        assertEquals(1f,canvasRegionMask(400f,500f,null,40f),0f)
    }
}
