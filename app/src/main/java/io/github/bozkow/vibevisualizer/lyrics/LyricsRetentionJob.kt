package io.github.bozkow.vibevisualizer.lyrics

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import io.github.bozkow.vibevisualizer.core.Vibe
import kotlinx.coroutines.*

/** Best-effort physical removal independent of activity visits. Android can defer jobs in Doze;
 * strict read/display checks enforce expiry even if this job has not run. */
class LyricsRetentionJob : JobService() {
    private var task: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        task = CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (LyricsCache.prune() == 0) getSystemService(JobScheduler::class.java).cancel(ID)
                io.github.bozkow.vibevisualizer.core.Net.purgeHostedLyricsCache()
                withContext(Dispatchers.Main) { io.github.bozkow.vibevisualizer.widget.Widgets.refresh() }
            }
            finally { jobFinished(params, false) }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean { task?.cancel(); return true }
    companion object {
        private const val ID = 0x4c5952
        fun schedule(ctx: Context) {
            val jobs = ctx.getSystemService(JobScheduler::class.java)
            if (jobs.getPendingJob(ID) == null) jobs.schedule(JobInfo.Builder(ID, ComponentName(ctx, LyricsRetentionJob::class.java))
                .setPeriodic(15 * 60_000L).setPersisted(true).build())
        }
    }
}
