package io.github.bozkow.vibevisualizer.lyrics

import org.junit.Assert.*
import org.junit.Test

class RomanizedWrappingTest {
    @Test fun aWholeJapaneseReadingProvidesIndependentWordBreaks() {
        val text = "Kimi no namae wo yonde ita"
        val pieces = romanizedWordPieces(text, TS(2.0, 8.0))
        assertEquals(text, pieces.joinToString("") { it.first })
        assertEquals(listOf("Kimi ", "no ", "namae ", "wo ", "yonde ", "ita"), pieces.map { it.first })
        assertEquals(pieces.indices.map { it..it }, wordSpans(pieces.map { it.first }))
        assertEquals(2.0, pieces.first().second.t, .0001)
        assertEquals(8.0, pieces.last().second.end, .0001)
        pieces.zipWithNext().forEach { (a, b) -> assertEquals(a.second.end, b.second.t, .0001) }
    }
    @Test fun existingTimedSyllablesAreNotSplitOrRetimed() {
        val time = TS(1.0, 1.5)
        val a = romanizedWordPieces("is", time).single()
        assertEquals("is", a.first); assertSame(time, a.second)
        assertEquals(listOf(0..1), wordSpans(listOf("is", "sho ")))
    }
    @Test fun spacesAndUnicodeTextSurviveWithoutExtendingTheTimingUnit() {
        val text = "  Tōkyō  de  "
        val pieces = romanizedWordPieces(text, TS(3.0, 5.0))
        assertEquals(text, pieces.joinToString("") { it.first })
        assertEquals(3.0, pieces.first().second.t, .0001)
        assertEquals(5.0, pieces.last().second.end, .0001)
        assertTrue(pieces.all { it.second.t <= it.second.end && it.second.t >= 3.0 && it.second.end <= 5.0 })
    }
    @Test fun suppliedWholeReadingRestoresSpacesBetweenUnspacedOriginalSyllables() {
        val words = listOf(Word(0.0,1.0,"君",false,"Kimi"), Word(1.0,2.0,"の",false,"no"),
            Word(2.0,3.0,"名",false,"na"),Word(3.0,4.0,"前",false,"mae"))
        val texts = romanizedSyllableTexts(words,"Kimi no namae")
        assertEquals(listOf("Kimi ","no ","na","mae"),texts)
        assertEquals(listOf(0..0,1..1,2..3),wordSpans(texts))
        assertEquals(listOf(0.0,1.0,2.0,3.0),words.map { it.t })
        assertEquals(listOf("Kimi","no","na","mae"),words.map { it.rom })
        // A different reading cannot silently retime or replace the supplied syllables.
        assertEquals(listOf("Kimi","no","na","mae"),romanizedSyllableTexts(words,"Something else"))
    }
    @Test fun backgroundReadingsAreIndependentAndPartialReadingsNeedFallback() {
        val full = Bg("Привет", "Privet",listOf(Word(0.0,1.0,"Привет",false,"Privet")))
        assertTrue(backgroundWordReading(full))
        assertEquals("Privet",backgroundLineReading(full))
        val partial = Bg("Привет мир", "Privet мир",listOf(Word(0.0,1.0,"Привет",true,"Privet"),Word(1.0,2.0,"мир",false)))
        assertFalse(backgroundWordReading(partial))
        assertNull(backgroundLineReading(partial))
        partial.rom = "Privet mir"
        assertEquals("Privet mir",backgroundLineReading(partial))
    }
    @Test fun plainLyricHeaderClearanceScalesWithViewportAndHasAMinimumGap() {
        assertEquals(96f,plainLyricsTopInset(400f,3f),.001f)
        assertEquals(144f,plainLyricsTopInset(1200f,3f),.001f)
        assertEquals(48f,plainLyricsTopInset(400f,1f),.001f)
    }
}
