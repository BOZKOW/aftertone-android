package io.github.bozkow.vibevisualizer.lyrics

/** Cached boundaries keep overlap decisions independent of intervening lines and word count. */
internal class FocusTimeline(private val lines: List<Line>) {
    private val ends = DoubleArray(lines.size) { i ->
        if (lines[i].dots) lines.getOrNull(i + 1)?.t?.minus(.2) ?: lines[i].t ?: 0.0
        else lineEnd(lines[i]) ?: lines.getOrNull(i + 1)?.t ?: Double.POSITIVE_INFINITY
    }
    data class Frame(val primary: Int, val out: Boolean, val due: List<Int>, val singing: List<Int>)
    fun ended(i: Int, position: Double) = i in ends.indices && position >= ends[i]
    fun at(position: Double): Frame {
        val last = findIdx(lines, position + .2)
        if (last < 0) return Frame(-1, false, emptyList(), emptyList())
        val first = (0..last).firstOrNull { !ended(it, position) } ?: last
        val due = ((first + 1)..last).filter { !lines[it].dots && !ended(it, position) }
        return Frame(first, ended(first, position), due, due.filter { position >= (lines[it].t ?: Double.POSITIVE_INFINITY) })
    }
}

/** Finished secondary lines keep their exit pose; the remaining lines reuse slots below the held line. */
internal fun focusSlotOffsets(primary: Int, following: List<Int>, tops: List<Float>, heights: List<Float>, gap: Float): Map<Int, Float> {
    if (primary !in tops.indices) return emptyMap()
    var next = tops[primary] + heights[primary] + gap
    return buildMap {
        put(primary, 0f)
        for (i in following.sorted()) {
            put(i, next - tops[i])
            next += heights[i] + gap
        }
    }
}

/** Hold the focused line in viewport coordinates, independent of collapsing dot rows above it. */
internal fun focusHeldScroll(targetY: Float, primaryTop: Float, heldViewportTop: Float): Float =
    minOf(targetY + primaryTop, heldViewportTop) - primaryTop
