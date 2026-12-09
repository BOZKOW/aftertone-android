package io.github.bozkow.vibevisualizer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.engine.E

/** Owners are disposed with their layouts, including the outgoing half of a player crossfade. */
internal object PortraitCanvasBounds {
    val header = mutableStateMapOf<Any, Rect>()
    val controls = mutableStateMapOf<Any, Rect>()
}

@Composable
internal fun Modifier.canvasBlurRegion(header: Boolean): Modifier {
    val owner = remember { Any() }
    val bounds = if (header) PortraitCanvasBounds.header else PortraitCanvasBounds.controls
    DisposableEffect(bounds) { onDispose { bounds.remove(owner) } }
    return onGloballyPositioned { bounds[owner] = it.boundsInWindow() }
}

internal fun canvasRegionMask(y: Float, headerEnd: Float?, controlsStart: Float?, feather: Float): Float {
    fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k*k*(3f-2f*k) }
    val f = feather.coerceAtLeast(1f)
    val top = headerEnd?.let { 1f-smooth((y-it)/f) } ?: 0f
    val bottom = controlsStart?.let { smooth((y-it+f)/f) } ?: 0f
    return maxOf(top, bottom)
}

/** One reusable GPU blur, masked to the measured portrait player regions. No video readback. */
@Composable
internal fun PortraitCanvasRegions(video: GraphicsLayer, videoSize: IntSize, opacity: Float) {
    val mode = S.str("cvPlayerBlur")
    val headerEnd = if (mode == "cover" || mode == "both") PortraitCanvasBounds.header.values.maxOfOrNull { it.bottom } else null
    val controlsStart = if (!io.github.bozkow.vibevisualizer.engine.Lyr.view.lyFree && (mode == "controls" || mode == "both"))
        PortraitCanvasBounds.controls.values.minOfOrNull { it.top } else null
    if (headerEnd == null && controlsStart == null) return
    val density = LocalDensity.current
    val feather = with(density) { 64.dp.toPx() }
    val radius = backgroundBlurRadius(S.bgblur, false)*256f/96f
    val effect = remember(radius) { BlurEffect(radius,radius,TileMode.Clamp) }
    val brushes = remember(headerEnd,controlsStart,feather,videoSize) {
        val height = videoSize.height.coerceAtLeast(1).toFloat()
        val stops = Array(65) { i -> i/64f to Color.Black.copy(alpha=canvasRegionMask(height*i/64f,headerEnd,controlsStart,feather)) }
        Brush.verticalGradient(*stops) to Brush.verticalGradient(*stops.map { it.first to it.second.copy(alpha=it.second.alpha*.22f) }.toTypedArray())
    }
    val blurred = rememberGraphicsLayer()
    val done = rememberGraphicsLayer()
    Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = opacity }) {
        if (E.playingState) E.drawTick.longValue
        if (videoSize.width <= 0 || videoSize.height <= 0) return@Canvas
        val w = 256
        val k = w / size.width
        val h = kotlin.math.ceil(size.height*k).toInt().coerceAtLeast(1)
        blurred.renderEffect = effect
        blurred.record(density,layoutDirection,IntSize(w,h)) { scale(k,k,pivot=Offset.Zero) { drawLayer(video) } }
        done.record(density,layoutDirection,IntSize(w,h)) { drawLayer(blurred) }
        scale(1f/k,1f/k,pivot=Offset.Zero) { drawLayer(done) }
        // Shade the same mask once to preserve readability on very bright Canvas frames.
        drawRect(brushes.first,blendMode=BlendMode.DstIn)
        drawRect(brushes.second)
    }
}
