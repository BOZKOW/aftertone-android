package io.github.bozkow.vibevisualizer.lyrics

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class ApprovalAttributionTest {
    @Test fun parserAndDiskRoundTripKeepExactNamesProviderAndOriginalUrls() {
        val uploader = "https://spicylyrics.org/uid/123?view=profile#credits"
        val maker = "https://spicylyrics.org/uid/456?x=%2F"
        val body = JSONObject().put("source","spicy_lyrics").put("Type","Line")
            .put("Content",org.json.JSONArray().put(JSONObject().put("Text","test").put("StartTime",0).put("EndTime",2)))
            .put("UploadAttribution",JSONObject()
                .put("Uploader",JSONObject().put("username","@Exact Uploader").put("url",uploader))
                .put("Maker",JSONObject().put("username","Exact Maker").put("url",maker)))
        val result = resultFrom(parseSpicy(JSONObject().put("Body",body),3.0).toJson())
        val c = result.credit!!
        assertEquals("spicy_lyrics",c.source)
        assertEquals("@Exact Uploader",c.uploader!!.username)
        assertEquals(uploader,contributorUrl(c.uploader!!))
        assertEquals("Exact Maker",c.maker!!.username)
        assertEquals(maker,contributorUrl(c.maker!!))
        assertEquals(2,attributionPeople(c).size)
    }
    @Test fun additionalMergeCreditsPreservePrimaryIdentityAndBothDonorPeople() {
        val donor = Credit("spicy_lyrics",uploader=Person("u",null,"https://example.com/u?a=%2F",null),
            maker=Person("m",null,"https://example.com/m#x",null))
        val c = Credit("lrclib",additional=listOf(donor))
        val roundtrip = creditFrom(c.toJson())!!
        assertEquals("lrclib",roundtrip.source)
        assertEquals(listOf("lrclib","spicy_lyrics"),attributionSources(roundtrip).map { it.source })
        assertEquals(listOf("https://example.com/m#x","https://example.com/u?a=%2F"),attributionPeople(roundtrip).map { it.second.url })
    }
    @Test fun missingSourceStaysUnknownAndNoProfileUrlIsInvented() {
        assertEquals("Unknown source",providerName(null,emptyMap()))
        assertEquals("Unknown source",providerName("unknown",emptyMap()))
        assertNull(contributorUrl(Person("u","123",null,null)))
        assertNull(contributorUrl(Person("u",null,"javascript:alert(1)",null)))
    }
    @Test fun proposedRestrictionIsSourceAwareForAllExternalRecipientsIncludingRomanization() {
        val spicy = LyricsResult(emptyList(),true,"Spicy Lyrics",Credit("apple_music"),prov="spicy")
        val local = LyricsResult(emptyList(),true,"Local",Credit("file"))
        ExternalLyricsProcessing.Recipient.entries.forEach { recipient ->
            assertEquals(ExternalLyricsProcessing.Review.NEEDS_SPICY_CLARIFICATION, ExternalLyricsProcessing.proposedReview(spicy,recipient))
            assertEquals(ExternalLyricsProcessing.Review.EXISTING_BEHAVIOR, ExternalLyricsProcessing.proposedReview(local,recipient))
        }
        val mixed = LyricsResult(emptyList(),true,"merged",Credit("lrclib",additional=listOf(Credit("spicy_lyrics"))))
        assertTrue(mixed.spicyDerived())
    }
}
