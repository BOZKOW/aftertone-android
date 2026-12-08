package io.github.bozkow.vibevisualizer.engine

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeoutOrNull

/** Queue time is cancellable but separate from a provider's active-work deadline. */
internal suspend fun <T> sourceRequestBudget(slots: Semaphore?, timeoutMs: Long, work: suspend () -> T): T? {
    slots?.acquire()
    return try { withTimeoutOrNull(timeoutMs) { work() } } finally { slots?.release() }
}
