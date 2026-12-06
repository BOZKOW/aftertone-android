package io.github.bozkow.vibevisualizer.spotify
import org.junit.Assert.*
import org.junit.Test
class MediaArtworkSourcesTest {
    @Test fun mediaArtworkKeepsPlayerOwnedContentAndResourceAddresses() {
        for(uri in listOf("content://player/album/42","file:///music/art.jpg","android.resource://player/drawable/cover")) assertEquals(uri,mediaArtworkAddress(uri))
        assertEquals("https://i.scdn.co/image/test",mediaArtworkAddress("spotify:image:test"))
        assertEquals("",mediaArtworkAddress("unreadable:artwork"))
    }
}
