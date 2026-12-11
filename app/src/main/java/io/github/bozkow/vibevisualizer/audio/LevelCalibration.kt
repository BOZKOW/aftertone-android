package io.github.bozkow.vibevisualizer.audio

import android.content.Context
import io.github.bozkow.vibevisualizer.core.Vibe
import io.github.bozkow.vibevisualizer.core.now

/** Process-lifetime profiles, saved periodically and when capture leaves the foreground. */
internal object LevelCalibration {
    private val prefs by lazy { Vibe.app.getSharedPreferences("visualizer-levels",Context.MODE_PRIVATE) }
    private val profiles by lazy {
        GainMemoryCodec.decode(prefs.getString("profiles",null)).mapValues { (_,saved) -> saved.map(::SessionGain) }.toMutableMap()
    }
    private var saveAt=Double.NaN
    private var dirty=false
    private val savedInputs=mutableSetOf<String>()

    fun gains(input: String): List<SessionGain> {
        require(input in GainMemoryCodec.inputs)
        dirty=true
        val profile=profiles.getOrPut(input) { List(3) { SessionGain() } }
        val t=now()
        val firstReference=input !in savedInputs && profile.any { it.learnedRange()!=null }
        if(firstReference) { save(); savedInputs.add(input) }
        else if(!saveAt.isFinite()) saveAt=t
        else if(t-saveAt >= 30_000) save()
        return profile
    }
    fun save() {
        if(!dirty) return
        val data=profiles.mapValues { (_,bands) -> bands.map(SessionGain::snapshot) }
        // Small numeric snapshots; SharedPreferences queues disk I/O off the calling thread.
        prefs.edit().putString("profiles",GainMemoryCodec.encode(data)).apply()
        dirty=false; saveAt=now()
    }
    fun reset() {
        profiles.clear(); savedInputs.clear(); prefs.edit().remove("profiles").apply(); dirty=false; saveAt=Double.NaN
    }
    fun info(): String = profiles.entries.joinToString("; ") { (input,bands) ->
        input+":"+bands.joinToString(",") { band -> band.learnedRange()?.let { "%.3f–%.3f".format(java.util.Locale.ROOT,it.low,it.high) } ?: "learning" }
    }.ifEmpty { "learning" }
}
