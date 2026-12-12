package io.github.bozkow.vibevisualizer.core

import kotlinx.coroutines.launch

/** Monotonic, shared by presentation and all lyric requests. Rejected attempts never renew it. */
internal class LyricsCooldown(private val clock: () -> Long) {
    private var until = 0L
    @Synchronized fun remainingMs(): Long = (until - clock()).coerceAtLeast(0)
    @Synchronized fun start(retryAfterMs: Long = 0) {
        val remaining = remainingMs()
        if (remaining == 0L) until = clock() + maxOf(60_000L, retryAfterMs)
        else if (retryAfterMs > remaining) until = clock() + retryAfterMs
    }
    @Synchronized fun restore(remainingMs: Long) { if (remainingMs > 0) until = maxOf(until, clock() + remainingMs) }
    fun check() { if (remainingMs() > 0) throw LyricsRateLimited() }
}
internal class LyricsRateLimited : Exception("Lyrics paused for a minute after rate limiting")
internal object LyricsRequests {
    val cooldown = LyricsCooldown { android.os.SystemClock.elapsedRealtime() }
    val services = setOf("spicy", "spotifylyr", "amll", "unison", "lrclib", "netease", "lrcmux", "lrcred", "kugou", "qq", "kuwo", "google", "deepl", "libre", "ai", "gemini")
    private val calls = java.util.concurrent.ConcurrentHashMap.newKeySet<okhttp3.Call>()
    fun register(call: okhttp3.Call) { calls.add(call); if (cooldown.remainingMs() > 0) call.cancel() }
    fun unregister(call: okhttp3.Call) { calls.remove(call) }
    private fun boot(ctx: android.content.Context) = android.provider.Settings.Global.getInt(ctx.contentResolver, "boot_count", -1)
    fun restore(ctx: android.content.Context) {
        val prefs = ctx.getSharedPreferences("lyrics-cooldown", android.content.Context.MODE_PRIVATE)
        val elapsed = android.os.SystemClock.elapsedRealtime()
        val remaining = if (boot(ctx) >= 0 && prefs.getInt("boot", -2) == boot(ctx))
            prefs.getLong("elapsedEnd", 0) - elapsed
        else {
            val wall = System.currentTimeMillis()
            if (wall < prefs.getLong("savedWall", 0)) prefs.getLong("remaining", 0)
            else prefs.getLong("wallEnd", 0) - wall
        }
        cooldown.restore(remaining.coerceIn(0, 86_400_000L))
    }
    fun pause(retryAfterMs: Long = 0) {
        cooldown.start(retryAfterMs)
        val remaining = cooldown.remainingMs()
        val wall = System.currentTimeMillis()
        Vibe.app.getSharedPreferences("lyrics-cooldown", android.content.Context.MODE_PRIVATE).edit()
            .putInt("boot", boot(Vibe.app)).putLong("elapsedEnd", android.os.SystemClock.elapsedRealtime() + remaining)
            .putLong("wallEnd", wall + remaining).putLong("savedWall", wall).putLong("remaining", remaining).apply()
        calls.forEach { it.cancel() }
        Vibe.scope.launch { io.github.bozkow.vibevisualizer.engine.Lyr.rateLimited() }
    }
}
