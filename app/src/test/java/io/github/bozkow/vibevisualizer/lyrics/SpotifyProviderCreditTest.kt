package io.github.bozkow.vibevisualizer.lyrics

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SpotifyProviderCreditTest {
    private fun response(provider: String) = JSONObject("""{"lyrics":{"syncType":"LINE_SYNCED","providerDisplayName":"$provider","lines":[{"startTimeMs":"1000","words":"Fixture"}]}}""")
    @Test fun musixmatchIsNamedOnlyWhenIdentifiedByTheResponse() {
        val known = SourceParse.spotify(response("Musixmatch"))!!
        assertEquals("musixmatch", known.credit!!.source)
        assertEquals("Spotify", known.credit!!.via)
        val other = SourceParse.spotify(response("Other supplier"))!!
        assertEquals("spotify", other.credit!!.source)
        assertEquals("Other supplier", other.credit!!.via)
        assertEquals("spotify", SourceParse.spotify(response(""))!!.credit!!.source)
    }
}
