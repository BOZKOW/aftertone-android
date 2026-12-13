package io.github.bozkow.vibevisualizer.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Cache
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException

/** One answer, read in full (bodies are small: JSON, lyrics, short pages). */
class Resp(val code: Int, val body: ByteArray, val headers: okhttp3.Headers, val ms: Long) {
    val ok get() = code in 200..299
    val text: String by lazy { body.toString(Charsets.UTF_8) }
    fun json(): JSONObject? = runCatching { JSONObject(text) }.getOrNull()
    fun jsonArray(): JSONArray? = runCatching { JSONArray(text) }.getOrNull()
    fun header(n: String): String? = headers[n]
}

/** A request that never reached the other side (offline, blocked, timed out). */
class NetError(msg: String, cause: Throwable? = null) : IOException(msg, cause)

data class NetStat(val ms: Long?, val status: Int?, val at: Long)

/** Inherited by speculative queue work so it cannot consume the current song's reserved slots. */
internal object SpeculativeRequest : kotlin.coroutines.AbstractCoroutineContextElement(Key) {
    object Key : kotlin.coroutines.CoroutineContext.Key<SpeculativeRequest>
}

/** Per-lookup state, not the last successful request from another song or a preload. */
internal class LookupRequestTrace(val primary: Boolean = false) : kotlin.coroutines.AbstractCoroutineContextElement(Key) {
    companion object Key : kotlin.coroutines.CoroutineContext.Key<LookupRequestTrace>
    @Volatile var phase = "preparing source"
}

object Net {
    lateinit var http: OkHttpClient
        private set
    private lateinit var artworkHttp: OkHttpClient
    private lateinit var avatarHttp: OkHttpClient
    private lateinit var cm: ConnectivityManager
    val stats = mutableStateMapOf<String, NetStat>()     // ping meter: service -> its last request
    val online = mutableStateOf(true)
    val JSON_TYPE = "application/json".toMediaType()

