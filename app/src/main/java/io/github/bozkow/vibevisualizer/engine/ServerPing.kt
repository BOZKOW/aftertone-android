package io.github.bozkow.vibevisualizer.engine

import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.bozkow.vibevisualizer.BuildConfig
import io.github.bozkow.vibevisualizer.core.Net
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.Server
import io.github.bozkow.vibevisualizer.core.Vibe
import io.github.bozkow.vibevisualizer.core.wall
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** The ping meter: your server pinged live, outside services timed on real requests. */
object Ping {
    var health by mutableStateOf<JSONObject?>(null); private set
    var label by mutableStateOf("– ms"); private set
    var level by mutableStateOf(""); private set            // good | ok | bad
    var serverDown by mutableStateOf(false); private set
    private var fails = 0
    private var job: Job? = null
    private var kickAt = 0L
    var open = false                                        // the ping meter sheet is showing: ping every 3 s

    fun lvl(ms: Long?) = when { ms == null -> ""; ms < 150 -> "good"; ms < 400 -> "ok"; else -> "bad" }

    private suspend fun ping() {
        // The shared service has no web-app manifest or legacy helper health route.
        val response = runCatching { Net.fetch("${io.github.bozkow.vibevisualizer.core.HostedBackend.BASE}/health", "helper", noCache = true) }.getOrNull()
        health = response?.takeIf { it.ok }?.json()
        val up = health?.optBoolean("ready", false) == true
        fails = if (up) 0 else fails + 1
        if (up) { label = "${response!!.ms} ms"; level = lvl(response.ms); serverDown = false }
        else if (fails >= 2 || !Net.online.value) { label = "offline"; level = "bad"; serverDown = true }

    }

    fun loop() {
        job?.cancel()
        job = Vibe.scope.launch {
            while (true) {
                if (E.visible && (S.lyrics || open)) ping()
                delay(if (fails > 0) 2000 else if (open) 3000 else 10000)   // 2 s after a failure, so problems show and clear quickly
            }
        }
    }

    fun kick() { if (wall() - kickAt > 2000) { kickAt = wall(); loop() } }   // something just failed: check now
}

/** Errors stay on this phone. Sharing uses the separately reviewed Report a problem flow. */
object Reports {
    private var seen = 0L
    private val journal by lazy { LocalErrorJournal(java.io.File(Vibe.app.filesDir, "local-errors.json")) }

    fun report(kind: String, msg: String, where: String = "", stack: String = "") {
        Vibe.scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { journal.record(kind, msg, where, stack, BuildConfig.VERSION_NAME) }
        }
    }
    fun appError(msg: String, where: String, stack: String) {
        report("error", msg, where, stack)
        if (wall() - seen < 8000) return
        seen = wall()
        E.snack(E.Snack("Something went wrong: " + msg.take(120), "err"))
    }
    suspend fun load(): List<Pair<String, String>> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        journal.entries().map { e ->
            e.optString("msg").ifEmpty { "(no message)" } to
                (java.text.DateFormat.getDateTimeInstance().format(java.util.Date(e.optLong("at"))) +
                    e.optString("where").takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty())
        }
    }
    suspend fun clear() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { journal.clear() }
}
