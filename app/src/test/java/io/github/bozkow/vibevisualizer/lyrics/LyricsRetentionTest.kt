package io.github.bozkow.vibevisualizer.lyrics

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LyricsRetentionTest {
    @get:Rule val folder = TemporaryFolder()
    private val day = LyricsProvenance.DAY
    private val start = 1_800_000_000_000L
    private fun spicy(p: LyricsProvenance? = LyricsProvenance(start,start+30*day,0)) = LyricsResult(
        listOf(Line(0.0,2.0,"Private test words")),true,"Spicy Lyrics",Credit("apple_music"),prov="spicy",provenance=p)

    @Test fun exactBoundariesAndBothOptions() {
        val p = spicy().provenance!!
        assertTrue(p.valid(start,0,30)); assertTrue(p.valid(start+30*day-1,0,30))
        assertFalse(p.valid(start+30*day,0,30)); assertFalse(p.valid(start-1,0,30))
        assertTrue(p.valid(start+7*day-1,0,7)); assertFalse(p.valid(start+7*day,0,7))
        val short = LyricsProvenance(start,start+7*day,0)
        assertFalse(short.valid(start+7*day,0,30))
    }
    @Test fun headersMustProveOriginalUpstreamAge() {
        fun read(v: String?="1",f: String?=start.toString(),e: String?=(start+30*day).toString()) =
            LyricsProvenance.upstream(v,f,e,start+day,0,7)
        assertEquals(start+7*day,read()!!.expiresAtMs)
        assertNull(read(null)); assertNull(read(f=null)); assertNull(read(f="broken"))
        assertNull(read(e=(start+31*day).toString())); assertNull(read(f=(start+2*day).toString()))
        assertNull(read(e=(start+day).toString()))
    }
    @Test fun memoryAndPreloadCannotReuseAfterDeadlineOrOfflineFailure() {
        var now = start
        val memory = RetainedLyricsMap { it.retained(now,0,7) }
        val preload = RetainedLyricsMap { it.retained(now,0,7) }
        memory["a"]=spicy(); preload["a"]=spicy()
        now += 7*day
        assertNull(memory["a"]); assertFalse(preload.containsKey("a"))
        memory["a"]=spicy() // A failed refetch may not reinsert the old result.
        assertNull(memory["a"])
    }
    @Test fun repeatedDiskSavesAndReadsNeverExtendAge() {
        var now = start
        val store = LyricsDiskCache(folder.newFolder(),{now},{0},{30})
        val r = spicy(); store.put("song",r)
        now += 20*day
        val hit = (store.get("song") as CachedLyrics.Hit).result
        store.put("song",hit)
        assertEquals(start,hit.provenance!!.fetchedAtMs)
        now = start+30*day
        assertSame(CachedLyrics.Absent,store.get("song"))
        store.put("song",hit)
        assertSame(CachedLyrics.Absent,store.get("song"))
    }
    @Test fun mergedAndTranslatedDataInheritEarliestInputDeadline() {
        val a = spicy(LyricsProvenance(start,start+30*day,0))
        val b = spicy(LyricsProvenance(start+day,start+8*day,0))
        val p = derivedProvenance(listOf(a,b))!!
        assertEquals(start,p.fetchedAtMs); assertEquals(start+8*day,p.expiresAtMs)
        val tr = RetainedTranslation("derived translation",p)
        assertTrue(tr.retained(start+8*day-1,0,30)); assertFalse(tr.retained(start+8*day,0,30))
        assertFalse(derivedProvenance(listOf(a,spicy(null)))!!.valid(start+day,0,30))
    }
    @Test fun rollbackInvalidatesLiveAndPersistedGenerationsAndMonotonicAgeKeepsMoving() {
        val clock = RetentionClock(start,0)
        assertEquals(start,clock.now(start,100))
        assertEquals(start+1000,clock.now(start,1100)) // frozen wall clock, monotonic age
        clock.now(start-1,1200)
        assertEquals(1L,clock.generation)
        assertFalse(spicy().retained(start+1100,clock.generation,30))
        val restarted = RetentionClock(start+day,0)
        restarted.now(start,0)
        assertEquals(1L,restarted.generation)
    }
    @Test fun legacySpicyIsDeletedWithoutTouchingLocalFilesSettingsOrCredentials() {
        val root = folder.newFolder()
        val cache = File(root,"lyrics").apply { mkdir() }
        val imported = File(root,"mylyrics/store.json").apply { parentFile!!.mkdirs();writeText("local lyrics") }
        val credentials = File(root,"hosted-credentials.xml").apply { writeText("test credential sentinel") }
        val settings = File(root,"settings.xml").apply { writeText("test settings sentinel") }
        val legacy = File(cache,"legacy.json")
        legacy.writeText(org.json.JSONObject().put("at",start).put("r",spicy(null).toJson()).toString())
        val store = LyricsDiskCache(cache,{start+day},{0},{30})
        assertEquals(0,store.prune()); assertFalse(legacy.exists())
        val local = LyricsResult(listOf(Line(0.0,2.0,"import")),true,"file",Credit("file"))
        store.put("local",local); assertTrue(store.get("local") is CachedLyrics.Hit)
        store.clear()
        assertEquals("local lyrics",imported.readText());assertEquals("test credential sentinel",credentials.readText())
        assertEquals("test settings sentinel",settings.readText())
    }
    @Test fun diskRejectsFutureTimestampsAndDeletesExpiredFilesDuringPruning() {
        var now = start
        val root = folder.newFolder(); val store = LyricsDiskCache(root,{now},{0},{7})
        store.put("song",spicy()); now--
        assertSame(CachedLyrics.Absent,store.get("song"))
        now=start;store.put("song",spicy());now+=7*day
        assertEquals(0,store.prune());assertEquals(0,root.listFiles()!!.size)
    }
    @Test fun processRestartUsesPersistedMonotonicAnchorWithoutRenewingLifetime() {
        val restarted = RetentionClock(start,0,1000)
        assertEquals(start+day,restarted.now(start,1000+day))
        assertFalse(spicy(LyricsProvenance(start,start+day,0)).retained(start+day,0,30))
    }
    @Test fun widgetRedrawCannotRenewTheSameSongAndNewSongCanReplacePlaceholder() {
        assertEquals(start+7*day,nextWidgetDeadline("a",start+7*day,"a",start+8*day))
        assertEquals(start+2*day,nextWidgetDeadline("a",start+7*day,"a",start+2*day))
        assertEquals(start+8*day,nextWidgetDeadline("a",start+7*day,"b",start+8*day))
    }
    @Test fun widgetSnapshotUsesSevenDaysOrEarlierSourceExpiry() {
        assertEquals(start+7*day,widgetLyricsDeadline(spicy(),start+day))
        assertEquals(start+2*day,widgetLyricsDeadline(spicy(LyricsProvenance(start,start+2*day,0)),start+day))
    }
    @Test fun legacyUnknownProvenanceIsNotInventedBySerialization() {
        val r = resultFrom(spicy(null).toJson())
        assertFalse(r.retained(start,0,30)); assertNull(r.provenance)
        assertEquals(spicy().provenance,resultFrom(spicy().toJson()).provenance)
    }
}
