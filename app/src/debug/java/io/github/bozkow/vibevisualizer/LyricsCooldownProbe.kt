package io.github.bozkow.vibevisualizer

import android.util.Log
import io.github.bozkow.vibevisualizer.core.*
import io.github.bozkow.vibevisualizer.engine.Lyr
import io.github.bozkow.vibevisualizer.lyrics.*
import kotlinx.coroutines.launch
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody

/** Synthetic HTTP 429; no network, credentials, real playback or server rate-limit changes. */
internal object LyricsCooldownProbe {
    private var originalSource: String? = null
    fun run(mode: String) {
        if (mode == "remote" || mode == "local") {
            val follower = io.github.bozkow.vibevisualizer.media.MediaApps
            if (follower.pkg.isNotBlank()) return
            val field = io.github.bozkow.vibevisualizer.spotify.SessionFollower::class.java.getDeclaredField("lastLocal").apply { isAccessible = true }
            if (mode == "remote") { originalSource = io.github.bozkow.vibevisualizer.engine.E.src; field.setBoolean(follower, false); io.github.bozkow.vibevisualizer.engine.E.src = "media" }
            else { field.setBoolean(follower, true); originalSource?.let { io.github.bozkow.vibevisualizer.engine.E.src = it }; originalSource = null }
            return
        }
        if (mode == "state") {
            Log.i("VV-cooldown", "remaining=${LyricsRequests.cooldown.remainingMs()} lines=${Lyr.lines} message=${Lyr.msg?.kind} pip=${io.github.bozkow.vibevisualizer.engine.E.inPip} rest=${Lyr.view.rest} away=${io.github.bozkow.vibevisualizer.audio.Audio.away} hidden=${io.github.bozkow.vibevisualizer.engine.E.uiHidden}")
            return
        }
        Vibe.scope.launch {
            val old = Net.http
            var requests = 0
            val field = Net::class.java.getDeclaredField("http").apply { isAccessible = true }
            field.set(Net, old.newBuilder().addInterceptor { chain ->
                requests++
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(429).message("Fixture")
                    .header("Retry-After", "60").body("{}".toResponseBody()).build()
            }.build())
            try {
                runCatching { Net.fetch("https://example.invalid/cooldown-fixture", "kugou") }
                Lyr.rateLimited()
                // A late cache/local result must not replace the warning.
                Lyr.applyFile(Parsed(listOf(Line(0.0,2.0,"Fixture cached line")), true), "Fixture cache")
                repeat(3) { runCatching { Net.fetch("https://example.invalid/cooldown-fixture", "lrclib") } }
                Log.i("VV-cooldown", "requests=$requests remaining=${LyricsRequests.cooldown.remainingMs()} lines=${Lyr.lines} message=${Lyr.msg?.kind} pip=${io.github.bozkow.vibevisualizer.engine.E.inPip} rest=${Lyr.view.rest} away=${io.github.bozkow.vibevisualizer.audio.Audio.away} hidden=${io.github.bozkow.vibevisualizer.engine.E.uiHidden}")
            } finally { field.set(Net, old) }
        }
    }
}
