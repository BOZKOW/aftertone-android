package io.github.bozkow.vibevisualizer.engine

import android.os.PowerManager
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.Vibe

/** Synchronize Low performance mode with Android Power saving when enabled in Settings. */
object Perf {
    /* ---- Power saving: Low performance mode follows it ---- */
    private val pp by lazy { Vibe.app.getSharedPreferences("perf", android.content.Context.MODE_PRIVATE) }

    /** The phone's Power saving came on or went off (or the app starts, and compares with how it was): on, Low
     *  performance mode turns on too; off, it turns off again if it came on that way. Only the change counts, so
     *  turning Low performance mode off by hand while Power saving is on keeps it off. */
    fun saverCheck(force: Boolean = false) {
        val on = runCatching { Vibe.app.getSystemService(PowerManager::class.java)?.isPowerSaveMode }.getOrNull() ?: return
        val was = pp.getBoolean("saver", false)
        pp.edit().putBoolean("saver", on).apply()
        if (!S.b("aSaverLow") || (on == was && !force)) return
        if (on && !S.low) {
            S.set("low", true); pp.edit().putBoolean("auto", true).apply()
            E.toast("Power saving is on, so Low performance mode is too", "ok")
        } else if (!on && pp.getBoolean("auto", false)) {
            pp.edit().putBoolean("auto", false).apply()
            if (S.low) { S.set("low", false); E.toast("Power saving is off, so Low performance mode is off again", "ok") }
        }
    }

    /** Low performance mode changed by hand: it isn't Power saving's to turn off any more. */
    fun lowByHand() { pp.edit().putBoolean("auto", false).apply() }

}
