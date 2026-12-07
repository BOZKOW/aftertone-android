package io.github.bozkow.vibevisualizer.ui

import org.junit.Assert.*
import org.junit.Test

class PlayerBarChoicesTest {
    @Test fun lyricsOffKeepsFourUsefulChoicesPlusSettingsWithoutChangingSavedChoices() {
        val saved = listOf("resync", "timing", "again", "songs")
        val resolved = playerBarChoices(saved, false)
        assertEquals(listOf("audio", "canvas", "rotate", "songs"), resolved)
        assertEquals(4, resolved.size)
        assertTrue(resolved.none { it in LYRICS_BAR_ACTIONS })
        assertEquals(saved, playerBarChoices(saved, true))
    }
    @Test fun replacementsDoNotDuplicateSavedActionsOrTheAudioSourceDestination() {
        val resolved = playerBarChoices(listOf("where", "canvas", "rom", "tr"), false)
        assertEquals(listOf("where", "canvas", "rotate", "songs"), resolved)
    }
    @Test fun explicitEmptySlotsAndLegacyChoicesArePreservedAppropriately() {
        assertEquals(listOf("none", "bars", "audio", "songs"), playerBarChoices(listOf("none", "lyrics", "viz", "songs"), false))
        assertEquals(listOf("bars", "timing"), playerBarChoices(listOf("lyrics", "viz"), true))
    }
}