    fun init(ctx: Context) {
        LyricsRequests.restore(ctx)
        http = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS).readTimeout(35, TimeUnit.SECONDS).callTimeout(40, TimeUnit.SECONDS)
            .cache(Cache(File(ctx.cacheDir, "http"), 30L * 1024 * 1024))
            .build()
        artworkHttp = http.newBuilder().dispatcher(okhttp3.Dispatcher().apply { maxRequests = 8; maxRequestsPerHost = 4 }).build()
        avatarHttp = http.newBuilder().dispatcher(okhttp3.Dispatcher().apply { maxRequests = 4; maxRequestsPerHost = 2 }).build()
        cm = ctx.getSystemService(ConnectivityManager::class.java)
        firstLook()
        // what the callback is told, not cm.activeNetwork read again: for an app started in the background (the
        // notification listener, the widget) that says "none" while its access is blocked, and nothing asks again when
        // it opens, so "No internet" stayed on screen while the phone was online. (Android warns against reading it in
        // these callbacks anyway.) A new default network always comes with its capabilities and link right after.
        cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) { online.value = false }
            override fun onCapabilitiesChanged(network: Network, nc: NetworkCapabilities) = caps(nc)
        })
    }

    /** Before the callback's first word. No default network may only mean this app is blocked for now: any network with
     *  internet counts then. (With none at all the callback says nothing, so this is what stays.) */
    private fun firstLook() {
        val n = cm.activeNetwork
        if (n != null) { cm.getNetworkCapabilities(n)?.let(::caps); return }
        @Suppress("DEPRECATION")
        online.value = cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true }
    }

    private fun caps(nc: NetworkCapabilities) {
        online.value = nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun mark(name: String, ms: Long?, status: Int?) { stats[name] = NetStat(ms, status, System.currentTimeMillis()) }

    // Close abandoned HTTP responses on a worker; TLS cleanup may perform network I/O.

    private val closer = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "vv-close").apply { isDaemon = true } }

    suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { if (cont.isActive) cont.resumeWithException(e) }
            override fun onResponse(call: Call, response: Response) { cont.resume(response) { _, _, _ -> closer.execute { runCatching { response.close() } } } }
        })
        cont.invokeOnCancellation { runCatching { cancel() } }
    }

    /** Remove old raw hosted lyric responses only. Other HTTP content, settings and logins stay intact. */
    fun purgeHostedLyricsCache() {
        runCatching {
            val urls = http.cache?.urls() ?: return
            while (urls.hasNext()) {
                val u = java.net.URI(urls.next())
                if ((u.host in setOf("vibe.bozkow.cz", "aftertone.bozkow.cz") && u.path == "/api/lyrics") ||
                    u.host in setOf("translate.googleapis.com", "translate.google.com")) urls.remove()
            }
        }
    }

    /** A request, timed for the ping meter under [name] (when given). Throws [NetError] when nothing came back. */
    private val gateLock = Any()
    private val requestGate = RequestGate(120, 60_000)
    private val routeCooldowns = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val hostCooldowns = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val hostGates = java.util.concurrent.ConcurrentHashMap<String, RequestGate>()
    fun allowanceInfo(): String = "${requestGate.count(SystemClock.elapsedRealtime())}/120 requests in last minute; 40 protected from fallback searches; avatars leave 20 for preferred lyrics and Canvas"
    private suspend fun pace(url: String, priority: RequestPriority) {
        val host = java.net.URI(url).host ?: throw NetError("Invalid request address")
        val route = host + java.net.URI(url).rawPath
        val gate = hostGates.getOrPut(host) { RequestGate(30, 10_000) }
        while (true) {
            val wait = synchronized(gateLock) {
                val now = SystemClock.elapsedRealtime()
                val remaining = maxOf(requestGate.waitMs(now, false, priority.globalReserve), gate.waitMs(now, false, priority.hostReserve), ((hostCooldowns[host] ?: 0L) - now).coerceAtLeast(0L), ((routeCooldowns[route] ?: 0L) - now).coerceAtLeast(0L))
                if (remaining == 0L) { requestGate.waitMs(now); gate.waitMs(now) }
                remaining
            }
            if (wait == 0L) return
            kotlinx.coroutines.delay(wait)
        }
    }

    suspend fun fetch(
        url: String, name: String? = null, method: String = "GET", headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null, contentType: String? = null, noCache: Boolean = false, timeoutMs: Long = 40_000,
    ): Resp {
        val hostedTrace = io.github.bozkow.vibevisualizer.BuildConfig.BUILD_TYPE == "debug" && url.startsWith(HostedBackend.BASE + "/")
        if (hostedTrace) android.util.Log.d("VV-hosted", "request: pacing")
        val context = kotlin.coroutines.coroutineContext
        val trace = context[LookupRequestTrace]
        val lyricsRequest = trace != null || name in LyricsRequests.services
        val priority = RequestPriority.select(context[SpeculativeRequest.Key] != null, trace?.primary == true, name)
        trace?.phase = "waiting for request allowance"
        if (lyricsRequest) LyricsRequests.cooldown.check()
        pace(url, priority) // applies to provider lookups, artwork/tempo discovery and control HTTP calls
        if (lyricsRequest) LyricsRequests.cooldown.check()
        if (hostedTrace) android.util.Log.d("VV-hosted", "request: signing")
        trace?.phase = "signing request"
        val t0 = SystemClock.elapsedRealtime()
        val rb = when {
            body != null -> body.toRequestBody((contentType ?: "application/octet-stream").toMediaType())
            method == "PUT" || method == "POST" -> ByteArray(0).toRequestBody(null)
            else -> null
        }
        val installationHeaders = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { HostedBackend.headers(url, method) }
        val req = Request.Builder().url(url).method(method, rb).apply {
            headers.forEach { (k, v) -> header(k, v) }
            installationHeaders.forEach { (k, v) -> header(k, v) }
            header("User-Agent", "VibeVisualizer-Android")
            if (url.toHttpUrl().host in setOf("vibe.bozkow.cz", "aftertone.bozkow.cz")) {
                header("X-Aftertone-App-Version", io.github.bozkow.vibevisualizer.BuildConfig.VERSION_NAME)
                header("X-Aftertone-App-Version-Code", io.github.bozkow.vibevisualizer.BuildConfig.VERSION_CODE.toString())
                header("X-Aftertone-App-Id", "android")
            }
            if (name in setOf("spicy", "google", "deepl", "libre", "ai")) header("Cache-Control", "no-store, no-cache")
            else if (noCache) header("Cache-Control", "no-cache")
        }.build()
        if (hostedTrace) android.util.Log.d("VV-hosted", "request: sending")
        try {
            // the answer read (and closed) off the main thread, wherever it was asked from: reading an https answer is network work
            return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                trace?.phase = "waiting for HTTP response"
                val client = when (name) { "avatar" -> avatarHttp; "artwork", "canvas" -> artworkHttp; else -> http }
                val call = client.newCall(req)
                call.timeout().timeout(timeoutMs, TimeUnit.MILLISECONDS)
                if (lyricsRequest) LyricsRequests.register(call)
                try { call.await().use { r ->
                    if (hostedTrace) android.util.Log.d("VV-hosted", "request: HTTP ${r.code}")
                    if (r.code == 429 && lyricsRequest) {
                        if (name != null) mark(name, SystemClock.elapsedRealtime() - t0, r.code)
                        LyricsRequests.pause(retryAfterMs(r.header("Retry-After"), System.currentTimeMillis()) ?: 0)
                        throw LyricsRateLimited()
                    }
                    trace?.phase = "reading HTTP ${r.code} body"
                    val maxBody = 16L * 1024 * 1024 // Also permits existing opt-in dance assets; never read unbounded bodies.
                    require(r.body.contentLength() <= maxBody) { "Response too large" }
                    val bytes = r.body.byteStream().readBounded(maxBody.toInt())
                    if (bytes.size > maxBody) throw NetError("Response too large")
                    if (r.code == 426 && req.url.host in setOf("vibe.bozkow.cz", "aftertone.bozkow.cz") &&
                        req.url.encodedPath in setOf("/api/lyrics", "/api/spotify-lyrics", "/api/canvas", "/api/qq")) {
                        HostedConfig.rejectedForUpdate(r.code, bytes.toString(Charsets.UTF_8))
                    }
                    if (r.code == 429 || r.code == 503) retryAfterMs(r.header("Retry-After"),System.currentTimeMillis())?.let {
                        val host=req.url.host; val until=SystemClock.elapsedRealtime()+it
                        if (providerScopedCooldown(r.code, req.url.encodedPath))
                            routeCooldowns.compute(host + req.url.encodedPath) { _, old -> maxOf(old ?: 0L, until) }
                        else hostCooldowns.compute(host) { _, old -> maxOf(old ?: 0L,until) }
                    }
                    val ms = SystemClock.elapsedRealtime() - t0
                    if (name != null) mark(name, ms, r.code)
                    trace?.phase = "processing HTTP ${r.code} response"
                    Resp(r.code, bytes, r.headers, ms)
                } } finally { LyricsRequests.unregister(call) }
            }
        } catch (e: IOException) {
            if (name != null) mark(name, null, null)
            if (name in setOf("spicy", "google", "deepl", "libre", "ai")) throw NetError("Service request failed (${e.javaClass.simpleName})")
            throw NetError(e.message ?: e.javaClass.simpleName, e)
        } catch (e: IllegalArgumentException) {
            throw NetError("Invalid service address")
        }
    }

    suspend fun getJson(url: String, name: String? = null): JSONObject {
        val r = fetch(url, name)
        if (!r.ok) throw NetError("HTTP ${r.code}")
        return r.json() ?: throw NetError("not JSON")
    }
}

/** Retired helper integration. Old backups may contain its address, but it must never be contacted.
 * Remaining legacy callers take their existing on-device fallback or skip their unsupported source. */
object Server {
    val base: String? get() = null
    fun url(path: String): String? = base?.let { it + path }
    val set get() = base != null
}
