package io.github.bozkow.vibevisualizer.ui

import kotlin.math.exp

/** Motion response only; it never invents beats when no local audio is available. */
internal class SnowResponse {
    var fall = 1f; private set
    var wind = 1f; private set
    var pulse = 0f; private set
    fun step(dt: Double, playing: Boolean, enabled: Boolean, live: Boolean, energy: Float, bass: Float, kick: Float) {
        if (!playing || !dt.isFinite() || dt<=0) return
        val on=enabled && live
        val e=if(on) energy.coerceIn(0f,1f) else 0f
        val b=if(on) bass.coerceIn(0f,1f) else 0f
        val k=if(on) kick.coerceIn(0f,1f) else 0f
        val targetFall=1f+.65f*e+.55f*b+.8f*k
        val targetWind=1f+.4f*e+1.5f*k
        val blend=(1-exp(-dt.coerceAtMost(100.0)/(if(targetFall>fall) 55.0 else 300.0))).toFloat()
        fall+=(targetFall-fall)*blend;wind+=(targetWind-wind)*blend
        pulse+=(k-pulse)*(1-exp(-dt.coerceAtMost(100.0)/(if(k>pulse) 40.0 else 220.0))).toFloat()
    }
}
