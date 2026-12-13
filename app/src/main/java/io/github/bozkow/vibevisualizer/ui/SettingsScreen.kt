package io.github.bozkow.vibevisualizer.ui

import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.onSizeChanged
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import io.github.bozkow.vibevisualizer.engine.Visuals
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bozkow.vibevisualizer.audio.Audio
import io.github.bozkow.vibevisualizer.core.Defaults
import io.github.bozkow.vibevisualizer.core.LANGS
import io.github.bozkow.vibevisualizer.core.Net
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.Server
import io.github.bozkow.vibevisualizer.core.Vibe
import io.github.bozkow.vibevisualizer.engine.Desync
import io.github.bozkow.vibevisualizer.engine.E
import io.github.bozkow.vibevisualizer.engine.parseHexColor
import io.github.bozkow.vibevisualizer.engine.SpicyStatus
import io.github.bozkow.vibevisualizer.engine.FilePicker
import io.github.bozkow.vibevisualizer.engine.Lyr
import io.github.bozkow.vibevisualizer.engine.Ping
import io.github.bozkow.vibevisualizer.engine.Reports
import io.github.bozkow.vibevisualizer.engine.Sync
import io.github.bozkow.vibevisualizer.engine.Updates
import io.github.bozkow.vibevisualizer.spotify.Spotify
import io.github.bozkow.vibevisualizer.spotify.SpotifyApp
import kotlinx.coroutines.launch

private val LocalWinterGlass = androidx.compose.runtime.staticCompositionLocalOf { false }

object SettingsUi {
    var last = "look"
    /** Settings over the player as a live blurred layer; in Low performance mode they cover it instead. */
    val live get() = !S.low
}

/* ---- the settings, declared once: shown in their pages, and found by the search box ---- */
sealed class Item(val search: String) {
    class Head(val t: String) : Item(t)
    class Sub(val t: String) : Item(t)
    class Sw(val k: String, val t: String, val d: String = "") : Item("$t $d")
    class Sl(val k: String, val t: String, val min: Int, val max: Int, val step: Int = 1, val d: String = "", val fmt: (Int) -> String = { "$it%" }) : Item("$t $d")
    class Ch(val k: String, val t: String, val opts: List<Pair<String, String>>, val d: String = "") : Item("$t $d " + opts.joinToString(" ") { it.second })
    class Txt(val t: String) : Item(t)
    /** [onTap]: what a tap anywhere on its tile does (a row whose one job is a button: the gallery pickers). */
    class Custom(text: String, val onTap: (() -> Unit)? = null, val shown: () -> Boolean = { true }, val c: @Composable () -> Unit) : Item(text)
}
/** A page of Settings: [sub] says what's on it (under its name in the list), [group] which card it's in there. */
class Page(val id: String, val name: String, val icon: ImageVector, val items: List<Item>, val sub: String = "", val group: Int = 0)

private val pct: (Int) -> String = { "$it%" }

/** What the buttons under the controls can be (PlayerScreen's BarButton). */
private val BAR_CHOICES = listOf("where" to "Where it plays (Spotify) / what the bars hear", "audio" to "What the bars hear",
    "bars" to "Visualizer settings", "resync" to "Resync the lyrics", "timing" to "Lyrics timing", "tr" to "Translate", "rom" to "Romanize",
    "canvas" to "Canvas on or off", "like" to "Like (Spotify)", "addlyr" to "Add a lyrics file for this song", "songs" to "Play songs from your phone",
    "again" to "Look up the lyrics again", "rotate" to "Rotate the screen (hold: follow the phone)", "none" to "Nothing")

