package io.github.bozkow.vibevisualizer.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Remove only data belonging to the retired dancer; imports, lyrics, credentials and other caches stay intact. */
internal fun removeRetiredFeatureData(ctx: Context) {
    Vibe.scope.launch(Dispatchers.IO) {
        val prefs = ctx.getSharedPreferences("retired-features", Context.MODE_PRIVATE)
        if (prefs.getBoolean("dancerRemoved", false)) return@launch
        val result = runCatching {
            ctx.deleteSharedPreferences("dance-pace")
            ctx.cacheDir.listFiles()?.filter {
                it.name.startsWith("dance-sequence-") || it.name == "song-tempo-v1.json" || it.name == "song-tempo-v1.json.tmp"
            }?.forEach { check(!it.exists() || it.delete()) }
            val urls = Net.http.cache?.urls()
            if (urls != null) while (urls.hasNext()) {
                val uri = java.net.URI(urls.next())
                if (uri.host == "cdn.jsdelivr.net" && uri.path.contains("/shigure-ui-dance-css")) urls.remove()
            }
        }
        if (result.isSuccess) prefs.edit().putBoolean("dancerRemoved", true).apply()
    }
}
