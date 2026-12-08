package io.github.bozkow.vibevisualizer.core
import org.junit.Assert.*
import org.junit.Test
class LyricsStyleTest {
    @Test fun allThreeExplicitStylesRemainSelectable() {
        for (style in listOf("spicy", "simple", "focus")) assertEquals(style, supportedLyricsStyle(style, false))
    }
    @Test fun olderSettingsPreserveTheirStyleWithoutChangingCurrentBloomUsers() {
        assertEquals("focus", supportedLyricsStyle(null, true, false))
        assertEquals("simple", supportedLyricsStyle(null, false, true))
        assertEquals("spicy", supportedLyricsStyle(null, false, false))
        assertEquals("simple", supportedLyricsStyle("simple", false, false))
    }
    @Test fun freshDefaultsSelectFocusWithoutEnablingLyrics() {
        val d = Defaults.S
        assertEquals("focus", supportedLyricsStyle(d["lstyle"] as String, d["xFocus"] as Boolean, d["lsimple"] as Boolean))
        assertEquals(true, d["xFocus"])
        assertEquals(false, d["lsimple"])
        assertEquals(false, d["lyricsEnabled"])
    }
}