private fun pages(): List<Page> = listOf(
    Page("look", "Appearance", Icons.Rounded.Palette, listOf(
        Item.Ch("uiFont", "App font", listOf("vv" to "Aftertone (default)", "system" to "System", "spicy" to "Spicy Lyrics"), "Aftertone uses Outfit. System follows your phone; Spicy Lyrics uses Inter’s display cut."),
        Item.Sub("Colours"),
        Item.Ch("theme", "Theme", listOf("cover" to "Cover colors", "aurora" to "Aurora", "sunset" to "Sunset", "neon" to "Neon", "ice" to "Ice", "mono" to "Mono", "custom" to "Custom"), "Cover colors: from the Canvas while one plays."),
        Item.Custom("Custom colors") { CustomColors() },
        Item.Sub("Background"),
        Item.Ch("bgStyle", "Background", listOf("dynamic" to "Dynamic (animated cover)", "artist" to "Artist image", "cover" to "Cover art", "color" to "Color", "none" to "None"), "Dynamic blurs and warps the animated artwork when available, falling back to the still cover; it does not play it as Canvas. Artist image needs Spotify; other songs use the cover art. Color: the cover’s, or one you pick (pure black for OLED screens)."),
        Item.Custom("background color your own hex code pure black amoled oled", shown = { S.bgStyle == "color" }) { BgColor() },
        Item.Sl("bgblur", "Blur", 0, 100),
        Item.Sl("bri", "Brightness", 20, 140),
        Item.Sl("sat", "Saturation", 0, 300),
        Item.Sl("bgspeed", "Motion speed (0 = still)", 0, 300, fmt = { if (it == 0) "Still" else String.format(java.util.Locale.getDefault(), "%.2g×", it / 100.0) }),
    ), sub = "Font, colours and background", group = 0),
    Page("player", "Player controls", Icons.Rounded.PlayCircle, listOf(
        Item.Sub("Playback"),
        Item.Ch("uiHide", "Playback controls", listOf("idle" to "Hide after a few seconds", "never" to "Always visible"), "The controls slide away after a few seconds without a touch, including while paused. The song, seek bar and lyrics stay; a tap brings the controls back."),
        Item.Ch("aHideSec", "Hide them after", listOf("2" to "2 seconds", "3" to "3 seconds", "5" to "5 seconds", "10" to "10 seconds"), "How long without a touch before the controls hide, playing or paused."),
        Item.Sw("aLike", "Like button", "The heart beside a Spotify song’s name, to save it to your Liked Songs."),
        Item.Sub("Buttons under the controls"),
        Item.Txt("The round buttons under play and pause. Settings is always the last one. Grouped controls and the timeline layout are experimental, adapted from Spicy Lyrics."),
        Item.Ch("aBar1", "First button", BAR_CHOICES),
        Item.Ch("aBar2", "Second button", BAR_CHOICES),
        Item.Ch("aBar3", "Third button", BAR_CHOICES),
        Item.Ch("aBar4", "Fourth button", BAR_CHOICES),
        Item.Sub("Song name and seek bar"),
        Item.Ch("aTitle", "Song name size", listOf("s" to "Small", "m" to "Medium", "l" to "Large")),
        Item.Sw("aYear", "Release year", "Beside the artist, when the song’s year is known. Adapted from Spicy Lyrics Mobile 0.18."),
        Item.Sw("aMarquee", "Scroll long names", "A song name too long for its row scrolls through, fading at the sides. Off, it ends in “…”."),
        Item.Ch("aSeek", "Seek bar", listOf("thin" to "Thin", "normal" to "Normal", "thick" to "Thick")),
    ), sub = "Playback buttons, song text and timeline", group = 0),
    Page("artwork", "Cover artwork", Icons.Rounded.Movie, listOf(
        Item.Sw("aLyrCover", "Cover at the top", "On the Lyrics screen with the phone upright, a big cover beside the song’s name at the top, in a layout adapted from Spicy Lyrics Mobile. With the Focus style’s Cover in long breaks it grows into the lyrics’ place in a break and goes back as the next line comes. Off: the name and artist alone up there."),
        Item.Sub("Cover"),
        Item.Sl("aCoverR", "Cover corners", 0, 40, 2, "How round the cover’s corners are (0: square).", fmt = { if (it == 0) "Square" else "$it" }),
        Item.Sw("aMotionCover", "Animated covers", "Where an album has one on Apple Music, its looping video plays over the still cover, including beside the song and in long breaks. A Canvas can play in the background at the same time. On its side, Canvas keeps its own layout without a cover. No account or key is needed: the artist and album go to Apple to find it, and a loop is a few MB, kept on the phone. Artwork lookup adapted from Spicy Lyrics Mobile."),
        Item.Sw("online", "Search cover online for your own files"),
        Item.Custom("Choose cover image", onTap = { FilePicker.image?.invoke() }) { Buttons("Choose cover image…" to { FilePicker.image?.invoke() }) },
        Item.Sw("aCoverLine", "Cover outline", "A thin light line around the cover, so it stands out from the background."),
    ), sub = "Still and animated covers", group = 0),
    Page("display", "Screen & interaction", Icons.Rounded.PhoneAndroid, listOf(
        Item.Sub("Screen"),
        Item.Sw("aKeepOn", "Keep the screen on while music plays"),
        Item.Sw("aLock", "Show over the lock screen", "The player shows on the lock screen while it’s open (Keep the screen on, docked in a stand). Settings and the other menus ask you to unlock first."),
        Item.Sw("aHideStatus", "Hide the status bar", "The bar with the time and notifications at the top. Swipe down from the top to see it for a moment."),
        Item.Sw("aHideNav", "Hide the navigation bar", "The gesture bar or buttons at the bottom. Swipe up from the bottom to see it for a moment."),
        Item.Sw("aHaptics", "Haptic feedback", "A light tick on taps and toggles."),
    ), sub = "Screen, system bars and touch feedback", group = 3),
    Page("winter", "Winter effects", Icons.Rounded.Palette, listOf(
        Item.Sub("Season and songs"),
        Item.Ch("winterMode", "Winter Mode", listOf("december" to "On during the event", "off" to "Off"), "Seasonal snow, available only during the centrally scheduled Winter event. Pauses with playback; off in Low performance and reduced motion."),
        Item.Ch("winterWhen", "When to snow", listOf("winter" to "Winter songs only", "all" to "All songs", "none" to "No songs")),
        Item.Sub("Snowfall and frost"),
        Item.Sl("winterAmount", "Snow amount", 25, 200, 25),
        Item.Sw("winterReact", "Music-reactive snow", "Bass hits push the snow; louder local audio increases its speed and wind. Remote playback has no local spectrum and uses steady snowfall."),
        Item.Sw("winterFrost", "Cover frost", "Ice around the cover’s edges while it snows. The rest of the screen stays clear."),
        Item.Sw("winterLyrics", "Frosted lyrics", "An icy glow on winter songs."),
        Item.Sw("winterAlways", "Always show snow", "Allow snow with other background styles and reduced motion. Low performance mode still disables it."),
    ), sub = "Snow, cover frost and icy lyrics", group = 0),
    Page("ambient", "Always-on display", Icons.Rounded.Bedtime, listOf(
        Item.Sw("aAmbient", "Always-on display (AOD)", "An in-app always-on display (AOD): while music plays untouched, Aftertone dims and shows the items you choose below. Touch to return. It does not enable or replace your phone’s system AOD."),
        Item.Ch("aAmbientSec", "Dim after", listOf("15" to "15 seconds", "30" to "30 seconds", "60" to "1 minute", "120" to "2 minutes", "300" to "5 minutes"), "How long untouched before the always-on display dims the screen."),
        Item.Sw("aAmbClock", "Clock and date"),
        Item.Sw("aAmbBattery", "Battery"),
        Item.Sw("aAmbCover", "Cover"),
        Item.Sw("aAmbSong", "Song name"),
        Item.Sw("aAmbLyrics", "Lyrics", "The lyrics go on in the middle; off, only what's above."),
        Item.Ch("aAmbBg", "Background", listOf("black" to "Black", "dim" to "The player, dimmed right down")),
        Item.Sl("aAmbBright", "Brightness", 3, 60, 1, "How bright the screen is at most while it's dimmed (never brighter than it was)."),
        Item.Sw("aAmbShift", "Drift a little every minute", "Moves everything a few pixels now and then, so nothing stays lit on the same spot (protects OLED screens from burn-in)."),
    ), sub = "The dimmed always-on screen while music plays untouched", group = 0),
    Page("canvas", "Canvas (experimental)", Icons.Rounded.Movie, listOf(
        Item.Sw("canvasOn", "Canvas", "Spotify’s short looping video plays as the background behind the player (found by Spicy Lyrics’ Canvas service)."),
        Item.Sw("cvNoArt", "Hide the cover while a Canvas plays", "Only the Canvas, no cover in front of it."),
        Item.Sw("cvShrink", "Smaller cover while a Canvas plays", "The cover glides to a smaller size in the middle, so more of the Canvas shows around it."),
        Item.Txt("Portrait: sharp without lyrics, blurred with lyrics (Colours & background → Blur). Landscape keeps its sharp Canvas stage."),
        Item.Sw("cvCameraSoft", "Soften Canvas behind camera", "A soft blur behind a centred camera cutout in portrait, while Canvas is sharp."),
        Item.Ch("cvPlayerBlur", "Portrait Canvas blur", listOf("off" to "Off", "cover" to "Cover and song header", "controls" to "Controls only", "both" to "Cover and controls"), "Live blur follows the cover/header and visualizer/control positions, with soft edges. Only with sharp Canvas in portrait; automatically skipped without Canvas or while the whole Canvas is blurred. Lyrics blur stays independent. Low performance mode disables it."),
        Item.Sl("cvLyrA", "Canvas behind the lyrics", 0, 80, 5, "How much of the video shows behind the lyrics, dimmed so they stay readable. 0: only its soft glow. Adapted from Spicy Lyrics Mobile 0.17.", fmt = pct),
        Item.Sub("Where it comes from"),
        Item.Sw("cvSpicy", "Spicy Lyrics’ Canvas service", "Look up Spotify Canvas videos through Spicy Lyrics’ Canvas service. Only the Spotify track ID is sent. Unofficial and experimental: availability may change."),
        Item.Custom("Choose canvas video", onTap = { FilePicker.video?.invoke() }) { Buttons("Choose canvas video…" to { FilePicker.video?.invoke() }) },
        Item.Custom("Canvas endpoint") { CanvasSection() },
    ), sub = "Video background, blur, what’s behind the controls", group = 0),
    Page("viz", "Visualizer", VIcons.bars, listOf(
        Item.Sub("What the bars hear"),
        Item.Custom("Audio for the bars phone sound microphone") { AudioChoice() },
        Item.Sub("Where"),
        Item.Txt("The visualizer stays on for local playback. It hides when music plays on another device and temporarily while you browse lyrics."),
        Item.Sub("Movement"),
        Item.Sw("auto", "Auto sensitivity", "Learns typical quiet and loud levels for bass, mids and treble, keeping quiet passages quieter instead of chasing their volume. Learned levels are remembered when you reopen the app."),
        Item.Sl("boost", "Sensitivity / boost", 30, 300),
        Item.Sl("resp", "Smoothness (low = snappier)", 0, 100),
        Item.Sl("blur", "Motion blur", 0, 90),
        Item.Sub("Look"),
        Item.Sl("bars", "Bar count", 24, 128, fmt = { "$it" }),
        Item.Sl("gap", "Bar gap", 0, 70),
        Item.Sw("glow", "Glow"),
        Item.Sw("round", "Rounded bars"),
        Item.Sw("barGlass", "Glass bars", "Frosted glass like the seek bar and the buttons, tinted with the song's colours."),
    ), sub = "Audio capture and bar appearance", group = 0),
    Page("lyrics", "Lyrics", VIcons.lyrics, listOf(
        Item.Sub("Sources"),
        Item.Custom("Sources, in priority order Spicy Lyrics LRCLIB NetEase AMLL Spotify your lyrics files") { Sources() },
        Item.Sw("lmerge", "Merge lyrics from sources", "Keep the preferred source’s words and credits, and borrow matching word timing from other enabled sources. Different versions and uncertain matches are kept separate. Off by default."),
        Item.Sw("lbetter", "Word timing over your order", "A source lower in your list is used over a higher one when it has word-by-word timing and the higher one only has line timing (adapted from Spicy Lyrics Mobile). Off: your order decides; a source lower down is only used when the ones above it have nothing synced."),
        Item.Sub("Your lyrics files"),
        Item.Custom("Add lyrics files use a file for this song remove all import lrc ttml") { MyFiles() },
        Item.Sub("Looking for lyrics"),
        Item.Sw("lkeep30", "Keep lyrics longer", "Found lyrics are kept on this phone for 30 days instead of 7, so songs you play often don't look them up again. Adapted from Spicy Lyrics Mobile 0.20."),
        Item.Ch("lstatic", "Auto-scroll for lyrics without timing", listOf("basic" to "Basic", "off" to "Off"), "Basic: lyrics without timing move with the song and hold still through quiet parts (3 s or more of silence the bars hear). Off: they stay where you leave them. Adapted from Spicy Lyrics Mobile 0.20."),
        Item.Sw("lnotice", "No lyrics notice", "Say so when a song has no lyrics."),
        Item.Sw("aPreload", "Get the next songs ready", "A few seconds into a song, the next ones in the queue (the next five in Spotify’s, the next one in the music app’s or your files’) have their lyrics, Canvas and cover looked up, so they show the moment one starts, also when you skip a few. One more request to Spotify a song."),
        Item.Sw("aUpNext", "Up next", "In a song’s last 30 seconds, the song that comes after it shows: on the Lyrics screen upright, a small line under the artist; elsewhere quietly at the top, where notices go, its cover beside its name and artist. Not on repeat-one. The queue is read once more as those 30 seconds begin (one more request to Spotify a song). Adapted from Spicy Lyrics 6.5.0."),
        Item.Sub("Text"),
        Item.Sl("lsize", "Text size", 60, 200),
        Item.Ch("lfont", "Lyrics font", listOf("vv" to "Aftertone (default)", "system" to "System", "spicy" to "Spicy Lyrics"), "Aftertone uses Outfit by default. Choose System for your phone’s font or Spicy Lyrics for Inter’s display cut."),
        Item.Sub("Style"),
        Item.Ch("lstyle", "Lyrics style", listOf("focus" to "Focus (default)", "simple" to "Bloom", "spicy" to "Spring"),
            "Spring: words gently grow and lift with the singing. Bloom: words fill with a soft edge and gently lift as they are sung. Focus: the current line stays prominent, with finished lines leaving as the next arrives. Adapted from Spicy Lyrics."),
        Item.Sw("lspace", "Increased line spacing", "Give Spring lyrics more room between lines."),
        Item.Sw("xBgPop", "Background vocal pop-out (experimental)", "Background vocals stay tucked under their line until it’s sung, then slide out while the lines below make room. With Bloom. Adapted from Spicy Lyrics 6.4.70."),
        Item.Ch("ljoinMode", "Join split words", listOf("off" to "Off", "full" to "All words", "steady" to "Steadily sung", "held" to "Held words"),
            "A word sung in syllables shown as one word. All words: every one that's a word (no space inside, not in a script written without spaces). Steadily sung: only those sung without a gap and at an even pace. Held words: only those held long enough to be drawn letter by letter. A dash or a slash between parts ends a word there (“tea|ry-|eyed” is “teary-” then “eyed”). Adapted from Spicy Lyrics 6.5.0."),
        Item.Sw("ljoinPace", "Keep syllable pace", "A joined held word still reads as one word, but each syllable’s letters fill at that syllable’s own speed, so a long “per” and a quick “fect” keep their timing. Adapted from Spicy Lyrics Mobile 0.18."),
        Item.Sw("lminimal", "Fade away previous lines", "Hide lines that have already been sung (Minimal lyrics mode before)."),
        Item.Sw("xKeep", "Keep overlapping lines (experimental)", "With Fade away previous lines, a line that ends while one above it is still being sung stays on screen, dimmed. Adapted from Spicy Lyrics 6.4.50."),
        Item.Sw("lblur", "Blur inactive lines"),
        Item.Sw("lhover", "Highlight on press", "Show a soft box behind a line while your finger is on it."),
        Item.Sw("lduet", "Duet line padding", "Indent each singer’s lines toward their side, so duets read as two columns."),
        Item.Sw("lbgBr", "Background vocals in brackets", "Show background vocals as (like this), using an option adapted from Spicy Lyrics Mobile."),
        Item.Sub("With the Focus style"),
        Item.Sw("aRestCover", "Cover in long breaks", "When nothing is sung for 5 s or more, the cover takes the lyrics’ place, until the next line comes in."),
        Item.Sub("Scrolling"),
        Item.Sw("lsmooth", "Smooth scrolling", "Glide from line to line instead of jumping."),
        Item.Sw("learly", "Early scroll", "Start scrolling to the next line just before it’s sung."),
        Item.Sl("learlyMs", "Early scroll time (ms)", 0, 800, 10, "How far ahead of the line the scroll starts.", fmt = { "$it ms" }),
        Item.Sub("Credits"),
        Item.Sw("xRefCred", "Refined credits (experimental)", "Quiet credits right below the last line: the songwriters, then the source, dim until the last line is sung, scrolled into view as the song ends. Turning it on moves the credits under the lyrics (below); off, they go back to the corner. Adapted from Spicy Lyrics 6.4.50."),
        Item.Ch("credPos", "Lyrics credits", listOf("corner" to "Player footer", "lyrics" to "Under the lyrics"), "Show source and contributor attribution in the player footer or at the end of the lyrics. Full-screen Focus uses the footer. PiP always places credits after the last lyric line."),
        Item.Sw("lcredLast", "Credits follow the last singer", "With credits under the lyrics: when a song ends on a line sung from the right, the credits move to the right too."),
    ), sub = "Sources, your lyrics files, size, font, the lyrics style, scrolling, credits", group = 1),
    Page("timing", "Lyrics timing", Icons.Rounded.Timer, listOf(
        Item.Sl("loff", "All songs (ms)", -3000, 3000, 50, "Lyrics behind the music? Raise it. Below: this output’s, this music app’s and this song’s own, added to it.", fmt = { (if (it > 0) "+" else "") + it + " ms" }),
        Item.Custom("this output headphones car speaker this music app player delay this song resync now") { TimingParts() },
        Item.Sub("Desync"),
        Item.Ch("lDesync", "Desync detection", listOf("ask" to "Ask before fixing", "auto" to "Fix automatically", "off" to "Off"), "Listens to the music and checks that the singing lines up with the lyrics. Needs real sound for the bars (phone sound, the microphone or your own file). A fix only applies to the song playing."),
        Item.Custom("desync status", shown = { Desync.stat.isNotEmpty() }) { if (Desync.stat.isNotEmpty()) Hint(Desync.stat) },
        Item.Sw("lseekFade", "Seek fade-in compensation", "Tapping a line starts Spotify 300 ms before it, so its fade-in doesn’t clip the first word."),
    ), sub = "All songs, this output, this music app, this song, the desync fix", group = 1),
    Page("tr", "Translation", VIcons.translate, listOf(
        Item.Sub("Romanization"),
        Item.Ch("romMode", "Romanization (Japanese, Korean, Chinese, Russian…)", listOf("replace" to "Instead of the original line", "below" to "Below the original line", "off" to "Off")),
        Item.Sub("Translation"),
        Item.Sw("tr", "Translate lyrics"),
        Item.Ch("trTo", "Translate into", LANGS),
        Item.Custom("Don’t translate lines in") { SkipLangs() },
        Item.Ch("aTrSvc", "Translation service", listOf("google" to "Google Translate (free)", "deepl" to "DeepL (your API key)", "libre" to "LibreTranslate", "openai" to "AI · OpenAI-compatible", "gemini" to "AI · Gemini")),
        Item.Custom("translation service key address model DeepL LibreTranslate OpenAI OpenRouter Groq Gemini") { TrService() },
        Item.Txt("Lines already in the language you translate into are never translated. The lyric lines go to the service you pick. Japanese, Chinese, Korean, Cyrillic and Greek are romanized on the phone first; Google fills in what it can’t do."),
    ), sub = "Romanization, translation and the service it uses", group = 1),
    Page("spotify", "Music apps & Spotify", VIcons.spotify, listOf(
        Item.Sub("The Spotify app on this phone"),
        Item.Txt("Follow Spotify through Android without a separate login. Paused and inactive controllers stay connected while their token works. For music on another device, Spotify must share its playback state with this phone. Reopen Spotify if Android ends its session."),
        Item.Sw("spRevive", "Reconnect to Spotify", "Look for Spotify’s Android session again if it disappears. Playback resumes only when you press Play."),
        Item.Custom("notification access") { SessionStatus() },
        Item.Sub("Your music"),
        Item.Custom("Play songs from your phone use Spotify connect choose where Spotify plays devices") { YourMusic() },
        Item.Sub("Other music apps"),
        Item.Sw("aOtherApps", "Follow other music apps", "When YouTube Music, SoundCloud, Apple Music, Deezer, TIDAL, Amazon Music, Poweramp or another music app plays, the app follows it: the song, its cover, the lyrics (found by name and length) and its controls. Something playing here or in Spotify comes first. Without a Spotify login, the Spotify app is followed this way too."),
        Item.Custom("other music apps YouTube Music SoundCloud notification access status") { OtherAppsStatus() },
    ), sub = "Spotify account, other music apps (YouTube Music, SoundCloud…), songs from your phone", group = 2),
    Page("server", "Enable Lyrics", Icons.Rounded.Dns, listOf(
        Item.Custom("community lyrics shared service verification HTTPS") { HostedSettings() },
        Item.Txt("The service is https://vibe.bozkow.cz. Source attribution remains visible wherever lyrics appear. Local TTML files are never uploaded."),
    ), sub = "Optional lyrics and service verification", group = 2),
    Page("small", "Small window & widget", Icons.Rounded.PictureInPictureAlt, listOf(
        Item.Sub("Picture-in-picture"),
        Item.Sw("aPip", "Picture-in-picture", "Leaving the app while music plays keeps the lyrics in a small window over your other apps."),
        Item.Sw("aPipTop", "Current line at the top", "In the small window, the line being sung sits just under its top edge instead of its middle, so the room goes to the lines coming next. Adapted from Spicy Lyrics Mobile 0.17."),
        Item.Sl("aPipSize", "Lyrics size in picture-in-picture", 60, 200, 10, "The small window’s own size, so big lyrics on the full screen don’t leave one word per row there."),
        Item.Sub("Home screen widget"),
        Item.Txt("Touch and hold your home screen, then Widgets → Aftertone. It follows the song line by line while the app runs. Each widget has its own settings: touch and hold it → Settings, or pick it here."),
        Item.Custom("widget settings lines around romanization translation size song controls progress background darker centred") { WidgetList() },
    ), sub = "Picture-in-picture, home screen widgets", group = 2),
    Page("perf", "Performance & battery", VIcons.bolt, listOf(
        Item.Sw("low", "Low performance mode", "For a slower or hot phone: no animations, blurs or frost, no moving background, the cover's colours even with a Canvas, 30 frames a second."),
        Item.Sw("aSaverLow", "Low performance mode with Power saving", "Turns on by itself while the phone’s Power saving is on, and off again when it ends (if it came on that way)."),
        Item.Sub("Comfort"),
        Item.Sw("aCalm", "Motion sickness", "Less movement on screen. The lyrics stay where they are and change line with a soft fade instead of scrolling, the words fill in without bouncing or lifting, lines don't fly in or out, long names end in “…” instead of sliding, the background holds still and screens change without sliding. The lyrics keep exact time; the bars and the Canvas still move."),
        Item.Sub("Smoothness"),
        Item.Ch("fpscap", "Limit frame rate", listOf("0" to "Off (as fast as the screen)", "30" to "30 fps", "60" to "60 fps", "90" to "90 fps", "120" to "120 fps"), "How often the animations redraw. 60 fps by default: more is smoother on a 120 Hz screen but warms the phone up and uses more battery."),
        Item.Ch("anim", "Animations", listOf("system" to "Follow the system setting", "on" to "Always on", "off" to "Off"), "“Follow the system setting” turns the animations off when Android’s Remove animations is on (Settings → Accessibility)."),
        Item.Sw("fps", "Show FPS"),
    ), sub = "Low performance mode, Power saving, frame rate, animations", group = 3),
    Page("exp", "Experiments", Icons.Rounded.Science, listOf(
        Item.Txt("Ideas being tried out. They may change, or go away, in a later version. The lyrics ones (the Focus style, Refined credits, Background vocal pop-out, Keep overlapping lines) are in Lyrics, beside what they go with."),
        Item.Sub("Player previews"),
        Item.Sw("xScrub", "Scrub preview", "While you drag the seek bar, a bubble above your finger shows the time it would jump to (and the volume slider, the level). Off, the times show where the song is until you let go. Adapted from Spicy Lyrics 6.4.50."),
        Item.Sw("xSkeleton", "Lyrics loading skeleton (experimental)", "While lyrics load, faint placeholder lines and a small “Loading lyrics” label instead of the big message. Adapted from Spicy Lyrics 6.4.0."),
        Item.Sub("Dancing visualizer"),
        Item.Sw("xDance", "Dancing visualizer", "Shigure Ui stays in the bottom-right landscape corner, including with lyrics. Looks up this recording’s BPM from ReccoBeats, without setup or audio capture. Slides out when BPM is unavailable and returns when a match arrives. Animation by ががめ; web version by Guyutongxue. Downloads and prepares the full animations on first use. Pauses with playback and under Settings."),
        Item.Custom("Dance animation parts sequence", shown = { S.b("xDance") }) { DancePartSettings() },
        Item.Sw("xDanceBeat", "Follow audio beats", "A small movement on detected audio hits. Uses the visualizer’s audio input."),
        Item.Custom("Dance speed for this song half normal double") { DanceSpeedSettings() },
        Item.Custom("Dance animation credits") { Buttons("Animation credits" to { openUrl("https://github.com/guyutongxue/shigure-ui-dance-css") }, "BPM: ReccoBeats" to { openUrl("https://reccobeats.com/docs/documentation/introduction") }) },
        Item.Sub("Glass material"),
        Item.Sw("xLiquid", "Liquid glass", "A clear, slightly darkened material for controls, Settings cards, switches and sheets. Their edges gently bend the view behind them, with soft highlights. Experimental; needs Android 13 or newer."),
    ), sub = "Ideas being tried out", group = 3),
    Page("help", "Help & about", Icons.AutoMirrored.Rounded.Help, listOf(
        Item.Sub("Support"),
        Item.Custom("Copy troubleshooting details app settings current song music app lyrics provider") { Buttons("Copy troubleshooting details" to { copyTroubleshootingDetails() }) },
        Item.Custom("Report a problem bugs feedback GitHub") { Buttons("Report a problem" to { E.openSheet("report") }) },
        Item.Sub("App updates"),
        Item.Custom("Updates check for updates update now release notes") { AppUpdates() },
        Item.Sub("Debug info and lyrics cache"),
        Item.Custom("Last lookup try another source copy debug info") { LookupLog() },
        Item.Custom("Clear this song’s cache clear stored lyrics reset this song’s lyrics") { CacheButtons() },
        Item.Sub("Error log"),
        Item.Custom("Error log show errors clear") { ErrorLog() },
        Item.Sub("Back up settings"),
        Item.Custom("Copy my settings paste settings") { Backup() },
        Item.Sub("This phone"),
        Item.Custom("Notification access battery app info permissions") { PhoneLinks() },
        Item.Sub("Start over"),
        Item.Custom("Open setup guide forget this device") { Buttons("Open setup guide" to { E.settingsPage = null; E.wizard = true }, "Forget this device" to { E.ask = E.Ask("Forget this device?", "Deletes Aftertone’s settings, saved lyrics and imported lyrics files from this phone.",
            listOf(E.Act("Cancel"), E.Act("Forget", pri = true) { Sync.forget { E.settingsPage = null; E.wizard = true } })) }) },
        Item.Custom("Reset app reset all settings defaults") {
            Hint("Restore the current default settings, including Focus, Aftertone fonts and lyrics off. Your files, saved lyrics and installation verification stay.")
            Buttons("Reset app settings" to {
                E.ask = E.Ask("Reset app settings?", "Applies the current defaults to all app settings, including playback volume, and resets learned visualizer levels. Your imported files, saved lyrics, Android permissions and installation verification are kept.",
                    listOf(E.Act("Cancel"), E.Act("Reset settings", pri = true) {
                        Vibe.settings.resetAll(); io.github.bozkow.vibevisualizer.audio.Audio.resetCalibration(); E.toast("Default settings restored", "ok")
                    }))
            })
        },
        Item.Sub("About"),
        Item.Custom("About license AGPL Spicy Lyrics unofficial source code") { About() },
    ), sub = "Updates, debug info, error log, backup, reset, about", group = 3),
)

