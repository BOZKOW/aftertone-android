package io.github.bozkow.vibevisualizer.lyrics

import android.content.Context
import android.os.SystemClock
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.Vibe

/** Separate from settings, credentials and imported files. No user content is stored here. */
object RetentionRuntime {
    private val prefs by lazy { Vibe.app.getSharedPreferences("lyrics-retention", Context.MODE_PRIVATE) }
    private val boot by lazy { android.provider.Settings.Global.getInt(Vibe.app.contentResolver, android.provider.Settings.Global.BOOT_COUNT, -1) }
    private val clock by lazy { RetentionClock(prefs.getLong("highWater",0), prefs.getLong("generation",0),
        prefs.getLong("elapsed",-1).takeIf { boot >= 0 && prefs.getInt("boot",-2) == boot && it >= 0 && it <= SystemClock.elapsedRealtime() }) }
    private var savedAt = 0L
    private var savedGeneration = Long.MIN_VALUE
    val days get() = if (S.b("lkeep30")) 30 else 7
    @Synchronized fun now(): Long {
        val value = clock.now(System.currentTimeMillis(), SystemClock.elapsedRealtime())
        if (value - savedAt >= 60_000 || clock.generation != savedGeneration) {
            prefs.edit().putLong("highWater",value).putLong("generation",clock.generation).putLong("elapsed",SystemClock.elapsedRealtime()).putInt("boot",boot).apply(); savedAt = value; savedGeneration = clock.generation
        }
        return value
    }
    val generation get(): Long { now(); return clock.generation }
    fun valid(r: LyricsResult): Boolean { if (!r.spicyDerived()) return true; val n = now(); return r.retained(n,clock.generation,days) }
    fun valid(p: LyricsProvenance?): Boolean = p == null || p.valid(now(),generation,days)
}
