package io.github.bozkow.vibevisualizer.engine

import io.github.bozkow.vibevisualizer.core.S
import java.time.LocalDate

/** Winter-title matching follows Spicy Lyrics' WinterSnow seasonal feature (AGPL-3.0). */
internal object Winter {
    private val keywords = Regex("(?<!\\p{L})(christmas\\p{L}*|xmas|x-mas|navidad|weihnacht\\p{L}*|noël(?!\\s+gallagher)|first noel|jingle bells?|santa claus|santa baby|santa tell me|here comes santa|sleigh ride|mistletoe|rudolph the red|run,? rudolph,? run|run,? run,? rudolph|frosty the snow ?man|winter wonderland|let it snow|silver bells|happy holidays|nutcracker|little drummer boy|carol of the bells|silent night|stille nacht|oh?,? holy night|deck the halls?|god rest (ye|you)|hark[!,]? the herald|away in a manger|oh?,? come,? all ye faithful|oh?,? little town of bethlehem|we wish you a merry|angels we have heard|oh?,? come,? oh?,? come,? emmanuel|good king wenceslas|we three kings|in the bleak midwinter|the holly and the ivy|it came upon (a|the) midnight clear|what child is this|do you hear what i hear|i saw three ships|ding dong merrily|oh?,? tannenbaum)(?!\\p{L})", RegexOption.IGNORE_CASE)
    fun matches(title: String, album: String) = keywords.containsMatchIn("$title\n$album")
    private var month = LocalDate.now().monthValue
    private var checkedAt = 0L
    private var title = ""
    private var album = ""
    private var matched = false
    fun season(): Boolean {
        val now = System.currentTimeMillis()
        if (now - checkedAt !in 0..60000) { month = LocalDate.now().monthValue; checkedAt = now }
        val mode = S.str("winterMode")
        return mode == "always" || mode == "december" && month == 12
    }
    fun song(): Boolean {
        if (title != E.title || album != E.album) { title=E.title; album=E.album; matched=matches(title,album) }
        return matched
    }
    fun snow() = season() && S.str("winterWhen") != "none" && (S.str("winterWhen") == "all" || song())
    fun icyLyrics() = season() && song() && S.b("winterLyrics") && !S.low
}
