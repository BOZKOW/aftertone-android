package io.github.bozkow.vibevisualizer.audio

import android.media.AudioDeviceInfo
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.log10

class CaptureVolumeTest {
    private val speaker = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER

    @Test fun mixerAttenuationIsUndoneBeforeLogCompression() {
        val gain = speakerCaptureGain(speaker,-12f,false)
        for (amplitude in listOf(2f,8f,24f,64f))
            assertEquals(capturedFrequencyLevel(amplitude,1f),capturedFrequencyLevel(amplitude/gain,gain),.0001f)
    }

    @Test fun compensationKeepsQuietPassagesAndBeatsDifferent() {
        val gain = speakerCaptureGain(speaker,-12f,false)
        val quiet = capturedFrequencyLevel(1.5f,gain)
        val loud = capturedFrequencyLevel(12f,gain)
        assertTrue(loud > quiet+70f)
        assertEquals(0f,capturedFrequencyLevel(0f,gain),0f)
        assertEquals(0f,capturedFrequencyLevel(12f,speakerCaptureGain(speaker,-12f,true)),0f)
    }

    @Test fun headphonesUsbAndUnknownOutputsAreNeverBoosted() {
        for (type in listOf(null,AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_USB_HEADSET,AudioDeviceInfo.TYPE_HDMI)) {
            assertEquals(1f,speakerCaptureGain(type,-24f,false),0f)
            assertEquals(1f,speakerCaptureGain(type,-24f,true),0f)
        }
        assertTrue(isBuiltinSpeakerOutput(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE))
    }

    @Test fun invalidCurvesHaveNoCorrectionAndExtremeGainIsBounded() {
        for (db in listOf(null,Float.NaN,Float.NEGATIVE_INFINITY,Float.POSITIVE_INFINITY,0f,5f))
            assertEquals(1f,speakerCaptureGain(speaker,db,false),0f)
        assertEquals(18f,20f*log10(speakerCaptureGain(speaker,-90f,false)),.0001f)
        assertEquals(0f,speakerCaptureGain(speaker,Float.NEGATIVE_INFINITY,true),0f)
    }

    @Test fun neutralScalingMatchesThePreviousCaptureMapping() {
        for (m in listOf(0f,.01f,1f,2f,8f,64f,128f,180f)) {
            val old=((20f*log10(m.coerceAtLeast(.001f)/128f)+48f)/48f*255f).coerceIn(0f,255f)
            assertEquals(old,capturedFrequencyLevel(m,1f),0f)
        }
    }
}
