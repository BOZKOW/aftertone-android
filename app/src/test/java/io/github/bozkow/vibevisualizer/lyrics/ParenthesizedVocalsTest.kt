package io.github.bozkow.vibevisualizer.lyrics

import org.junit.Assert.*
import org.junit.Test

class ParenthesizedVocalsTest {
    private fun result() = LyricsResult(listOf(Line(1.0,4.0,"Hello (yeah) world",listOf(
        Word(1.0,2.0,"Hello",true),Word(2.0,3.0,"(yeah)",true),Word(3.0,4.0,"world",false)))),true,"Other",Credit("other"))
    @Test fun movesTimedParenthesesWithoutChangingTheSource() {
        val source = result()
        val line = parenthesizedVocals(source).single()
        assertEquals("Hello world",line.text)
        assertEquals("Yeah",line.bg!!.single().text)
        assertTrue(line.bg!!.single().words!!.single().t >= 2.0)
        assertTrue(line.bg!!.single().words!!.single().end!! <= 3.0)
        assertEquals("Hello (yeah) world",source.lines.single().text)
        assertEquals(listOf("Hello","world"),line.words!!.map { it.text.trim() })
    }
    @Test fun preservesCommunityAndLocalStructure() {
        val source = result()
        source.credit = Credit("spicy_lyrics")
        assertSame(source.lines,parenthesizedVocals(source))
        source.credit = Credit("file")
        assertSame(source.lines,parenthesizedVocals(source))
    }
    @Test fun fullWidthPunctuationDoesNotRejectRomanization() {
        assertFalse(hasNonLatinLetters("（hai） ✨"))
        assertTrue(hasNonLatinLetters("（はい）"))
        assertTrue(backgroundWordReading(Bg("はい",null,listOf(Word(0.0,1.0,"はい",false,"（hai）")))))
    }
    @Test fun openingBackingLineRemainsVisibleWithoutAPrecedingLead() {
        val source = LyricsResult(listOf(Line(1.0,2.0,"(yeah)",listOf(Word(1.0,2.0,"(yeah)",false)))),true,"Other",Credit("other"))
        assertEquals("(yeah)",parenthesizedVocals(source).single().text)
    }
    @Test fun standaloneGroupsAttachToLatestLeadAndPreserveReadingsAndSource() {
        val source = LyricsResult(listOf(Line(0.0,1.0,"Lead"),
            Line(1.0,2.0,"（はい）",listOf(Word(1.0,2.0,"（はい）",false,"（hai）"))),
            Line(2.0,3.0,"(yeah)")),true,"Other",Credit("other"))
        val shown=parenthesizedVocals(source)
        assertEquals(1,shown.size)
        assertEquals(listOf("はい","yeah"),shown.single().bg!!.map { it.text })
        assertEquals("hai",shown.single().bg!![0].words!!.single().rom)
        assertEquals(1.0,shown.single().bg!![0].words!!.single().t,0.0)
        assertEquals(3,source.lines.size)
        assertEquals("（はい）",source.lines[1].text)
    }
}