/** Settings: categories (with a search box), each a page; two panes on a wide screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(background: Backdrop? = null) {
    androidx.compose.runtime.CompositionLocalProvider(LocalGlassBackdrop provides background) { SettingsContent(background) }
}

@Composable
private fun SettingsContent(background: Backdrop?) {
    val all = remember(S.lyrics, io.github.bozkow.vibevisualizer.core.HostedConfig.winterAvailable) {
        pages().filter { p -> (S.lyrics || p.id !in setOf("lyrics", "timing", "tr")) && (p.id != "winter" || io.github.bozkow.vibevisualizer.core.HostedConfig.winterAvailable) }
            .map { p -> Page(p.id,p.name,p.icon,p.items.filter { item ->
                val key = when(item) { is Item.Sw -> item.k; is Item.Sl -> item.k; is Item.Ch -> item.k; else -> null }
                S.lyrics || (key !in setOf("aLyrCover","aRestCover","aUpNext","aPipSize","aPipTop","aAmbLyrics","xSkeleton","winterLyrics") &&
                    !(item is Item.Custom && (item.search.startsWith("widget settings") || item.search.startsWith("Last lookup") || item.search.startsWith("Clear this song"))) &&
                    !(item is Item.Sub && item.t == "Debug info and lyrics cache") && !(p.id == "server" && item is Item.Txt))
            },p.sub,p.group) }
    }
    var page by remember { mutableStateOf<String?>(E.settingsPage?.takeIf { p -> all.any { it.id == p } }) }
    var q by remember { mutableStateOf("") }
    LaunchedEffect(all) { if (page != null && all.none { it.id == page }) { page = null; E.settingsPage = "" } }
    LaunchedEffect(E.settingsPage) { E.settingsPage?.takeIf { p -> all.any { it.id == p } }?.let { page = it } }
    LaunchedEffect(page) { page?.let { SettingsUi.last = it; if (it == "cache") Lyr.refreshCounts() } }
    val listState = rememberLazyListState()   // the list keeps its place while a page is open
    remember(page) { Stagger.shownAt = android.os.SystemClock.uptimeMillis(); 0 }   // Settings or a page just opened: its cards slide in
    var pageFrom by remember { mutableStateOf(androidx.compose.ui.graphics.TransformOrigin.Center) }
    var paneBox by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }   // where pages show: they grow out of the row you tapped
    val open = { id: String -> q = ""; pageFrom = Pop.origin(paneBox); page = id }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp
        // a phone on its side: the title and the search over each other took most of the height, and a row and a half of the list
        // was left; here the close button and the search share one row
        val short = maxHeight < 480.dp
        BackHandler { if (q.isNotEmpty()) q = "" else if (!wide && page != null && E.settingsPage == null) page = null else if (!wide && page != null) { page = null } else E.settingsPage = null }
        if (!SettingsUi.live) GlassBackdrop()   // Glass in Low performance mode: the blurred cover shows through
        // contentColor: on Glass's see-through surface the text and icons defaulted to black
        // over the player blurred live (VibeRoot draws it), or the design's own background in Low performance mode
        // over the player as a blurred layer (VibeRoot draws it), or the design's own background in Low performance mode
        Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = Color.White) {
            // edge to edge: the lists run from the screen's top to its bottom, under the status bar, the title and the search,
            // and behind the navigation bar (they were cut off in a hard line a little under the search); the titles keep
            // clear of the status bar
            val topInset = WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
            val navH = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
            Row(Modifier.fillMaxSize().windowInsetsPadding(cutoutInsets().only(WindowInsetsSides.Horizontal))) {
                // Collapse the settings header into a floating search island as the list scrolls.

                val statusH = topInset.asPaddingValues().calculateTopPadding()
                val edges = Modifier.fillMaxSize().fadeEdges(statusH + 12.dp, navH + 24.dp)
                // The list survives a section visit; its expanded header measurement must survive too.
                // Re-measuring a newly composed, already collapsed island shrank the list's top padding on Back.
                val density = androidx.compose.ui.platform.LocalDensity.current
                var listHeaderRest by remember(short, statusH, density.density, density.fontScale) { androidx.compose.runtime.mutableIntStateOf(0) }
                @Composable fun ListPane(m: Modifier) {
                    val resState = rememberLazyListState()
                    val under = rememberBackdrop(if (SettingsUi.live) background else null)   // the list, for the island's glass
                    val k by collapse(if (q.isNotEmpty() && !wide) resState else listState, 64.dp)
                    val head = with(density) { listHeaderRest.toDp() }
                    val pad = androidx.compose.foundation.layout.PaddingValues(start = 14.dp, end = 14.dp, top = head + (if (short) 12.dp else 22.dp), bottom = navH + 28.dp)
                    Box(m) {
                    if (q.isNotEmpty() && !wide) SearchResults(all, q, edges.backdropSource(under, (short || k > 0f) && !S.low), head, navH, resState)
                    else LazyColumn(edges.backdropSource(under, (short || k > 0f) && !S.low), state = listState, contentPadding = pad) {
                        cardPages(all, page, wide) { open(it) }
                    }
                    Column(Modifier.fillMaxWidth().onSizeChanged { if (listHeaderRest == 0 || k < .01f) listHeaderRest = it.height }.windowInsetsPadding(topInset)) {
                        val close = @Composable { IconButton(onClick = { E.settingsPage = null }, Modifier.then(if (short) Modifier.padding(4.dp).glassIsland(under, shape = androidx.compose.foundation.shape.CircleShape, baseGlass = true) else if (k > .5f) Modifier.padding(4.dp).glassChip(k) else Modifier)) { Icon(Icons.Rounded.Close, "Close settings", tint = Color.White) } }
                        val search = @Composable { sm: Modifier, x: Boolean ->
                            TextField(q, { q = it }, sm.glassIsland(under, k, baseGlass = true), singleLine = true,
                                placeholder = { Text(if (wide && short) "Search" else "Search settings", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, color = Color.White.copy(alpha = .55f)) },
                                // (an island: the close button comes into it, the title it was beside being gone)
                                leadingIcon = { if (x) close() else Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = .7f)) },
                                trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Rounded.Close, "Clear") } },
                                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent))
                        }
                        if (short) Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 14.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) { close(); search(Modifier.weight(1f), false) }
                        else {
                            Row(Modifier.fillMaxWidth().collapseHeight(k).graphicsLayer { alpha = (1f - k * 1.6f).coerceIn(0f, 1f) }.padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                close()
                                Text("Settings", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Color.White, letterSpacing = (-.3).sp)
                            }
                            search(Modifier.fillMaxWidth().padding(horizontal = 16.dp + 6.dp * k, vertical = 8.dp), k > .5f)
                        }
                        SettingsNote(under, Modifier.padding(horizontal = 6.dp * k))
                    }
                    }
                }
                @Composable fun PagePane(pg: Page) {
                    val st = rememberLazyListState()
                    val under = rememberBackdrop(if (SettingsUi.live) background else null)
                    val k by collapse(st, 48.dp)
                    var headRest by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                    val head = with(androidx.compose.ui.platform.LocalDensity.current) { headRest.toDp() }
                    Box(Modifier.fillMaxSize()) {
                        ItemsList(pg.items.filterIndexed { i, it -> !(i == 0 && it is Item.Head && pg.items.count { x -> x is Item.Head } == 1) }, edges.backdropSource(under, (short || k > 0f) && !S.low), head, navH, st, winter = pg.id == "winter")
                        // the page's title row: scrolled, an island too (back and the name, smaller, on frosted glass)
                        // (the notice under it belongs to the header: the list starts under both)
                        Column(Modifier.fillMaxWidth().onSizeChanged { if (headRest == 0 || k < .01f) headRest = it.height }.windowInsetsPadding(topInset)) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp * k, vertical = 6.dp * k)) {
                            // (a short name: a short island, round its back arrow and name; at rest the row as wide as ever)
                            Row(Modifier.then(if (k > .001f) Modifier else Modifier.fillMaxWidth()).glassIsland(under, k).padding(start = 8.dp, end = 16.dp, top = 6.dp * (1 - k)).then(if (short) Modifier.defaultMinSize(minHeight = 56.dp) else Modifier), verticalAlignment = Alignment.CenterVertically) {   // (level with the search)
                                if (!wide) IconButton(onClick = { page = null }, Modifier.then(if (k > .5f) Modifier.padding(4.dp).glassChip(k) else Modifier)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) } else Spacer(Modifier.width(16.dp))
                                Text(pg.name, fontSize = ((if (short) 24f else 28f) - 8f * k).sp, fontWeight = FontWeight.SemiBold, color = Color.White, letterSpacing = (-.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (!wide) SettingsNote(under, Modifier.padding(horizontal = 6.dp * k))
                        }
                    }
                }
                if (wide) {
                    ListPane(Modifier.width(300.dp).fillMaxHeight())
                    if (q.isNotEmpty()) SearchResults(all, q, Modifier.weight(1f).fadeEdges(statusH + 12.dp, navH + 24.dp), statusH, navH)
                    else {
                        val p = all.find { it.id == (page ?: SettingsUi.last) } ?: all[0]   // two panes: the last page you had open beside the list
                        // the new page grows out of the row you tapped; the old one is gone first, nothing overlaps
                        AnimatedContent(p, Modifier.weight(1f).popBounds { paneBox = it }, transitionSpec = { popIn(pageFrom, .3f) togetherWith fadeOut(tween(90)) }, label = "page") { pg ->
                            Box(popClip(48.dp)) { PagePane(pg) }
                        }
                    }
                } else {
                    // one pane: a page grows out of its row over the list, and shrinks back into it on Back
                    val shown = if (q.isNotEmpty()) null else all.find { it.id == page }
                    AnimatedContent(shown, Modifier.fillMaxSize().popBounds { paneBox = it }, contentKey = { it?.id }, transitionSpec = {
                        when {
                            initialState == null && targetState != null -> popIn(pageFrom, .1f) togetherWith (fadeOut(tween(200)) + scaleOut(tween(280), targetScale = .94f))
                            targetState == null -> ((fadeIn(tween(220, delayMillis = 50)) + scaleIn(tween(320), initialScale = .94f)) togetherWith popOut(pageFrom, .1f)).apply { targetContentZIndex = -1f }
                            else -> fadeIn(tween(200)) togetherWith fadeOut(tween(120))
                        }
                    }, label = "page") { pg ->
                        if (pg == null) ListPane(Modifier.fillMaxSize()) else Box(popClip(96.dp)) { PagePane(pg) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResults(all: List<Page>, q: String, modifier: Modifier, head: Dp = 0.dp, foot: Dp = 0.dp, state: androidx.compose.foundation.lazy.LazyListState? = null) {
    // forgiving: any order, half-typed words, a typo or two; each setting also matches by its section and page.
    // The pages with the closest matches come first, and the closest settings first in each
    val words = remember(q) { SearchMatch.query(q) }
    val hits = remember(words) {
        all.mapNotNull { p ->
            var section = ""
            val its = p.items.mapNotNull { it ->
                when (it) {
                    is Item.Head -> { section = it.t; null }
                    is Item.Sub -> { section = it.t; null }
                    else -> SearchMatch.score(words, it.search, p.name + " " + section)?.let { sc -> it to sc }
                }
            }.sortedByDescending { it.second }
            if (its.isEmpty()) null else Triple(p, its.map { it.first }, its.first().second)
        }.sortedByDescending { it.third }.map { it.first to it.second }
    }
    if (hits.isEmpty()) { Text("No setting matches that.", Modifier.padding(start = 24.dp, end = 24.dp, top = head + 24.dp, bottom = 24.dp), color = Color.White.copy(alpha = .6f)); return }
    LazyColumn(modifier, state = state ?: rememberLazyListState(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 14.dp, end = 14.dp, top = head + 22.dp, bottom = foot + 40.dp)) {
        hits.forEach { (p, its) ->
            item(key = "h" + p.id) { Box(Modifier.animateItem()) { CardLabel(Item.Sub(p.name)) } }
            item(key = "c" + p.id) { Box(Modifier.animateItem()) {
                androidx.compose.runtime.CompositionLocalProvider(LocalWinterGlass provides (p.id == "winter")) { ItemGroup(its) }
            } }
        }
    }
}

@Composable
private fun ItemsList(items: List<Item>, modifier: Modifier, head: Dp = 0.dp, foot: Dp = 0.dp, st: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(), winter: Boolean = false) {
    androidx.compose.runtime.CompositionLocalProvider(LocalWinterGlass provides winter) {
        LazyColumn(modifier, state = st, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 14.dp, end = 14.dp, top = head + 22.dp, bottom = foot + 48.dp)) {
            cardItems(items)
        }
    }
}

/** How far a list has scrolled into its header's height ([by]), 0 at rest to 1: the header becomes an island. */
@Composable
private fun collapse(st: androidx.compose.foundation.lazy.LazyListState, by: Dp): androidx.compose.runtime.State<Float> {
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { by.toPx() }
    return remember(st, px) { derivedStateOf { if (st.firstVisibleItemIndex > 0) 1f else (st.firstVisibleItemScrollOffset / px).coerceIn(0f, 1f) } }
}

