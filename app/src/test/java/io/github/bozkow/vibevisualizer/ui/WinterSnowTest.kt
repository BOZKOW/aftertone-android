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
    @Test fun visibleSnowMovesContinuouslyAcrossBeatsAndWrapsOffscreen() {
        val response=SnowResponse();var drift=0.0
        var previous=snowX(.8f,drift,.2f,1080f,48f)
        repeat(30_000) { frame ->
            val kick=if(frame % 25 == 0) 1f else 0f
            response.step(16.0,true,true,true,.8f,.8f,kick)
            drift+=16*.012*response.wind
            val x=snowX(.8f,drift,.2f,1080f,48f)
            if(previous in 0f..1080f && x in 0f..1080f) assertTrue(kotlin.math.abs(x-previous)<2f)
            previous=x
        }
    }
}
