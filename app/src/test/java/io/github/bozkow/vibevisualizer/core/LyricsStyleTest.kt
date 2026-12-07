package io.github.bozkow.vibevisualizer.core

import org.junit.Assert.*
import org.junit.Test

class LyricsStyleTest {
    @Test fun retiredSpringAndUnknownSelectionsFallBackToBloom() {
        assertEquals("simple", supportedLyricsStyle("spicy", false))
        assertEquals("simple", supportedLyricsStyle("spicy", true))
        assertEquals("simple", supportedLyricsStyle("unsupported", false))
        assertEquals("simple", supportedLyricsStyle(null, false))
    }
    @Test fun bloomAndFocusSelectionsAndLegacyFocusArePreserved() {
        assertEquals("simple", supportedLyricsStyle("simple", false))
        assertEquals("focus", supportedLyricsStyle("focus", false))
        assertEquals("focus", supportedLyricsStyle(null, true))
    }
}