/** Gone as [k] goes to 1: measured whole, laid out shorter, its foot staying where it was. */
private fun Modifier.collapseHeight(k: Float): Modifier = this.layout { m, c ->
    val p = m.measure(c); val h = (p.height * (1f - k)).roundToInt()
    layout(p.width, h) { p.place(0, h - p.height) }
}

@Composable
private fun ResetBtn(k: String) {
    if (Vibe.settings.changed(k)) IconButton(onClick = { E.haptic(); Vibe.settings.reset(k) }, Modifier.size(32.dp)) { Icon(Icons.Rounded.Restore, "Reset to default", Modifier.size(18.dp), tint = Color.White.copy(alpha = .6f)) }
}

/** A setting that only works with another one (or not alongside it): why it can't be changed now, or null. */
private fun needs(k: String): String? = when (k) {
    "aHideSec" -> if (S.str("uiHide") == "never") "Only when the controls hide (above)" else null
    "aAmbientSec", "aAmbClock", "aAmbBattery", "aAmbCover", "aAmbSong", "aAmbLyrics", "aAmbBars", "aAmbBg", "aAmbBright", "aAmbShift" ->
        if (!S.b("aAmbient")) "Turn on Always-on display first" else null
    "cvNoArt", "cvSpicy", "cvPlayerBlur" -> if (!S.canvasOn) "Turn on Canvas first" else if (k == "cvPlayerBlur" && S.low) "Off in Low performance mode" else null
    "cvShrink" -> if (!S.canvasOn) "Turn on Canvas first" else if (S.b("cvNoArt")) "Not while the cover is hidden" else null
    "glow", "blur" -> if (S.low) "Off in Low performance mode" else null
    "bgspeed" -> if (S.str("bgStyle") != "dynamic") "Only with the Dynamic background" else if (S.low) "Still in Low performance mode" else null
    "bgblur" -> if (S.str("bgStyle") in setOf("color", "none") && !S.canvasOn) "Not with this background" else null
    "fpscap" -> if (S.low) "Low performance mode keeps it at 30 fps" else null
    // the Focus style (Lyrics → Lyrics style) places, fades and blurs the lines its own way: what it does instead is greyed while
    // it's on, and the cover in long breaks goes with it
    "aRestCover" -> if (!S.xFocus) "Pick the Focus style first (above)" else null
    "lblur" -> if (S.xFocus) "The Focus style blurs the lines its own way" else null
    "lminimal" -> if (S.xFocus) "The Focus style already hides the sung lines" else null
    "learly" -> if (S.xFocus) "The Focus style brings each line in its own way" else null
    "learlyMs" -> if (S.xFocus) "The Focus style brings each line in its own way" else if (!S.learly) "Turn on Early scroll first" else null
    "xRefCred" -> if (S.xFocus) "Focus keeps credits in the player footer; your choice is saved for Bloom and Spring" else null
    "xKeep" -> if (S.xFocus) "Not with the Focus style" else if (!S.lminimal) "Turn on Fade away previous lines first" else null
    "lspace" -> if (S.lsimple || S.xFocus) "Only with the Spring style" else if (S.low) "Unavailable in Low performance mode" else null
    "xBgPop" -> if (!S.lsimple) "Pick the Bloom style first" else null
    "credPos" -> if (S.xFocus) "Focus keeps credits in the player footer; your choice is saved for Bloom and Spring" else null
    "lcredLast" -> if (S.xFocus) "Focus keeps credits in the player footer" else if (!S.b("xRefCred") || S.credPos != "lyrics") "Needs Refined credits under the lyrics" else null
    "aMotionCover" -> if (S.low) "Off in Low performance mode" else null
    "ljoinPace" -> if (S.joinMode == "off") "Turn on Join split words first" else null
    "winterWhen", "winterAmount", "winterReact", "winterFrost", "winterAlways", "winterLyrics" -> when {
        S.str("winterMode") == "off" -> "Turn on Christmas mode first"
        k != "winterWhen" && k != "winterLyrics" && S.str("winterWhen") == "none" -> "Choose winter songs or all songs first"
        S.low -> "Off in Low performance mode"
        else -> null
    }
    "xDanceBeat" -> if (!S.b("xDance")) "Turn on Dancing visualizer first" else null
    "xDance" -> if (S.low) "Off in Low performance mode" else if (E.reduceMotion()) "Off with reduced motion" else null
    "xLiquid" -> if (android.os.Build.VERSION.SDK_INT < 33) "Needs Android 13 or newer" else if (S.low) "Off in Low performance mode" else if (S.calm) "Off with Motion sickness" else null
    "aPipSize", "aPipTop" -> if (!S.b("aPip")) "Turn on picture-in-picture first" else null
    "cvCameraSoft" -> if (!S.canvasOn) "Turn on Canvas first" else if (S.low) "Off in Low performance mode" else if (S.str("cvPlayerBlur") in setOf("cover", "both")) "Included in the cover/header blur; choose Controls only or Off to change this separately" else null
    "cvLyrA" -> if (!S.canvasOn) "Turn on Canvas first" else null
    "spRevive" -> if (!S.b("aSession")) "Needs Exact timing and controls from the Spotify app" else null
    else -> null
}

