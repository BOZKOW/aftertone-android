package io.github.bozkow.vibevisualizer.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Give the preferred provider a head start; the first usable answer then wins without a slow loser blocking it. */
internal suspend fun canvasWithBackup(primary: suspend () -> String?, backup: (suspend () -> String?)?, headStartMs: Long = 1800): Pair<String, Boolean>? = coroutineScope {
    data class Answer(val url: String?, val primary: Boolean)
    val answers = Channel<Answer>(2)
    val jobs = mutableListOf<kotlinx.coroutines.Job>()
    fun ask(first: Boolean, get: suspend () -> String?) {
        jobs += launch {
            val url = try { get() } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            answers.send(Answer(url?.takeIf { it.isNotBlank() }, first))
        }
    }
    try {
        ask(true, primary)
        if (backup == null) return@coroutineScope answers.receive().let { it.url?.let { url -> url to it.primary } }
        val first = withTimeoutOrNull(headStartMs) { answers.receive() }
        first?.url?.let { return@coroutineScope it to true }
        ask(false, backup)
        repeat(if (first == null) 2 else 1) {
            val next = answers.receive()
            next.url?.let { return@coroutineScope it to next.primary }
        }
        null
    } finally { jobs.forEach { it.cancel() }; answers.close() }
}
