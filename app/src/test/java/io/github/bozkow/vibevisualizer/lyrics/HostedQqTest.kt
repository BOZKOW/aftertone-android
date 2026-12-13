package io.github.bozkow.vibevisualizer.lyrics

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class HostedQqTest {
    private val song=SongMeta(title="Song",artist="Artist",duration=180.0)
    private fun answer(title:String="Song",end:Int=1000)=JSONObject().put("provider","qq").put("lyrics",
        "<QrcInfos><LyricInfo><Lyric_1 LyricContent=\"[ti:$title]&#10;[ar:Artist]&#10;[0,$end]Fixture(0,$end)\"/></LyricInfo></QrcInfos>".replace("&#10;","\n"))
    @Test fun matchingQrcKeepsProviderAndIntermediary() {
        val result=SourceParse.hostedQq(answer(),song)!!
        assertTrue(result.sync);assertEquals("qq",result.credit!!.source);assertEquals("Better Lyrics",result.credit!!.via)
    }
    @Test fun wrongRecordingForeignProviderAndImplausibleTimingAreRejected() {
        assertNull(SourceParse.hostedQq(answer("Song (Remix)"),song))
        assertNull(SourceParse.hostedQq(answer().put("provider","other"),song))
        assertNull(SourceParse.hostedQq(answer(end=250000),song))
    }
}
