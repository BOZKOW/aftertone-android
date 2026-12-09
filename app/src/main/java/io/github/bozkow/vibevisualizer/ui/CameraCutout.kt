package io.github.bozkow.vibevisualizer.ui

import android.graphics.Rect
import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView

/** Punch-hole bounds can be inset below y=0; unlike a notch they need not touch the screen edge. */
internal fun centredTopCamera(left: Int, top: Int, right: Int, bottom: Int, width: Int, height: Int): Boolean =
    width > 0 && height > 0 && right > left && bottom > top && top >= 0 && bottom < height * .2f &&
        kotlin.math.abs((left.toLong() + right) / 2f - width / 2f) < width * .15f

/** Observe arriving/changed native insets without replacing Compose's own inset listener. */
@Composable
internal fun rememberCameraCutout(): Rect? {
    val view = LocalView.current
    var cutout by remember(view) { mutableStateOf<Rect?>(null) }
    DisposableEffect(view) {
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            val metrics = view.context.getSystemService(android.view.WindowManager::class.java).currentWindowMetrics
            val bounds = metrics.bounds
            val physical = metrics.windowInsets.displayCutout ?: view.rootWindowInsets?.displayCutout
            cutout = physical?.boundingRects?.firstOrNull {
                centredTopCamera(it.left,it.top,it.right,it.bottom,bounds.width(),bounds.height())
            }?.let(::Rect)
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        view.post { listener.onGlobalLayout() }
        onDispose { if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
    }
    return cutout
}
