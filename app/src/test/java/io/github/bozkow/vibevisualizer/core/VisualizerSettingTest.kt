package io.github.bozkow.vibevisualizer.core
import org.junit.Assert.*
import org.junit.Test
class VisualizerSettingTest {
    @Test fun legacyOffValuesCannotDisableLocalVisualization() {
        assertEquals("both", visualizerSetting("view", "lyrics"))
        assertEquals("phone", visualizerSetting("aCap", "off"))
        assertEquals(true, visualizerSetting("aAmbBars", false))
    }
    @Test fun captureChoiceAndVisualCustomizationArePreserved() {
        assertEquals("mic", visualizerSetting("aCap", "mic"))
        assertEquals(72, visualizerSetting("bars", 72))
        assertEquals(false, visualizerSetting("glow", false))
    }
}
