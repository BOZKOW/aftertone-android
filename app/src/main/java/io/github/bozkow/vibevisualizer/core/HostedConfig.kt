package io.github.bozkow.vibevisualizer.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.time.Instant

/** Public, small, centrally controlled capabilities. No credentials or song metadata are sent. */
object HostedConfig {
    private var window: EventWindow? = null
    private var updatePolicy: AndroidUpdatePolicy? = null
    private var metadataRejectionExpiresAt = 0L
    var updateRequired by mutableStateOf(false); private set
    var winterAvailable by mutableStateOf(false); private set
    var qqLyricsAvailable by mutableStateOf(false); private set
    var ownCanvasAvailable by mutableStateOf(false); private set
    var spotifyLyricsAvailable by mutableStateOf(false); private set
    private var job: Job? = null
    private val configChanged = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    private var fetchedAt = 0L
    private val refreshGuard = kotlinx.coroutines.sync.Mutex()
    private val prefs get() = Vibe.app.getSharedPreferences("hosted-config", android.content.Context.MODE_PRIVATE)
    private fun date(value: String): Long = Instant.parse(value).toEpochMilli()
    private fun accept(text: String, persist: Boolean) {
        val now = System.currentTimeMillis()
        runCatching {
            val json = JSONObject(text)
            require(json.optInt("schemaVersion") == 1)
            val winter = json.getJSONObject("events").getJSONObject("winter")
            val end = if (winter.isNull("endsAt")) null else date(winter.getString("endsAt"))
            val next = EventWindow.valid(winter.getBoolean("enabled"), date(winter.getString("startsAt")), end, date(json.getString("expiresAt")), now)
            require(next != null)
            window = next
            updatePolicy = AndroidUpdatePolicy.parse(json.optJSONObject("androidUpdatePolicy"), date(json.getString("expiresAt")), now)
            if (updatePolicy == null) metadataRejectionExpiresAt = 0L
            qqLyricsAvailable = json.optJSONObject("lyricsProviders")?.optBoolean("qq", false) == true
            ownCanvasAvailable = json.optJSONObject("canvasProviders")?.optBoolean("spotify", false) == true
            spotifyLyricsAvailable = json.optJSONObject("lyricsProviders")?.optBoolean("spotify", false) == true
            if (persist) prefs.edit().putString("config", text).apply()
        }
        update()
        configChanged.trySend(Unit)
    }
    private fun update() {
        val now = System.currentTimeMillis()
        updateRequired = updatePolicy?.blocks(io.github.bozkow.vibevisualizer.BuildConfig.VERSION_CODE.toLong(), now) == true || now < metadataRejectionExpiresAt
        val before = winterAvailable
        winterAvailable = window?.available(System.currentTimeMillis()) == true
        if (window?.expiresAt?.let { it <= System.currentTimeMillis() } == true) { spotifyLyricsAvailable = false; ownCanvasAvailable = false; qqLyricsAvailable = false }
        if (before != winterAvailable && S.lyrics) io.github.bozkow.vibevisualizer.engine.Lyr.relayout()
    }
    /** A verified-installation lyrics request was rejected by the Worker for compatibility. */
    fun rejectedForUpdate(status: Int, body: String) {
        val policy = AndroidUpdatePolicy.fromRejection(status, body, System.currentTimeMillis()) ?: return
        val missingMetadata = runCatching { JSONObject(body).optString("reason") == "version_metadata_required" }.getOrDefault(false)
        if (!missingMetadata && !policy.blocks(io.github.bozkow.vibevisualizer.BuildConfig.VERSION_CODE.toLong(), System.currentTimeMillis())) return
        updatePolicy = policy
        if (missingMetadata) metadataRejectionExpiresAt = policy.expiresAt
        update()
        configChanged.trySend(Unit)
        // The public configuration is the recovery authority; it can disable the warning without an app restart.
        Vibe.scope.launch { refresh(force = true) }
    }
    fun start() {
        if (job?.isActive == true) return
        prefs.getString("config", null)?.let { accept(it, false) }
        job = Vibe.scope.launch {
            var fetching: Job? = null
            while (true) {
                // Expiry is local and must never wait for request pacing, DNS or the server.
                update()
                if (S.lyrics && io.github.bozkow.vibevisualizer.engine.E.visible && Net.online.value) HostedBackend.keepAlive()
                if (fetching?.isActive != true) fetching = launch { refresh() }
                kotlinx.coroutines.withTimeoutOrNull(window?.nextCheckDelay(System.currentTimeMillis()) ?: 60_000L) {
                    configChanged.receive() // A changed schedule re-arms its deadline immediately.
                }
            }
        }
    }
    suspend fun refresh(force: Boolean = false) = refreshGuard.withLock {
        val now = android.os.SystemClock.elapsedRealtime()
        if (fetchedAt != 0L && now - fetchedAt in 0 until (if (force) 30_000L else 15 * 60_000L)) return
        if (!io.github.bozkow.vibevisualizer.engine.E.visible || !Net.online.value) return
        fetchedAt = now
        try {
            val response = Net.fetch(HostedBackend.BASE + "/v1/app-config", "appconfig", timeoutMs = 5000)
            if (response.ok) accept(response.text, true)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { } // Last valid lease, never an indefinite local override.
        update()
    }
}
