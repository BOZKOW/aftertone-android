package io.github.bozkow.vibevisualizer.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.util.LruCache
import io.github.bozkow.vibevisualizer.core.readBounded
import io.github.bozkow.vibevisualizer.core.Net
import io.github.bozkow.vibevisualizer.core.Vibe
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.withLock

/** Cover art, artist photos, avatars: downloaded once (OkHttp's disk cache), decoded small enough for the screen. */
object Images {
    private val mem = object : LruCache<String, Bitmap>(48 * 1024 * 1024) { override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount }

    fun cached(url: String): Bitmap? = mem.get(url)

    /** Retain a small media-session/file thumbnail without encoding it or writing it to storage. */
    fun retainCover(key: String, bitmap: Bitmap): String {
        val uri = "vv-artwork://" + key.hashCode().toUInt().toString(16) + "/" + bitmap.generationId
        mem.put("$uri@full", bitmap)
        if (mem.get("$uri@128") == null) {
            val size = maxOf(bitmap.width, bitmap.height)
            val small = if (size > 128) Bitmap.createScaledBitmap(bitmap,
                (bitmap.width * 128 / size).coerceAtLeast(1), (bitmap.height * 128 / size).coerceAtLeast(1), true) else bitmap
            mem.put("$uri@128", small)
        }
        return uri
    }

    /** Why the last picture didn't load (for the debug info). */
    var lastError = ""; private set

    private val flights = mutableMapOf<String, kotlinx.coroutines.Deferred<Bitmap?>>()
    private val flightGuard = kotlinx.coroutines.sync.Mutex()
    suspend fun load(url: String, max: Int = 1000, fresh: Boolean = false): Bitmap? {
        if (!fresh) mem.get("$url@$max")?.let { return it }
        val requestContext = kotlin.coroutines.coroutineContext[io.github.bozkow.vibevisualizer.core.SpeculativeRequest.Key] ?: kotlin.coroutines.EmptyCoroutineContext
        val key = "$url@$max" + if (fresh) "!fresh" else ""
        val task = flightGuard.withLock {
            flights.getOrPut(key) { Vibe.scope.async(Dispatchers.IO + requestContext) {
                try { loadOnce(url,max,fresh) }
                finally { flightGuard.withLock { flights.remove(key) } }
            } }
        }
        return task.await()
    }

