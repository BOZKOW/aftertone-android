package io.github.bozkow.vibevisualizer.audio

import org.junit.Assert.*
import org.junit.Test

class SessionGainTest {
    private fun bars(level: Float)=FloatArray(48) { level }
    private fun run(g: SessionGain,level: Float,ms: Int): Float {
        var gain=0f
        repeat(ms/20) { gain=g.gain(bars(level),48,20.0) }
        return gain
    }

    @Test fun quietPassagesDoNotGetBoostedAfterEstablishedLoudness() {
        val g=SessionGain()
        run(g,.5f,60_000)
        val before=g.gain(bars(.05f),48,20.0)
        val after=run(g,.05f,30_000)
        assertTrue("$before -> $after",after <= before*1.1f)
        val quiet=AutoGain.output(.05f*after)
        val loud=AutoGain.output(.5f*g.gain(bars(.5f),48,20.0))
        assertTrue(loud > quiet*4)
    }

    @Test fun familiarLoudSectionsDoNotTriggerFastGainReduction() {
        val g=SessionGain()
        repeat(30) { run(g,.12f,1000);run(g,.7f,1000) }
        val before=g.gain(bars(.12f),48,20.0)
        val during=run(g,.7f,4000)
        assertTrue(during > before*.95f)
        assertTrue(AutoGain.output(.7f*during)>AutoGain.output(.12f*before)*2)
    }

    @Test fun isolatedSpikeDoesNotChangeTheLearnedRange() {
        val g=SessionGain();run(g,.2f,60_000)
        val original=g.learnedRange()!!
        run(g,6f,100);run(g,.2f,1000)
        assertEquals(original,g.learnedRange())
    }

    @Test fun completeProcessRestartRetainsReferenceForAQuietOpening() {
        val first=SessionGain();run(first,.5f,60_000)
        val before=first.gain(bars(.5f),48,20.0)
        val saved=mapOf("phone" to List(3) { first.snapshot() })
        val decoded=GainMemoryCodec.decode(GainMemoryCodec.encode(saved))
        val reopened=SessionGain(decoded.getValue("phone")[0])
        val after=reopened.gain(bars(.05f),48,20.0)
        assertEquals(before,after,.005f)
        assertEquals(first.learnedRange(),reopened.learnedRange())
    }

    @Test fun silenceDoesNotReplaceMemoryAndHistoryIsBounded() {
        val g=SessionGain();run(g,.3f,10_000)
        val range=g.learnedRange()
        val before=g.gain(bars(.3f),48,20.0)
        val after=run(g,0f,30_000)
        assertEquals(before,after,.00001f)
        assertEquals(range,g.learnedRange())
        run(g,.3f,2_000_000)
        assertTrue(g.snapshot().weights.sum()<=SessionGain.WINDOW_MS)
        assertTrue(SessionGain.valid(g.snapshot()))
    }

    @Test fun inputsAreIndependentAndMalformedMemoryFallsBackSafely() {
        val phone=SessionGain();run(phone,.7f,10_000)
        val file=SessionGain();run(file,.08f,10_000)
        val restored=GainMemoryCodec.decode(GainMemoryCodec.encode(mapOf(
            "phone" to List(3) { phone.snapshot() },"file" to List(3) { file.snapshot() })))
        assertTrue(SessionGain(restored.getValue("phone")[0]).learnedRange()!!.high >
            SessionGain(restored.getValue("file")[0]).learnedRange()!!.high*4)
        assertTrue(GainMemoryCodec.decode("not json").isEmpty())
        assertTrue(GainMemoryCodec.decode("{\"version\":99}").isEmpty())
        assertFalse(SessionGain.valid(GainSnapshot(Float.NaN,List(64) { 0.0 })))
        assertFalse(SessionGain.valid(GainSnapshot(.3f,List(64) { -1.0 })))
        assertTrue(GainMemoryCodec.decode(GainMemoryCodec.encode(emptyMap())).isEmpty())
    }

    @Test fun aNewMuchLouderRecordingRecoversHeadroomWithoutTrackingEveryBeat() {
        val g=SessionGain();run(g,.03f,6000)
        val before=g.gain(bars(.8f),48,20.0)
        val after=run(g,.8f,3000)
        assertTrue(after < before*.6f)
        assertTrue(AutoGain.output(.8f*after)<1f)
    }

    @Test fun corruptInputProfileDoesNotDiscardOtherInputs() {
        val g=SessionGain();run(g,.3f,6000)
        val json=org.json.JSONObject(GainMemoryCodec.encode(mapOf("phone" to List(3) { g.snapshot() })))
        json.getJSONObject("profiles").put("file",org.json.JSONArray().put("broken"))
        val saved=GainMemoryCodec.decode(json.toString())
        assertTrue("phone" in saved)
        assertFalse("file" in saved)
    }

    @Test fun persistedDataContainsOnlyNumericalCalibration() {
        val g=SessionGain();run(g,.2f,6000)
        val saved=GainMemoryCodec.encode(mapOf("phone" to List(3) { g.snapshot() }))
        assertTrue(saved.contains("weights"))
        for (forbidden in listOf("lyrics","title","artist","audio","credential","timestamp"))
            assertFalse(saved.contains(forbidden))
    }
}