/** Greyed (fading) while it can't be changed, with why under it. */
@Composable
private fun Needs(k: String, h: Dp = 0.dp, content: @Composable (Boolean) -> Unit) {
    val why = needs(k)
    val last = remember { arrayOfNulls<String>(1) }; if (why != null) last[0] = why
    val a by animateFloatAsState(if (why != null) .38f else 1f, tween(220), label = "needs")
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.graphicsLayer { alpha = a }) { content(why == null) }
        AnimatedVisibility(why != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Text(last[0] ?: "", fontSize = 12.5.sp, color = Color(0xFFFFD27A).copy(alpha = .9f), modifier = Modifier.padding(start = h, end = h, bottom = 6.dp))
        }
    }
}

/** One setting on its tile: [h] / [v] the tile's padding and [shape] its shape, so a switch, a choice or a one-button row
 *  takes a tap anywhere on the tile (with its press and ripple there), not only on its text or its control. */
@Composable
fun ItemView(it: Item, h: Dp = 0.dp, v: Dp = 0.dp, shape: Shape = RoundedCornerShape(16.dp)) {
    when (it) {
        is Item.Head -> Text(it.t, Modifier.padding(horizontal = h).padding(top = 22.dp + v, bottom = 6.dp + v), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        is Item.Sub -> Box(Modifier.padding(horizontal = h, vertical = v)) { SectionLabel(it.t) }
        is Item.Txt -> Box(Modifier.padding(horizontal = h, vertical = v)) { Hint(it.t) }
        // a Column, not a Box: rows that put several things one under another (the server field, its Test and save
        // button and its answer) were drawn over each other. With [Item.Custom.onTap] the whole tile does its job (its button
        // still does too: a tap on it is the button's alone)
        is Item.Custom -> {
            val tap = it.onTap
            Column(Modifier.fillMaxWidth().then(if (tap != null) Modifier.squishClick(shape, .985f) { E.haptic(); tap() } else Modifier)
                .padding(horizontal = h, vertical = v).padding(vertical = 4.dp)) { it.c() }
        }
        // the whole tile is the switch; the switch itself only shows where it is, so a tap never counts twice (and TalkBack
        // reads the row as one switch)
        is Item.Sw -> Needs(it.k, h) { on ->
            val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            Row(Modifier.fillMaxWidth().pressScale(src, .985f).clip(shape)
                .toggleable(S.b(it.k), src, androidx.compose.material3.ripple(), enabled = on, role = Role.Switch) { x -> S.set(it.k, x); E.haptic() }
                .defaultMinSize(minHeight = 72.dp).padding(horizontal = h, vertical = v).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(it.t, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White)
                    if (it.d.isNotEmpty()) SettingDescription(it.d)
                }
                if (on) ResetBtn(it.k)
                Spacer(Modifier.width(8.dp))
                VSwitch(S.b(it.k), null, enabled = on)
            }
        }
        is Item.Sl -> Needs(it.k, h) { on -> Column(Modifier.fillMaxWidth().padding(horizontal = h, vertical = v).padding(vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(it.t, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White, modifier = Modifier.weight(1f))
                if (on) ResetBtn(it.k)
                Text(it.fmt(S.i(it.k)), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            val range = (it.max - it.min).toFloat()
            Slider((S.i(it.k) - it.min) / range, { f -> S.set(it.k, it.min + (Math.round(f * range / it.step) * it.step)) }, enabled = on, steps = 0, colors = glassSlider())
            if (it.d.isNotEmpty()) SettingDescription(it.d)
        } }
        // the whole tile (its note too) opens the choices
        is Item.Ch -> Needs(it.k, h) { on ->
            var open by remember { mutableStateOf(false) }
            val barIndex = it.k.removePrefix("aBar").toIntOrNull()?.takeIf { n -> it.k.startsWith("aBar") && n in 1..4 }
            val shown = if (!S.lyrics && barIndex != null) playerBarChoices((1..4).map { i -> S.str("aBar$i") }, false)[barIndex - 1] else S.str(it.k)
            val shownName = if (!S.lyrics && barIndex != null && shown == "bars") "Visualizer settings" else it.opts.find { o -> o.first == shown }?.second ?: shown
            val cur = shownName + if (shown != S.str(it.k)) " (while lyrics are off)" else ""
            Column(Modifier.fillMaxWidth().clip(shape).clickable(enabled = on, role = Role.DropdownList) { open = true }.padding(horizontal = h, vertical = v).padding(vertical = 4.dp)) {
                Box {
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(it.t, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White)
                            // a new choice slides in
                            AnimatedContent(cur, transitionSpec = { (fadeIn(tween(220)) + slideInVertically { it / 2 }) togetherWith fadeOut(tween(120)) }, label = "chval") { c ->
                                Text(c, fontSize = 13.5.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        if (on) ResetBtn(it.k)
                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Color.White.copy(alpha = .6f))
                    }
                    DropdownMenu(open, { open = false }, glassMenu(), shape = RoundedCornerShape(18.dp), containerColor = glassMenuColor(), shadowElevation = 16.dp, border = menuEdge) {
                        (if (!S.lyrics && it.k.startsWith("aBar")) it.opts.filter { o -> o.first !in LYRICS_BAR_ACTIONS } else it.opts).forEach { (v, l) -> DropdownMenuItem(text = { Text(l, fontWeight = if (v == S.str(it.k)) FontWeight.Bold else FontWeight.Normal) }, onClick = { open = false; E.haptic(); S.set(it.k, v) }) }
                    }
                }
                if (it.d.isNotEmpty()) SettingDescription(it.d)
            }
        }
    }
}

/** Keep rows readable at a glance; the complete explanation is available without changing the setting. */
@Composable
private fun SettingDescription(text: String) {
    var expanded by remember(text) { mutableStateOf(false) }
    val detailed = text.length > 105 || text.contains("\n")
    val summary = text.substringBefore(". ").trimEnd('.')
    Row(Modifier.fillMaxWidth().then(if (detailed) Modifier.clickable(role = Role.Button,
        onClickLabel = if (expanded) "Hide explanation" else "Read full explanation") { expanded = !expanded } else Modifier)
        .padding(top = 3.dp, bottom = 2.dp), verticalAlignment = Alignment.Top) {
        Text(if (expanded || !detailed) text else summary, Modifier.weight(1f), fontSize = 13.sp, lineHeight = 18.sp,
            color = Color.White.copy(alpha = .6f), maxLines = if (expanded || !detailed) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
        if (detailed) Text(if (expanded) "Less" else "More", Modifier.padding(start = 8.dp), fontSize = 12.sp,
            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
    }
}

/* ---- custom rows ---- */

/** Settings → Translation: the chosen service's address, key and model (saved on this phone as you type). */
@Composable
private fun TrService() {
    @Composable fun field(name: String, label: String, hint: String, secret: Boolean = false) {
        var v by remember(name) { mutableStateOf(Vibe.cfg.trKey(name)) }
        androidx.compose.material3.OutlinedTextField(v, { v = it; Vibe.cfg.saveTrKey(name, it) }, Modifier.fillMaxWidth().padding(vertical = 4.dp), singleLine = true,
            label = { Text(label) }, placeholder = { Text(hint, color = Color.White.copy(alpha = .4f)) },
            visualTransformation = if (secret) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None)
    }
    Column(Modifier.fillMaxWidth()) {
        when (S.str("aTrSvc")) {
            "deepl" -> { field("deeplKey", "DeepL API key", "from deepl.com → API keys (a free one ends in :fx)", secret = true) }
            "libre" -> { field("libreUrl", "Server", "https://libretranslate.com"); field("libreKey", "API key (if the server needs one)", "", secret = true) }
            "openai" -> { field("aiUrl", "Address", "https://api.openai.com/v1 (or OpenRouter, Groq, Mistral, your own…)"); field("aiKey", "API key", "", secret = true); field("aiModel", "Model", "e.g. gpt-5-mini") }
            "gemini" -> { field("geminiKey", "Gemini API key", "from Google AI Studio", secret = true); field("geminiModel", "Model", io.github.bozkow.vibevisualizer.lyrics.Translators.GEMINI_MODEL) }
            else -> Hint("Google Translate’s free web service (unofficial): no key needed.")
        }
        if (S.str("aTrSvc") != "google") Hint("Kept on this phone only, never in backups. Translations made this way may cost you on that service.")
    }
}

/** A switch row for a setting that isn't a plain on/off key. */
@Composable
private fun SwitchRow(t: String, d: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().squishClick { E.haptic(); set(!on) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(t, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White)
            if (d.isNotEmpty()) Text(d, fontSize = 13.5.sp, lineHeight = 19.sp, color = Color.White.copy(alpha = .62f), modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(8.dp))
        VSwitch(on, { E.haptic(); set(it) })
    }
}

/** Settings → Phone → Your music: what plays. */
@Composable
private fun YourMusic() {
    val sp = E.src == "spotify"
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VTonalButton(onClick = { E.haptic(); E.settingsPage = null; FilePicker.pickAudio() }) { SettingsButtonLabel("Play songs from your phone") }
        if (!sp) VTonalButton(onClick = { E.haptic(); SpotifyApp.open(Vibe.app) }) { SettingsButtonLabel("Open Spotify") }
    }
}

/** Keep action labels readable without turning a constrained button into a tall text column. */
@Composable
private fun SettingsButtonLabel(text: String) {
    Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Buttons(vararg b: Pair<String, () -> Unit>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { b.forEach { (l, f) -> VTonalButton(onClick = { E.haptic(); f() }) { SettingsButtonLabel(l) } } }
}

/** The Color background's color: the cover's, a dark preset that keeps white lyrics readable (black first, for OLED
 *  screens) or any hex code (Spicy Lyrics Mobile 0.18). Only a whole code is kept, so a half-typed one doesn't flash. */
@Composable
private fun BgColor() {
    if (S.bgStyle != "color") return
    val cur = S.str("aBgHex"); var text by remember { mutableStateOf(cur) }
    Column {
        Text("The color", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            FilterChip(cur.isEmpty(), { E.haptic(); text = ""; S.set("aBgHex", "") }, label = { Text("From the cover") })
            listOf("#000000", "#121212", "#0B1426", "#1E0E24", "#0D1F17", "#2A0B12", "#2B2118").forEach { h ->
                val on = cur.equals(h, true)
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(parseHexColor(h)!!)).border(if (on) 2.dp else 1.dp, if (on) Color.White else GlassEdge, CircleShape)
                    .clickable { E.haptic(); text = h; S.set("aBgHex", h) }.semantics { contentDescription = h })
            }
        }
        OutlinedTextField(text, { t -> text = t; if (t.isBlank()) S.set("aBgHex", "") else parseHexColor(t)?.let { S.set("aBgHex", "#" + t.trim().removePrefix("#").uppercase()) } },
            Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Or a hex code") }, placeholder = { Text("#000000") }, singleLine = true)
    }
}

@Composable
private fun CustomColors() {
    val sw = listOf("#ff5a5f", "#ff8a3d", "#ffd23d", "#19f5b0", "#19e3ff", "#4f8cff", "#7a5cff", "#c24bff", "#ff2bd6", "#ffffff")
    Column {
        Text("Custom colors", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        listOf("c1" to "Color 1", "c2" to "Color 2").forEach { (k, l) ->
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(l, fontSize = 13.sp, color = Color.White.copy(alpha = .7f), modifier = Modifier.width(64.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sw.forEach { h -> val c = Color(android.graphics.Color.parseColor(h)); val on = S.str(k).equals(h, true)
                        Box(Modifier.size(if (on) 30.dp else 26.dp).clip(CircleShape).background(c).clickable { S.set(k, h); if (S.str("theme") != "custom") S.set("theme", "custom") }) }
                }
            }
        }
    }
}

@Composable
private fun AudioChoice() {
    val opts = listOf("phone" to "Phone sound (everything this phone plays)", "mic" to "Microphone")
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { open = true }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Audio for the bars", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(opts.find { it.first == S.str("aCap") }?.second ?: "", fontSize = 13.5.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text(Audio.labelTip, fontSize = 12.5.sp, color = Color.White.copy(alpha = .55f))
            }
            Icon(Icons.Rounded.KeyboardArrowDown, null)
        }
        DropdownMenu(open, { open = false }, glassMenu(), shape = RoundedCornerShape(18.dp), containerColor = glassMenuColor(), shadowElevation = 16.dp, border = menuEdge) {
            opts.forEach { (k, l) -> DropdownMenuItem(text = { SettingsButtonLabel(l) }, onClick = { open = false
                if (k != "off" && !Audio.permitted()) Perms.mic { ok -> if (ok) S.set("aCap", k) } else S.set("aCap", k) }) }
        }
    }
}

@Composable
private fun Sources() {
    val list = Lyr.provList()
    var expanded by remember { mutableStateOf(false) }
    var ordering by remember { mutableStateOf(false) }
    Column(Modifier.animateContentSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Lyrics sources", Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            VOutlinedButton({ expanded = !expanded; if (!expanded) ordering = false }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                SettingsButtonLabel(if (expanded) "Close" else "Manage")
            }
        }
        if (!expanded) {
            Text("${list.count { it.on }} enabled", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            Text(list.filter { it.on }.take(3).joinToString(" → ") { Lyr.PROVS.getValue(it.k).name },
                fontSize = 13.sp, color = Color.White.copy(alpha = .6f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("In priority order", Modifier.weight(1f), fontSize = 13.sp, color = Color.White.copy(alpha = .6f))
            VOutlinedButton({ ordering = !ordering }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                SettingsButtonLabel(if (ordering) "Done" else "Reorder")
            }
        }
        list.forEachIndexed { i, p ->
            val pr = Lyr.PROVS.getValue(p.k)
            Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = if (p.on) .06f else .02f)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(24.dp))
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(pr.name, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = Color.White.copy(alpha = if (p.on) 1f else .5f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        SettingDescription(pr.desc)
                    }
                    VSwitch(p.on, { v -> Lyr.setProv(list.map { x -> if (x.k == p.k) x.copy(on = v) else x }) })
                }
                if (ordering) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = { val l = list.toMutableList(); l[i] = l[i - 1].also { l[i - 1] = l[i] }; Lyr.setProv(l) }, enabled = i > 0) { Icon(Icons.Rounded.KeyboardArrowUp, "Move ${pr.name} up") }
                    IconButton(onClick = { val l = list.toMutableList(); l[i] = l[i + 1].also { l[i + 1] = l[i] }; Lyr.setProv(l) }, enabled = i < list.size - 1) { Icon(Icons.Rounded.KeyboardArrowDown, "Move ${pr.name} down") }
                }
            }
        }
        Hint(if (ordering) "Use the arrows to change priority." else "Higher sources are preferred. Reorder to change priority.")
        }
    }
}

