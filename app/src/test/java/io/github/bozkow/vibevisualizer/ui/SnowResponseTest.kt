package io.github.bozkow.vibevisualizer.ui
import org.junit.Assert.*
import org.junit.Test
class SnowResponseTest {
    @Test fun bassHitsChangeMotionQuicklyAndReleaseSmoothly() {
        val s=SnowResponse()
        repeat(5) { s.step(16.0,true,true,true,.7f,.8f,1f) }
        assertTrue(s.fall>2f);assertTrue(s.wind>2f);assertTrue(s.pulse>.7f)
        val before=s.fall;s.step(16.0,true,true,true,0f,0f,0f)
        assertTrue(s.fall<before && s.fall>1f)
        repeat(150) { s.step(16.0,true,true,true,0f,0f,0f) };assertEquals(1f,s.fall,.01f)
    }
    @Test fun disabledOrAbsentAudioNeverProducesSyntheticBeats() {
        for(live in listOf(false,true)) {
            val s=SnowResponse();repeat(20){s.step(16.0,true,false,live,1f,1f,1f)}
            assertEquals(1f,s.fall,0f);assertEquals(0f,s.pulse,0f)
        }
        val s=SnowResponse();repeat(20){s.step(16.0,true,true,false,1f,1f,1f)}
        assertEquals(1f,s.wind,0f);assertEquals(0f,s.pulse,0f)
    }
    @Test fun pauseHoldsTheMotionResponse() {
        val s=SnowResponse();s.step(100.0,true,true,true,1f,1f,1f)
        val fall=s.fall;val pulse=s.pulse
        repeat(20){s.step(16.0,false,true,true,0f,0f,0f)}
        assertEquals(fall,s.fall,0f);assertEquals(pulse,s.pulse,0f)
    }
}
