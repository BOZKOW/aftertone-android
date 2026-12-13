package io.github.bozkow.vibevisualizer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.clipRect
import io.github.bozkow.vibevisualizer.audio.Audio
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.engine.E
import io.github.bozkow.vibevisualizer.engine.Visuals
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

@Composable
fun BarsView(modifier: Modifier = Modifier) { SpectrumBars(modifier) }

/** The bar visualizer, drawn as the web app draws it: a soft dark edge so the bars never melt into the background, an
 *  optional glow, rounded bars that rest as small dots, the colors of the cover, and optional motion blur. */
@Composable
internal fun SpectrumBars(modifier: Modifier = Modifier) {
    if (Audio.away) return
    val st = remember { BarsState() }
    // the music plays on another device that the bars can't hear: they fade away
    val k by androidx.compose.animation.core.animateFloatAsState(if (Audio.away) 0f else 1f, androidx.compose.animation.core.tween(600), label = "baraway")
    if (k <= 0f) return
    // Glass bars (Settings → Visualizer): as the seek bar and the buttons: frosted on the player, see-through in the small window
    val glassy = S.b("barGlass")
    val paintFrost = if (glassy && LocalFrost.current) frostPainter() else null
    var at by remember { mutableStateOf(Offset.Zero) }
    Canvas(modifier.then(if (k < 1f) Modifier.graphicsLayer { alpha = k } else Modifier).then(if (paintFrost != null) Modifier.onGloballyPositioned { at = it.positionInWindow() } else Modifier)) {
        E.barsTick.longValue
        val n = Audio.N; val vals = Audio.vals; val pal = Visuals.pal
        if (n == 0 || vals.size < n || pal.size < n || size.width <= 0f) return@Canvas
        val W = size.width; val H = size.height
        val glow = S.b("glow") && !S.low
        val edge = ceil(W / n * (if (glow) .5f else .18f)) + 1; val step = (W - edge * 2) / n; val gp = step * S.i("gap") / 100f
        val bw = max(1f, step - gp); val maxH = H * .84f; val by = H * .95f; val rd = S.b("round") && bw > 2; val r = bw / 2
        val brush = st.brush(pal, W)
        // one path, emptied and refilled for each pass (a drawn path is copied when it's recorded), and the bars added
        // without a new object each
        fun pass(v: FloatArray, gr: Float): Path {
            val p = st.path; p.rewind(); val ap = p.asAndroidPath(); val hMin = if (rd) bw else 3f
            for (i in 0 until n) {
                val h = max(hMin, v[i] * maxH); val x = edge + i * step + gp / 2 - gr; val y = by - h - gr; val hh = h + gr * 2; val ww = bw + gr * 2
                if (rd) { val cr = min(r + gr, hh / 2); ap.addRoundRect(x, y, x + ww, y + hh, cr, cr, android.graphics.Path.Direction.CW) } else ap.addRect(x, y, x + ww, y + hh, android.graphics.Path.Direction.CW)
            }
            return p
        }
        // Feather the combined bar shapes rather than drawing a rectangular background.
        // Reuse the path for three cheap passes; gaps and bar geometry remain unchanged.
        if (!S.low) clipRect(0f, 0f, W, H) {
            drawPath(pass(vals, max(1f, bw * .32f)), Color.Black, alpha = .06f)
            drawPath(pass(vals, max(.7f, bw * .22f)), Color.Black, alpha = .10f)
            drawPath(pass(vals, max(.5f, bw * .12f)), Color.Black, alpha = .22f)
        }
        if (glassy) {
            val p = pass(vals, 0f)
            if (paintFrost != null) clipPath(p) { paintFrost(this, at) }
            drawPath(p, brush, alpha = .85f)   // tinted with the song's colours, or they'd all be one grey
            drawPath(p, GlassFill)
            drawPath(p, brush, alpha = .8f, style = Stroke(1.dp.toPx()))
            return@Canvas
        }
        // motion blur: the last frames, fading (the web app fades the canvas a little every frame)
        val blur = if (S.low) 0 else S.i("blur")
        if (blur > 0) {
            st.push(vals, n)
            val keep = blur / 100f * .9f
            var a = .95f * keep
            for (k in 1 until st.hist.size) { if (a < .03f) break; drawPath(pass(st.hist[st.hist.size - 1 - k], 0f), brush, alpha = a); a *= keep }
        } else st.hist.clear()
        if (!S.low) clipRect(0f, 0f, W, H) {
            if (glow) drawPath(pass(vals, bw * .4f), brush, alpha = .16f)
        }
        drawPath(pass(vals, 0f), brush)
    }
}

private class BarsState {
    private var version = -1L; private var w = 0f; private var b: Brush? = null
    val hist = ArrayList<FloatArray>()
    val path = Path()
    fun brush(pal: IntArray, width: Float): Brush {
        if (b != null && version == Visuals.palVersion && w == width) return b!!
        version = Visuals.palVersion; w = width
        val n = minOf(pal.size, 16)
        b = Brush.horizontalGradient(*Array(n) { i -> (i.toFloat() / (n - 1).coerceAtLeast(1)) to Color(pal[i * (pal.size - 1) / (n - 1).coerceAtLeast(1)]) }, startX = 0f, endX = width)
        return b!!
    }
    fun push(v: FloatArray, n: Int) {
        val frame = if (hist.size >= 40) hist.removeAt(0).takeIf { it.size == n } ?: FloatArray(n) else FloatArray(n)
        v.copyInto(frame, endIndex = n); hist.add(frame)
    }
    @Suppress("unused") fun pow(x: Float) = x.pow(1)
}
