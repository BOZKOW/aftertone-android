package io.github.bozkow.vibevisualizer.ui
import org.junit.Assert.*
import org.junit.Test
class LyricsBleedBoundaryTest {
    @Test fun bottomLimitTracksMaximumBarGeometryNotCurrentAmplitude() {
        assertEquals(1011f,visualizerMaximumTop(1000f,100f),.001f)
        assertEquals(11,lyricBleedBelow(1000f,300f,1011f))
        assertEquals(0,lyricBleedBelow(1000f,300f,null))
        assertEquals(0,lyricBleedBelow(1000f,300f,900f))
    }
}