@Composable
private fun MyFiles() {
    LaunchedEffect(Unit) { Lyr.refreshCounts() }
    Column {
        Buttons("Add lyrics files…" to { FilePicker.lyrics?.invoke(false) }, "Use a file for this song…" to { FilePicker.lyrics?.invoke(true) }, "Remove all" to { Lyr.clearFiles() })
        Text(if (Lyr.filesCount == 0) "No lyrics files added yet." else if (Lyr.filesCount == 1) "1 lyrics file saved on this phone." else "${Lyr.filesCount} lyrics files saved on this phone.", Modifier.padding(top = 8.dp), fontSize = 13.sp, color = Color.White)
        Hint("Your own TTML or LRC files, kept on this phone. Name them Artist - Title.ttml, or include the Spotify track id, and they’re used whenever that song plays (Spotify or your own file). “Use a file for this song” keeps it for the song playing. Turn “Your lyrics files” on or off, or move it, in the list of sources above.")
    }
}

@Composable
private fun SkipLangs() {
    val sel = S.trSkip.split(',').filter { it.isNotEmpty() }.toSet()
    Column {
        Text("Don’t translate lines in (pick any)", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LANGS.filter { it.first != "zh-TW" }.forEach { (c, n) ->
                val k = c.split('-')[0]; val on = k in sel
                FilterChip(on, { val s = sel.toMutableSet(); if (on) s.remove(k) else s.add(k); S.set("trSkip", s.joinToString(",")) }, label = { Text(if (c == "zh-CN") "Chinese" else n) })
            }
        }
    }
}

