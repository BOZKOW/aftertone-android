package io.github.bozkow.vibevisualizer.lyrics

import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

sealed class CachedLyrics {
    object Absent : CachedLyrics()
    object Miss : CachedLyrics()
    class Hit(val result: LyricsResult) : CachedLyrics()
}

/** A dedicated directory only: no settings, credentials or imported-file paths are reachable here. */
class LyricsDiskCache(private val directory: File, private val now: () -> Long,
    private val generation: () -> Long, private val days: () -> Int) {
    private fun file(key: String) = File(directory, MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) } + ".json")
    private fun decode(file: File): CachedLyrics {
        return try {
            val o = JSONObject(file.readText())
            val at = o.optLong("at"); val n = now()
            val miss = o.isNull("r")
            val limit = if (miss) LyricsProvenance.DAY else days().coerceIn(1,30) * LyricsProvenance.DAY
            val result = if (miss) null else resultFrom(o.getJSONObject("r"))
            if (at <= 0 || n < at || n-at >= limit || result?.retained(n,generation(),days()) == false) {
                file.delete(); CachedLyrics.Absent
            } else if (result == null) CachedLyrics.Miss else CachedLyrics.Hit(result)
        } catch (_: Exception) { file.delete(); CachedLyrics.Absent }
    }
    @Synchronized fun get(key: String): CachedLyrics = file(key).takeIf { it.isFile }?.let(::decode) ?: CachedLyrics.Absent
    @Synchronized fun put(key: String, result: LyricsResult?) {
        val n = now(); val f = file(key)
        if (result != null && !result.retained(n,generation(),days())) { f.delete(); return }
        directory.mkdirs()
        val data = JSONObject().put("at",result?.provenance?.fetchedAtMs ?: n).put("r",result?.toJson() ?: JSONObject.NULL)
        val tmp = File(directory,f.name + ".tmp")
        tmp.writeText(data.toString())
        check(tmp.renameTo(f)) { "Could not save lyrics cache" }
    }
    @Synchronized fun delete(key: String) { file(key).delete() }
    @Synchronized fun clear() { directory.listFiles()?.filter { it.isFile }?.forEach { it.delete() } }
    @Synchronized fun prune(): Int {
        var hits = 0
        directory.listFiles()?.filter { it.isFile }?.forEach { f ->
            if (f.extension != "json") f.delete() else if (decode(f) is CachedLyrics.Hit) hits++
        }
        return hits
    }
}
