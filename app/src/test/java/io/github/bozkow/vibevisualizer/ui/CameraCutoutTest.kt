package io.github.bozkow.vibevisualizer.ui
import org.junit.Assert.*
import org.junit.Test
class CameraCutoutTest {
    @Test fun insetPunchHoleIsAcceptedAlongWithEdgeNotch() {
        assertTrue(centredTopCamera(510,24,570,84,1080,2340))
        assertTrue(centredTopCamera(510,0,570,80,1080,2340))
        assertFalse(centredTopCamera(0,510,84,570,2340,1080))
        assertFalse(centredTopCamera(0,24,60,84,1080,2340))
        assertFalse(centredTopCamera(510,800,570,860,1080,2340))
    }
}
