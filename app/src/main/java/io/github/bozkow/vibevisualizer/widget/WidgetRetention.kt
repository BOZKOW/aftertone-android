package io.github.bozkow.vibevisualizer.widget

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import io.github.bozkow.vibevisualizer.core.Vibe
import io.github.bozkow.vibevisualizer.lyrics.*

/** Snapshot deadline survives process death; a rewrite of the same song can only shorten it. */
object WidgetRetention {
    private val prefs get() = Vibe.app.getSharedPreferences("widget-retention",Context.MODE_PRIVATE)
    fun update(song: String, result: LyricsResult) {
        val now = RetentionRuntime.now()
        val key = java.security.MessageDigest.getInstance("SHA-256").digest((song + "|" + result.provenance?.fetchedAtMs).toByteArray()).joinToString("") { "%02x".format(it) }
        val proposed = widgetLyricsDeadline(result,now)
        val old = prefs.getLong("until",0)
        val until = nextWidgetDeadline(prefs.getString("song",null),old,key,proposed)
        if (prefs.getString("song",null) == key && old == until && prefs.getLong("generation",-1) == RetentionRuntime.generation) return
        prefs.edit().putString("song",key).putLong("until",until).putLong("generation",RetentionRuntime.generation).apply()
        val job = JobInfo.Builder(0x4c5953, ComponentName(Vibe.app,LyricsRetentionJob::class.java))
            .setMinimumLatency((until-now).coerceAtLeast(0)).setOverrideDeadline((until-now).coerceAtLeast(0)+60_000)
            .setPersisted(true).build()
        Vibe.app.getSystemService(JobScheduler::class.java).schedule(job)
    }
    fun expired(): Boolean {
        val until = prefs.getLong("until",0)
        return until > 0 && (RetentionRuntime.now() >= until || prefs.getLong("generation",-1) != RetentionRuntime.generation)
    }
}
