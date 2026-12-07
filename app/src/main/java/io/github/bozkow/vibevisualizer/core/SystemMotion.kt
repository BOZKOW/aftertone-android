package io.github.bozkow.vibevisualizer.core

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue

/** Observe Android's animation setting once per change, rather than querying its provider in every word/frame. */
object SystemMotion {
    var scale by mutableFloatStateOf(1f); private set
    private var observing = false
    fun init() {
        if (observing) return
        observing = true
        refresh()
        Vibe.app.contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) { refresh() }
            })
    }
    fun refresh() {
        scale = runCatching { Settings.Global.getFloat(Vibe.app.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f) }.getOrDefault(1f)
    }
}
