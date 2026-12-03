package io.github.bozkow.vibevisualizer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.now
import io.github.bozkow.vibevisualizer.engine.E
import io.github.bozkow.vibevisualizer.audio.Audio
import java.time.LocalDate
import kotlin.math.sin
import kotlin.math.pow
import io.github.bozkow.vibevisualizer.engine.Winter
import kotlin.random.Random

internal fun winterEnabled(mode: String, month: Int) = mode == "always" || mode == "december" && month == 12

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
        val seconds = (clock[1]/1000).toFloat(); val wind = (clock[2]/1000).toFloat()
        val count = (40 * 10.0.pow((S.i("winterAmount").coerceIn(25,200)-100)/100.0)).toInt().coerceIn(8,240)
        for (i in 0 until count) {
            val p = i*4
            val x = ((flakes[p] + wind*.006f + sin(wind*.22f+flakes[p+3]*6.28f)*.025f + response.pulse*.018f*flakes[p+2] + 1f)%1f)*size.width
            val y = ((flakes[p+1]+seconds*(.018f+flakes[p+2]*.025f))%1f)*size.height
            // Fade both ends; a flake never appears abruptly at the screen boundary.
            val edge = minOf(y/48f,(size.height-y)/48f,1f).coerceAtLeast(0f)
            drawCircle(Color.White.copy(alpha = (.2f+flakes[p+2]*.3f+energy*.08f+response.pulse*.08f)*edge),
                (1f+flakes[p+2]*1.3f)*density, Offset(x,y))
        }
    }
}

/** A static edge treatment inside CoverArt's rounded clip; never a full-screen frosting layer. */
@Composable
internal fun WinterCoverFrost() {
    if (!Winter.snow() || !S.b("winterFrost") || S.low || E.ambient) return
    val crystals = remember { val random=Random(2512); FloatArray(240) { random.nextFloat() } }
    Canvas(Modifier.fillMaxSize()) {
        val ice = Color(0x55D8F3FF)
        val clear = Color.Transparent
        val edge = minOf(size.width,size.height)*.075f
        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(ice,clear),endY=edge))
        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(clear,ice),startY=size.height-edge,endY=size.height))
        drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(ice,clear),endX=edge))
        drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(clear,ice),startX=size.width-edge,endX=size.width))
        for (i in 0 until 60) {
            val along=crystals[i*4];val depth=crystals[i*4+1]*edge*.7f
            val point=when(i%4) { 0->Offset(along*size.width,depth);1->Offset(size.width-depth,along*size.height);2->Offset(along*size.width,size.height-depth);else->Offset(depth,along*size.height) }
            val radius=(1f+crystals[i*4+2]*2)*density*(minOf(size.width,size.height)/(160f*density)).coerceIn(.18f,1f)
            drawCircle(Color.White.copy(alpha=.1f+crystals[i*4+3]*.18f),radius,point)
            drawLine(Color(0x44E8F8FF),point-Offset(radius*2,0f),point+Offset(radius*2,0f),density*.6f)
            drawLine(Color(0x44E8F8FF),point-Offset(0f,radius*2),point+Offset(0f,radius*2),density*.6f)
        }
    }
}
