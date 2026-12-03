package io.github.bozkow.vibevisualizer.engine
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
class LocalErrorJournalTest {
    @get:Rule val folder=TemporaryFolder()
    @Test fun logsPersistLocallyWithNewestFirstAndBoundedHistory() {
        val file=java.io.File(folder.root,"errors.json");val log=LocalErrorJournal(file){123L}
        repeat(30){log.record("error","Error $it","Player","trace","test")}
        val rows=LocalErrorJournal(file).entries()
        assertEquals(20,rows.size);assertEquals("Error 29",rows.first().getString("msg"))
        assertEquals(123L,rows.first().getLong("at"));assertTrue(file.length()<400000)
        log.clear();assertFalse(file.exists());assertTrue(log.entries().isEmpty())
    }
    @Test fun tokensAreRedactedAndMessagesAreBounded() {
        val file=java.io.File(folder.root,"errors.json");val log=LocalErrorJournal(file)
        log.record("error","Bearer private-token https://service.test/?access_token=secret sl_sk_hidden","where","x".repeat(5000),"test")
        val text=file.readText();assertFalse(text.contains("private-token"));assertFalse(text.contains("=secret"));assertFalse(text.contains("sl_sk_hidden"))
        assertTrue(text.contains("redacted"));assertEquals(1500,log.entries().first().getString("stack").length)
    }
    @Test fun corruptOldLogDoesNotPreventNewErrorsBeingRecorded() {
        val file=java.io.File(folder.root,"errors.json");file.writeText("broken")
        val log=LocalErrorJournal(file);assertTrue(log.entries().isEmpty())
        log.record("error","New error","","","test");assertEquals(1,log.entries().size)
    }
    @Test fun repeatedFailuresDoNotHammerStorageAndClearAllowsNewErrors() {
        val log=LocalErrorJournal(java.io.File(folder.root,"errors.json")){123L}
        repeat(30){log.record("error","Same error","Player","trace","test")}
        assertEquals(1,log.entries().size)
        log.clear();log.record("error","Same error","Player","trace","test")
        assertEquals(1,log.entries().size)
    }

}
