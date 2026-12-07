package io.github.bozkow.vibevisualizer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.now
import io.github.bozkow.vibevisualizer.engine.E
import io.github.bozkow.vibevisualizer.audio.Audio
import kotlin.math.sin
import kotlin.math.pow
import io.github.bozkow.vibevisualizer.engine.Winter
import kotlin.random.Random

/** Seasonal background decoration inspired by Spicy Lyrics' winter mode, drawn on the existing frame clock. */
@Composable
internal fun WinterSnow() {
    if (!Winter.snow() || S.low || (E.reduceMotion() || S.str("bgStyle") != "dynamic") && !S.b("winterAlways") ||
        E.ambient || E.inPip || !E.visible || E.quiet || E.settingsPage != null || E.sheet != null || E.src == "none") return
    val flakes = remember { val random = Random(1225); FloatArray(240 * 4) { i ->
        when (i % 4) { 2 -> .4f + random.nextFloat() * .6f; else -> random.nextFloat() }
    } }
    val clock = remember { doubleArrayOf(now(), 0.0, 0.0) }
    val response = remember { SnowResponse() }
    Canvas(Modifier.fillMaxSize()) {
        E.drawTick.longValue
        val t = now(); val dt = (t-clock[0]).coerceIn(0.0, 100.0); clock[0] = t
        val live = Audio.realAudio && !Audio.away
        val energy = if (S.b("winterReact") && live) Audio.bgEnergy.coerceIn(0f,1f) else 0f
        response.step(dt,E.playingState,S.b("winterReact"),live,Audio.bgEnergy,Audio.bass,Audio.bgKick)
        if (E.playingState) { clock[1] += dt*response.fall; clock[2] += dt*response.wind }
        val seconds = (clock[1]/1000).toFloat(); val drift = clock[2] * .012 * density
        val count = (40 * 10.0.pow((S.i("winterAmount").coerceIn(25,200)-100)/100.0)).toInt().coerceIn(8,240)
        for (i in 0 until count) {
            val p = i*4
            val x = snowX(flakes[p], drift, flakes[p+3], size.width, 48f * density)
            val y = ((flakes[p+1]+seconds*(.018f+flakes[p+2]*.025f))%1f)*size.height
            // Fade both ends; a flake never appears abruptly at the screen boundary.
            val edge = minOf(y/48f,(size.height-y)/48f,x/(24f*density),(size.width-x)/(24f*density),1f).coerceIn(0f,1f)
            drawCircle(Color.White.copy(alpha = (.2f+flakes[p+2]*.3f+energy*.08f+response.pulse*.08f)*edge),
                (1f+flakes[p+2]*1.3f)*density, Offset(x,y))
        }
    }
}

/** Spicy Lyrics' seeded edge frost, adapted to the cover rather than the screen (AGPL-3.0).
 * Geometry is cached at the displayed size; the artwork beneath it stays sharp and untouched. */
internal fun Modifier.winterEdgeFrost(leftOnly: Boolean = false): Modifier = this.drawWithCache {
    val reach = minOf(size.width, size.height) * .1f
    val random = Random(0x5eed)
    val branches = androidx.compose.ui.graphics.Path()
    val grains = androidx.compose.ui.graphics.Path()
    fun point(): Pair<Offset, Float> {
        val depth = reach * random.nextFloat().pow(3)
        val along = random.nextFloat()
        return when (if (leftOnly) 2 else random.nextInt(4)) {
            0 -> Offset(along * size.width, depth) to (Math.PI.toFloat() / 2)
            1 -> Offset(along * size.width, size.height - depth) to (-Math.PI.toFloat() / 2)
            2 -> Offset(depth, along * size.height) to 0f
            else -> Offset(size.width - depth, along * size.height) to Math.PI.toFloat()
        }
    }
    fun branch(p: Offset, angle: Float, length: Float, level: Int) {
        val end = p + Offset(kotlin.math.cos(angle) * length, kotlin.math.sin(angle) * length)
        branches.moveTo(p.x, p.y); branches.lineTo(end.x, end.y)
        if (level == 0) return
        val forks = random.nextInt(2, 5)
        for (i in 1..forks) {
            val t = i.toFloat() / (forks + 1)
            val at = p + (end - p) * t
            val sub = length * (.45f - .25f * t)
            branch(at, angle + Math.PI.toFloat() / 3, sub, level - 1)
            branch(at, angle - Math.PI.toFloat() / 3, sub, level - 1)
        }
    }
    val perimeter = if (leftOnly) size.height / density else (size.width + size.height) * 2 / density
    repeat((perimeter / 1000 * 22).toInt().coerceIn(5, 48)) {
        val (p, angle) = point()
        branch(p, angle + (random.nextFloat() - .5f) * 1.6f, reach * (.12f + random.nextFloat() * .28f), 2)
    }
    repeat((perimeter * 1.6f).toInt().coerceIn(60, 1600)) {
        val (p, _) = point()
        val r = (.4f + random.nextFloat() * .9f) * density
        grains.addRect(androidx.compose.ui.geometry.Rect(p.x, p.y, p.x + r, p.y + r))
    }
    val ice = Color(0x1AE1EEFF)
    val left = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(ice, Color.Transparent), endX = reach)
    val right = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Transparent, ice), startX = size.width - reach, endX = size.width)
    val top = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(ice, Color.Transparent), endY = reach)
    val bottom = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, ice), startY = size.height - reach, endY = size.height)
    val corners = listOf(Offset.Zero, Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height)).map {
        androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0x1FEBF4FF),Color.Transparent),it,reach)
    }
    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(.6f * density, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    onDrawWithContent {
        drawContent()
        drawRect(left)
        if (!leftOnly) {
            drawRect(right); drawRect(top); drawRect(bottom)
            corners.forEach { drawRect(it) }
        }
        drawPath(branches, Color(0x28EBF4FF), style = stroke)
        drawPath(grains, Color(0x27F0F7FF))
    }
}

@Composable
internal fun WinterCoverFrost() {
    if (!Winter.snow() || !S.b("winterFrost") || S.low || E.ambient) return
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().then(Modifier.graphicsLayer()).winterEdgeFrost())
}
