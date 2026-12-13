package io.github.bozkow.vibevisualizer.engine

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class CanvasFallbackTest {
    @Test fun fastPreferredAnswerAvoidsBackup() = runBlocking {
        var calls=0
        assertEquals("primary" to true,canvasWithBackup({"primary"},{calls++;"backup"},20))
        assertEquals(0,calls)
    }
    @Test fun missingOrFailedPreferredUsesIndependentBackup() = runBlocking {
        assertEquals("backup" to false,canvasWithBackup({null},{"backup"},1))
        assertEquals("backup" to false,canvasWithBackup({error("offline")},{"backup"},1))
    }
    @Test fun hangingPreferredCannotDelayUsableBackup() = runBlocking {
        withTimeout(1000) { assertEquals("backup" to false,canvasWithBackup({awaitCancellation()},{"backup"},10)) }
    }
    @Test fun failedBackupDoesNotDiscardLaterPreferred() = runBlocking {
        assertEquals("primary" to true,canvasWithBackup({delay(40);"primary"},{error("offline")},1))
        assertNull(canvasWithBackup({null},{null},1))
    }
    @Test fun cancellationStopsBothBranches() = runBlocking {
        val primary=CompletableDeferred<Unit>();val backup=CompletableDeferred<Unit>();var cancelled=0
        val job=launch { canvasWithBackup({primary.complete(Unit);try{awaitCancellation()}finally{cancelled++}},
            {backup.complete(Unit);try{awaitCancellation()}finally{cancelled++}},1) }
        primary.await();backup.await();job.cancelAndJoin();assertEquals(2,cancelled)
    }
}
