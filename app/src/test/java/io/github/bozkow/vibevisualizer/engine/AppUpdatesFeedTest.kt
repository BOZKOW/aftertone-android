package io.github.bozkow.vibevisualizer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** GitHub's release feed, as it looks (two entries, the notes escaped HTML). */
class UpdatesFeedTest {
    private val feed = """<?xml version="1.0" encoding="UTF-8"?>
<feed xmlns="http://www.w3.org/2005/Atom" xmlns:media="http://search.yahoo.com/mrss/" xml:lang="en-US">
  <id>tag:github.com,2008:https://github.com/BOZKOW/vibe-visualizer/releases</id>
  <link type="text/html" rel="alternate" href="https://github.com/BOZKOW/vibe-visualizer/releases"/>
  <title>Release notes from vibe-visualizer</title>
  <entry>
    <id>tag:github.com,2008:Repository/1/web-v1.4.0</id>
    <updated>2026-10-25T12:27:22Z</updated>
    <link rel="alternate" type="text/html" href="https://github.com/BOZKOW/vibe-visualizer/releases/tag/web-v1.4.0"/>
    <title>web-v1.4.0: 1.4.0: The Stage design is gone</title>
    <content type="html">&lt;p&gt;Stage is removed.&lt;/p&gt;</content>
  </entry>
  <entry>
    <id>tag:github.com,2008:Repository/1/android-v0.19.3</id>
    <updated>2026-10-25T21:06:40Z</updated>
    <link rel="alternate" type="text/html" href="https://github.com/BOZKOW/vibe-visualizer/releases/tag/android-v0.19.3"/>
    <title>Vibe Visualizer for Android 0.19.3 beta</title>
    <content type="html">&lt;p&gt;Vibe Visualizer for Android 0.19.3 (beta). (Settings → Help &amp;amp; about → Update now).&lt;/p&gt;
&lt;h3&gt;New&lt;/h3&gt;
&lt;ul&gt;
&lt;li&gt;&lt;strong&gt;A warning when the phone gets warm&lt;/strong&gt;, with the battery&#39;s temperature (&quot;getting warm&quot;)&lt;/li&gt;
&lt;li&gt;Previous and next
animate&lt;/li&gt;
&lt;/ul&gt;</content>
  </entry>
</feed>"""

    @Test fun entries() {
        val f = Updates.parseFeed(feed)
        assertEquals(listOf("web-v1.4.0", "android-v0.19.3"), f.map { it.tag })
        val a = f[1]
        assertEquals("Vibe Visualizer for Android 0.19.3 beta", a.title)
        assertEquals("2026-10-25T21:06:40Z", a.date)
        assertEquals(listOf("A warning when the phone gets warm, with the battery's temperature (\"getting warm\")", "Previous and next animate"), a.points)
        assertTrue(f[0].points.isEmpty())
    }

    @Test fun renamedAndHistoricalReleaseTitlesRemainReadable() {
        val renamed = feed.replace("Vibe Visualizer for Android", "Aftertone for Android")
        val entry = Updates.parseFeed(renamed).last()
        assertEquals("Aftertone for Android 0.19.3 beta", entry.title)
        assertEquals(Updates.parseFeed(feed).last().tag, entry.tag)
        assertEquals(Updates.parseFeed(feed).last().points, entry.points)
    }

    @Test fun nothing() = assertTrue(Updates.parseFeed("<html>not a feed</html>").isEmpty())

    @Test
    fun `the newest release is the highest version, whenever it was published`() {
        // 0.36.1's build finished after 0.36.2's, so it was published later: it isn't the newer one
        val tags = listOf("android-v0.36.1", "android-v0.36.2", "android-v0.36.0", "android-v0.35.10", "android-v0.35.9")
        val sorted = tags.sortedWith { a, b -> Updates.verCmp(b.removePrefix("android-v"), a.removePrefix("android-v")) }
        assertEquals(listOf("android-v0.36.2", "android-v0.36.1", "android-v0.36.0", "android-v0.35.10", "android-v0.35.9"), sorted)
    }
    @Test fun publishedReleaseWithMissingAssetMetadataStillOffersUploadedApk() = kotlinx.coroutines.runBlocking {
        var probed = ""
        val url = Updates.resolveDownload("android-v0.66.5", "") { probed = it; true }
        assertEquals("https://github.com/BOZKOW/aftertone-android/releases/download/android-v0.66.5/vibe-visualizer-android.apk", url)
        assertEquals(url, probed)
    }
    @Test fun publishingOrUnreachableApkIsNotOfferedAsReady() = kotlinx.coroutines.runBlocking {
        assertEquals(null, Updates.resolveDownload("android-v0.66.5", "") { false })
        assertEquals(null, Updates.resolveDownload("android-v0.66.5", "") { throw java.io.IOException("offline") })
        assertEquals(null, Updates.resolveDownload("android-vbad/path", "") { error("must not probe") })
    }
    @Test fun listedAssetDoesNotSpendAnotherRequest() = kotlinx.coroutines.runBlocking {
        val asset = "https://github.com/example/releases/download/tag/app.apk"
        assertEquals(asset, Updates.resolveDownload("android-v0.66.5", asset) { error("unnecessary probe") })
    }
    @Test fun cancelledReadinessCheckStaysCancelled() = kotlinx.coroutines.runBlocking {
        var cancelled = false
        try { Updates.resolveDownload("android-v0.66.5", "") { throw kotlinx.coroutines.CancellationException("closed") } }
        catch (_: kotlinx.coroutines.CancellationException) { cancelled = true }
        assertTrue(cancelled)
    }

}