    /** Player-provided media URI may expose embedded art even when it publishes no artwork URI. */
    suspend fun embedded(uri: String): Bitmap? = withContext(Dispatchers.IO) {
        if (!uri.startsWith("content://") && !uri.startsWith("file://")) return@withContext null
        val data = runCatching {
            android.media.MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(Vibe.app, Uri.parse(uri)); retriever.embeddedPicture
            }
        }.getOrNull() ?: return@withContext null
        decode(data,1600)
    }

    private suspend fun loadOnce(url: String, max: Int, fresh: Boolean): Bitmap? {
        if (url.isEmpty()) { lastError = "no address"; return null }
        if (url.startsWith("vv-artwork:")) return if (max > 128) mem.get("$url@full") ?: mem.get("$url@128") else mem.get("$url@128")
        if (!fresh) mem.get("$url@$max")?.let { return it }
        val bytes: ByteArray = if (url.startsWith("content:") || url.startsWith("file:") || url.startsWith("android.resource:"))
            withContext(Dispatchers.IO) { runCatching { Vibe.app.contentResolver.openInputStream(Uri.parse(url))?.use { it.readBounded(16 * 1024 * 1024) } }.getOrNull() } ?: run { lastError = "couldn’t open it"; return null }
        else try {
            val r = Net.fetch(url, "artwork", noCache = fresh, timeoutMs = 8000)
            if (!r.ok) { lastError = "HTTP ${r.code}"; return null }
            r.body
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { lastError = "not reached (" + (e.message ?: e.javaClass.simpleName) + ")"; return null }
        val bm = decode(bytes, max) ?: run { lastError = "not a picture it can read (${bytes.size} bytes)"; return null }
        mem.put("$url@$max", bm)
        return bm
    }

    suspend fun decode(bytes: ByteArray, max: Int = 1000): Bitmap? = withContext(Dispatchers.Default) {
        runCatching {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            var s = 1; while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s; inPreferredConfig = Bitmap.Config.ARGB_8888 })
                // on to the graphics card now, in the background: else it went there in the first frame that drew it, and the
                // song change stuttered
                ?.also { it.prepareToDraw() }
        }.getOrNull()
    }

    private val avatarData = object : LruCache<String, ByteArray>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray) = value.size
    }
    private val avatarFlights = mutableMapOf<String, kotlinx.coroutines.Deferred<ByteArray?>>()
    private val avatarFailures = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val avatarGuard = kotlinx.coroutines.sync.Mutex()

    /** Share in-flight downloads between compact credits and the details sheet. */
    private suspend fun avatarBytes(url: String): ByteArray? {
        avatarData.get(url)?.let { return it }
        if (android.os.SystemClock.elapsedRealtime() < (avatarFailures[url] ?: 0L)) return null
        val task = avatarGuard.withLock {
            avatarFlights.getOrPut(url) {
                Vibe.scope.async(Dispatchers.IO) {
                    try {
                        kotlinx.coroutines.withTimeoutOrNull(12_000) {
                            avatarData.get(url) ?: Net.fetch(url, "avatar", timeoutMs = 6000).let { answer ->
                                if (answer.ok) answer.body.also { avatarData.put(url,it); avatarFailures.remove(url) }
                                else { avatarFailures[url] = android.os.SystemClock.elapsedRealtime() + if (answer.code == 404) 300_000 else 10_000; null }
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { null }
                    finally { avatarGuard.withLock { avatarFlights.remove(url) } }
                }
            }
        }
        return task.await()
    }

    private val avatarVersions = androidx.compose.runtime.mutableStateMapOf<String, Int>()
    fun avatarRevision(url: String): Int = avatarVersions[avatarUrl(url, false)] ?: 0

    fun cachedAvatar(url: String, max: Int): Bitmap? = mem.get("${avatarUrl(url, false)}@$max")
    suspend fun loadAvatar(url: String, max: Int): Bitmap? {
        cachedAvatar(url, max)?.let { return it }
        val address = avatarUrl(url, false)
        // Tiny still thumbnails survive process restarts independently of the shared HTTP cache.
        val saved = withContext(Dispatchers.IO) { readAvatarThumbnail(address, max) }
        val bitmap = saved ?: avatarBytes(address)?.let { decode(it, max) } ?: return null
        if (saved == null) withContext(Dispatchers.IO) { saveAvatarThumbnail(address, bitmap) }
        mem.put("$address@$max", bitmap)
        withContext(Dispatchers.Main.immediate) {
            avatarVersions[address] = (avatarVersions[address] ?: 0) + 1
            while (avatarVersions.size > 64) avatarVersions.remove(avatarVersions.keys.first())
        }
        return bitmap
    }

    private fun avatarThumbnail(address: String): java.io.File {
        val key = java.security.MessageDigest.getInstance("SHA-256").digest(address.toByteArray()).joinToString("") { "%02x".format(it) }
        return java.io.File(java.io.File(Vibe.app.cacheDir, "avatar-thumbnails"), "$key.png")
    }
    private suspend fun readAvatarThumbnail(address: String, max: Int): Bitmap? = runCatching {
        val file = avatarThumbnail(address)
        if (!file.isFile || System.currentTimeMillis() - file.lastModified() !in 0L..7L*24*3600_000 || file.length() > 1024*1024) return@runCatching null
        file.inputStream().use { decode(it.readBounded(1024*1024),max) }
    }.getOrNull()
    private fun saveAvatarThumbnail(address: String, bitmap: Bitmap) {
        runCatching {
            val file = avatarThumbnail(address); file.parentFile?.mkdirs()
            val tmp = java.io.File.createTempFile("avatar-", ".part", file.parentFile)
            try {
                tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                if (!tmp.renameTo(file)) tmp.delete()
            } finally { tmp.delete() }
            file.parentFile?.listFiles()?.filter { it.extension == "png" }?.sortedByDescending { it.lastModified() }?.drop(64)?.forEach { it.delete() }
        }
    }

    private val moving = LruCache<String, AnimatedImageDrawable>(4)   // each keeps its file in memory: at most two show at once
    private val stills = LruCache<String, Boolean>(64)                // looked at, and they don't move

    fun cachedMoving(url: String, max: Int): AnimatedImageDrawable? = moving.get("$url@$max")

    /** A picture's moving version if it has one (GIF, animated WebP, whatever the address says), already running; null for
     *  a still one. Android decodes and draws its frames off the main thread, and only while it's being drawn. */
    suspend fun loadMoving(url: String, max: Int): AnimatedImageDrawable? {
        val key = "$url@$max"
        moving.get(key)?.let { return it }
        if (stills.get(key) != null) return null
        val bytes = avatarBytes(avatarUrl(url, true)) ?: return null
        val d = withContext(Dispatchers.Default) {
            runCatching {
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { dec, info, _ ->
                    val w = info.size.width; val h = info.size.height; val big = maxOf(w, h)
                    if (big > max) dec.setTargetSize((w * max / big).coerceAtLeast(1), (h * max / big).coerceAtLeast(1))
                } as? AnimatedImageDrawable
            }.getOrNull()
        }
        if (d == null) { stills.put(key, true); return null }
        d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        d.start()
        moving.put(key, d)
        return d
    }
}

/** Discord starts the name of a picture that can move with a_, and serves it still unless it's asked for the GIF. */
fun movingUrl(url: String): String {
    val m = Regex("""^(https://cdn\.discordapp\.com/.*/a_[^/?]+)\.(?:png|jpe?g|webp)(\?.*)?$""").find(url) ?: return url
    return m.groupValues[1] + ".gif" + m.groupValues[2]
}

/** Request thumbnail-sized Discord avatars; keep signatures/parameters on every other host untouched. */
internal fun avatarUrl(url: String, animated: Boolean): String {
    val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return url
    if (uri.scheme != "https" || uri.host != "cdn.discordapp.com" || !uri.path.contains("/avatars/")) return url
    val path = if (!animated && uri.path.substringAfterLast('/').startsWith("a_"))
        uri.path.substringBeforeLast('.') + ".png" else if (animated) java.net.URI(movingUrl(url)).path else uri.path
    val query = uri.rawQuery.orEmpty().split('&').filter { it.isNotEmpty() && it.substringBefore('=') != "size" }
    return "https://cdn.discordapp.com" + path + "?" + (query + "size=128").joinToString("&")
}
