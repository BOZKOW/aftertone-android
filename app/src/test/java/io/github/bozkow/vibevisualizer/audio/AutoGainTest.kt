package io.github.bozkow.vibevisualizer.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoGainTest {
    @Test fun sustainedOverloadRecoversWithoutFlatteningShortBeats() {
        val g = AutoGain()
        run(g,bars(.03f),5000)
        val first = g.gain(bars(.8f),64,16.0)
        val settled = run(g,bars(.8f),2500)
        assertTrue("$first -> $settled", settled < first*.6f)
        assertTrue(AutoGain.output(.8f*settled) < 1f)
    }
    @Test fun quietPassageRecoversWithinAFewSecondsAndBassHasNoShelf() {
        val g = AutoGain(); run(g,bars(.6f),5000)
        val before = g.gain(bars(.06f),64,16.0)
        val after = run(g,bars(.06f),5000)
        assertTrue(after > before*1.5f)
        val bands = FrequencyBands(72,48000)
        assertTrue(bands.sensitivityWeightAt(0) > 1.4f)
        assertEquals(1.18f,bands.sensitivityWeightAt(24),.001f)
        assertTrue(kotlin.math.abs(bands.sensitivityWeightAt(23)-bands.sensitivityWeightAt(24)) < .01f)
    }
    @Test fun midsAndTrebleHaveSmoothBoundedSensitivityWithoutLosingDynamics() {
        val bands = FrequencyBands(72,48000)
        assertTrue(bands.sensitivityWeightAt(36) > 1.18f)
        assertTrue(bands.sensitivityWeightAt(60) > 1.25f)
        for (i in 0 until 72) {
            val weight = bands.sensitivityWeightAt(i)
            assertTrue(weight in 1.18f..1.51f)
            if (i > 0) assertTrue(kotlin.math.abs(weight-bands.sensitivityWeightAt(i-1)) < .025f)
        }
        // Independent auto gains keep vocal/treble accents louder than quieter passages after the lift.
        for (i in listOf(36,60)) {
            val g = AutoGain()
            val weight = bands.sensitivityWeightAt(i)
            run(g,bars(.08f*weight),5000)
            val quiet = AutoGain.output(.08f*weight*g.gain(bars(.08f*weight),64,16.0))
            val accent = AutoGain.output(.4f*weight*g.gain(bars(.4f*weight),64,16.0))
            assertTrue(accent > quiet*2)
            assertTrue(accent < 1.1f)
        }
    }
    @Test fun inheritedCalibrationAdaptsWithoutAnInitialGainJump() {
        val g = AutoGain()
        val previous = run(g,bars(.2f),10000)
        val first = g.gain(bars(.6f),64,16.0)
        assertEquals(previous,first,.02f)
        val settled=run(g,bars(.6f),10000)
        assertTrue(settled < first)
        assertTrue(AutoGain.output(.6f*first) > AutoGain.output(.2f*previous))
    }
    private fun bars(v: Float, n: Int = 64) = FloatArray(n) { v }
    private fun run(g: AutoGain, raw: FloatArray, ms: Int): Float { var x = 0f; repeat(ms / 16) { x = g.gain(raw, raw.size, 16.0) }; return x }

    @Test fun sustainedSectionsKeepTheirLoudnessDifference() {
        val g = AutoGain()
        val quiet = AutoGain.output(.05f * run(g,bars(.05f),40000))
        val loud = AutoGain.output(.5f * run(g,bars(.5f),40000))
        assertTrue("quiet=$quiet loud=$loud", loud > quiet*2)
        val quietAgain = AutoGain.output(.05f * run(g,bars(.05f),40000))
        assertTrue(quietAgain < loud*.5f)
    }

    @Test fun aLoudTrackAfterAQuietTrackDoesNotInheritExcessiveGain() {
        val g = AutoGain()
        run(g,bars(.03f),10000)
        g.reset()
        val output = AutoGain.output(.7f*g.gain(bars(.7f),64,16.0))
        assertTrue(output > .5f && output < .95f)
    }

    @Test fun quietMusicHasBoundedExtraHeadroom() {
        val g = AutoGain(); val gain = run(g, bars(.05f), 30000)
        assertTrue(gain > 1f && gain <= AutoGain.MAX)
    }

    @Test fun oneSpikeDoesNotTurnEverythingDown() {
        val g = AutoGain(); run(g, bars(.3f), 5000)
        val before = g.gain(bars(.3f), 64, 16.0)
        val spike = bars(.3f).also { it[10] = 1.5f }
        repeat(6) { g.gain(spike, 64, 16.0) }   // ~100 ms
        val after = g.gain(bars(.3f), 64, 16.0)
        assertTrue("gain $before -> $after", after > before * .9f)
    }

    @Test fun silenceHoldsTheLevel() {
        val g = AutoGain(); val loud = run(g, bars(.5f), 3000)
        val afterSilence = run(g, bars(0f), 10000)
        assertEquals(loud, afterSilence, .01f)
    }

    @Test fun sustainedLouderPartChangesNormalizationOverSeconds() {
        val g = AutoGain(); run(g, bars(.2f), 5000)
        run(g, bars(.6f), 10000)
        assertTrue(g.level > .5f)
    }
    @Test fun beatsKeepTheirDynamicsInsteadOfBeingNormalizedToOneHeight() {
        val g = AutoGain(); run(g, bars(.3f), 5000)
        val before = g.gain(bars(.3f), 64, 16.0)
        val quiet = AutoGain.output(.15f * before)
        val loudGain = run(g, bars(.7f), 160)
        val loud = AutoGain.output(.7f * loudGain)
        assertTrue(loud > quiet * 2.5f)
        assertTrue(loudGain > before * .94f)
    }
    @Test fun loudPeaksStayDistinctBelowTheCeiling() {
        val peaks = listOf(.6f, 1.1f, 1.8f, 3f).map { AutoGain.output(it) }
        assertTrue(peaks.zipWithNext().all { (a, b) -> b > a })
        assertTrue(peaks.last() < 1.1f)
        assertEquals(0f, AutoGain.output(0f), 0f)
    }
    @Test fun quietOpeningDoesNotWaitSeveralSecondsForUsefulGain() {
        val gain = AutoGain().gain(bars(.06f), 64, 16.0)
        assertTrue(gain >= 3.5f && gain <= AutoGain.MAX)
    }

    @Test fun capturedSpectrumKeepsQuietAndLoudPassagesDistinct() {
        // Feed identical pitches at different amplitudes through the real PCM spectrum path.
        val analyser = Analyser()
        val spectrum = FloatArray(1024)
        val gain = AutoGain()
        fun passage(amplitude: Float): Float {
            val pcm = FloatArray(2048) { i -> amplitude * kotlin.math.sin(2.0 * Math.PI * 375 * i / 48000).toFloat() }
            var height = 0f
            repeat(625) {
                analyser.compute(pcm, .35f, spectrum)
                val raw = FloatArray(4) { j -> Math.pow((spectrum[15 + j] / 255f).toDouble(), 1.5).toFloat() }
                val g = gain.gain(raw, raw.size, 16.0)
                height = raw.maxOf { AutoGain.output(it * g) }
            }
            return height
        }
        val quiet = passage(.004f)
        val loud = passage(.1f)
        val quietAgain = passage(.004f)
        assertTrue("quiet=$quiet loud=$loud", loud > quiet * 1.25f)
        assertTrue("loud=$loud quietAgain=$quietAgain", quietAgain < loud * .8f)
    }

}
