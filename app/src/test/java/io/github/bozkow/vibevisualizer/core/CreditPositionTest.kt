package io.github.bozkow.vibevisualizer.core
import org.junit.Assert.*
import org.junit.Test
class CreditPositionTest {
    @Test fun focusDoesNotReplaceBloomOrSpringSavedPlacement() {
        assertEquals("corner",effectiveCreditPosition(true,"lyrics"))
        assertEquals("lyrics",effectiveCreditPosition(false,"lyrics"))
        assertEquals("corner",effectiveCreditPosition(false,"corner"))
        assertEquals("corner",effectiveCreditPosition(false,"bad-import"))
    }
}