@Composable
private fun LookupLog() {
    Column {
        SectionLabel("Last lookup")
        Hint("What each lyrics source said for the song that’s playing, in the order they were asked.")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .05f)).padding(12.dp)) {
            if (Lyr.lookupLog.isEmpty()) Text("No lookup yet.", fontSize = 13.sp, color = Color.White.copy(alpha = .6f))
            else {
                Text(Lyr.lookupSong, fontSize = 12.sp, color = Color.White.copy(alpha = .6f))
                Lyr.lookupLog.forEach { x -> Row(Modifier.padding(top = 6.dp)) { Text(Lyr.PROVS[x.p]?.name ?: x.p, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White, modifier = Modifier.width(150.dp)); Text(x.st + (x.ms?.let { " · $it ms" } ?: ""), fontSize = 12.5.sp, color = Color.White.copy(alpha = .7f)) } }
            }
        }
        Spacer(Modifier.height(8.dp))
        Buttons("Try another source" to { Lyr.other() }, "Copy debug info" to { Lyr.copy(Lyr.debugInfo()); E.copied("Debug info") })
    }
}

@Composable
private fun CacheButtons() {
    LaunchedEffect(Unit) { Lyr.refreshCounts() }
    Column {
        Text(when (Lyr.savedCount) { 0 -> "No songs’ lyrics saved on this phone."; 1 -> "1 song’s lyrics saved on this phone."; else -> "${Lyr.savedCount} songs’ lyrics saved on this phone." }, Modifier.padding(vertical = 8.dp), fontSize = 13.sp, color = Color.White)
        @Composable fun row(t: String, d: String, b: String, f: () -> Unit) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(t, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White); Text(d, fontSize = 12.5.sp, color = Color.White.copy(alpha = .6f)) }
                Spacer(Modifier.width(10.dp)); VTonalButton(onClick = { E.haptic(); f() }) { SettingsButtonLabel(b) }
            }
        }
        row("Clear this song’s cache", "Remove everything saved for the song that’s playing (lyrics, romanization, translation) and fetch it again.", "Clear") { Lyr.clearSong() }
        row("Clear stored lyrics", "Delete all lyrics and translations saved on this phone (kept for 7 days, or 30 with Keep lyrics longer), and look up the song that’s playing again.", "Clear") { Lyr.clearStored() }
        row("Reset this song’s lyrics", "Drop the playing song’s lyrics from memory only, so they load again.", "Reset") { Lyr.resetSong() }
    }
}

@Composable
private fun SpotifySection() {
    var id by remember { mutableStateOf(Vibe.cfg.spotId) }
    Column {
        OutlinedTextField(id, { id = it.trim(); Vibe.cfg.saveSpotId(id) }, Modifier.fillMaxWidth(), label = { Text("Client ID") }, placeholder = { Text("From developer.spotify.com/dashboard") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        Text("Redirect URI to register", fontSize = 13.sp, color = Color.White.copy(alpha = .7f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Spotify.redirectUri(), Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            TextButton(onClick = { Lyr.copy(Spotify.redirectUri()); E.copied("Redirect URI") }) { Text("Copy URI") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!Spotify.connected) VButton(onClick = { E.spLogin() }) { SettingsButtonLabel("Connect") }
            else VTonalButton(onClick = { Spotify.disconnect(); if (E.src == "spotify") { E.setSource("none"); E.title = ""; E.artist = ""; Lyr.clear(""); E.goHome() } }) { SettingsButtonLabel("Disconnect") }
        }
        Text(if (!Spotify.connected) (if (id.isNotEmpty()) "Client ID saved. Press Connect." else "Not connected.") else if (E.src == "spotify") (if (Spotify.meta != null) "Connected · " + (if (Spotify.isPlaying) "playing" else "paused") else "Connected · nothing playing") else "Connected. Tap the Spotify chip to use it.",
            Modifier.padding(top = 8.dp), fontSize = 13.5.sp, color = Color.White)
        Hint("Optional Web API connection: register the Redirect URI above in the Spotify dashboard, paste the Client ID and press Connect. In development mode, add your account under User Management. Android media-session playback does not need this connection.")
        Hint("Bars for the Spotify app on this phone come from “Phone sound” (Visualizer settings). For a nearby speaker, use the microphone.")
    }
}

@Composable
private fun SessionStatus() {
    LaunchedEffect(Unit) { SpotifyApp.refresh(Vibe.app) }
    Column {
        Text(when {
            !SpotifyApp.installed(Vibe.app) -> "The Spotify app isn’t on this phone."
            !SpotifyApp.access.value -> "Needs notification access (no notification is read; it only lets the app see the Spotify app’s player)."
            SpotifyApp.connected.value -> "✓ Connected to the Spotify app" + if (Spotify.appTiming()) " · timing comes from it now" else ""
            else -> "Allowed. It connects when the Spotify app plays."
        }, fontSize = 13.5.sp, color = Color.White)
        if (!SpotifyApp.access.value) Buttons("Open notification access" to { Perms.notificationAccess() })
    }
}

@Composable
private fun CanvasSection() {
    var u by remember { mutableStateOf(Vibe.cfg.canvasUrl) }
    Column {
        if (io.github.bozkow.vibevisualizer.core.HostedConfig.ownCanvasAvailable) {
            Hint("Backup Canvas (experimental) uses Aftertone’s shared service automatically when needed. No Spotify login or custom server is needed on this phone.")
            if (!io.github.bozkow.vibevisualizer.core.HostedBackend.ready()) VOutlinedButton(onClick = {
                E.activity?.let { io.github.bozkow.vibevisualizer.core.HostedBackend.verify(it) }
            }) { Text("Verify this installation for backup Canvas") }
        }
        OutlinedTextField(u, { u = it; Vibe.cfg.saveCanvasUrl(it) }, Modifier.fillMaxWidth(), label = { Text("Canvas endpoint") }, placeholder = { Text("/api/canvas?id={id}") }, singleLine = true)
        Hint("Optional advanced override: an HTTPS URL returning a video, or JSON with a url field. Leave the default unchanged to use the built-in Canvas service. Placeholders: {id} {uri} {title} {artist}.")
    }
}

@Composable
private fun PhoneLinks() {
    val ctx = E.activity ?: return
    Column {
        Buttons(
            "Notification access" to { Perms.notificationAccess() },
            "Battery: don’t restrict" to { runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } },
            "App info & permissions" to { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))) },
        )
        Hint("Microphone access is only used to read the spectrum of what the phone plays (or the room, with Microphone); nothing is recorded or sent.")
    }
}

@Composable
private fun AppUpdates() {
    LaunchedEffect(Unit) { if (Updates.appStat == "Not checked yet." || Updates.downloadPending) Updates.checkApp(false) }
    Column {
        Text(Updates.appStat, fontSize = 13.5.sp, color = Color.White)
        if (Updates.downloading) LinearProgressIndicator({ Updates.progress }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
        if (Updates.stage.isNotEmpty()) Text(Updates.stage + if (Updates.downloading) " " + (Updates.progress * 100).toInt() + "%" else "", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            VTonalButton(onClick = { Updates.checkApp(true) }) { SettingsButtonLabel("Check for updates") }
            Updates.latest?.let { r -> VButton(onClick = { Updates.install(r) }, enabled = !Updates.downloading) { SettingsButtonLabel("Update now") } }
            if (Updates.downloadPending) VTonalButton(onClick = {}, enabled = false) { SettingsButtonLabel("Preparing download") }
        }
        Hint("Update now downloads the new version from GitHub and installs it over this one; your settings and saved lyrics stay. The first time, Android asks you to allow it; after that, updates install by themselves.")
        if (Updates.notes.isNotEmpty()) {
            SectionLabel("Release notes")
            Updates.notes.forEachIndexed { i, n -> NoteView(n, i == 0) }   // (the newest open, the rest a tap away)
        }
    }
}

/** A release note's line with its Markdown drawn: **bold**, *italic* and `code` (the marks themselves left out). */
private fun md(s: String): androidx.compose.ui.text.AnnotatedString = androidx.compose.ui.text.buildAnnotatedString {
    val re = Regex("""\*\*(.+?)\*\*|\*(.+?)\*|`(.+?)`""")
    var at = 0
    for (m in re.findAll(s)) {
        append(s.substring(at, m.range.first))
        val g = m.groups
        when {
            g[1] != null -> withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append(g[1]!!.value) }
            g[2] != null -> withStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(g[2]!!.value) }
            else -> withStyle(androidx.compose.ui.text.SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)) { append(g[3]!!.value) }
        }
        at = m.range.last + 1
    }
    append(s.substring(at))
}

/** One point of a release's notes; one under another indented, with a hollow dot (they were all flat before 0.58.0). */
@Composable
fun NotePoint(p: String, size: androidx.compose.ui.unit.TextUnit = 13.sp) {
    val sub = p.startsWith(Updates.SUB)
    val t = p.removePrefix(Updates.SUB)
    Row(Modifier.padding(top = 3.dp, start = if (sub) 16.dp else 0.dp)) {
        Text(if (sub) "◦" else "•", fontSize = size, color = Color.White.copy(alpha = .8f), modifier = Modifier.width(14.dp))
        Text(md(t), fontSize = size, color = Color.White.copy(alpha = .8f))
    }
}

@Composable
private fun NoteView(n: Updates.Note, open: Boolean) {
    // the version you have is marked, and open (Spicy Lyrics Mobile 0.17's changelog)
    val mine = Updates.isMine(n.tag)
    var o by remember { mutableStateOf(open || mine) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = if (mine) .1f else .05f))
        .then(if (mine) Modifier.border(1.dp, GlassEdge, RoundedCornerShape(14.dp)) else Modifier).clickable { o = !o }.animateContentSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(n.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White, modifier = Modifier.weight(1f))
            if (mine) Text("Yours", Modifier.padding(end = 8.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary.copy(alpha = .3f)).padding(horizontal = 8.dp, vertical = 2.dp),
                fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(n.date.take(10), fontSize = 12.sp, color = Color.White.copy(alpha = .5f))
        }
        if (o) n.points.forEach { NotePoint(it) }
        else if (n.points.isNotEmpty()) Text("${n.points.size} change" + (if (n.points.size > 1) "s" else "") + " ›", fontSize = 12.sp, color = Color.White.copy(alpha = .5f))
    }
}

@Composable
private fun ErrorLog() {
    var rows by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var stat by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column {
        Hint("Recent errors are saved only on this phone. Nothing is uploaded automatically. Use Report a problem to share a reviewed troubleshooting snapshot.")
        rows?.let { r -> if (r.isEmpty()) Text("No errors saved.", fontSize = 13.sp, color = Color.White) else r.forEach { (m, w) -> Column(Modifier.padding(vertical = 4.dp)) { Text(m, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White); Text(w, fontSize = 11.5.sp, color = Color.White.copy(alpha = .5f)) } } }
        if (stat.isNotEmpty()) Text(stat, fontSize = 13.sp, color = Color.White)
        Buttons("Show errors" to { stat = "Loading…"; scope.launch { try { rows = Reports.load(); stat = "" } catch (e: Exception) { stat = "Couldn’t load the error log (${e.message})." } } },
            "Clear" to { scope.launch { Reports.clear(); rows = emptyList(); stat = "Cleared." } })
    }
}

