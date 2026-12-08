package io.github.bozkow.vibevisualizer.ui

import io.github.bozkow.vibevisualizer.core.S
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import kotlin.math.roundToInt
import kotlin.math.PI
import kotlin.math.sin

private val playMorph by lazy { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }

/** Material 3 Expressive shape morphing: a circle that turns into a cookie while music plays. */
fun morphShape(progress: Float): Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = playMorph.toPath(progress.coerceIn(0f, 1f)).asComposePath()
        val m = androidx.compose.ui.graphics.Matrix(); m.scale(size.width, size.height); p.transform(m)
        return Outline.Generic(p)
    }
}

/** A seek bar whose played part is a wave while music plays (as Android's own media controls), with a pill thumb. */
@Composable
fun WavySeek(frac: Float, wavy: Boolean, onDrag: (Float) -> Unit, onDone: (Float) -> Unit, enabled: Boolean) {
    val tr = rememberInfiniteTransition(label = "wave")
    val phase by tr.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "phase")
    val amp by animateFloatAsState(if (wavy) 1f else 0f, tween(450), label = "amp")
    val drag by rememberUpdatedState(onDrag); val done by rememberUpdatedState(onDone)
    var last by remember { mutableFloatStateOf(0f) }
    val pct = (frac.coerceIn(0f, 1f) * 100).roundToInt()   // what TalkBack reads (see ThickSeek)
    Canvas(Modifier.fillMaxWidth().height(30.dp)
        .semantics {
            contentDescription = "Seek"; progressBarRangeInfo = ProgressBarRangeInfo(pct / 100f, 0f..1f)
            if (enabled) setProgress { v -> done(v.coerceIn(0f, 1f)); true }
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(onLongPress = { }) { o -> done((o.x / size.width).coerceIn(0f, 1f)) }   // (held and let go: no seek)
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectHorizontalDragGestures(onDragStart = { o -> last = (o.x / size.width).coerceIn(0f, 1f); drag(last) }, onDragEnd = { done(last) }, onDragCancel = { done(last) }) { ch, _ ->
                last = (ch.position.x / size.width).coerceIn(0f, 1f); drag(last)
            }
        }) {
        val y = size.height / 2; val w = size.width; val x = (frac.coerceIn(0f, 1f) * w)
        val sw = 4.dp.toPx(); val gap = 5.dp.toPx(); val a = 3.dp.toPx() * amp; val wl = 26.dp.toPx()
        if (x + gap < w) drawLine(Color.White.copy(alpha = if (enabled) .25f else .12f), Offset(x + gap, y), Offset(w, y), sw, StrokeCap.Round)
        if (x - gap > 0) {
            val p = Path(); var px = 0f
            p.moveTo(0f, y + sin(-phase) * a)
            while (px < x - gap) { px = minOf(px + 3f, x - gap); p.lineTo(px, y + sin(px / wl * 2 * PI.toFloat() - phase) * a) }
            drawPath(p, Color.White, style = Stroke(sw, cap = StrokeCap.Round))
        }
        if (enabled) drawRoundRect(Color.White, Offset(x - 2.dp.toPx(), y - 10.dp.toPx()), Size(4.dp.toPx(), 20.dp.toPx()), CornerRadius(2.dp.toPx()))
    }
}

/** The seek bar as Spicy Lyrics Mobile draws it: a thick pill with a soft outline that fills from the left, no thumb.
 *  [frac] is read when it's drawn, so a playing song only repaints the bar (it rebuilt the whole row every frame). */
@Composable
fun ThickSeek(frac: () -> Float, onDrag: (Float) -> Unit, onDone: (Float) -> Unit, enabled: Boolean, thick: androidx.compose.ui.unit.Dp = 12.dp, modifier: Modifier = Modifier, under: (DrawScope.(Offset) -> Unit)? = null) {
    val liquid = liquidOn()
    val lens = if (liquid) rememberLens() else null
    val backdrop = if (liquid) androidx.compose.ui.graphics.rememberGraphicsLayer() else null
    val drag by rememberUpdatedState(onDrag); val done by rememberUpdatedState(onDone)
    val clip = remember { Path() }   // [under]: what the track shows instead of what's behind it (Frost)
    var last by remember { mutableFloatStateOf(0f) }
    // what TalkBack reads, in whole percent: it changes every second or two, not every frame. Each change makes Compose
    // go over the whole screen again for accessibility, and with any accessibility service on (a lot of phones have one)
    // that took a third of the phone's time and made every animation stutter
    val now by rememberUpdatedState(frac)
    val pct by remember { derivedStateOf { (now().coerceIn(0f, 1f) * 100).roundToInt() } }
    Box(modifier.fillMaxWidth().height(30.dp)
        .semantics {
            contentDescription = "Seek"; progressBarRangeInfo = ProgressBarRangeInfo(pct / 100f, 0f..1f)
            if (enabled) setProgress { v -> done(v.coerceIn(0f, 1f)); true }
        }
        .pointerInput(enabled) { if (!enabled) return@pointerInput; detectTapGestures(onLongPress = { }) { o -> done((o.x / size.width).coerceIn(0f, 1f)) } }   // (held and let go: no seek)
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectHorizontalDragGestures(onDragStart = { o -> last = (o.x / size.width).coerceIn(0f, 1f); drag(last) }, onDragEnd = { done(last) }, onDragCancel = { done(last) }) { ch, _ ->
                last = (ch.position.x / size.width).coerceIn(0f, 1f); drag(last)
            }
        }) {
        // Progress ticks repaint only the white fill. The backdrop keeps its own layer/input invalidations.
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
        val h = thick.toPx(); val y = (size.height - h) / 2; val r = CornerRadius(h / 2); val w = size.width
        clip.reset(); clip.addRoundRect(RoundRect(0f, y, w, y + h, r))
        if (under != null) clipPath(clip) {
            if (lens != null && backdrop != null && w >= 1f && h >= 1f) {
                backdrop.renderEffect = lens.effect(w, h, h / 2)
                backdrop.record(androidx.compose.ui.unit.IntSize(w.roundToInt(), h.roundToInt())) { under(Offset(0f, y)) }
                translate(0f, y) { drawLayer(backdrop) }
            } else under(Offset.Zero)
        }
        // your bar, in the glass the rest of the app has (0.58.2, the owner: "keep my design but the glass from the rest"):
        // its body (the dark base, the song's colour) and its rim catching the light at the top
        clipPath(clip) { inset(0f, y, 0f, y) { glassBody(0f, if (enabled) 1f else .5f) } }
        drawRoundRect(GlassRim, Offset(.5f, y + .5f), Size(w - 1f, h - 1f), r, style = Stroke(1.dp.toPx()))
        }
        Canvas(Modifier.matchParentSize()) {
            val h = thick.toPx(); val y = (size.height - h) / 2; val r = CornerRadius(h / 2)
            val x = frac().coerceIn(0f, 1f) * size.width
            if (x > 0f) {
                // Reveal a full-size pill through the track, keeping the cap circular even below one bar-height.
                clip.reset(); clip.addRoundRect(RoundRect(0f, y, size.width, y + h, r))
                clipPath(clip) { drawRoundRect(Color.White, Offset(minOf(0f, x - h), y), Size(maxOf(h, x), h), r) }
            }
        }
    }
}
