package io.github.bozkow.vibevisualizer

import android.util.Log
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.lyrics.Line
import io.github.bozkow.vibevisualizer.lyrics.LyricsRenderer
import io.github.bozkow.vibevisualizer.lyrics.Tween

/** Exercise a separate native renderer; never changes media sessions, playback or the live lyrics. */
internal object FocusOverlapProbe {
    fun run() {
        val focus = S.b("xFocus")
        val r = LyricsRenderer()
        try {
            S.set("xFocus", true)
            r.size(1000f, 1200f, 1200f, 1080f, 2340f, 3f, 72f, 0f, 0f)
            r.set(listOf(Line(0.0, 30.0, "Held line"), Line(5.0, 8.0, "Short line"), Line(10.0, 14.0, "Next line")), true, true)
            val field = LyricsRenderer::class.java.getDeclaredField("lv").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST") fun rows() = field.get(r) as List<LyricsRenderer.LV>
            val scroll = LyricsRenderer::class.java.getDeclaredField("lyY").apply { isAccessible = true }
            r.frame(1000.0, 6.0, true)
            check(rows()[0].fv && rows()[1].fn)
            val slot = rows()[1].top + rows()[1].focusSlot.target
            r.frame(3000.0, 7.9, true)
            val before = (scroll.get(r) as Tween).target
            r.frame(3200.0, 8.1, true)
            check(rows()[0].fv && rows()[1].fu && !rows()[1].fn)
            check(rows()[1].fy.target < 0f)
            check((scroll.get(r) as Tween).target <= before + .5f)
            r.frame(5200.0, 11.0, true)
            check(rows()[0].fv && rows()[2].fn && rows()[1].fu)
            check(kotlin.math.abs(rows()[2].top + rows()[2].focusSlot.target - slot) < 1f)
            (scroll.get(r) as Tween).value(6000.0)
            rows().forEach { it.focusSlot.value(6000.0); it.fy.value(6000.0); it.opacity.value(6000.0) }
            val next = rows()[2]
            check(r.lineAt((scroll.get(r) as Tween).v + next.top + next.focusSlot.v + next.fy.v + next.h / 2) == 2)
            r.set(listOf(Line(0.0, 90.0, "Held")) + (1..12).map { Line(it * 4.0, it * 4.0 + 2, "Short") }, true, true)
            r.frame(7000.0, 49.0, true)
            check(rows()[0].fv && rows()[0].a)
            Log.i("VV-focus", "PASS: held primary, independent secondary exit, reused slot, no downward recenter")
        } catch (e: Exception) { Log.e("VV-focus", "FAIL: ${e.message}", e) }
        finally { S.set("xFocus", focus) }
    }
}