@Composable
private fun Backup() {
    Column {
        Hint("Copy your settings (not your logins) to paste them on another device, or into the web app.")
        Buttons("Copy my settings" to { Lyr.copy(Sync.backupText()); E.copied("Settings") },
            "Paste settings" to {
                val cm = Vibe.app.getSystemService(android.content.ClipboardManager::class.java)
                val t = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(Vibe.app)?.toString() ?: ""
                val n = Sync.restore(t)
                if (n < 0) E.toast("That isn’t a copy of Aftertone’s settings", "warn") else E.toast("$n settings restored", "ok")
            })
    }
}

@Composable
private fun About() {
    Column(Modifier.padding(top = 12.dp)) {
        HorizontalDivider(color = Color.White.copy(alpha = .1f))
        VOutlinedButton(onClick = { E.openSheet("privacy") }) { Text("Privacy & online services") }
        Text("Aftertone for Android " + io.github.bozkow.vibevisualizer.BuildConfig.VERSION_NAME, Modifier.padding(top = 12.dp), fontWeight = FontWeight.Bold, color = Color.White)
        Hint("Aftertone is free software under the GNU AGPL-3.0. Its lyrics animation and related features are adapted from Spicy Lyrics by Spikerko and contributors, and Spicy Lyrics Mobile by TheX24 and contributors. Aftertone is an unofficial project, not made by or affiliated with Spicy Lyrics. Outfit by the Outfit project authors and Inter by Rasmus Andersson (both OFL). Japanese readings by kuromoji (Apache 2.0).")
        Row { TextButton(onClick = { openUrl("https://github.com/BOZKOW/aftertone-android") }) { Text("Source code") }; TextButton(onClick = { openUrl("https://www.gnu.org/licenses/agpl-3.0.html") }) { Text("License") }; TextButton(onClick = { openUrl("https://github.com/Spikerko/spicy-lyrics") }) { Text("Spicy Lyrics") } }
    }
    @Suppress("unused") val keep = listOf(Defaults, Net)
}

/** A choice menu: a solid dark panel with a fine light edge (a see-through one let the text behind show through it),
 *  fading at its edges as it scrolls. */
private fun glassMenu(): Modifier = Modifier.fadeEdges(10.dp, 10.dp)
@Composable
private fun glassMenuColor(): Color = Color(0xFF1D1D26)
private val menuEdge = androidx.compose.foundation.BorderStroke(1.dp, GlassEdge)

/* ================= Glass (Settings → Appearance → Design) =================
   Frosted glass over your cover: Settings shows the blurred cover behind it, and its rows sit in glass cards. */

@Composable
private fun GlassBackdrop() {
    Visuals.bakeVer
    val bm = Visuals.baked
    Box(Modifier.fillMaxSize().background(io.github.bozkow.vibevisualizer.ui.theme.Bg)) {
        if (bm != null) { val img = remember(bm) { bm.asImageBitmap() }; Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .5f), Color.Black.copy(alpha = .62f)))))
    }
}

/** A card of settings: frosted glass in Glass, a solid card in Android. */
/** Android 17's grouped rows (Material 3 Expressive, as its Settings): each row a tile of its own, 2 dp apart, the group's
 *  ends rounder (20 dp) than where its rows meet (4 dp). The same in both looks: Glass's tiles frosted glass with its light
 *  edge, Android's the brighter tonal surface on the page's darker one. */
@Composable
private fun SegGroup(n: Int, row: @Composable (Int) -> Unit) {
    val winter = LocalWinterGlass.current
    Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(vertical = 6.dp)
        .glass(RoundedCornerShape(24.dp), lift = false)
        .then(if (winter) Modifier.winterSettingsGlow(RoundedCornerShape(24.dp)) else Modifier)) {
        for (i in 0 until n) {
            if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp)
                .background(Color.White.copy(alpha = .07f)))
            Box(Modifier.fillMaxWidth()) { row(i) }
        }
    }
}

/** A section's settings, each on its tile ([SegGroup]); a row with nothing to show at the moment has no tile (an empty
 *  sliver of glass showed, e.g. the background colour picker with another background). */
@Composable
private fun ItemGroup(its: List<Item>) {
    val shown = its.filter { x -> x !is Item.Custom || x.shown() }
    if (shown.isEmpty()) return
    SegGroup(shown.size) { i -> ItemView(shown[i], 18.dp, 4.dp, segShape(i, shown.size)) }
}

private fun segShape(i: Int, n: Int): RoundedCornerShape {
    val top = if (i == 0) 20.dp else 4.dp; val bottom = if (i == n - 1) 20.dp else 4.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** A heading or a note between the cards: white enough, with a soft shadow, to read on any cover. */
@Composable
private fun CardLabel(it: Item) {
    val sh = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = .6f), androidx.compose.ui.geometry.Offset(0f, 1f), 6f))
    when (it) {
        is Item.Head -> Text(it.t, Modifier.padding(start = 8.dp, top = 22.dp, bottom = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White, style = sh)
        is Item.Sub -> Text(it.t.uppercase(), Modifier.padding(start = 10.dp, top = 18.dp, bottom = 6.dp), fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.2.sp, color = Color.White.copy(alpha = .7f), style = sh)
        is Item.Txt -> Text(it.t, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), fontSize = 13.sp, lineHeight = 18.sp, color = Color.White.copy(alpha = .75f), style = sh)
        else -> {}
    }
}

/** A page's items in cards: one for each section, under its heading. */
private fun LazyListScope.cardItems(items: List<Item>) {
    val groups = ArrayList<Pair<Item?, MutableList<Item>>>()
    for (x in items) when (x) {
        is Item.Head, is Item.Sub, is Item.Txt -> groups.add(x to ArrayList())
        else -> { if (groups.isEmpty() || groups.last().first is Item.Txt) groups.add(null to ArrayList()); groups.last().second.add(x) }
    }
    groups.forEachIndexed { gi, (h, its) ->
        if (h != null) item(key = "h$gi") { CardLabel(h) }
        if (its.isNotEmpty()) item(key = "c$gi") { Box(Modifier.animateItem().staggerIn(gi)) { ItemGroup(its) } }
    }
}

/** Settings' pages in four cards (how it looks, the lyrics, music and connections, the app): each with its icon
 *  on a soft tile, what's on it, and an arrow, as Android's own settings. */
private fun pageSummary(page: Page): String = when (page.id) {
    "look" -> "Colour and background"
    "player" -> "Buttons, song text and timeline"
    "artwork" -> "Still and animated covers"
    "display" -> "Screen, system bars and feedback"
    "winter" -> "Snow, cover frost and icy lyrics"
    "ambient" -> "Dimmed listening screen"
    "canvas" -> "Video background"
    "viz" -> "Audio and bar appearance"
    "lyrics" -> "Sources, files and appearance"
    "timing" -> "Sync and delay"
    "tr" -> "Translation and romanization"
    "spotify" -> "Playback and connections"
    "server" -> "Optional lyrics and service verification"
    "small" -> "PiP and home-screen widgets"
    "perf" -> "Smoothness and power"
    "exp" -> "Optional experiments"
    "help" -> "Updates, support and credits"
    else -> page.sub
}

private fun LazyListScope.cardPages(all: List<Page>, page: String?, wide: Boolean, pick: (String) -> Unit) {
    all.groupBy { it.group }.toSortedMap().values.forEachIndexed { gi, g ->
        item(key = "g$gi") {
            Box(Modifier.staggerIn(gi)) { SegGroup(g.size) { i -> val p = g[i]
                run {
                    val on = wide && (page ?: SettingsUi.last) == p.id
                    Row(Modifier.fillMaxWidth().background(if (on) Color.White.copy(alpha = .1f) else Color.Transparent)
                        .then(if (p.id == "winter") Modifier.winterSettingsGlow(segShape(i, g.size), rim = false) else Modifier)
                        .squishClick(segShape(i, g.size), .985f) { E.haptic(); pick(p.id) }
                        .heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = .1f)), contentAlignment = Alignment.Center) {
                            Icon(p.icon, null, Modifier.size(20.dp), tint = Color.White.copy(alpha = .92f))
                        }
                        Spacer(Modifier.width(14.dp))
                        // what's on the page, so a setting isn't hidden in plain sight
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (p.sub.isNotEmpty()) Text(pageSummary(p), fontSize = 13.sp, lineHeight = 17.sp, color = Color.White.copy(alpha = .58f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(20.dp), tint = Color.White.copy(alpha = .35f))
                    }
                }
            } }
        }
    }
}

/** The widgets on your home screen, each opening its own settings. */
@Composable
private fun WidgetList() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var ids by remember { mutableStateOf(io.github.bozkow.vibevisualizer.widget.Widgets.placed()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(2000); val n = io.github.bozkow.vibevisualizer.widget.Widgets.placed(); if (!n.contentEquals(ids)) ids = n } }   // placed while you look
    if (ids.isEmpty()) { Hint("No Aftertone widget on your home screen yet."); return }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ids.forEachIndexed { i, id ->
            val (w, h) = io.github.bozkow.vibevisualizer.widget.Widgets.sizeDp(id)
            VTonalButton(onClick = { E.haptic(); ctx.startActivity(android.content.Intent(ctx, io.github.bozkow.vibevisualizer.widget.WidgetSetupActivity::class.java)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id)) }) {
                Text(if (ids.size == 1) "Set up the widget" else "Set up widget ${i + 1} (${w}×$h)")
            }
        }
    }
}

/** Which other music app is followed now, or why none is. */
@Composable
private fun OtherAppsStatus() {
    LaunchedEffect(Unit) { io.github.bozkow.vibevisualizer.media.MediaApps.refresh(Vibe.app) }
    val m = io.github.bozkow.vibevisualizer.media.MediaApps
    Column {
        Text(when {
            !S.b("aOtherApps") -> "Off."
            !SpotifyApp.access.value -> "Needs notification access (no notification is read; it only lets the app see the music apps' players)."
            E.src == "media" -> "✓ Following " + m.appName() + (if (m.title.isNotEmpty()) ": " + m.title else "")
            m.connected.value -> "Sees " + m.appName() + ". It's followed when it plays (and nothing plays here or in Spotify)."
            else -> "Allowed. It follows a music app as soon as one plays."
        }, fontSize = 13.5.sp, color = Color.White)
        if (S.b("aOtherApps") && !SpotifyApp.access.value) Buttons("Open notification access" to { Perms.notificationAccess() })
    }
}

/** Icy light within the winter section's existing glass; gradients only, no extra blur or animation. */
private fun Modifier.winterSettingsGlow(shape: Shape, rim: Boolean = true): Modifier = this.clip(shape).drawWithCache {
    val glow = Brush.radialGradient(listOf(Color(0x526EAFFF), Color(0x146EAFFF), Color.Transparent),
        center = androidx.compose.ui.geometry.Offset(0f, size.height * .5f), radius = maxOf(size.width, size.height) * .8f)
    onDrawBehind { drawRect(glow) }
}.winterEdgeFrost(leftOnly = true).then(if (rim) Modifier.border(1.dp,
    Brush.verticalGradient(listOf(Color(0x3DAAD2FF), Color(0x2EF0F7FF), Color(0x226EAFFF))), shape) else Modifier)
