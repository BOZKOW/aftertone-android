package io.github.bozkow.vibevisualizer.engine

import org.junit.Assert.*
import org.junit.Test

class ArtworkBackgroundBlurTest {
    @Test fun gpuGaussianMatchesTheThreePassBoxVarianceAfterWarpScaling() {
        for (percent in listOf(1,17,30,60,100)) {
            val box=artworkBackgroundBlur(percent)
            val lo=kotlin.math.floor(box); val f=box-lo
            val expected=lo*(lo+1f)*(1f-f)+(lo+1f)*(lo+2f)*f
            val gpu=artworkBackgroundGaussianBlur(percent,320f,.82f)
            val sourceSigma=(gpu*.57735f+.5f)*.82f/(320f/128f)
            assertEquals(expected,sourceSigma*sourceSigma,.0001f)
        }
        assertEquals(0f,artworkBackgroundGaussianBlur(0),0f)
    }
    @Test fun zeroDisablesBlurAndExistingDefaultStrengthIsPreserved() {
        assertEquals(0f,artworkBackgroundBlur(0),0f)
        assertEquals(8f,artworkBackgroundBlur(60),0f)
        assertEquals(12f,artworkBackgroundBlur(100),0f)
    }
    @Test fun movingAndStillBackgroundsUseTheSamePercentageAtTheirRenderScale() {
        for(percent in listOf(0,10,30,60,100))
            assertEquals(artworkBackgroundBlur(percent)/128f,artworkBackgroundBlur(percent,320f)/320f,.00001f)
        assertEquals(0f,artworkBackgroundBlur(-1),0f)
        assertEquals(artworkBackgroundBlur(100),artworkBackgroundBlur(101),0f)
    }
}
