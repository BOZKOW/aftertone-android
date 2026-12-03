package io.github.bozkow.vibevisualizer.engine

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Bounded private error history. No network, settings dump, or provider response is stored here. */
internal class LocalErrorJournal(private val file: File, private val now: () -> Long = System::currentTimeMillis) {
    private var lastSignature = ""
    private var lastAt = Long.MIN_VALUE
    private val secret = Regex("sl_(?:sk|pk)_[A-Za-z0-9_-]+|(?i:Bearer)\\s+[A-Za-z0-9._~+/-]+=*")
    private val querySecret = Regex("(?i)([?&](?:access_token|refresh_token|token|key|api_key|secret|signature|code)=)[^&\\s]+")
    private fun clean(text: String, limit: Int) = querySecret.replace(secret.replace(text, "[redacted]")) { it.groupValues[1]+"[redacted]" }.take(limit)
    @Synchronized fun entries(): List<JSONObject> = runCatching {
        if (!file.isFile || file.length()>400000) return@runCatching emptyList()
        val a=JSONArray(file.readText())
        (0 until minOf(a.length(),20)).mapNotNull { a.optJSONObject(it) }
    }.getOrDefault(emptyList())

    @Synchronized fun record(kind: String, message: String, where: String, stack: String, version: String) {
        val at=now();val msg=clean(message,1000);val place=clean(where,200)
        val signature=kind+"|"+msg+"|"+place
        if(signature==lastSignature && at-lastAt in 0..30000) return
        val row=JSONObject().put("at",at).put("kind",clean(kind,30)).put("msg",msg)
            .put("where",place).put("stack",clean(stack,1500)).put("version",clean(version,80))
        val rows=JSONArray().put(row)
        entries().take(19).forEach { rows.put(it) }
        file.parentFile?.mkdirs()
        val tmp=File(file.path+".tmp");tmp.writeText(rows.toString())
        Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE)
        lastSignature=signature;lastAt=at
    }
    @Synchronized fun clear() { Files.deleteIfExists(file.toPath());lastSignature="";lastAt=Long.MIN_VALUE }
}
