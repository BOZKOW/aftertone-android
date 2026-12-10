package io.github.bozkow.vibevisualizer.lyrics

private val ROM_WORD = Regex("\\S+\\s*")

/** A Japanese timing unit may read as several Latin words. Expose their spaces to the row wrapper instead of
 * treating the entire reading as one oversized word. Keep all text and the unit's start/end; with no finer word
 * timings available, its continuous fill is divided by character position inside that same interval. */
internal fun romanizedWordPieces(text: String, time: TS): List<Pair<String, TS>> {
    val words = ROM_WORD.findAll(text).toList()
    if (words.size <= 1) return listOf(text to time)
    val coreEnd = text.trimEnd().length
    val count = text.codePointCount(0, coreEnd).coerceAtLeast(1)
    val duration = (time.end - time.t).coerceAtLeast(0.0)
    fun at(index: Int) = time.t + duration * text.codePointCount(0, index.coerceAtMost(coreEnd)) / count
    return words.mapIndexed { i, word ->
        val from = if (i == 0) 0 else word.range.first
        val to = if (i == words.lastIndex) text.length else words[i + 1].range.first
        text.substring(from, to) to TS(at(from), if (i == words.lastIndex) time.end else at(to))
    }
}

/** Recover word boundaries from a supplied complete reading when the original script's timing units
 * have no spaces. Only use the complete reading if its letters match exactly; never invent syllable text. */
internal fun romanizedSyllableTexts(words: List<Word>, reading: String?): List<String> {
    val fallback = words.map { (it.rom ?: it.text) + if (it.sp || it.romSp) " " else "" }
    if (reading.isNullOrBlank()) return fallback
    fun letters(s: String) = s.filterNot(Char::isWhitespace).lowercase(java.util.Locale.ROOT)
    if (letters(fallback.joinToString("")) != letters(reading)) return fallback
    var at = 0
    return words.map { w ->
        val count = (w.rom ?: w.text).count { !it.isWhitespace() }
        val start = at
        var seen = 0
        while (at < reading.length && seen < count) { if (!reading[at].isWhitespace()) seen++; at++ }
        while (at < reading.length && reading[at].isWhitespace()) at++
        reading.substring(start,at)
    }
}

internal fun backgroundWordReading(b: Bg): Boolean = b.words?.let { words ->
    words.any { it.rom != null } && words.none { hasNonLatinLetters(it.rom ?: it.text) }
} == true

internal fun backgroundLineReading(b: Bg): String? = b.rom?.takeIf { it.isNotBlank() && !hasNonLatinLetters(it) }

/** Punctuation, emoji and Japanese brackets are not unromanized letters. */
internal fun hasNonLatinLetters(text: String): Boolean {
    var at=0
    while(at<text.length) {
        val cp=text.codePointAt(at); at+=Character.charCount(cp)
        if(Character.isLetter(cp) && Character.UnicodeScript.of(cp) !in setOf(Character.UnicodeScript.LATIN,Character.UnicodeScript.COMMON,Character.UnicodeScript.INHERITED)) return true
    }
    return false
}
