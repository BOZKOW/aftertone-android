package io.github.bozkow.vibevisualizer.audio
import org.junit.Assert.*
import org.junit.Test
class LocalAudioTimelineTest {
    @Test fun delayedFirstReadAndReturningToTheAppDoNotRebasePlaybackToZero() {
        val timeline = LocalAudioTimeline(); timeline.flushed(0,48000)
        assertEquals(48000L,timeline.frameAt(1000.0))
        assertEquals(2880000L,timeline.frameAt(60000.0))
    }
    @Test fun seeksAndGaplessTransitionsKeepTheCorrectDecodedFrame() {
        val timeline = LocalAudioTimeline(); timeline.positionChanged(10000.0); timeline.flushed(75000,48000)
        assertEquals(75000L,timeline.frameAt(10000.0))
        assertEquals(123000L,timeline.frameAt(11000.0))
        timeline.nextItem(20000.0)
        assertEquals(555000L,timeline.frameAt(0.0))
    }
}
