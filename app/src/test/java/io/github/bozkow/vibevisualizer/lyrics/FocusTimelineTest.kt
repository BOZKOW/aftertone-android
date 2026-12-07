package io.github.bozkow.vibevisualizer.lyrics

import org.junit.Assert.*
import org.junit.Test

class FocusTimelineTest {
    private val lines = listOf(Line(0.0, 30.0, "Held"), Line(5.0, 8.0, "Short"), Line(10.0, 14.0, "Next"), Line(18.0, 22.0, "Later"))
    @Test fun heldLineSurvivesFinishedInterveningLines() {
        val t = FocusTimeline(lines)
        assertEquals(0, t.at(6.0).primary)
        assertEquals(listOf(1), t.at(6.0).singing)
        assertEquals(0, t.at(9.0).primary)
        assertTrue(t.at(9.0).due.isEmpty())
        assertEquals(0, t.at(11.0).primary)
        assertEquals(listOf(2), t.at(11.0).singing)
        assertTrue(t.ended(1, 11.0))
        assertEquals(0, t.at(20.0).primary)
        assertEquals(listOf(3), t.at(20.0).singing)
        assertTrue(t.at(30.0).out)
    }
    @Test fun heldLineSurvivesMoreThanSixInterveningLines() {
        val many = listOf(Line(0.0, 90.0, "Held")) + (1..12).map { Line(it * 4.0, it * 4.0 + 2, "Short") }
        assertEquals(0, FocusTimeline(many).at(49.0).primary)
        assertEquals(listOf(12), FocusTimeline(many).at(49.0).singing)
    }
    @Test fun dueLineAppearsEarlyButLeavesOnItsOwnEnd() {
        val t = FocusTimeline(lines)
        assertEquals(listOf(1), t.at(4.9).due)
        assertTrue(t.at(4.9).singing.isEmpty())
        assertFalse(t.ended(1, 7.999))
        assertTrue(t.ended(1, 8.0))
        assertTrue(t.at(8.0).due.isEmpty())
    }
    @Test fun secondaryLinesReuseTheSameSlotWithoutMovingPrimary() {
        val tops = listOf(0f, 80f, 160f, 240f)
        val heights = List(4) { 60f }
        val first = focusSlotOffsets(0, listOf(1), tops, heights, 20f)
        val next = focusSlotOffsets(0, listOf(2), tops, heights, 20f)
        assertEquals(0f, first[0]!!, 0f)
        assertEquals(0f, next[0]!!, 0f)
        assertEquals(tops[1] + first[1]!!, tops[2] + next[2]!!, 0f)
    }
    @Test fun collapsingBreakDotsCannotPullTheFocusedLineUnderTheHeader() {
        val viewportTop = 36f
        val beforeDotsCollapse = 500f
        val afterDotsCollapse = 367f // The 133 px dot row has disappeared.
        val before = focusHeldScroll(viewportTop - beforeDotsCollapse, beforeDotsCollapse, viewportTop)
        val after = focusHeldScroll(viewportTop - afterDotsCollapse, afterDotsCollapse, before + beforeDotsCollapse)
        assertEquals(viewportTop, before + beforeDotsCollapse, .001f)
        assertEquals(viewportTop, after + afterDotsCollapse, .001f)
    }
    @Test fun heldLineStillMovesUpForOverlapButDoesNotDipWhenSecondaryLineEnds() {
        val top = 500f
        val movedUp = focusHeldScroll(20f - top, top, 36f)
        assertEquals(20f, movedUp + top, .001f)
        val held = focusHeldScroll(36f - top, top, movedUp + top)
        assertEquals(20f, held + top, .001f)
    }

}
