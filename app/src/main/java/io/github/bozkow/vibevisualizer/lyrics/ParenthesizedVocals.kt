package io.github.bozkow.vibevisualizer.lyrics

import io.github.bozkow.vibevisualizer.lyrics.blend.BlendDonors
import io.github.bozkow.vibevisualizer.lyrics.blend.BlendSyllable
import io.github.bozkow.vibevisualizer.lyrics.blend.BlendText

/** Entire parenthesized phrases, including full-width Japanese parentheses. Unbalanced/inline text isn't a group. */
internal fun parentheticalBody(text: String): String? {
    val out=StringBuilder(); val stack=ArrayList<Char>()
    for (c in text.trim()) when {
        c=='(' || c=='（' -> { if(stack.isNotEmpty()) out.append(c) else if(out.isNotEmpty()) out.append(' '); stack.add(if(c=='(') ')' else '）') }
        c==')' || c=='）' -> { if(stack.isEmpty() || stack.removeAt(stack.lastIndex)!=c) return null; if(stack.isNotEmpty()) out.append(c) }
        stack.isNotEmpty() -> out.append(c)
        !c.isWhitespace() -> return null
    }
    return out.toString().trim().takeIf { stack.isEmpty() }
}
private fun withoutParentheses(text: String) = text.filterNot { it in "()（）" }.trim()
private fun backingWord(word: Word) = Word(word.t,word.end,withoutParentheses(word.text),word.sp,
    word.rom?.let(::withoutParentheses)).also { it.romOwn=word.romOwn; it.romSp=word.romSp }

/** Presentation-only extraction. Community syncs and local TTML keep their authored vocal structure.
 * Standalone backing lines attach to the latest real lead; the original response and timings remain untouched. */
internal fun parenthesizedVocals(result: LyricsResult): List<Line> {
    val credit=result.credit
    if(result.prov=="local" || credit?.source=="file" || credit?.source=="spicy_lyrics" || credit?.uploader!=null || credit?.maker!=null) return result.lines
    val out=ArrayList<Line>(); var leadAt=-1
    result.lines.forEachIndexed { index,line ->
        if(line.dots) { out.add(line); return@forEachIndexed }
        val body=parentheticalBody(line.text)
        if(body!=null) {
            if(body.isBlank()) return@forEachIndexed
            if(leadAt<0) { out.add(line); return@forEachIndexed } // No preceding lead: never hide an opening lyric.
            val words=line.words?.map(::backingWord)?.filter { it.text.isNotBlank() }?.takeIf { it.isNotEmpty() }
                ?: line.t?.let { t ->
                    val end=line.end?.takeIf { it>t } ?: result.lines.drop(index+1).firstOrNull { (it.t ?: -1.0)>t }?.t
                        ?: result.srcDur?.takeIf { it>t } ?: (t+1.5)
                    listOf(Word(t,end,body,false))
                }
            val bg=Bg(body,line.apiRom?.let { parentheticalBody(it) ?: it },words)
            val lead=out[leadAt].copy()
            lead.bg=lead.bg.orEmpty()+bg+line.bg.orEmpty()
            out[leadAt]=lead
            return@forEachIndexed
        }
        val words=line.words
        var shown=line
        if(!words.isNullOrEmpty() && line.text.any { it=='(' || it=='（' }) {
            val syllables=words.mapIndexed { i,w -> BlendSyllable(w.text,w.t,w.end ?: words.getOrNull(i+1)?.t ?: line.end ?: w.t+1,!w.sp) }
            val (lead,background)=BlendDonors.splitBackground(syllables,setOf('(','（'))
            if(background.isNotEmpty()) {
                fun timed(parts: List<BlendSyllable>) = parts.map { part ->
                    val source=words.firstOrNull { it.t==part.start && withoutParentheses(it.text).equals(part.text.trim(),true) }
                    Word(part.start,part.end,part.text,!part.partOfWord,source?.rom?.let(::withoutParentheses)).also {
                        it.romOwn=source?.romOwn ?: false; it.romSp=source?.romSp ?: false
                    }
                }
                val backing=background.map { Bg(BlendText.syllablesText(it.syllables),null,timed(it.syllables)) }
                shown=Line(line.t,line.end,BlendText.syllablesText(lead),timed(lead),line.bg.orEmpty()+backing,
                    line.opp,line.dots,line.apiRom,line.apiTr,line.apiTrLang)
            }
        }
        out.add(shown)
        if(shown.text.isNotBlank()) leadAt=out.lastIndex
    }
    return out
}
