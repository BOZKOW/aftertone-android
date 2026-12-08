package io.github.bozkow.vibevisualizer.engine

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import org.junit.Assert.*
import org.junit.Test

class SourceRequestBudgetTest {
    @Test fun queuedSourceKeepsItsOwnBudget() = runBlocking {
        val slots = Semaphore(1, 1)
        val result = async(start = CoroutineStart.UNDISPATCHED) { sourceRequestBudget(slots, 50) { "answer" } }
        delay(150)
        assertFalse(result.isCompleted)
        slots.release()
        assertEquals("answer", result.await())
        assertEquals(1, slots.availablePermits)
    }
    @Test fun activeTimeoutAndCancellationReleaseTheirSlot() = runBlocking {
        val slots = Semaphore(1)
        assertNull(sourceRequestBudget(slots, 20) { awaitCancellation() })
        assertEquals(1, slots.availablePermits)
        val entered = CompletableDeferred<Unit>()
        val request = launch { sourceRequestBudget(slots, 60_000) { entered.complete(Unit); awaitCancellation() } }
        entered.await(); request.cancelAndJoin()
        assertEquals(1, slots.availablePermits)
    }
}
