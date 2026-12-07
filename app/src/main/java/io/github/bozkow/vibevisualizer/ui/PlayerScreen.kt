package io.github.bozkow.vibevisualizer.ui

import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import android.graphics.Matrix
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import kotlinx.coroutines.launch
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.YoutubeSearchedFor
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import kotlin.math.roundToInt
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.audio.Audio
import io.github.bozkow.vibevisualizer.core.Server
import io.github.bozkow.vibevisualizer.core.clockLeft
import io.github.bozkow.vibevisualizer.core.fmtTime
import io.github.bozkow.vibevisualizer.core.wall
import io.github.bozkow.vibevisualizer.engine.AnimatedCover
import io.github.bozkow.vibevisualizer.engine.CanvasVideo
import io.github.bozkow.vibevisualizer.engine.E
import io.github.bozkow.vibevisualizer.engine.FilePicker
import io.github.bozkow.vibevisualizer.engine.Images
import io.github.bozkow.vibevisualizer.engine.Lyr
import io.github.bozkow.vibevisualizer.engine.Preload
import io.github.bozkow.vibevisualizer.spotify.SpotifyApp
import io.github.bozkow.vibevisualizer.media.MediaApps
import io.github.bozkow.vibevisualizer.core.Vibe
import io.github.bozkow.vibevisualizer.engine.Updates
import io.github.bozkow.vibevisualizer.engine.Visuals
import io.github.bozkow.vibevisualizer.media.Local
import io.github.bozkow.vibevisualizer.spotify.Spotify

private val textShadow = Shadow(Color.Black.copy(alpha = .45f), androidx.compose.ui.geometry.Offset(0f, 2f), 14f)
private val dim = Color.White.copy(alpha = .68f)

/** The player, laid out as a music app: Now Playing (cover, title, controls), full-screen Lyrics and Visualizer with
 *  compact controls, or side by side on a wide screen (landscape, tablets, a foldable open). */
@Composable
fun PlayerScreen() {
    val boundary = remember { LyricsBleedBoundary() }
    androidx.compose.runtime.CompositionLocalProvider(LocalLyricsBleedBoundary provides boundary) { PlayerScreenContent() }
}

@Composable
private fun PlayerScreenContent() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // side by side: a big screen held wide (a tablet, an open foldable on its side), or a phone on its side; held
        // upright they get the phone's layout, no wider than 600 dp
        val wide = (maxWidth >= 600.dp && maxWidth >= maxHeight) || (maxWidth > maxHeight && maxHeight < 520.dp)
        if (E.wide != wide) { E.wide = wide; Visuals.palDirty = true }
        // clear of the bars and of the camera hole (where it really is: on its side some phones report less room)
        val ins = WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.navigationBarsIgnoringVisibility).union(cutoutInsets())
        val dn = androidx.compose.ui.platform.LocalDensity.current; val ldir = androidx.compose.ui.platform.LocalLayoutDirection.current
        val insL = with(dn) { ins.getLeft(dn, ldir).toDp() }
        // a phone on its side: Spicy Lyrics' stage for the Canvas
        val stage = if (wide && maxHeight < 560.dp) LandscapeStage((maxWidth - insL - with(dn) { ins.getRight(dn, ldir).toDp() }).value, (maxHeight - with(dn) { (ins.getTop(dn) + ins.getBottom(dn)).toDp() }).value) else null
        ScreenGrade(wide, stage != null)
        if (CanvasVideo.active) CanvasBackdrop(wide, centred = wide && maxHeight >= 560.dp && soloWide(), stage = stage, stageStart = insL)
        AmbientBlack()
        WinterSnow()
        val pad = Modifier.fillMaxSize().windowInsetsPadding(ins.only(WindowInsetsSides.Vertical + WindowInsetsSides.Horizontal))
        // Ambient mode: its own screen, as a phone's always-on display
        if (E.ambient) { Box(pad) { AmbientScreen() }; return@BoxWithConstraints }
        androidx.compose.runtime.SideEffect { Frost.upright = !wide }
        when {
            E.src == "none" -> Box(pad) { EmptyState() }
            // a phone on its side, edge to edge: only the camera's side (and a navigation bar there) keeps its room; the
            // cover and the lyrics run under the status bar and down to the foot, what's on them kept clear of the bars
            wide && maxHeight < 560.dp -> Box(Modifier.fillMaxSize().windowInsetsPadding(ins.only(WindowInsetsSides.Horizontal))) { WideLayout() }
            wide -> Box(pad) { WideLayout() }
            // one screen: the cover, the lyrics and the bars together (a song without lyrics: the big cover)
            else -> Box(pad.onGloballyPositioned { Frost.cover = it.boundsInWindow() }, contentAlignment = Alignment.TopCenter) {
                // frosted as on its side: the lyrics run behind all of this now (no cover here: its blurred copy stands for the screen)
                androidx.compose.runtime.CompositionLocalProvider(LocalFrost provides !S.low) { Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) { LyricsScreen() } }
            }
        }
        if (danceEnabled() && E.src != "none") {
            DanceCorner(Modifier.align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Right))
                .padding(end = 3.dp, bottom = 3.dp).size(width = 126.dp, height = 106.dp))
        }
    }
}

/* ================= Now Playing ================= */
@Composable
private fun NowPlaying(noLyricsNote: Boolean = false) {
    val hidden = E.uiHidden
    val hiddenGap by androidx.compose.animation.core.animateDpAsState(if (hidden) 16.dp else 0.dp,
        if (Pop.calm) tween(0) else tween(300), label = "controlsGap")
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // while music plays untouched, the controls slide away (as in Spicy Lyrics Mobile): the cover, the song and the
        // seek bar stay; a tap brings the rest back
        TopBar(floatNotice = true)
        TitleRow(big = true, center = true, like = true)
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp).ambientOut(), contentAlignment = Alignment.Center) {
            // upright it grows to Apple's tall shape while a tall animated cover plays (Spicy Lyrics Mobile 0.19.0)
            if (!(CanvasVideo.cvmode && S.b("cvNoArt"))) CoverArt(Modifier.aspectRatio(bigCoverShape(), matchHeightConstraintsFirst = true).canvasShrink(), corner = 22.dp, tall = true)
        }
        if (S.view == "both") ExtraBars(Modifier.fillMaxWidth().height(visualizerHeight()).padding(bottom = 6.dp))   // (48 dp tall until 0.46.1; edge to edge in 0.46.2 only, the owner preferred it inside the margins)
        SongInfo(big = true, note = noLyricsNote && S.lyrics, name = false)
        AnimatedVisibility(!hidden, enter = expandVertically(expandFrom = Alignment.Top, clip = false) + fadeIn(), exit = shrinkVertically(shrinkTowards = Alignment.Top, clip = false) + fadeOut()) {
            Column { Transport(big = true); if (S.b("volshow")) VolumeRow(); BottomBar() }
        }
        Spacer(Modifier.height(hiddenGap))
    }
}

/* ================= Lyrics ================= */
@Composable
private fun LyricsScreen() {
    // a song without lyrics (or still looking for them after one without): the big cover, the song, the seek bar,
    // controls that slide away, with a short note under the song
    Crossfade(noLyrics(), label = "nolyrics") { big -> if (big) NowPlaying(noLyricsNote = true) else LyricsWithLyrics() }
}

/** The Lyrics screen upright (0.53.0, after Spicy Lyrics Mobile, the owner's pick): the song at the top, right under the
 *  status bar, no top line (a big cover, its name and artist beside it, translate / romanize and the heart at its end), the
 *  lyrics under it, then the bars, the credits and the seek bar, and the controls when they're woken. Notices come first,
 *  above the song, pushing it down while they show. With the
 *  Focus style's Cover in long breaks, the cover itself grows from its place into the lyrics' and goes back as the next
 *  line comes ([MovingCover]); the name stays. Without the cover (Settings → Player screen → Cover at the top): the name
 *  alone up there, and a break's cover fades in over the lyrics as before. */
@Composable
private fun LyricsWithLyrics() {
    val browsing = Lyr.view.lyFree
    val hidden = E.uiHidden || browsing
    val hiddenGap by androidx.compose.animation.core.animateDpAsState(if (hidden) 16.dp else 0.dp,
        if (Pop.calm) tween(0) else tween(300), label = "controlsGap")
    val withCover = S.b("aLyrCover")
    val liftHeader = withCover && !S.low
    val headerPicture = rememberGraphicsLayer()
    var headerAt by remember { mutableStateOf(Offset.Zero) }
    var slot by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }   // the cover's place in the song at the top (in the root)
    var area by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }   // the lyrics' area (in the root)
    var origin by remember { mutableStateOf(Offset.Zero) }
    var nameAt by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }   // the moving name/artist block (in the root)
    // a long break: the cover in the lyrics' place, gone 2 s before the next line (not while you scroll them)
    val rest = restCover()
    val rk by animateFloatAsState(if (rest) 1f else 0f, if (S.low || E.reduceMotion()) tween(0) else if (rest) spring(.85f, Spring.StiffnessVeryLow) else tween(360, easing = FastOutSlowInEasing), label = "rest")
    LaunchedEffect(rest, E.trackVer) {
        if (rest) E.sharpenCoverForBreak()
    }
    val over = rk >= .99f
    androidx.compose.runtime.SideEffect { Lyr.view.covered = over }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { Lyr.view.covered = false } }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize()) {
            // no top line here (the owner's pick: the song as high as Spicy Lyrics has it); notices still come first
            // (notices float over the song at the top, drawn last below: the owner's ask; they pushed it down)
            TopBar(Modifier.padding(horizontal = 24.dp), floatNotice = true, line = false, upNext = false, report = false, notices = false)
            // (the song at the top is where the top's shade and the Canvas's blur reach down to, as the top line was and the
            // controls are: the owner's ask)
            Box(Modifier.reportTop().onGloballyPositioned { headerAt = it.positionInRoot() }
                .then(if (liftHeader) Modifier.drawWithContent { headerPicture.record { this@drawWithContent.drawContent() } } else Modifier)
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                TitleRow(big = false, bleed = true, cover = withCover, header = true, coverSlot = { slot = it }, textSlot = { nameAt = it }, coverTravel = if (withCover) rk else 0f)
            }
            var areaH by remember { mutableFloatStateOf(0f) }
            Box(Modifier.weight(1f).fillMaxWidth().zIndex(-1f).onSizeChanged { areaH = it.height.toFloat() }.onGloballyPositioned { area = it.boundsInRoot() }) {   // (under all the rest: the lyrics run behind it)
                LyricsPane(Modifier.fillMaxSize().graphicsLayer { alpha = (1f - rk).coerceIn(0f, 1f) }, areaHeightPx = areaH, padStart = 24f, padEnd = 24f, problems = false, behind = true)
                if (!withCover && rk > .01f) Box(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp).ambientOut()
                    .graphicsLayer { alpha = rk.coerceIn(0f, 1f); val s = .9f + .1f * rk; scaleX = s; scaleY = s }, contentAlignment = Alignment.Center) {
                    CoverArt(Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true).canvasShrink(), corner = 22.dp)
                }
            }
            // (lined up with the seek bar and the lyrics, 24 dp in: they reached 12 dp further out on both sides, the owner's pick)
            val barsHeight by androidx.compose.animation.core.animateDpAsState(if (hidden) visualizerHeight() + 20.dp else visualizerHeight(),
                if (Pop.calm) tween(0) else tween(300), label = "controlsBars")
            if (S.view == "both") ExtraBars(Modifier.fillMaxWidth().height(barsHeight).padding(horizontal = 24.dp))
            Column(Modifier.padding(horizontal = 24.dp)) { SongInfo(big = false, lyrics = true, name = false, restCover = rest) }
            AnimatedVisibility(!hidden, enter = expandVertically(expandFrom = Alignment.Top, clip = false) + fadeIn(), exit = shrinkVertically(shrinkTowards = Alignment.Top, clip = false) + slideOutVertically(tween(if (Pop.calm) 0 else 300)) { it * 2 } + fadeOut()) {
                // (higher above the gesture bar: the owner found them too low)
                Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) { Transport(big = false, mid = true); BottomBar(big = false, mid = true, lyricsToggles = true) }
            }
            Spacer(Modifier.height(hiddenGap))
        }
        if (withCover && slot.width > 0f) MovingCover(slot, area, rk, origin, nameAt.bottom, rest)
        // The cover travels behind the readable header, never across the first letters of a moving title.
        // Record once in its real layout and draw once here; its controls keep their original hit areas.
        if (liftHeader) Canvas(Modifier.fillMaxSize()) {
            translate(headerAt.x - origin.x, headerAt.y - origin.y) { drawLayer(headerPicture) }
        }
        // notices over the cover and the name, taking no room
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).align(Alignment.TopCenter)) { NoticeSpace(false, upNext = false) }
    }
}

/** The cover of the song at the top, drawn over the screen at its place there ([slot]); in a long break ([k] going to 1) it
 *  grows into the middle of the lyrics' [area], as big as the break's cover was, and flows back as the next line comes
 *  (the owner: "make the cover get bigger, the text would stay"). Positions are in the root; [origin] is this layer's. */
@Composable
private fun MovingCover(slot: androidx.compose.ui.geometry.Rect, area: androidx.compose.ui.geometry.Rect, k0: Float, origin: Offset, nameBottom: Float = 0f, inBreak: Boolean = false) {
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val cvk by animateFloatAsState(if (CanvasVideo.cvmode && S.b("cvShrink")) .56f else 1f, if (S.low || E.reduceMotion()) tween(0) else spring(.85f, Spring.StiffnessVeryLow), label = "cvcover")
    val k = k0.coerceIn(0f, 1f)
    // big, from just under the name centred at the top down to the lyrics' foot, as wide as the margins allow (only the
    // lyrics' area, under the whole song's place, made it look small: the owner)
    val padH = with(dens) { 24.dp.toPx() }; val padV = with(dens) { 12.dp.toPx() }
    // (clear of the bars under it too: their tallest reach above their own room)
    val top = (if (nameBottom > 0f) nameBottom else area.top) + padV; val bottom = area.bottom - with(dens) { 28.dp.toPx() }
    val bigSide = (minOf(area.width - 2 * padH, bottom - top) * cvk).coerceAtLeast(slot.width)
    // A stable surface avoids resizing the TextureView on every spring frame, and keeps fractional travel positions.
    val surface = (area.width - 2 * padH).coerceAtLeast(slot.width).coerceAtLeast(1f)
    val pose = coverTravelPose(slot.left, slot.top, slot.width,
        area.center.x - bigSide / 2, (top + bottom) / 2 - bigSide / 2, bigSide, surface, k)
    val scale = pose.scale.coerceAtLeast(.001f)
    val corner = (pose.corner / scale).dp
    val shape = RoundedCornerShape(corner)
    // The returning artwork must never occlude a newly due lyric after a seek or clock correction.
    Box(Modifier.zIndex(if (!inBreak && k > .01f) -1f else 0f).size(with(dens) { surface.toDp() }).graphicsLayer {
        transformOrigin = TransformOrigin(0f, 0f)
        translationX = pose.x - origin.x; translationY = pose.y - origin.y
        scaleX = scale; scaleY = scale
    }.ambientOut()) {
        // Shadow and corners scale back to the same on-screen sizes, without swapping layers at the travel endpoints.
        CoverArt(Modifier.fillMaxSize().shadow((pose.shadow / scale).dp, shape, ambientColor = Color.Black, spotColor = Color.Black),
            corner = corner, small = true, motion = true)
    }
}

/** The cover's size in the song at the top of the Lyrics screen: about a third of the width, as Spicy Lyrics Mobile has it
 *  (115 dp on a 360 dp phone), less on a short screen. */
@Composable
private fun headerCoverSize(): Dp {
    val c = androidx.compose.ui.platform.LocalConfiguration.current
    return minOf(c.screenWidthDp * .32f, c.screenHeightDp * .16f).coerceIn(64f, 128f).dp
}

/* ================= Visualizer ================= */

/* ================= side by side ================= */
@Composable
private fun WideLayout() {
    BoxWithConstraints(Modifier.fillMaxSize()) { if (maxHeight < 560.dp) LandscapePhone() else Tablet() }
}

/** A tablet or an open foldable: Now Playing on the left, the lyrics (or the bars) on the right. */
@Composable
private fun Tablet() {
    val solo = soloWide()   // no lyrics: Now Playing alone, the cover big
    Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.Center) {
        Column(Modifier.fillMaxHeight().then(if (solo) Modifier.widthIn(max = 560.dp) else Modifier.weight(.42f).widthIn(max = 480.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
            TopBar(Modifier.ambientOut(), floatNotice = true)
            TitleRow(big = true, center = true, like = true)
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp).ambientOut(), contentAlignment = Alignment.Center) {
                if (!(CanvasVideo.cvmode && S.b("cvNoArt"))) CoverArt(Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true).canvasShrink(), corner = 22.dp)
            }
            if (solo && S.view == "both") ExtraBars(Modifier.fillMaxWidth().height(visualizerHeight()).padding(bottom = 6.dp))
            if (solo) NoLyricsNote()
            SeekRow()
            Column(Modifier.ambientOut()) {
                Transport(big = true)
                if (S.b("volshow")) VolumeRow()
                BottomBar()
            }
        }
        if (!solo) {
            Spacer(Modifier.width(32.dp))
            RightPane(Modifier.fillMaxHeight().weight(.58f))
        }
    }
}

/** A phone on its side: all that isn't lyrics on the left (where it plays, what's wrong, the cover or the Canvas, the
 *  song, the seek bar and the controls, which come and go as in portrait), the lyrics (or the bars) with the whole
 *  height on the right. */
@Composable
private fun LandscapePhone() = LandscapeSplit()

private val showCtl = expandVertically(expandFrom = Alignment.Top, clip = false) + fadeIn()
private val hideCtl = shrinkVertically(shrinkTowards = Alignment.Top, clip = false) + fadeOut()

/** A phone on its side: while a Canvas plays, as on the desktop (the video over the left half, the cover smaller and
 *  the song centred over it, the lyrics on the right); otherwise the cover as tall as the screen on the left. */
@Composable
private fun LandscapeSplit() {
    androidx.compose.runtime.CompositionLocalProvider(LocalFrost provides !S.low) {   // (Low performance mode: see-through)
        Crossfade(CanvasVideo.cvmode, label = "landcv") { cv -> if (cv) LandscapeCanvas() else LandscapeCover() }
    }
}

/** With a Canvas, Spicy Lyrics': the video takes the cover's place (the backdrop), so none is drawn, and the song, the seek bar
 *  and the controls are docked at its foot like a video player's, stacked from the bottom, the name a caption (CanvasImmersive
 *  in Spicy Lyrics, CoverStage in Spicy Lyrics Mobile). The lyrics take the rest, from over the video's soft edge. */
@Composable
private fun LandscapeCanvas() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val st = LandscapeStage(maxWidth.value, maxHeight.value)
        val start = if (cameraOnLeft()) 48.dp else 20.dp   // (as the cover's, without a Canvas)
        // (the song in its big size, but the seek bar and the buttons at the stage's width: wider, as on 0.45.1, looked worse to the owner)
        val dockW = maxOf(st.solid.dp - start, 220.dp)
        Row(Modifier.fillMaxSize().padding(start = start, top = 8.dp, bottom = 8.dp)) {
            Column(Modifier.width(dockW).fillMaxHeight().ambientOut().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.navigationBarsIgnoringVisibility).only(WindowInsetsSides.Vertical))) {
                TopBar(side = true)
                Spacer(Modifier.weight(1f))
                TitleRow(big = true, toggles = !barsInstead())
                SeekRow()
                SideControls()
            }
            val gap = maxOf(st.lyricsStart.dp - start - dockW, 8.dp)
            Spacer(Modifier.width(gap))
            SideColumn(Modifier.weight(1f), endGap = maxOf(st.lyricsEndGap.dp, 8.dp), startRoom = gap * .8f)
        }
    }
}

/** Without a Canvas: the cover as tall as the screen on the left, and over it where it plays (and what's wrong) at its
 *  head, the song in its big size, the seek bar and the controls at its foot, each on a soft shade so they read on any
 *  cover. When the controls hide, the cover has its middle back. */
@Composable
private fun LandscapeCover() {
  BoxWithConstraints(Modifier.fillMaxSize()) {
    // the cover's size goes by the screen: the height there is (8 dp clear above and below), but no more than 40% of the
    // width, so the lyrics, the bars and the credits keep most of it (as tall as the screen, it took nearly half a wide
    // phone: "too large"); never so small its buttons get cramped. Centred in the height
    val dn = androidx.compose.ui.platform.LocalDensity.current
    val side = minOf(maxHeight - 16.dp, maxOf(maxWidth * .4f, 280.dp)).coerceAtLeast(160.dp)
    val gapY = (maxHeight - side) / 2
    // only what of the status and navigation bars lies over the cover keeps its words clear of them
    val headIn = (with(dn) { WindowInsets.statusBarsIgnoringVisibility.getTop(dn).toDp() } - gapY).coerceAtLeast(0.dp)
    val footIn = (with(dn) { WindowInsets.navigationBarsIgnoringVisibility.getBottom(dn).toDp() } - gapY).coerceAtLeast(0.dp)
    // further in on the camera's side: the owner's phone still had the cover in the hole with the room it reports
    Row(Modifier.fillMaxSize().padding(start = if (cameraOnLeft()) 48.dp else 20.dp), verticalAlignment = Alignment.CenterVertically) {
        val coverShape = RoundedCornerShape(18.dp * (S.i("aCoverR").coerceIn(0, 40) / 22f))
        Box(Modifier.size(side).ambientOut().onGloballyPositioned { Frost.cover = it.boundsInWindow() }) {
            var headH by remember { mutableFloatStateOf(0f) }
            var footH by remember { mutableFloatStateOf(0f) }
            // Glass samples the finished, rounded and shaded artwork, before the controls are drawn.
            Box(Modifier.fillMaxSize().liveCoverFrost().clip(coverShape).drawWithContent {
                drawContent()
                // (eased at their ends: from clear straight to dark, the edge showed as a line across a bright cover)
                val down = 36.dp.toPx(); val up = 72.dp.toPx()
                val h0 = headH / (headH + down); val f = up / (footH + up)
                if (headH > 0f) drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = .6f), h0 to Color.Black.copy(alpha = .35f), h0 + (1 - h0) * .5f to Color.Black.copy(alpha = .1f), 1f to Color.Transparent, endY = headH + down),
                    size = androidx.compose.ui.geometry.Size(size.width, headH + down))
                val y = size.height - footH - up
                drawRect(Brush.verticalGradient(0f to Color.Transparent, f * .35f to Color.Black.copy(alpha = .06f), f * .7f to Color.Black.copy(alpha = .22f), f to Color.Black.copy(alpha = .38f), 1f to Color.Black.copy(alpha = .72f), startY = y, endY = size.height),
                    topLeft = Offset(0f, y), size = androidx.compose.ui.geometry.Size(size.width, footH + up))
            }) { CoverArt(Modifier.fillMaxSize(), corner = 18.dp) }
            Column(Modifier.fillMaxSize().clip(coverShape)) {
                TopBar(Modifier.onSizeChanged { headH = it.height.toFloat() }.padding(top = headIn).padding(horizontal = 10.dp), side = true)
                Spacer(Modifier.weight(1f))
                Column(Modifier.fillMaxWidth().onSizeChanged { footH = it.height.toFloat() }.padding(bottom = footIn).padding(start = 18.dp, end = 18.dp, bottom = 6.dp)) {
                    TitleRow(big = true, toggles = !barsInstead())
                    SeekRow()
                    SideControls()
                }
            }
        }
        Spacer(Modifier.width(20.dp))
        SideColumn(Modifier.weight(1f).padding(vertical = 8.dp), endGap = 20.dp, startRoom = 16.dp)
    }
  }
}

/** On its side, the bars take the lyrics' place: the Visualizer, or a song without lyrics. */
private fun barsInstead() = E.screen == "viz" || noLyrics()

/** The controls on its side, in two rows, each its full size (side by side in one row they were too small to hit);
 *  they hide after a few seconds. */
@Composable
private fun SideControls() {
    AnimatedVisibility(!E.uiHidden && !Lyr.view.lyFree, enter = showCtl, exit = hideCtl) {
        Column(Modifier.fillMaxWidth()) { Transport(big = false); BottomBar(big = false) }
    }
}

/** The right side on its side: the lyrics with the whole height (duets and background vocals have room), or the bars,
 *  then the small bars and the credits under them. All the rest is on the left. */
@Composable
private fun SideColumn(modifier: Modifier, endGap: Dp = 20.dp, startRoom: Dp = 40.dp, lyricsEnd: Dp = 6.dp) {
    // the column runs to the screen's right side, its lyrics blurring out there; the lines, the bars and the credits stay
    // [endGap] in from it, as until 0.47.0 (0.48.0 ran the bars to the edge, faded there: too far right, clipped); the
    // lyrics' blur reaches no further left than [startRoom] (it lay over the cover's edge); the credits clear of the
    // navigation bar
    Column(modifier.fillMaxHeight()) {
        val bars = barsInstead()
        if (bars && E.screen != "viz") NoLyricsNote(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.only(WindowInsetsSides.Top)).padding(end = endGap))
        var areaH by remember { mutableFloatStateOf(0f) }
        Box(Modifier.weight(1f).fillMaxWidth().zIndex(-1f).onSizeChanged { areaH = it.height.toFloat() }) {
            if (bars) { BarsView(Modifier.fillMaxSize().padding(top = 8.dp, bottom = 8.dp, end = if (danceEnabled()) endGap * (1f-danceProgress()) else endGap)); AwayNote(Modifier.align(Alignment.Center)) }
            // the lyrics nearer the side than the bars ([lyricsEnd]): the other singer's lines, set at the right, end close to
            // the screen's edge (28 dp in, they sat towards the middle: "move the duet vocals more to the right")
            else LyricsPane(Modifier.fillMaxSize().padding(end = lyricsEnd), areaHeightPx = areaH, padStart = 4f, padEnd = 6f, problems = false, behind = true, startRoom = startRoom)
        }
        if (!bars && S.view == "both") ExtraBars(Modifier.fillMaxWidth().padding(end = if (danceEnabled()) endGap * (1f-danceProgress()) else endGap).height(60.dp))
        Box(Modifier.windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility.only(WindowInsetsSides.Bottom)).padding(end = if (danceEnabled()) endGap + (138.dp-endGap) * danceProgress() else endGap)) { SongInfo(big = false, lyrics = !bars, name = false, seek = false) }
    }
}

/* ================= Ambient mode ================= */

/** Fades out (slowly) while Ambient mode dims the screen, back at once on a touch. */
@Composable
private fun Modifier.ambientOut(): Modifier {
    val k by animateFloatAsState(if (E.ambient) 0f else 1f, tween(if (E.ambient) 1500 else 300), label = "ambout")
    return graphicsLayer { alpha = k }
}

/** Ambient mode's black, over the background and the Canvas, under the lyrics and the song. */
@Composable
private fun AmbientBlack() {
    // black, or the player behind dimmed right down (Settings → Player screen → Ambient mode → Background)
    val k by animateFloatAsState(if (E.ambient) (if (S.str("aAmbBg") == "dim") .78f else 1f) else 0f, tween(if (E.ambient) 1500 else 300), label = "ambblack")
    if (k > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = k }.background(Color.Black))
}

@Composable
private fun RightPane(modifier: Modifier) {
    Column(modifier) {
        var areaH by remember { mutableFloatStateOf(0f) }
        // the Visualizer, or a song without lyrics: the bars (and why there are no lyrics, at the top)
        val bars = E.screen == "viz" || noLyrics()
        if (bars && E.screen != "viz") NoLyricsNote(Modifier.fillMaxWidth())
        Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { areaH = it.height.toFloat() }) {
            if (bars) { BarsView(Modifier.fillMaxSize().padding(vertical = 16.dp)); AwayNote(Modifier.align(Alignment.Center)) }
            else LyricsPane(Modifier.fillMaxSize(), areaHeightPx = areaH, padStart = 8f, padEnd = 16f, problems = false)
        }
        if (!bars && S.view == "both") ExtraBars(Modifier.fillMaxWidth().height(visualizerHeight()))
        LyricsCredits()
    }
}

/* ================= nothing playing yet ================= */
@Composable
private fun EmptyState() {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        TopBar(home = true)
        Spacer(Modifier.weight(1f))
        AppLogo(96.dp)
        Spacer(Modifier.height(20.dp))
        Text("Nothing playing", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text("Play something in Spotify, YouTube Music, SoundCloud or another music app, or a song from your phone: the app follows it, with its cover and lyrics.",
            Modifier.padding(top = 8.dp).widthIn(max = 420.dp), fontSize = 15.sp, color = dim, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        VButton(onClick = { E.haptic(); FilePicker.pickAudio() }, Modifier.fillMaxWidth().widthIn(max = 360.dp).height(52.dp)) { Text("Play songs from your phone", fontSize = 15.sp) }
        Spacer(Modifier.height(10.dp))
        // (0.57.0: no Spotify account; the Spotify app is followed as it plays, through Android)
        VTonalButton(onClick = { E.haptic(); SpotifyApp.open(Vibe.app) }, Modifier.fillMaxWidth().widthIn(max = 360.dp).height(52.dp)) {
            Icon(VIcons.spotify, null, Modifier.size(20.dp)); HSpace(8.dp); Text("Open Spotify", fontSize = 15.sp)
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { E.wizard = true }) { Text("Setup guide") }
            TextButton(onClick = { E.openSettings() }) { Text("Settings") }
            TextButton(onClick = { E.openSettings("help") }) { Text("What’s new") }
        }
    }
}

/* ================= parts ================= */

/** The top of every screen: where the music plays from at the left and on what device at the right, and under them the
 *  space for what's wrong. Always there, also with the controls away. */
@Composable
private fun TopBar(modifier: Modifier = Modifier, home: Boolean = false, side: Boolean = false, floatNotice: Boolean = false, line: Boolean = true,
                   upNext: Boolean = true, noticeGap: Boolean = true, report: Boolean = true, notices: Boolean = true) {
    E.sec.intValue
    // where it plays from and on, short enough to stand either side of the camera whole (with "PLAYING FROM …" and
    // "PLAYING ON …" both only ever showed their first words, crawling); an icon says which is which
    val app = io.github.bozkow.vibevisualizer.media.MediaApps.appName().uppercase()
    // your own files playing with Spotify connected: the line says so and is the way back (a tap: Spotify again, 0.46.0)
    val back = E.src == "file" && Spotify.connected
    val toSpotify: (() -> Unit)? = if (back) ({ E.setSource("spotify") }) else null
    val top = when (E.src) { "spotify" -> "SPOTIFY"; "file" -> if (back) "THIS PHONE · ⇄ SPOTIFY" else "THIS PHONE"; "media" -> app; else -> "AFTERTONE" }
    val topIcon = when (E.src) { "spotify" -> VIcons.spotify; "file" -> Icons.Rounded.PhoneAndroid; "media" -> Icons.Rounded.MusicNote; else -> null }
    val sd = Spotify.device
    val dev = when (E.src) { "spotify" -> sd?.name ?: if (Spotify.meta == null) "NOTHING PLAYING" else ""; "file" -> Local.position(); else -> "" }.uppercase()
    val devIcon = when (E.src) { "spotify" -> sd?.let { deviceIcon(it.type) }; "file" -> Icons.AutoMirrored.Rounded.QueueMusic; else -> null }
    Column(modifier.fillMaxWidth().then(if (report) Modifier.reportTop() else Modifier)) {
        // the status bar hidden: the line goes up where it was, either side of the camera, and takes no room here
        // where it plays from and on: gone since 0.55.0 (the owner: "remove the playing from and on completely"); only the
        // home screen keeps its line (the app's name). Notices stay
        val showLine = home && S.b("aTopLine")
        if (side && showLine) {
            // on its side, one line with room for the words: "PLAYING FROM SPOTIFY ON <DEVICE>"
            val one = when (E.src) {
                "spotify" -> "PLAYING FROM SPOTIFY" + (if (sd != null) " ON $dev" else if (dev.isNotEmpty()) " · $dev" else "")
                "file" -> "PLAYING ON THIS PHONE" + (if (dev.isNotEmpty()) " · $dev" else "") + (if (back) " · ⇄ SPOTIFY" else "")
                "media" -> "PLAYING FROM $app"
                else -> top
            }
            // the words "PLAYING FROM / ON" only where they fit whole: over a Canvas (the controls' narrow panel) they made the
            // line slide; without them it's the upright line's "THIS PHONE · SONG 1 OF 2", which slides only if even that's long
            val short = when (E.src) {
                "spotify" -> "SPOTIFY" + (if (dev.isNotEmpty()) " · $dev" else "")
                "file" -> "THIS PHONE" + (if (dev.isNotEmpty()) " · $dev" else "") + (if (back) " · ⇄ SPOTIFY" else "")
                "media" -> app
                else -> top
            }
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(26.dp).then(if (toSpotify != null) Modifier.clickable { E.haptic(); toSpotify() } else Modifier), contentAlignment = Alignment.Center) {
                val tm = androidx.compose.ui.text.rememberTextMeasurer()
                val style = androidx.compose.material3.LocalTextStyle.current.merge(TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp))
                val room = constraints.maxWidth - with(androidx.compose.ui.platform.LocalDensity.current) { 4.dp.roundToPx() }   // (whole, it sits in the middle with no padding)
                val fits = remember(one, room, style) { tm.measure(one, style, maxLines = 1, softWrap = false).size.width <= room }
                AnimatedContent(if (fits) one else short, Modifier.fillMaxWidth(), contentAlignment = Alignment.Center, transitionSpec = { (fadeIn(tween(260)) + slideInVertically { it / 2 }) togetherWith fadeOut(tween(160)) }, label = "hdone") { t ->
                    TopText(t, 11.sp, FontWeight.Bold, dim, 1.sp)
                }
            }
        } else if (showLine && line) TopLine(top, topIcon, dev, devIcon, Modifier, beside = S.b("aHideStatus"), onTopClick = toSpotify)
        // [floatNotice]: the notice floats in a room of a fixed height (NoticeGap): the lyrics and the cover move down by the same
        // amount whatever its size, one line or two (0.46.1; at its own height a taller notice pushed them further, and on the
        // lyrics screen in 0.45.4 it took no room at all while the cover screen made room for it)
        if (!notices) Unit
        else if (floatNotice) {
            Box(Modifier.fillMaxWidth().zIndex(1f).layout { m, c -> val p = m.measure(c.copy(minHeight = 0)); layout(p.width, 0) { p.place(0, 0) } }) { NoticeSpace(home, row = side, upNext = upNext) }
            if (noticeGap) NoticeGap(home, upNext)   // ([noticeGap] false: on its side they float over the cover's top edge, the owner's pick)
        }
        else NoticeSpace(home, row = side, upNext = upNext)
    }
}

/** The room a notice gets on the upright screens while one shows: always the same, so everything under it moves alike. */
@Composable
private fun NoticeGap(home: Boolean, upNext: Boolean = true) {
    val on = E.notices(home).any { upNext || it.id != "upnext" }
    val h by androidx.compose.animation.core.animateDpAsState(if (on) 60.dp else 0.dp,
        if (S.low || E.reduceMotion()) tween(0) else spring(.85f, Spring.StiffnessMediumLow), label = "noticegap")
    Spacer(Modifier.height(h))
}

/** Where the top's text (and what's wrong under it) ends on screen, in px: the Canvas is blurred down to there. */
private object TopArea { var bottom by mutableFloatStateOf(0f) }
private fun Modifier.reportTop() = onGloballyPositioned { TopArea.bottom = it.positionInWindow().y + it.size.height }

/** Where it plays from at the left, the device at the right, each in the middle of its side. Beside the camera:
 *  drawn up in the hidden status bar's place, level with the camera and clear of it at both sides. */
@Composable
private fun TopLine(top: String, topIcon: ImageVector?, dev: String, devIcon: ImageVector?, modifier: Modifier, beside: Boolean = false, onTopClick: (() -> Unit)? = null) {
    val view = androidx.compose.ui.platform.LocalView.current
    val dens = androidx.compose.ui.platform.LocalDensity.current
    var at by remember { mutableStateOf<Offset?>(null) }            // where this row starts in the window
    var w by remember { mutableFloatStateOf(0f) }
    var cut by remember { mutableStateOf<android.graphics.Rect?>(null) }   // the camera hole above the row
    val e = with(dens) { 8.dp.toPx() }      // up there it reaches a little further out (the corners are clear at that height)
    val gap = with(dens) { 16.dp.toPx() }   // room to the camera
    val x0 = (at?.x ?: 0f) - (if (beside) e else 0f)
    val ww = w + (if (beside) 2 * e else 0f)
    val c = cut?.takeIf { beside && it.right > x0 && it.left < x0 + ww }
    // where each text goes (px from the row's start, and how wide): either side of a camera in the middle; with the
    // camera near a corner, both share the side that has room; without one, a half each
    val minSide = with(dens) { 90.dp.toPx() }
    val half = gap / 2
    val spots = if (c == null) floatArrayOf(0f, ww / 2 - half, ww / 2 + half, ww / 2 - half) else {
        val l1 = c.left - x0 - gap; val r0 = c.right - x0 + gap
        when {
            l1 >= minSide && ww - r0 >= minSide -> floatArrayOf(0f, l1, r0, ww - r0)
            // a corner: the side with room, shared (or all of it when there's no device to name)
            l1 < minSide -> if (dev.isEmpty()) floatArrayOf(r0, ww - r0, ww, 0f) else { val m = (r0 + ww) / 2; floatArrayOf(r0, m - half - r0, m + half, ww - m - half) }
            else -> if (dev.isEmpty()) floatArrayOf(0f, l1, l1, 0f) else { val m = l1 / 2; floatArrayOf(0f, m - half, m + half, l1 - m - half) }
        }
    }
    val lx = spots[0]; val rx = spots[2]
    // the outer ends reach out to the screen's sides when a text starts at the row's start or ends at its end (no camera there)
    val winW = view.width.toFloat()
    val outerL = if (at != null && lx == 0f) with(dens) { x0.coerceAtLeast(0f).toDp() } else 0.dp
    val outerR = if (at != null && kotlin.math.abs(rx + spots[3] - ww) < 1f && winW > 0f) with(dens) { (winW - x0 - ww).coerceAtLeast(0f).toDp() } else 0.dp
    val lw = with(dens) { spots[1].coerceAtLeast(1f).toDp() }
    val rw = with(dens) { spots[3].coerceAtLeast(1f).toDp() }
    Box(modifier.fillMaxWidth()
        .onGloballyPositioned { lc ->
            val p = lc.positionInWindow(); at = p; w = lc.size.width.toFloat()
            if (beside) cut = view.rootWindowInsets?.displayCutout?.boundingRects?.firstOrNull { it.top <= 0 && it.bottom <= p.y + 1 && it.width() < lc.size.width }
        }
        .then(if (beside) Modifier.layout { m, cs ->
            val ex = e.roundToInt()
            val pl = m.measure(cs.copy(minWidth = cs.maxWidth + 2 * ex, maxWidth = cs.maxWidth + 2 * ex, minHeight = 0))
            val y0 = at?.y ?: 0f
            val cy = cut?.exactCenterY() ?: (y0 / 2)   // level with the camera; without one, the middle of the bar's place
            layout(cs.maxWidth, 0) { pl.place(-ex, (cy - y0 - pl.height / 2f).roundToInt()) }
        } else Modifier.height(32.dp))
        .graphicsLayer { alpha = if (at == null) 0f else 1f }) {
        // each in the middle of its side
        AnimatedContent(top to topIcon, Modifier.align(Alignment.CenterStart).offset { androidx.compose.ui.unit.IntOffset(lx.roundToInt(), 0) }.width(lw).then(if (onTopClick != null) Modifier.quickClick(null, indication = androidx.compose.material3.ripple()) { E.haptic(); onTopClick() } else Modifier), contentAlignment = Alignment.Center, transitionSpec = { (fadeIn(tween(260)) + slideInVertically { it / 2 }) togetherWith fadeOut(tween(160)) }, label = "hdtop") { (t, ic) ->
            TopText(t, 11.sp, FontWeight.Bold, dim, 1.sp, icon = ic, bleedL = outerL)
        }
        AnimatedContent(dev to devIcon, Modifier.align(Alignment.CenterStart).offset { androidx.compose.ui.unit.IntOffset(rx.roundToInt(), 0) }.width(rw), contentAlignment = Alignment.Center, transitionSpec = { (fadeIn(tween(260)) + slideInVertically { it / 2 }) togetherWith fadeOut(tween(160)) }, label = "hdsub") { (t, ic) ->
            if (t.isNotEmpty()) TopText(t, 11.sp, FontWeight.Bold, dim, 1.sp, icon = ic, bleedR = outerR)
        }
    }
}

/** A text of the top line, in the middle of its side; too long for it, it slides on and on, as a long song name does,
 *  fading out at both ends of its side. At rest its first letter is whole, just after the fade (or it ends in "…" with
 *  Scroll long names off). */
@Composable
private fun TopText(text: String, size: androidx.compose.ui.unit.TextUnit, weight: FontWeight, color: Color, spacing: androidx.compose.ui.unit.TextUnit = 0.sp,
                    icon: ImageVector? = null, align: Alignment = Alignment.Center, bleedL: Dp = 0.dp, bleedR: Dp = 0.dp) {
    var boxW by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var rowW by remember(text) { androidx.compose.runtime.mutableIntStateOf(0) }
    val over = boxW > 0 && rowW > boxW
    Box(Modifier.fillMaxWidth().onSizeChanged { boxW = it.width }, contentAlignment = align) {
        if (!S.b("aMarquee") || S.low || S.calm) Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, null, Modifier.size(12.dp), tint = color); Spacer(Modifier.width(5.dp)) }
            Text(text, Modifier.weight(1f, fill = false), fontSize = size, fontWeight = weight, letterSpacing = spacing, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            // too long: the icon goes along with the words, and at the line's outer ends ([bleedL], [bleedR]: nothing else
            // there, no camera) the scrolling reaches out to the screen's side, fading out (0.46.1)
            val iter = if (E.settingsPage == null) Int.MAX_VALUE else 0
            val m = if (over) Modifier.edgeMarquee(bleedL, bleedR, if (bleedL > 0.dp) 12.dp else 10.dp, if (bleedR > 0.dp) 16.dp else 14.dp, iter)
                .then(if (bleedL > 0.dp) Modifier else Modifier.padding(start = 10.dp))
                else Modifier.pingPong(iter)
            Box(m) {
                Row(Modifier.onSizeChanged { rowW = it.width }, verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) { Icon(icon, null, Modifier.size(12.dp), tint = color); Spacer(Modifier.width(5.dp)) }
                    Text(text, fontSize = size, fontWeight = weight, letterSpacing = spacing, color = color, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** Under the top line: what's wrong (or that the phone is warm), while it lasts, even with the controls away. One at a
 *  time: several take turns (4.5 s each), a new one first, with a dot for each, and you can swipe between them, after which it
 *  stays on the one you left it on. Only a hard error has a button. */
@Composable
private fun NoticeSpace(home: Boolean, row: Boolean = false, upNext: Boolean = true) {
    val host = LocalPlayerNotices.current
    if (host == null) PlayerNoticeContent(home, row, upNext) else PlayerNoticeSlot(host, home, row, upNext)
}

@Composable
internal fun PlayerNoticeContent(home: Boolean, row: Boolean = false, upNext: Boolean = true) {
    val behind = LocalNoticeBackdrop.current
    // ([upNext] false: the upright Lyrics screen, where Up next has its line in the song at the top instead)
    val all = E.notices(home).let { l -> if (upNext) l else l.filter { it.id != "upnext" } }
    val ids = all.map { it.id }
    var turn by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // on and on while there's more than one (a change in the list doesn't start them over)…
    val many = all.size > 1
    var byHand by remember { mutableStateOf(false) }   // swiped: no more turns by themselves, until a new one comes
    var dir by remember { androidx.compose.runtime.mutableIntStateOf(0) }   // which way the last swipe went (1: on to the next)
    // (each turn 4.5 s, or as long as its words need to slide to their end and be read there)
    val nowAll by androidx.compose.runtime.rememberUpdatedState(all)
    LaunchedEffect(many, byHand) {
        while (many && !byHand) {
            val t0 = android.os.SystemClock.uptimeMillis(); kotlinx.coroutines.delay(4500)
            while (true) {
                val cur = nowAll.getOrNull(((turn % nowAll.size.coerceAtLeast(1)) + nowAll.size.coerceAtLeast(1)) % nowAll.size.coerceAtLeast(1))
                val left = E.readNeed(cur) - (android.os.SystemClock.uptimeMillis() - t0); if (left <= 0) break; kotlinx.coroutines.delay(left)
            }
            turn++
        }
    }
    // …and a new one shows first
    val seen = remember { HashSet<String>() }
    LaunchedEffect(ids) { if (ids.any { it !in seen && it != "upnext" }) { turn = 0; byHand = false; dir = 0 }; seen.clear(); seen.addAll(ids) }   // (Up next waits its turn)
    val k = if (all.isEmpty()) 0 else ((turn % all.size) + all.size) % all.size
    val swipe = remember { Animatable(0f) }; val scope = androidx.compose.runtime.rememberCoroutineScope()
    val p = all.getOrNull(k)
    val last = remember { arrayOfNulls<E.Prob>(1) }   // still shown while it slides away
    if (p != null) last[0] = p
    // Up next is there but quiet ("kinda hidden while also being visible"): one line, its pill and words faded back
    val quiet by animateFloatAsState(if (p?.k == "next") .7f else 1f, tween(300), label = "quiet")
    AnimatedVisibility(p != null, enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(), exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()) {
        Column(Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally) {
            // on frosted glass, as the seek bar's track: a soft white pill with a light edge (no blur of its own: what's
            // under it is the blurred background already); it grows and shrinks to each notice
            val shape = RoundedCornerShape(if (row) 14.dp else 18.dp)
            // tapped: its detail screen (what's wrong, what to do, OK), growing out of it; pressed, it gives a little
            val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            Box(Modifier.padding(top = if (row) 2.dp else 6.dp, bottom = 4.dp).padding(horizontal = 8.dp).widthIn(max = 560.dp).pressScale(press, .96f)
                .graphicsLayer { alpha = quiet }
                .then(if (behind != null && !S.low) Modifier else Modifier.shadow(8.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = .4f), spotColor = Color.Black.copy(alpha = .5f)))
                .then(if (behind != null && !S.low) Modifier.glassIsland(behind, shape = shape, tint = 0f)
                    else Modifier.clip(shape).liquidFrost(radius = if (row) 14.dp else 18.dp)
                        .then(if (S.low) Modifier.background(Color(0xFF101018).copy(alpha = .7f)) else Modifier)
                        .drawBehind { glassBody(0f) }.border(1.dp, GlassRim, shape))
                .then(if (!many) Modifier else Modifier.pointerInput(Unit) {
                    // byHand already at the start: a turn by itself under the finger made the swipe land back on the same one
                    detectHorizontalDragGestures(onDragStart = { byHand = true }, onDragEnd = {
                        scope.launch {
                            val far = kotlin.math.abs(swipe.value) > size.width * .18f
                            if (far) { dir = if (swipe.value < 0) 1 else -1; turn += dir; byHand = true; swipe.snapTo(0f) }
                            else swipe.animateTo(0f, spring(.8f, Spring.StiffnessMediumLow))
                        }
                    }, onDragCancel = { scope.launch { swipe.animateTo(0f) } }) { ch, dx -> ch.consume(); scope.launch { swipe.snapTo(swipe.value + dx) } }
                })
                .quietTouch().clickable(press, androidx.compose.material3.ripple()) { last[0]?.let { E.haptic(); E.noticeOpen = it } }
                .animateContentSize(if (Pop.calm) tween(0) else spring(.8f, Spring.StiffnessMediumLow))) {
                // a different one cross-fades in; a countdown in the same one just counts
                AnimatedContent(last[0], Modifier.graphicsLayer { translationX = swipe.value; alpha = 1f - (kotlin.math.abs(swipe.value) / size.width.coerceAtLeast(1f)).coerceAtMost(1f) * .8f }, contentKey = { it?.let { q -> q.id + q.t } }, contentAlignment = Alignment.Center, transitionSpec = {
                    if (Pop.calm) fadeIn(tween(200)) togetherWith fadeOut(tween(120))
                    else if (dir != 0) (fadeIn(tween(200)) + androidx.compose.animation.slideInHorizontally(tween(240)) { w -> dir * w }) togetherWith (fadeOut(tween(160)) + androidx.compose.animation.slideOutHorizontally(tween(240)) { w -> -dir * w })
                    else (fadeIn(tween(260)) + slideInVertically(spring(.7f, Spring.StiffnessMediumLow)) { it / 2 } + scaleIn(spring(.6f, Spring.StiffnessMediumLow), initialScale = .92f)) togetherWith (fadeOut(tween(160)) + scaleOut(tween(160), targetScale = .96f))
                }, label = "notice") { q ->
                    // words alone, in the middle of the glass: OK and what fixes it are on the screen tapping opens
                    val one = row || q?.k == "next"
                    Row(Modifier.padding(start = if (one) 8.dp else 12.dp, end = 16.dp, top = if (one) 4.dp else 8.dp, bottom = if (one) 4.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (q != null) NoticeIcon(q.k, if (one) 22.dp else 28.dp, q.img)
                        Column(Modifier.weight(1f, fill = false).padding(start = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) { if (q != null) NoticeLines(q, one) }
                    }
                }
            }
            if (all.size > 1) Row(Modifier.padding(bottom = if (row) 2.dp else 4.dp)) {
                all.indices.forEach { i ->
                    val on by animateFloatAsState(if (i == k) 1f else 0f, tween(300), label = "dot")
                    Box(Modifier.padding(horizontal = 3.dp).size(width = 5.dp + 7.dp * on, height = 5.dp).clip(CircleShape).background(Color.White.copy(alpha = .3f + .6f * on)))
                }
            }
        }
    }
}

/** What kind of notice it is at a glance (Material 3 Expressive): broken (red), waiting (yellow) or good news (white), its
 *  icon on a soft round tile of its colour. */
@Composable
fun NoticeIcon(k: String, size: Dp = 28.dp, img: String? = null) {
    if (k == "next") { NoticeCover(img, size); return }   // Up next: the song's cover
    val (icon, tint) = when (k) {
        "err" -> Icons.Rounded.ErrorOutline to Color(0xFFFFB4AB)
        "ok" -> Icons.Rounded.CheckCircle to Color.White
        else -> Icons.Rounded.HourglassTop to Color(0xFFFFD27A)
    }
    Box(Modifier.size(size).clip(CircleShape).background(tint.copy(alpha = .16f)).border(1.dp, tint.copy(alpha = .28f), CircleShape), contentAlignment = Alignment.Center) {   // (glass: its light edge)
        Icon(icon, null, Modifier.size(size * .62f), tint = tint)
    }
}

/** What's wrong, in red (broken) or yellow (waiting), or good news in white: words alone (OK, and what fixes it, are
 *  on its detail screen). On its side, where the room is the left column's: one text of two lines at most. */
@Composable
fun NoticeLines(p: E.Prob, row: Boolean = false, live: Boolean = false) {
    val tint = when (p.k) { "err" -> Color(0xFFFFB4AB); "ok", "next" -> Color.White; else -> Color(0xFFFFD27A) }   // red broken, white good news (and Up next), yellow waiting
    val act: @Composable () -> Unit = {}
    if (p.k == "next") {   // Up next: "UP NEXT  Song · Artist" in one quiet line, beside the song's cover
        val words = androidx.compose.ui.text.buildAnnotatedString {
            withStyle(androidx.compose.ui.text.SpanStyle(color = dim, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)) { append("UP NEXT  ") }
            withStyle(androidx.compose.ui.text.SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) { append(p.t) }
            if (p.s.isNotEmpty()) withStyle(androidx.compose.ui.text.SpanStyle(color = dim, fontSize = 12.sp)) { append("  ·  " + p.s) }
        }
        if (S.b("aMarquee") && !S.low && !S.calm) NoticeText(words, 13.sp, live = live)
        else Text(words, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    // each line scrolls across the pill when it's too long, instead of wrapping (0.46.1); with Scroll long names off, or in Low
    // performance mode, they wrap as before
    if (S.b("aMarquee") && !S.low && !S.calm) {
        if (row) NoticeText(androidx.compose.ui.text.buildAnnotatedString {
            withStyle(androidx.compose.ui.text.SpanStyle(color = tint, fontWeight = FontWeight.Bold)) { append(p.t) }
            if (p.s.isNotEmpty()) withStyle(androidx.compose.ui.text.SpanStyle(color = dim, fontSize = 12.sp)) { append("  ·  " + p.s) }
        }, 13.sp, live = live)
        else {
            NoticeText(androidx.compose.ui.text.AnnotatedString(p.t), 13.sp, FontWeight.Bold, tint, live)
            if (p.s.isNotEmpty()) NoticeText(androidx.compose.ui.text.AnnotatedString(p.s), 12.sp, color = dim, live = live)
        }
        return
    }
    if (row) Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        // one text: the title whole first, the detail after it cut short if the room runs out
        Text(androidx.compose.ui.text.buildAnnotatedString {
            withStyle(androidx.compose.ui.text.SpanStyle(color = tint, fontWeight = FontWeight.Bold)) { append(p.t) }
            if (p.s.isNotEmpty()) withStyle(androidx.compose.ui.text.SpanStyle(color = dim, fontSize = 12.sp)) { append("  ·  " + p.s) }
        }, Modifier.weight(1f, fill = false), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        act()
    } else {
        Text(p.t, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tint, maxLines = if (p.s.isEmpty()) 2 else 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (p.s.isNotEmpty()) Text(p.s, fontSize = 12.sp, color = dim, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        act()
    }
}

/** One line of a notice: too long for the pill, it scrolls across it, out into the pill's padding and fading there. */
@Composable
private fun NoticeText(text: androidx.compose.ui.text.AnnotatedString, size: androidx.compose.ui.unit.TextUnit, weight: FontWeight? = null, color: Color = Color.Unspecified, live: Boolean = false) {
    var maxW by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var textW by remember(text) { androidx.compose.runtime.mutableIntStateOf(0) }
    val over = maxW > 0 && textW > maxW
    // ([live]: in Settings' header, on top: it slides there too; the player's rest under Settings)
    val iter = if (live || E.settingsPage == null) Int.MAX_VALUE else 0
    val key = text.text
    Text(text, Modifier.layout { m, c -> if (c.hasBoundedWidth && c.maxWidth != maxW) maxW = c.maxWidth; val pl = m.measure(c); layout(pl.width, pl.height) { pl.place(0, 0) } }
        .then(if (over) Modifier.edgeMarquee(0.dp, 16.dp, 12.dp, 12.dp, iter, onRead = { ms -> E.readMs[key] = ms }) else Modifier.pingPong(iter)),   // (not into the icon at its start)
        fontSize = size, fontWeight = weight, color = color, maxLines = 1, softWrap = false, textAlign = TextAlign.Center, onTextLayout = { textW = it.size.width })
}

/** More vertical room, constrained on short screens; the lyrics/cover keep the remaining flexible area. */
@Composable
private fun visualizerHeight(): Dp {
    val c = androidx.compose.ui.platform.LocalConfiguration.current
    return when { c.screenHeightDp < 400 -> 60.dp; c.screenHeightDp < 640 -> 80.dp; else -> 104.dp }
}

@Composable
private fun ExtraBars(modifier: Modifier) {
    val boundary = LocalLyricsBleedBoundary.current
    AnimatedVisibility(!Audio.away && !Lyr.view.lyFree, enter = fadeIn() + expandVertically(clip = false) + slideInVertically { it }, exit = fadeOut() + shrinkVertically(clip = false) + slideOutVertically(tween(if (Pop.calm) 0 else 300)) { it * 5 }) {
        val owner = remember { Any() }
        androidx.compose.runtime.DisposableEffect(boundary) { onDispose { boundary?.bars?.remove(owner) } }
        BarsView(modifier.onGloballyPositioned {
            boundary?.bars?.set(owner, visualizerMaximumTop(it.positionInWindow().y, it.size.height.toFloat()))
        })
    }
}

/** Where the bars were on the Visualizer: why they're gone (the music plays elsewhere), and how they could hear it. */
@Composable
private fun AwayNote(modifier: Modifier) {
    AnimatedVisibility(Audio.away && !Lyr.view.lyFree, modifier, enter = fadeIn(tween(600)), exit = fadeOut()) {
        val where = when (E.src) { "spotify" -> Spotify.device?.name ?: "another device"; else -> "another device" }
        Column(Modifier.widthIn(max = 360.dp).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Playing on $where", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("The bars only hear this phone. Pick the microphone if the music plays in the room.", Modifier.padding(top = 4.dp),
                fontSize = 13.sp, color = dim, textAlign = TextAlign.Center)
            TextButton(onClick = { E.haptic(); E.openSheet("audio") }) { Text("What the bars hear") }
        }
    }
}

/** The foot of every portrait screen: the song, the seek bar and where the lyrics are from. They stay when the
 *  controls slide away. */
@Composable
private fun SongInfo(big: Boolean, note: Boolean = false, toggles: Boolean = false, lyrics: Boolean = false, name: Boolean = true, restCover: Boolean = false, seek: Boolean = true) {
    Column(Modifier.fillMaxWidth()) {
        if (name) TitleRow(big = big, toggles = toggles, bleed = true, cover = lyrics && S.b("aLyrCover") && !restCover)
        else if (toggles && (Lyr.needTr || Lyr.needRom)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (Lyr.needTr) SmallToggle(VIcons.translate, "Translate lyrics", S.tr) { toggleTr() }
            if (Lyr.needRom) SmallToggle(null, "Romanize lyrics", S.romMode != "off", text = "あa") { toggleRom() }
        }
        if (note) NoLyricsNote(Modifier.fillMaxWidth())
        val c = Lyr.credit
        // on the Lyrics screen, Refined credits under the last line say it already while they're on screen (a break's
        // cover over the lyrics hides them; with the Canvas and no cover, or on its side, the lyrics stay and so do they)
        val refined = lyrics && S.credPos == "lyrics" && S.b("xRefCred") && !restCover
        AnimatedVisibility(c != null && Lyr.lines > 0 && !refined, enter = fadeIn(tween(600)) + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            val boundary = LocalLyricsBleedBoundary.current
            val owner = remember { Any() }
            androidx.compose.runtime.DisposableEffect(boundary, Lyr.view.lyFree) {
                onDispose { boundary?.bars?.remove(owner) }
            }
            if (c != null) CreditsLine(c, Modifier.fillMaxWidth().padding(bottom = 4.dp).onGloballyPositioned {
                if (Lyr.view.lyFree) boundary?.bars?.set(owner, it.positionInWindow().y + it.size.height)
                else boundary?.bars?.remove(owner)
            })
        }
        if (seek) AnimatedVisibility(!Lyr.view.lyFree, enter = expandVertically(clip = false) + slideInVertically { it } + fadeIn(),
            exit = shrinkVertically(clip = false) + slideOutVertically(tween(if (Pop.calm) 0 else 300)) { it * 5 } + fadeOut()) {
            Column { Spacer(Modifier.height(if (big) 10.dp else 6.dp)); SeekRow() }
        }
    }
}

@Composable
private fun SmallToggle(icon: ImageVector?, desc: String, on: Boolean, text: String? = null, onClick: () -> Unit) {
    val bg by androidx.compose.animation.animateColorAsState(if (on) Color.White else GlassFill, tween(220), label = "tglbg")   // off: frosted glass
    val fg by androidx.compose.animation.animateColorAsState(if (on) Color(0xFF111116) else Color.White, tween(220), label = "tglfg")
    val pop = remember { Animatable(1f) }
    LaunchedEffect(on) { if (!S.low && !E.reduceMotion() && pop.value == 1f) { pop.snapTo(.82f); pop.animateTo(1f, spring(.45f, Spring.StiffnessMedium)) } }
    // like the seek bar: tapped while the controls are hidden, it only does its job (they stay away)
    IconButton(onClick = { E.haptic(); onClick() }, Modifier.quietTouch().graphicsLayer { scaleX = pop.value; scaleY = pop.value }.liquidFrost(inset = 4.dp)
        .semantics { contentDescription = desc; selected = on },
        colors = IconButtonDefaults.iconButtonColors(containerColor = bg, contentColor = fg)) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp)) else Text(text ?: "", fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MoreButton() {
    IconButton(onClick = { E.haptic(); E.openSettings() }, Modifier.semantics { contentDescription = "Settings" }) { Icon(Icons.Rounded.MoreVert, null, tint = Color.White) }
}

@Composable
private fun TitleRow(big: Boolean, center: Boolean = false, toggles: Boolean = false, like: Boolean = !center, bleed: Boolean = false, cover: Boolean = false,
                     header: Boolean = false, coverSlot: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
                     textSlot: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null, coverTravel: Float = 0f) {
    val ver = E.trackVer
    // [cover]: the Lyrics screen upright, where the big cover only shows in long breaks: a small one beside the name, so
    // it's always in sight; it steps aside while the big one shows
    val ck by animateFloatAsState(if (cover) 1f else 0f, if (S.low || E.reduceMotion()) tween(0) else spring(.85f, Spring.StiffnessMediumLow), label = "smallcover")
    // [bleed] (upright, in the 24 dp margins): long names scroll out to the screen's sides, fading out there; on the right
    // only when nothing's beside them (translate, romanize, the heart); on the left not past the small cover
    val busyRight = (toggles && (Lyr.needTr || Lyr.needRom)) || (E.src == "spotify" && like && S.b("aLike"))
    val bl = if (bleed && ck < .01f) 24.dp else 0.dp; val br = if (bleed && !busyRight) 24.dp else 0.dp
    val a = remember { Animatable(1f) }
    var shownVer by remember { mutableStateOf(ver) }
    LaunchedEffect(ver) {
        if (shownVer != ver) {
            shownVer = ver
            if (!Pop.calm) { a.snapTo(0f); a.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
            else a.snapTo(1f)
        }
    }
    // Keep the cover's measured slot fixed: a draw-only translation on this Row wasn't reflected reliably in its
    // onGloballyPositioned callback, so the separately travelling cover could jump during a song change.
    val songText = Modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 10f * density }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (ck > .01f) {
            // [header]: the Lyrics screen's song at the top, its big cover drawn by MovingCover at the place kept here
            if (header && coverSlot != null) Box(Modifier.size(headerCoverSize() * ck).onGloballyPositioned { coverSlot(it.boundsInRoot()) })
            else Box(Modifier.size(52.dp * ck).graphicsLayer { alpha = ck.coerceIn(0f, 1f) }) { CoverArt(Modifier.fillMaxSize(), corner = 10.dp, small = true) }
            Spacer(Modifier.width((if (header) 16.dp else 12.dp) * ck))
        }
        // [header]: the buttons on the name's line and the heart on the artist's (the owner's sketch), so the artist and Up next
        // have the column's whole width; the name and the artist still slide in step
        if (header) {
            Column(Modifier.weight(1f)
                .coverTitleTravel(coverTravel, (headerCoverSize() + 16.dp) * ck)
                .onGloballyPositioned { textSlot?.invoke(it.boundsInRoot()) }.then(songText)) {
                androidx.compose.runtime.CompositionLocalProvider(LocalSlideGroup provides remember { SlideGroup() }) {
                    val k = when (S.str("aTitle")) { "s" -> .85f; "l" -> 1.18f; else -> 1f }   // Settings → Player screen → Song name size
                    // (they slide out right up to the cover's edge, fading there: from the column's own edge they faded 16 dp short
                    // of it, the owner's screenshot)
                    val hl = if (ck > .01f) 16.dp * ck else bl
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { Scrolling(E.title, 24f.times(k).sp, FontWeight.Bold, Color.White, (-.3).sp, hl, if (toggles && (Lyr.needTr || Lyr.needRom)) 0.dp else br, centerProgress = coverTravel) }
                        if (toggles) {
                            if (Lyr.needTr) SmallToggle(VIcons.translate, "Translate lyrics", S.tr) { toggleTr() }
                            if (Lyr.needRom) SmallToggle(null, "Romanize lyrics", S.romMode != "off", text = "あa") { toggleRom() }
                        }
                    }
                    val by = E.byLine()
                    val heart = (E.src == "spotify" || E.src == "media") && like && S.b("aLike")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { if (by.isNotEmpty()) Scrolling(by, 16f.times(k).sp, FontWeight.SemiBold, dim, bleedL = hl, bleedR = if (heart) 0.dp else br, centerProgress = coverTravel) }
                        if (heart) Box(Modifier.coverControlSlot(coverTravel)) {
                            if (coverTravel >= .999f) Spacer(Modifier.size(48.dp))
                            else if (E.src == "media") MediaLikeButton() else LikeButton()
                        }
                    }
                }
                if (S.b("aUpNext")) UpNextLine(centerProgress = coverTravel)
            }
            return@Row
        }
        // the name and the artist slide in step (Spicy Lyrics 6.5.0's TextScroller): they leave together, the shorter waits
        // at its end, and they come back together
        Column(Modifier.weight(1f).then(songText), horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
            androidx.compose.runtime.CompositionLocalProvider(LocalSlideGroup provides remember { SlideGroup() }) {
                val k = when (S.str("aTitle")) { "s" -> .85f; "l" -> 1.18f; else -> 1f }   // Settings → Player screen → Song name size
                Scrolling(E.title, (if (big) 27f else 19f).times(k).sp, FontWeight.Bold, Color.White, (-.3).sp, bl, br)
                val by = E.byLine()
                if (by.isNotEmpty()) Scrolling(by, (if (big) 19f else 15f).times(k).sp, FontWeight.Medium, dim, bleedL = bl, bleedR = br)
            }
        }
        if (toggles) {   // the Lyrics screen: translate and romanize, when the lyrics need them
            if (Lyr.needTr) SmallToggle(VIcons.translate, "Translate lyrics", S.tr) { toggleTr() }
            if (Lyr.needRom) SmallToggle(null, "Romanize lyrics", S.romMode != "off", text = "あa") { toggleRom() }
        }
        if (E.src == "spotify" && like && S.b("aLike")) LikeButton()
        else if (E.src == "media" && like && S.b("aLike")) MediaLikeButton()
    }
}

/** Expand into the empty cover slot while moving the same title/artist block, keeping the cover's measured slot fixed. */
private fun Modifier.coverTitleTravel(progress: Float, space: Dp): Modifier = this.then(Modifier.layout { measurable, constraints ->
    val shift = space.toPx() * progress.coerceIn(0f, 1f)
    val extra = shift.roundToInt()
    val child = measurable.measure(constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, child.height) {
        child.placeWithLayer(0, 0) { translationX = -shift }
    }
})

/** Each short label slides toward the same screen centre; long labels retain their existing marquee viewport. */
private fun Modifier.centerDuringCoverTravel(progress: Float): Modifier = this.layout { measurable, constraints ->
    val child = measurable.measure(constraints.copy(minWidth = 0))
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else child.width
    layout(width, child.height) {
        child.placeWithLayer(0, 0) { translationX = (width - child.width).coerceAtLeast(0) * .5f * progress.coerceIn(0f, 1f) }
    }
}

/** Keep the heart's drawing size steady while its reserved space and opacity disappear into the centred header. */
private fun Modifier.coverControlSlot(progress: Float): Modifier = this.layout { measurable, constraints ->
    val child = measurable.measure(constraints)
    val remaining = 1f - progress.coerceIn(0f, 1f)
    layout((child.width * remaining).roundToInt(), (child.height * remaining).roundToInt()) {
        child.placeWithLayer(0, 0) { alpha = remaining }
    }
}

/** A name that slides to its end and back when it's too long for its row, fading out at both sides (it rests under Settings). */
@Composable
private fun Scrolling(text: String, size: androidx.compose.ui.unit.TextUnit, weight: FontWeight, color: Color, spacing: androidx.compose.ui.unit.TextUnit = 0.sp,
                      bleedL: Dp = 0.dp, bleedR: Dp = 0.dp, centerProgress: Float? = null) {
    val placement = if (centerProgress != null) Modifier.centerDuringCoverTravel(centerProgress) else Modifier
    var boxW by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var textW by remember(text) { androidx.compose.runtime.mutableIntStateOf(0) }
    val over = boxW > 0 && textW > boxW
    if (!S.b("aMarquee") || S.low || S.calm) {   // Settings → Player screen → Scroll long names, off (or Low performance mode, or Motion sickness): it ends in "…"
        Text(text, modifier = placement, style = TextStyle(shadow = textShadow), fontSize = size, fontWeight = weight, letterSpacing = spacing, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    // too long: it slides within its own row, or out to the screen's side where [bleedL] / [bleedR] say nothing else is
    // there; never over what's beside it (it slid 20 dp over the small cover, and in landscape past the cover's edge).
    // Each side fades while there's more of the name past it; at rest it starts where it always does, its first letter
    // whole. A name that fits isn't moved (a centred one would sit off centre)
    val iter = if (E.settingsPage == null) Int.MAX_VALUE else 0
    val scroll = if (over) Modifier.edgeMarquee(bleedL, bleedR, 14.dp, if (bleedR > 0.dp) 18.dp else 24.dp, iter)
        else Modifier.pingPong(iter)
    androidx.compose.runtime.key(text) {
        Box(Modifier.onSizeChanged { boxW = it.width }) {
            Text(text, placement.then(scroll), style = TextStyle(shadow = textShadow),
                fontSize = size, fontWeight = weight, letterSpacing = spacing, color = color, maxLines = 1, onTextLayout = { textW = it.size.width })
        }
    }
}

/** Up next in the song at the top of the upright Lyrics screen (the owner's pick: there nothing moves for it): a small line
 *  under the artist, the next song's cover and name, in a song's last 30 s. Its room is always kept, empty otherwise, so the
 *  name doesn't shift when it comes. */
@Composable
private fun UpNextLine(center: Boolean = false, centerProgress: Float = if (center) 1f else 0f) {
    val nx = Preload.shown?.takeIf { !E.inPip && !E.ambient }
    var last by remember { mutableStateOf<io.github.bozkow.vibevisualizer.lyrics.SongMeta?>(null) }
    if (nx != null) last = nx
    Box(Modifier.fillMaxWidth().height(24.dp).padding(top = 4.dp), contentAlignment = Alignment.CenterStart) {
        androidx.compose.animation.AnimatedVisibility(nx != null, modifier = Modifier.centerDuringCoverTravel(centerProgress), enter = fadeIn(tween(400)), exit = fadeOut(tween(250))) {
            val m = last ?: return@AnimatedVisibility
            Row(verticalAlignment = Alignment.CenterVertically) {
                NoticeCover(m.cover.ifEmpty { null }, 18.dp)
                Spacer(Modifier.width(6.dp))
                androidx.compose.runtime.CompositionLocalProvider(LocalSlideGroup provides remember { SlideGroup() }) {
                    Scrolling("Up next: " + m.title, 13.sp, FontWeight.SemiBold, Color.White.copy(alpha = .75f))
                }
            }
        }
    }
}

/** A song's cover as a notice's icon (Up next), rounded; a note while it loads or when the song has none. */
@Composable
fun NoticeCover(url: String?, size: Dp) = androidx.compose.runtime.key(url) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * .12f))) {
        NoticeCoverImage(url, size)
        WinterCoverFrost()
    }
}

@Composable
private fun NoticeCoverImage(url: String?, size: Dp) {
    val bm by produceState(url?.let { Images.cached("$it@128") }, url) { value = url?.let { Images.load(it, 128) } }
    Box(Modifier.size(size).clip(RoundedCornerShape(size * .22f)).background(GlassFill).border(1.dp, GlassEdge, RoundedCornerShape(size * .22f)), contentAlignment = Alignment.Center) {
        val b = bm
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.MusicNote, null, Modifier.size(size * .6f), tint = Color.White.copy(alpha = .7f))
    }
}

@Composable
private fun LikeButton() {
    Spotify.version
    val liked = Spotify.liked == true
    val pop = remember { Animatable(1f) }
    LaunchedEffect(liked) { if (liked && !S.low && !E.reduceMotion()) { pop.snapTo(.6f); pop.animateTo(1f, spring(.35f, Spring.StiffnessMedium)) } }
    // the icon's edge lines up with the title's right edge (the touch area reaches past it)
    val ok = Spotify.meta?.ep == false
    Box(Modifier.offset(x = 12.dp).size(48.dp).clip(CircleShape).quickClick(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, ok, androidx.compose.material3.ripple()) { E.haptic(); Spotify.toggleLike() }
        .semantics { contentDescription = if (liked) "Remove from Liked Songs" else "Save to Liked Songs" }, contentAlignment = Alignment.Center) {
        Icon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, Modifier.size(28.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
            tint = (if (liked) Color(0xFF1ED760) else Color.White).let { if (ok) it else it.copy(alpha = .38f) })
    }
}

/** Shuffle, previous, play / pause (its shape morphs), next, repeat. */
@Composable
private fun Transport(big: Boolean, mid: Boolean = false) {
    Spotify.version
    val sp = E.src == "spotify"
    // Stable transport geometry in every player layout.
    // a music app's own shuffle and repeat (the Spotify app's too, since 0.57.0: all local), as it publishes them, its icons
    // showing whether they're on
    val customs = if (E.src == "media") remember(E.mediaVer.intValue, MediaApps.title) { MediaApps.customs() } else emptyList()
    val shuf = customs.firstOrNull { it.kind == "shuffle" }; val rep = customs.firstOrNull { it.kind == "repeat" }
    Row(Modifier.fillMaxWidth().layout { measurable, constraints ->
        // Fit the whole transport uniformly on narrow landscape covers; never squeeze only the final button.
        val width = maxOf(constraints.maxWidth, 300.dp.roundToPx())
        val child = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        val scale = constraints.maxWidth.toFloat() / width
        layout(constraints.maxWidth, (child.height * scale).roundToInt()) {
            child.placeWithLayer(0, 0) { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f) }
        }
    }.padding(vertical = if (big) 6.dp else 0.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        if (sp) CtlIcon(Icons.Rounded.Shuffle, "Shuffle", size = 40.dp, enabled = Spotify.spState != null && "toggling_shuffle" !in Spotify.disallows, on = Spotify.shuffle, dot = true) { Spotify.toggleShuffle() }
        else if (shuf != null) CustomIcon(shuf, 40.dp)
        else CtlIcon(if (Local.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, if (Local.muted) "Unmute" else "Mute", enabled = E.src == "file") { Local.muted = !Local.muted }
        // Spicy Lyrics Mobile's transport (0.58.0, the owner's pick): its glyphs, skips 52 dp wide, play / pause 9.25/12 of that,
        // no round button; held they shrink to .9, let go they bounce
        val skipW = 52.dp
        SpicyGlyph(SpicyGlyphs.skip, skipW, "Previous", E.src != "none", mirror = true, nudge = -1) { E.prev() }
        SpicyPlay(skipW * (9.25f / 12f))
        SpicyGlyph(SpicyGlyphs.skip, skipW, "Next", E.canNext(), nudge = 1) { E.next() }
        if (sp) {
            val r = Spotify.repeat
            CtlIcon(if (r == "track") Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat: " + when (r) { "context" -> "all"; "track" -> "this song"; else -> "off" },
                size = 32.dp, enabled = Spotify.spState != null, on = r != "off", dot = true) { Spotify.cycleRepeat() }
        } else if (rep != null) CustomIcon(rep, 32.dp) else Box(Modifier.size(48.dp))
    }
}

/** One of a music app's own buttons, with its own icon (white), pressed through its player. */
@Composable
private fun CustomIcon(c: io.github.bozkow.vibevisualizer.spotify.SessionFollower.Custom, size: Dp = 24.dp) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(Modifier.size(maxOf(48.dp, size + 16.dp)).pressScale(src, .86f).clip(CircleShape)
        .quickClick(src, true, androidx.compose.material3.ripple()) { E.haptic(); MediaApps.custom(c.action); E.poke() }
        .semantics { contentDescription = c.name.ifEmpty { c.kind } }, contentAlignment = Alignment.Center) {
        val d = c.icon
        if (d != null) {
            val bm = remember(d) { runCatching {
                val b = android.graphics.Bitmap.createBitmap(72, 72, android.graphics.Bitmap.Config.ARGB_8888)
                val c0 = android.graphics.Canvas(b); val old = d.bounds; d.setBounds(0, 0, 72, 72); d.draw(c0); d.bounds = old
                b.asImageBitmap() }.getOrNull() }
            if (bm != null) Image(bm, null, Modifier.size(size), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.White))
        } else Text(c.name.take(2), fontSize = 12.sp, color = Color.White)
    }
}

/** The heart, as the music app gives it (the Spotify app's "add to Liked Songs"): its own icon says whether the song is in. */
@Composable
private fun MediaLikeButton() {
    val c = remember(E.mediaVer.intValue, MediaApps.title) { MediaApps.customs() }.firstOrNull { it.kind == "like" } ?: return
    CustomIcon(c, 22.dp)
}

private val LocalBarCapsule = androidx.compose.runtime.staticCompositionLocalOf { false }

/** The music app's bottom row: four picked buttons and additional language toggles, with Settings
 *  always last (Settings → Player screen → Buttons under the controls). */
@Composable
private fun BottomBar(big: Boolean = true, mid: Boolean = false, lyricsToggles: Boolean = false) {
    val picks = playerBarChoices((1..4).map { S.str("aBar$it") }, S.lyrics)
    val first = if (!S.lyrics || !lyricsToggles) emptyList() else listOfNotNull("tr".takeIf { Lyr.needTr && "tr" !in picks }, "rom".takeIf { Lyr.needRom && "rom" !in picks })
    val count = picks.size + first.size + 1
    BoxWithConstraints(Modifier.fillMaxWidth().then(if (count > 5 && lyricsToggles) Modifier.bleedX(16.dp) else Modifier)
        .padding(top = if (E.wide) 6.dp else 16.dp, bottom = if (E.wide) 4.dp else 12.dp)) {
    val inset = 6.dp
    val gap = if (count > 5) 0.dp else 6.dp
    val d = minOf(48.dp, (maxWidth - inset * 2 - gap * (count - 1)) / count,
        (maxHeight - 16.dp).coerceAtLeast(0.dp))
    val shape = RoundedCornerShape(50)
    androidx.compose.runtime.CompositionLocalProvider(LocalBarCapsule provides true) {
    Row(Modifier.align(Alignment.Center).clip(shape).liquidFrost(radius = d / 2 + inset).drawBehind { glassBody(0f) }
        .border(1.dp, GlassRim, shape).padding(horizontal = inset, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
        for (k in first + picks) BarButton(k, d)
        BarIcon(Icons.Rounded.Settings, "Settings", false, d) { E.openSettings() }
    }
    }
    }
}

/** One of the bottom row's buttons you pick (the keys of BAR_CHOICES in Settings). */
@Composable
private fun BarButton(k: String, d: Dp) {
    if (!S.lyrics && k in LYRICS_BAR_ACTIONS) return
    val sp = E.src == "spotify"
    when (k) {
        "where" -> if (sp) BarIcon(Icons.Rounded.Cast, Spotify.device?.let { "Playing on ${it.name}" } ?: "Choose where Spotify plays", false, d) { E.openSheet("devices") }
            else BarIcon(Icons.Rounded.GraphicEq, "What the bars hear", false, d) { E.openSheet("audio") }
        "audio" -> BarIcon(Icons.Rounded.GraphicEq, "What the bars hear", false, d) { E.openSheet("audio") }
        "bars" -> if (S.lyrics) BarIcon(VIcons.bars, "The bars", S.view == "both", d) { S.set("view", if (S.view == "both") "lyrics" else "both") }
            else BarIcon(VIcons.bars, "Visualizer settings", false, d) { E.openSettings(); E.settingsPage = "viz" }
        "timing" -> BarIcon(Icons.Rounded.Timer, "Lyrics timing", false, d) { E.openSheet("timing") }
        "tr" -> BarIcon(VIcons.translate, "Translate lyrics", S.tr, d) { toggleTr() }
        "rom" -> BarIcon(null, "Romanize lyrics", S.romMode != "off", d, text = "あa") { toggleRom() }
        "canvas" -> BarIcon(Icons.Rounded.Movie, "Canvas", S.canvasOn, d) { S.set("canvasOn", !S.canvasOn) }
        "like" -> if (E.src == "media") {
            // the music app's own heart (the Spotify app's, all local since 0.57.0)
            val c = remember(E.mediaVer.intValue, MediaApps.title) { MediaApps.customs() }.firstOrNull { it.kind == "like" }
            BarIcon(if (c?.name?.contains("remove", true) == true) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, c?.name?.ifEmpty { null } ?: "Like", false, d, enabled = c != null) { c?.let { MediaApps.custom(it.action); E.poke() } }
        } else {
            Spotify.version
            val liked = sp && Spotify.liked == true
            BarIcon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (liked) "Remove from Liked Songs" else "Save to Liked Songs", liked, d,
                enabled = sp && Spotify.meta?.ep == false) { Spotify.toggleLike() }
        }
        "addlyr" -> BarIcon(Icons.AutoMirrored.Rounded.NoteAdd, "Add a lyrics file for this song", false, d) { FilePicker.lyrics?.invoke(true) }
        "songs" -> BarIcon(Icons.Rounded.LibraryMusic, "Play songs from your phone", false, d) { FilePicker.pickAudio() }
        "again" -> BarIcon(Icons.Rounded.YoutubeSearchedFor, "Look up the lyrics again", false, d) { Lyr.clearSong() }
        "rotate" -> {
            // tap: turned on its side (or back upright), and it stays so whatever the phone's tilt; hold: follows the phone again
            val act = androidx.activity.compose.LocalActivity.current
            val side = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            BarIcon(Icons.Rounded.ScreenRotation, if (rotLock) "Rotate the screen (hold: follow the phone)" else "Rotate the screen", rotLock, d,
                onLongClick = { act?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED; rotLock = false }) {
                act?.requestedOrientation = if (side) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                rotLock = act != null
            }
        }
        "none" -> Spacer(Modifier.size(d))
        else -> BarIcon(VIcons.resync, "Resync the lyrics", false, d) { Lyr.resync() }
    }
}

/** The rotate button turned the screen and holds it there (until it's held, or the app starts again). */
private var rotLock by mutableStateOf(false)

/** A round outlined button (filled softly while it's the screen you're on). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun BarIcon(icon: ImageVector?, desc: String, on: Boolean, d: Dp = 54.dp, text: String? = null, enabled: Boolean = true, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val grouped = LocalBarCapsule.current
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val k by animateFloatAsState(if (on) 1f else 0f, tween(260), label = "baron")   // the highlight fades between screens
    val a by animateFloatAsState(if (enabled) 1f else .4f, tween(220), label = "barok")
    // on: filled white with a dark icon, as the translate and romanize buttons, so on and off can't be mistaken
    val fg = androidx.compose.ui.graphics.lerp(Color.White, Color(0xFF111116), k)
    // off: the glass (0.55.0: the cover's colour, a sheen and a rim that catches the light, over the frost behind it)
    // (Liquid glass, the experiment: what's behind through a lens, clear)
    Box(Modifier.size(d).alpha(a).pressScale(src).clip(CircleShape)
        .then(if (grouped) Modifier else Modifier.liquidFrost().drawBehind { glassBody(0f, 1f - k) })
        .background(Color.White.copy(alpha = .9f * k))
        .then(if (grouped) Modifier else Modifier.border(1.dp, GlassRim, CircleShape))
        .quickClick(src, enabled, androidx.compose.material3.ripple(), onHold = onLongClick?.let { h -> { E.haptic(); h() } }) { E.haptic(); onClick() }
        .semantics { contentDescription = desc; selected = on }, contentAlignment = Alignment.Center) {
        if (icon != null) Icon(icon, null, Modifier.size(if (grouped) minOf(24.dp, d * .55f) else d * .42f), tint = fg)
        else Text(text ?: "", fontSize = (if (grouped) 17f else d.value * .3f).sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

@Composable
private fun CtlIcon(icon: ImageVector, desc: String, size: Dp = 24.dp, enabled: Boolean = true, on: Boolean = false, nudge: Int = 0, dot: Boolean = false, onClick: () -> Unit) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val tint by androidx.compose.animation.animateColorAsState(if (on) MaterialThemeAccent() else Color.White, tween(220), label = "ctlon")   // shuffle / repeat light up softly
    // [dot]: a toggle (shuffle, repeat) has a small dot under it while it's on, popping in and shrinking away
    val dk by animateFloatAsState(if (dot && on) 1f else 0f, if (Pop.calm) tween(0) else spring(.5f, Spring.StiffnessMedium), label = "ctldot")
    // previous / next ([nudge] -1 / 1): the arrows slide out the way you skip, fading, and spring back in from the other side
    val k = remember { Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // (a round button as IconButton is, but only a quick tap counts: quickClick)
    Box(Modifier.size(maxOf(48.dp, size + 16.dp)).pressScale(src, .86f).clip(CircleShape)
        .quickClick(src, enabled, androidx.compose.material3.ripple()) {
            E.haptic(); onClick()
            if (nudge != 0 && !Pop.calm) scope.launch { k.snapTo(0f); k.animateTo(1f, tween(130, easing = androidx.compose.animation.core.FastOutLinearInEasing)); k.snapTo(-1f); k.animateTo(0f, spring(.62f, 520f)) }
        }
        .semantics { contentDescription = desc; if (dot) selected = on }, contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size).graphicsLayer { val x = k.value; translationX = x * nudge * size.toPx() * .38f; alpha = 1f - kotlin.math.abs(x) * .9f }
            .drawWithContent { drawContent(); if (dk > .01f) drawCircle(tint, 2.2.dp.toPx() * dk.coerceAtMost(1.2f), Offset(this.size.width / 2, this.size.height + 5.dp.toPx()), alpha = dk.coerceIn(0f, 1f)) }, tint = if (enabled) tint else Color.White.copy(alpha = .3f))
    }
}

/** Spicy Lyrics Mobile's transport glyphs (its LyricsControls.kt SpicyIcons, AGPL-3.0). */
private object SpicyGlyphs {
    private fun icon(w: Float, h: Float, d: String) = ImageVector.Builder(defaultWidth = w.dp, defaultHeight = h.dp, viewportWidth = w, viewportHeight = h)
        .addPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString(d).toNodes(), fill = androidx.compose.ui.graphics.SolidColor(Color.White)).build()
    val skip = icon(35f, 20f, "M 19.467 19.905 C 20.008 19.905 20.463 19.746 21.005 19.426 L 33.61 12.023 C 34.533 11.482 35 10.817 35 9.993 C 35 9.158 34.545 8.53 33.61 7.977 L 21.005 0.574 C 20.463 0.254 19.998 0.094 19.456 0.094 C 18.374 0.094 17.475 0.917 17.475 2.418 L 17.475 9.49 C 17.315 8.898 16.873 8.408 16.135 7.977 L 3.529 0.574 C 3 0.254 2.533 0.094 1.993 0.094 C 0.911 0.094 0 0.917 0 2.418 L 0 17.582 C 0 19.083 0.91 19.906 1.993 19.906 C 2.533 19.906 3 19.746 3.529 19.426 L 16.135 12.023 C 16.861 11.593 17.315 11.088 17.475 10.485 L 17.475 17.582 C 17.475 19.083 18.386 19.906 19.467 19.906 L 19.467 19.905 Z")
    val play = icon(18f, 20f, "M 1.558 20 C 2.006 20 2.381 19.838 2.874 19.561 L 16.622 11.572 C 17.527 11.053 17.894 10.65 17.894 9.997 C 17.894 9.35 17.527 8.948 16.622 8.419 L 2.874 0.439 C 2.381 0.153 2.006 0 1.558 0 C 0.706 0 0.106 0.654 0.106 1.694 L 0.106 18.298 C 0.106 19.346 0.706 20 1.558 20 L 1.558 20 Z")
    val pause = icon(15f, 20f, "M 4.427 19.963 C 5.513 19.963 6.06 19.416 6.06 18.33 L 6.06 1.66 C 6.06 0.545 5.513 0.037 4.427 0.037 L 1.633 0.037 C 0.548 0.037 0 0.575 0 1.66 L 0 18.331 C -0.009 19.416 0.538 19.963 1.633 19.963 L 4.427 19.963 Z M 13.377 19.963 C 14.462 19.963 15 19.416 15 18.33 L 15 1.66 C 15 0.545 14.462 0.037 13.376 0.037 L 10.573 0.037 C 9.487 0.037 8.949 0.575 8.949 1.66 L 8.949 18.331 C 8.949 19.416 9.487 19.963 10.573 19.963 L 13.376 19.963 L 13.377 19.963 Z")
}

/** One of Spicy Lyrics Mobile's transport glyphs, [width] wide (its height by its shape), a 48 dp touch at least: held it
 *  shrinks to .9, let go it bounces back (its PressableGlyph); a skip slides out the way it goes and springs back in. */
@Composable
private fun SpicyGlyph(v: ImageVector, width: Dp, desc: String, enabled: Boolean, mirror: Boolean = false, nudge: Int = 0, onClick: () -> Unit) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val k = remember { Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val h = width * (v.viewportHeight / v.viewportWidth)
    Box(Modifier.size(60.dp, 76.dp).pressScale(src, .9f)
        .quickClick(src, enabled, null) {
            E.haptic(); onClick()
            if (nudge != 0 && !Pop.calm) scope.launch { k.snapTo(0f); k.animateTo(1f, tween(130, easing = androidx.compose.animation.core.FastOutLinearInEasing)); k.snapTo(-1f); k.animateTo(0f, spring(.62f, 520f)) }
        }
        .semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Icon(v, null, Modifier.size(width, h).graphicsLayer { scaleX = if (mirror) -1f else 1f; val x = k.value; translationX = x * nudge * width.toPx() * .3f; alpha = 1f - kotlin.math.abs(x) * .9f },
            tint = if (enabled) Color.White else Color.White.copy(alpha = .3f))
    }
}

/** Play / pause as Spicy Lyrics Mobile draws it: the glyph alone, the two swapping with a quick scale and fade. */
@Composable
private fun SpicyPlay(width: Dp) {
    val playing = E.playingState
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val h = width * (20f / 15f)
    Box(Modifier.size(76.dp).pressScale(src, .9f)
        .quickClick(src, true, null) { E.haptic(); E.toggle() }
        .semantics { contentDescription = if (playing) "Pause" else "Play" }, contentAlignment = Alignment.Center) {
        // (the swap your round button had: a quarter turn, a springy scale and a fade; the owner: "not 1:1 like Mobile")
        AnimatedContent(playing, transitionSpec = {
            (if (Pop.calm) fadeIn(tween(120)) togetherWith fadeOut(tween(100))
            else (fadeIn(tween(140)) + scaleIn(spring(.55f, 500f), initialScale = .45f)) togetherWith (fadeOut(tween(110)) + scaleOut(tween(150), targetScale = .45f)))
                .using(SizeTransform(clip = false))
        }, modifier = Modifier.size(76.dp), contentAlignment = Alignment.Center, label = "spicyplay") { p ->
            val turn by transition.animateFloat(transitionSpec = { spring(.6f, 420f) }, label = "playturn") { st ->
                if (Pop.calm) 0f else when (st) { androidx.compose.animation.EnterExitState.PreEnter -> -90f; androidx.compose.animation.EnterExitState.PostExit -> 90f; else -> 0f }
            }
            val v = if (p) SpicyGlyphs.pause else SpicyGlyphs.play
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(v, null, Modifier.size(width * (v.viewportWidth / 15f), h).graphicsLayer { rotationZ = turn }, tint = Color.White)
            }
        }
    }
}

@Composable private fun MaterialThemeAccent() = androidx.compose.material3.MaterialTheme.colorScheme.primary

/** Play / pause: big and round; while music plays it morphs into a soft cookie shape (Material 3 Expressive). */
@Composable
private fun PlayButton(size: Dp) {
    val playing = E.playingState
    val pop = remember { Animatable(1f) }
    LaunchedEffect(playing) { if (!S.low && !E.reduceMotion()) { pop.snapTo(.86f); pop.animateTo(1f, spring(.45f, Spring.StiffnessMedium)) } }
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(Modifier.size(size).pressScale(src, .88f).clip(CircleShape).quickClick(src, indication = androidx.compose.material3.ripple()) { E.haptic(); E.toggle() }.semantics { contentDescription = if (playing) "Pause" else "Play" }, contentAlignment = Alignment.Center) {
        // play and pause swap with a quick scale and fade
        // play and pause swap with a quarter turn, a springy scale and a fade
        AnimatedContent(playing, transitionSpec = {
            if (Pop.calm) fadeIn(tween(120)) togetherWith fadeOut(tween(100))
            else (fadeIn(tween(140)) + scaleIn(spring(.55f, 500f), initialScale = .45f)) togetherWith (fadeOut(tween(110)) + scaleOut(tween(150), targetScale = .45f))
        }, label = "playicon") { p ->
            val turn by transition.animateFloat(transitionSpec = { spring(.6f, 420f) }, label = "playturn") { st ->
                if (Pop.calm) 0f else when (st) { androidx.compose.animation.EnterExitState.PreEnter -> -90f; androidx.compose.animation.EnterExitState.PostExit -> 90f; else -> 0f }
            }
            Icon(if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, Modifier.size(size).graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = turn }, tint = Color.White)
        }
    }
}

/** The seek bar: a wave while music plays (as Android's own media controls), the time it would jump to while dragging. */
@Composable
private fun SeekRow(inline: Boolean = false) {
    var drag by remember { mutableStateOf<Float?>(null) }
    // where the song is, worked out as the bar draws, on the app's own frames (E.drawTick): smooth, and never a frame of its
    // own (its 260 ms glide towards a target that moved every 240 ms never ended, and kept the app drawing at 120 Hz)   // under Settings' blur it steps (a glide re-blurs the screen every frame)
    // read by the bar as it draws: the glide repaints the bar alone instead of rebuilding this whole row every frame
    // (it follows the frames only while the music plays: paused it isn't drawn again, 0.58.1)
    val frac = { drag ?: if (E.seeking) E.seekFrac else { if (E.playingState) E.drawTick.longValue else E.timeText; val d = E.curDur(); if (d > 0) (E.curTime() / d).toFloat().coerceIn(0f, 1f) else 0f } }
    val d0 = drag   // while dragging, the times and the bubble follow the finger
    E.timeText   // the row itself is rebuilt with the time ticker (once a second or so): the times and a new song's length
    val dur = E.curDur()
    val thick = when (S.str("aSeek")) { "thin" -> 6.dp; "thick" -> 18.dp; else -> 12.dp }   // Settings → Player screen → Seek bar (your own again since 0.58.1)
    // Scrub preview (Experiments): while you drag, a bubble above your finger with the time you'd jump to, and the
    // times say the same; off, they show where the song really is until you let go
    val scrub = S.b("xScrub")
    // frosted: it lies right on the cover, the video or the lyrics
    var at by remember { mutableStateOf(Offset.Zero) }
    val paintFrost = if (LocalFrost.current) frostPainter() else null
    val under: (androidx.compose.ui.graphics.drawscope.DrawScope.(Offset) -> Unit)? = if (paintFrost != null) ({ offset -> paintFrost(this, at + offset) }) else null
    val bar = @Composable { m: Modifier ->
        Box(m) {
            ThickSeek(frac, thick = thick, onDrag = { f -> drag = f; E.seekDrag(true) }, onDone = { f -> if (drag == null) E.seekDrag(true); drag = null; E.seekFraction(f); E.seekDrag(false) }, enabled = E.src != "none" && dur > 0, under = under, modifier = Modifier.quietTouch().then(if (under != null) Modifier.onGloballyPositioned { at = it.positionInWindow() } else Modifier))
            if (scrub) ScrubTip(d0 != null, d0 ?: 0f, fmtTime((d0 ?: 0f) * dur))
        }
    }
    // the time moves on with the app's time ticker (a few times a second), not every frame
    val now = @Composable { Text(fmtTime(if (d0 != null && scrub) d0 * dur else E.curTime()), fontSize = 14.sp, color = if (d0 != null && scrub) Color.White else dim, fontWeight = FontWeight.Medium) }
    val end = @Composable { Text(if (d0 != null && scrub) "-" + fmtTime(dur - d0 * dur) else fmtTime(dur), fontSize = 14.sp, color = dim, fontWeight = FontWeight.Medium) }
    // inline: the times on either side of the bar (under a cover in landscape)
    if (inline) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { now(); Spacer(Modifier.width(12.dp)); bar(Modifier.weight(1f)); Spacer(Modifier.width(12.dp)); end() }
    else Column(Modifier.fillMaxWidth()) {
        bar(Modifier)
        Row(Modifier.fillMaxWidth()) { now(); Spacer(Modifier.weight(1f)); end() }
    }
}

/** Scrub preview (Spicy Lyrics 6.4.50): while a bar is dragged, a small bubble above the finger with what letting go
 *  would set (the time on the seek bar, the level on the volume), kept inside the bar's width. Takes no room. */
@Composable
private fun ScrubTip(show: Boolean, f: Float, text: String, inset: Dp = 0.dp) {
    val k by animateFloatAsState(if (show) 1f else 0f, tween(if (show) 140 else 220), label = "scrubtip")
    val last = remember { object { var f = 0f; var t = "" } }
    if (show) { last.f = f; last.t = text }
    if (k <= 0f) return
    Box(Modifier.fillMaxWidth().layout { m, c ->
        val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
        layout(c.maxWidth, 0) {
            val ins = inset.roundToPx(); val track = (c.maxWidth - 2 * ins).coerceAtLeast(1)
            val x = (ins + last.f * track - p.width / 2f).roundToInt().coerceIn(0, maxOf(0, c.maxWidth - p.width))
            p.place(x, -p.height - 4.dp.roundToPx())
        }
    }) {
        Text(last.t, Modifier.graphicsLayer { alpha = k; val s = .8f + .2f * k; scaleX = s; scaleY = s; transformOrigin = TransformOrigin(.5f, 1f); translationY = (1 - k) * 6.dp.toPx() }
            .clip(RoundedCornerShape(10.dp)).background(Color.White).padding(horizontal = 10.dp, vertical = 4.dp),
            color = Color(0xFF111116), fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun VolumeRow() {
    val sp = E.src == "spotify"
    val dev = Spotify.device
    val canVol = !sp || (dev != null && dev.supportsVolume && dev.volume != null)
    val v = if (sp) (dev?.volume ?: 0) else S.i("volume")
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val dragged by src.collectIsDraggedAsState(); val pressed by src.collectIsPressedAsState()
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, Modifier.size(20.dp), tint = Color.White.copy(alpha = if (canVol) .7f else .3f))
        Box(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Slider(value = v / 100f, onValueChange = { f -> val x = (f * 100).toInt(); if (sp) Spotify.setVolume(x) else S.set("volume", x); E.poke() }, enabled = canVol, interactionSource = src,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = if (sp) "Spotify volume" else "Volume" },
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = .22f), disabledInactiveTrackColor = Color.White.copy(alpha = .1f)))
            if (S.b("xScrub")) ScrubTip(canVol && (dragged || pressed), v / 100f, "$v%", inset = 10.dp)   // the level it sets
        }
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(20.dp), tint = Color.White.copy(alpha = if (canVol) .7f else .3f))
    }
}

@Composable
private fun LyricsCredits() {
    val c = Lyr.credit
    // in the corner, unless Refined credits are under the lyrics; in Focus mode those only come at the end, so the corner
    // ones show until then (where the lyrics are from is always on screen)
    val show = c != null && Lyr.lines > 0 && (S.credPos == "corner" || !S.b("xRefCred"))
    AnimatedVisibility(show, enter = fadeIn(tween(600)), exit = fadeOut()) {
        if (c != null) CornerCredits(c, Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp), alignEnd = S.credPos == "lyrics" && S.b("lcredLast") && Lyr.L.lastOrNull { !it.dots }?.opp == true)
    }
}

/* ================= cover and Canvas ================= */

/** While a Canvas plays, the cover glides to a smaller size in the middle, so more of the Canvas shows (as the web app's
 *  cover shrinks to the middle); it grows back when there's none. Drawn smaller, not laid out again, so nothing jumps. */
@Composable
private fun Modifier.canvasShrink(): Modifier {
    val k by animateFloatAsState(if (CanvasVideo.cvmode && S.b("cvShrink")) .56f else 1f, if (S.low || E.reduceMotion()) tween(0) else spring(.85f, Spring.StiffnessVeryLow), label = "cvcover")
    return graphicsLayer { scaleX = k; scaleY = k }
}

/** The cover, in its frame (the Canvas plays behind the player, not in here). */
@Composable
fun CoverArt(modifier: Modifier, corner: Dp, small: Boolean = false, tall: Boolean = false, motion: Boolean = !small) {
    val shape = RoundedCornerShape(corner * (S.i("aCoverR").coerceIn(0, 40) / 22f))   // Settings → Player screen → Cover corners (22: as designed)
    Box(modifier.then(if (small) Modifier else Modifier.shadow(24.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)).clip(shape).background(Color.White.copy(alpha = .08f))
        .then(if (S.b("aCoverLine")) Modifier.border(1.dp, Color.White.copy(alpha = .22f), shape) else Modifier)) {   // Settings → Player screen → Cover outline
        Cover(Modifier.fillMaxSize())
        if (motion) MotionCoverLayer(tall)   // ([motion]: Apple Music's animated cover over it, also in the song at the top of the Lyrics screen)
        WinterCoverFrost()
    }
}

/** Over the still cover: the album's animated cover from Apple Music, where it has one (it fades in on its first frame;
 *  none, or it fails, and the still cover is simply what shows). Canvas can play behind it. [tall]: a
 *  cover that grows taller for Apple's tall (3:4) stream, where the record has one (Spicy Lyrics Mobile 0.19.0). */
@Composable
private fun MotionCoverLayer(tall: Boolean = false) {
    val on = motionCoverOn()
    val artist = E.artist; val album = E.album; val title = E.title
    val url by produceState<String?>(null, on, artist, album, title, tall) {
        value = null; if (on) value = if (tall) AnimatedCover.findTall(artist, album, title) else AnimatedCover.find(artist, album, title)
    }
    val u = url ?: return
    val a by animateFloatAsState(if (AnimatedCover.ready) 1f else 0f, tween(600), label = "motioncover")
    AndroidView({ ctx -> TextureView(ctx) }, Modifier.fillMaxSize().graphicsLayer { alpha = a }, update = { AnimatedCover.attach(it, u) }, onRelease = { AnimatedCover.detach(it) })
}

private fun motionCoverOn() = S.b("aMotionCover") && !S.low && !E.dj && E.src != "none" && E.title != "Nothing playing"

/** How wide the upright big cover is for its height: 1 (square), or Apple's tall shape while its tall stream plays. */
@Composable
private fun bigCoverShape(): Float {
    val tall = motionCoverOn() && AnimatedCover.ready && AnimatedCover.aspect < .9f
    val k by animateFloatAsState(if (tall) AnimatedCover.aspect.coerceIn(.6f, 1f) else 1f,
        if (S.low || E.reduceMotion()) tween(0) else spring(.85f, Spring.StiffnessLow), label = "tallcover")
    return k
}

/** Artwork swaps within one fixed frame; only intentional layout travel moves the cover. */
@Composable
fun Cover(modifier: Modifier = Modifier) {
    val ver = Visuals.coverVer
    var cur by remember { mutableStateOf(Visuals.cover) }
    var prev by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val k = remember { Animatable(1f) }
    val calm = S.low || E.reduceMotion() || Visuals.quietVer == ver
    LaunchedEffect(ver) {
        val next = Visuals.cover
        if (next === cur) return@LaunchedEffect
        if (calm || next == null || cur == null) {
            prev = null; cur = next; k.snapTo(1f)
        } else {
            prev = if (k.value < .5f) prev ?: cur else cur
            cur = next
            k.snapTo(0f)
            k.animateTo(1f, tween(io.github.bozkow.vibevisualizer.engine.PlayerTransitions.PRIMARY_MS, easing = FastOutSlowInEasing))
            prev = null
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (cur == null && prev == null) Icon(VIcons.bars, null, Modifier.fillMaxSize(.36f), tint = Color.White.copy(alpha = .35f))
        prev?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.High) }
        cur?.let { Image(it.asImageBitmap(), "Album cover", Modifier.fillMaxSize().graphicsLayer { alpha = if (prev == null) 1f else k.value }, contentScale = ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.High) }
    }
}

/** Every song's screen as one with a Canvas (the owner's wish): over the background without one, the blurred Canvas's grade. On a
 *  phone on its side, as the stage's backdrop there: flat, brightness .65 at the default slider. A colour you picked stays as it is. */
@Composable
private fun ScreenGrade(wide: Boolean, stage: Boolean) {
    val behindLyrics = !wide && E.screen == "lyrics" && Lyr.lines > 0 && !lyricBreakCover()
    val dark = true
    // as much of the shade as the Canvas's, which is part of its video: faint behind the lyrics
    val shade = if (!dark || wide) 0f else if (behindLyrics) S.i("cvLyrA").coerceIn(0, 80) / 100f else 1f
    val top = TopArea.bottom + with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.toPx() }
    val k by animateFloatAsState(if (CanvasVideo.cvlive || S.bgStyle == "color") 0f else 1f, tween(800), label = "grade")
    androidx.compose.runtime.SideEffect { Frost.gradeTop = top; Frost.gradeShade = shade }
    Canvas(Modifier.fillMaxSize().onSizeChanged { Frost.gradeW = it.width.toFloat(); Frost.gradeH = it.height.toFloat() }) {
        if (k <= 0f) return@Canvas
        if (stage) drawRect(Color.Black.copy(alpha = (1f - .65f * S.bri / 70f / Visuals.bgBri().toFloat()).coerceIn(0f, 1f) * k))
        else screenGrade(size.width, size.height, top, shade, k)
    }
}

/** The Canvas is the background: the video fills the screen behind the player and fades into the blurred Canvas toward
 *  the bottom, so the controls stay readable. Behind the lyrics it's dimmed right down, so the words stay sharp. On a
 *  wide screen it fills the left side and fades out to the right, as in the web app. The view is there from the start:
 *  the video's first frame (which reveals it) can only be drawn into one. */
@Composable
private fun CanvasBackdrop(wide: Boolean, centred: Boolean, stage: LandscapeStage? = null, stageStart: Dp = 0.dp) {
    val behindLyrics = !wide && E.screen == "lyrics" && Lyr.lines > 0 && !lyricBreakCover()
    val a by animateFloatAsState(if (!CanvasVideo.cvmode) 0f else if (behindLyrics) S.i("cvLyrA").coerceIn(0, 80) / 100f else 1f, if (stage != null) tween(900, easing = androidx.compose.animation.core.CubicBezierEasing(.23f, 1f, .32f, 1f)) else tween(800), label = "canvas")
    // Spicy Lyrics' stage: a veil that deepens while the controls show
    val ctl by animateFloatAsState(if (E.uiHidden) 0f else 1f, if (S.low) tween(0) else tween(300), label = "cvctl")
    // side by side without lyrics, the video glides to the middle and fades out on both sides (moved, not laid out
    // again: the video's crop is set for its size)
    val c by animateFloatAsState(if (centred) 1f else 0f, if (S.low || E.reduceMotion()) tween(0) else tween(700, easing = FastOutSlowInEasing), label = "cvcentre")
    // The Canvas is automatically soft only when lyrics exist. Controls keep their own material;
    // there is no separate control-region blur or competing stored Canvas blur mode.
    val dark = true
    val d = androidx.compose.ui.platform.LocalDensity.current
    val topPx = TopArea.bottom; val rampPx = with(d) { 28.dp.toPx() }
    val topK = 1f
    val view = androidx.compose.ui.platform.LocalView.current
    // Compose insets can be consumed or hidden with the status bar. Keep the physical cutout bounds.
    val composeCutoutTop = WindowInsets.displayCutout.getTop(d)
    val cameraBounds = rememberCameraCutout()
    val cutoutHeight = maxOf(composeCutoutTop, cameraBounds?.bottom ?: 0).toFloat()
    val centredCutout = cameraBounds != null
    val cameraFadeEnd = if (S.b("cvCameraSoft") && !wide && !lyricsCanvasBlur() && !S.low && centredCutout && cutoutHeight > 0f)
        cutoutHeight + with(d) { 32.dp.toPx() } else 0f

    // the video, recorded as it's drawn, so the background can draw it again blurred (on the GPU, see CanvasBlur)
    val vid = rememberGraphicsLayer()
    var vidSize by remember { mutableStateOf(IntSize.Zero) }
    val alreadyBlurred = lyricsCanvasBlur()
    val fullBlur = alreadyBlurred
    val fullBlurMix by animateFloatAsState(if (fullBlur) 1f else 0f, tween(if (Pop.calm) 0 else 260), label = "canvasSceneBlur")
    Box(Modifier.fillMaxSize().liveCanvasFrost(!S.low, alreadyBlurred, reduced = fullBlur && fullBlurMix >= .999f)) {
    CanvasBlur(vid, { vidSize }, wide, stage != null)
    // on its side the sharp video first blurs where it is, then fades into the blurred background (straight from sharp to the
    // blurred copy, which sits elsewhere, the two showed as an edge)
    val stageW = stage?.let { stageStart + it.width.dp }; val featherPx = stage?.let { with(d) { it.feather.dp.toPx() } } ?: 0f
    // (.75: translucent, so the blurred backdrop carries through the video and the two read as one surface; Low performance mode has
    // no such backdrop, and it was the cover's colours that came through)
    Box((if (stageW != null) Modifier.fillMaxHeight().width(stageW) else if (wide) Modifier.fillMaxHeight().fillMaxWidth(.56f) else Modifier.fillMaxSize()).alpha(maxOf(a, .01f) * (if (stage != null && !S.low) .75f else 1f))
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; if (wide) translationX = size.width * (.22f / .56f) * c }.drawWithContent {
            drawContent()
            // as dark at the top (behind the status bar and the top bar) as behind the controls at the bottom
            val tf = ((topPx + rampPx * 2) / size.height).coerceIn(.02f, .45f)
            val shade = Brush.verticalGradient(0f to Color.Black.copy(alpha = (if (cameraFadeEnd > 0f) .12f else .45f) * topK), tf to Color.Transparent, .55f to Color.Transparent, 1f to Color.Black.copy(alpha = .45f))
            if (stage != null) {
                // a black veil at 1 - b is the picture at brightness b, without a filter pass per frame; darker to the foot for the
                // dock (eased: a short straight ramp showed as a band; over .75, as all of this is); and a soft edge only toward
                // the lyrics and over the top, on eased stops: a straight ramp leaves a line where it reaches full strength
                val b = 1f - .45f * ctl
                drawRect(Color.Black.copy(alpha = 1f - .8f * (.45f + .55f * b)))
                drawRect(Brush.verticalGradient(0f to Color.Transparent, .45f to Color.Transparent, .6f to Color.Black.copy(alpha = .05f), .72f to Color.Black.copy(alpha = .15f), .84f to Color.Black.copy(alpha = .25f), 1f to Color.Black.copy(alpha = .35f)))
                val w = size.width; fun x(at: Float) = ((w - featherPx * at) / w).coerceIn(0f, 1f)
                drawRect(Brush.horizontalGradient(0f to Color.Black, x(1f) to Color.Black, x(.72f) to Color.Black.copy(alpha = .85f), x(.38f) to Color.Black.copy(alpha = .36f), x(.18f) to Color.Black.copy(alpha = .1f), 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                drawRect(Brush.verticalGradient(0f to Color.Transparent, .09f to Color.Black.copy(alpha = .28f), .18f to Color.Black), blendMode = BlendMode.DstIn)
            } else if (wide) {
                // side by side: the shade fades out with the video (drawn after the fade it stopped in a hard line at the
                // edge), over a long, eased fade into the blurred Canvas behind
                // the desktop's: darker at the top and the foot, for the text over it
                drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = .4f), .22f to Color.Transparent, .52f to Color.Transparent, 1f to Color.Black.copy(alpha = .7f)))
                // where the fade starts: the sharp video keeps most of its side (from .3 it took nearly half, the owner's complaint on
                // 0.43.0), a little later in the middle
                val s = .6f + .1f * c
                drawRect(Brush.horizontalGradient(0f to Color.Black, *Array(6) { i -> (s + (1 - s) * EASE_AT[i]) to Color.Black.copy(alpha = EASE_A[i]) }), blendMode = BlendMode.DstIn)
                // in the middle, the same fade on the left
                if (c > 0f) drawRect(Brush.horizontalGradient(*Array(6) { k -> val j = 5 - k; .3f * (1 - EASE_AT[j]) to Color.Black.copy(alpha = 1 - c * (1 - EASE_A[j])) }, 1f to Color.Black), blendMode = BlendMode.DstIn)
            } else {
                // the video softens into the blurred Canvas at the top too, as it does (longer) toward the controls
                val fade = arrayOf(0f to Color.Black.copy(alpha = 1 - .65f * topK), .08f to Color.Black.copy(alpha = 1 - .3f * topK), .2f to Color.Black, .45f to Color.Black, .58f to Color.Black.copy(alpha = .85f), .74f to Color.Black.copy(alpha = .5f), .88f to Color.Black.copy(alpha = .18f), 1f to Color.Transparent)
                if (Lyr.lines > 0) drawRect(Brush.verticalGradient(*fade), blendMode = BlendMode.DstIn)
                if (dark) drawRect(shade)

            }
        }) {
        Box(Modifier.fillMaxSize().drawWithContent {
                vid.record { this@drawWithContent.drawContent() }; drawLayer(vid)
                if (vid.size != vidSize) vidSize = vid.size
            }) { CanvasVideoView() }
    }
    if (cameraFadeEnd > 0f && !E.quiet) {
        // A tiny, ungraded video crop: softness must not inherit the backdrop's dark grade.
        val soft = rememberGraphicsLayer()
        val cameraRadius = with(d) { 10.dp.toPx() }
        val effect = remember(cameraRadius, vidSize.width) {
            android.graphics.RenderEffect.createBlurEffect(cameraRadius * 128f / vidSize.width.coerceAtLeast(1),
                cameraRadius * 128f / vidSize.width.coerceAtLeast(1), android.graphics.Shader.TileMode.CLAMP).asComposeRenderEffect()
        }
        Canvas(Modifier.fillMaxWidth().height(with(d) { cameraFadeEnd.toDp() })
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            if (vidSize.width > 0 && vidSize.height > 0) {
                val k = 128f / size.width
                soft.renderEffect = effect
                soft.record(IntSize(128, kotlin.math.ceil((size.height + cameraRadius * 3f) * k).toInt())) {
                    scale(k, k, pivot = Offset.Zero) { drawLayer(vid) }
                }
                scale(1f/k, 1f/k, pivot = Offset.Zero) { drawLayer(soft) }
                val start = (cutoutHeight/cameraFadeEnd).coerceIn(0f, .9f)
                drawRect(Brush.verticalGradient(0f to Color.Black,
                    *Array(9) { i ->
                        val t = i / 8f
                        (start + (1f-start)*t) to Color.Black.copy(alpha = 1f-t*t*(3f-2f*t))
                    }), blendMode = BlendMode.DstIn)
                // Tint after the blur mask so the feather does not attenuate the shade twice.
                drawRect(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .5f),
                    .45f to Color.Black.copy(alpha = .32f),
                    .8f to Color.Black.copy(alpha = .08f),
                    1f to Color.Transparent))
            }
        }
    }
    }
}

private val EASE_AT = floatArrayOf(0f, .214f, .429f, .629f, .814f, 1f)   // the eased fade's steps (where, how opaque)
private val EASE_A = floatArrayOf(1f, .9f, .66f, .38f, .14f, 0f)

/** A stable decoder view: sharp without lyrics, or softened once in a 96px GPU texture while lyrics show. */
@Composable
private fun CanvasVideoView() {
    val enabled = lyricsCanvasBlur()
    val blend by animateFloatAsState(if (enabled) 1f else 0f,
        tween(if (Pop.calm) 0 else 260), label = "canvasBlur")
    val raw = rememberGraphicsLayer()
    val small = rememberGraphicsLayer()
    val done = rememberGraphicsLayer()
    done.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
    // Keep the native TextureView and its crop stable. Resizing/recreating it when lyrics arrive
    // causes a missing frame and a sudden quality jump; only the shared GPU copy changes here.
    val radius = backgroundBlurRadius(S.bgblur, E.wide)
    val factor = 96f
    Box(Modifier.fillMaxSize().drawWithCache {
        val (sw, sh) = canvasTextureSize(size.width, size.height, factor.toInt())
        small.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
        onDrawWithContent {
            if (S.low || blend <= .001f) { drawContent(); return@onDrawWithContent }
            raw.record { this@onDrawWithContent.drawContent() }
            if (blend < .999f) drawLayer(raw)
            small.record(IntSize(sw, sh)) {
                scale(sw / raw.size.width.toFloat().coerceAtLeast(1f), sh / raw.size.height.toFloat().coerceAtLeast(1f), pivot = Offset.Zero) { drawLayer(raw) }
            }
            done.record(IntSize(sw, sh)) { drawLayer(small) }
            done.alpha = blend
            scale(size.width / sw, size.height / sh, pivot = Offset.Zero) { drawLayer(done) }
        }
    }) { CanvasView() }
}

/** Picture-in-picture: the Canvas behind the lyrics there too, darkened so they stay readable. */
@Composable
fun PipCanvas() {
    if (!CanvasVideo.active) return
    val a by animateFloatAsState(if (CanvasVideo.cvmode) 1f else 0f, tween(800), label = "pipcanvas")
    Box(Modifier.fillMaxSize().alpha(maxOf(a, .01f)).drawWithContent { drawContent(); drawRect(Color.Black.copy(alpha = .45f)) }) { CanvasVideoView() }
}

@Composable
private fun CanvasView() {
    // fitted again whenever its size changes: turned on its side, it kept the upright size's numbers and the video stretched
    AndroidView({ ctx -> TextureView(ctx).also { tv -> CanvasVideo.bindView(tv); tv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> coverFit(tv) } } }, Modifier.fillMaxSize(), onRelease = { CanvasVideo.unbind(it) })
}

/** A long break on the upright Lyrics screen: the cover takes the lyrics' place (not while you scroll them, nor while a
 *  Canvas plays with the cover hidden). */
private fun lyricBreakCover() = S.lyrics && Lyr.view.rest && !(Lyr.view.allsung && S.credPos == "lyrics" && S.b("xRefCred")) && !Lyr.view.lyFree
private fun restCover() = lyricBreakCover() && !(CanvasVideo.cvmode && S.b("cvNoArt"))

/** The lookup is done and found no lyrics: the cover takes their place (what's wrong, if anything, is at the top). */
private fun noLyrics() = !S.lyrics || Lyr.empty && Lyr.lines == 0

/** Side by side with no lyrics (and not the Visualizer): the song alone, in the middle. */
private fun soloWide() = noLyrics() && E.screen != "viz"

/** Under the big cover: why there are no lyrics, and the one thing to do about it. */
@Composable
private fun NoLyricsNote(modifier: Modifier = Modifier) {
    val m = Lyr.msg?.takeIf { !it.err } ?: return   // lyrics that couldn't load are an error: at the top
    // still looking: as where the lyrics go (the skeleton's label and a line the light runs along, or the spinner)
    if (m.kind == "load") return Row(modifier.padding(top = 2.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        if (S.b("xSkeleton")) {
            Text("Loading lyrics", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = .5f))
            Spacer(Modifier.width(12.dp))
            SkeletonBar(Modifier.weight(1f).height(10.dp))
        } else {
            androidx.compose.material3.LoadingIndicator(Modifier.size(24.dp), color = Color.White.copy(alpha = .7f))
            Spacer(Modifier.width(10.dp))
            Text(m.msg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    val act = m.actions.firstOrNull { it.pri } ?: m.actions.firstOrNull()
    Row(modifier.padding(top = 2.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(VIcons.lyrics, null, Modifier.size(16.dp), tint = dim)
        Spacer(Modifier.width(8.dp))
        Text(m.msg, Modifier.weight(1f, fill = false), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        act?.let { a -> TextButton(onClick = { E.haptic(); a.fn?.invoke() }) { Text(a.label, fontSize = 13.sp) } }
    }
}

/** object-fit: cover for the TextureView (Canvas videos are 9:16), and object-position 50% 40%, as Spicy Lyrics': faces sit in
 *  the upper half of most, and a centred crop cuts them off. */
private fun coverFit(tv: TextureView) {
    val vw = 720f; val vh = 1280f
    val w = tv.width.toFloat(); val h = tv.height.toFloat(); if (w <= 0 || h <= 0) return
    val s = maxOf(w / vw, h / vh); val m = Matrix(); m.setScale(vw * s / w, vh * s / h, w / 2, h * .4f); tv.setTransform(m)
}

private var lastRom = "replace"
fun toggleTr() {
    val n = io.github.bozkow.vibevisualizer.core.LANGS.find { it.first == S.trTo }?.second ?: S.trTo
    @Suppress("UNUSED_VARIABLE") val unused = n
    S.set("tr", !S.tr)
}
fun toggleRom() {
    if (S.romMode != "off") lastRom = S.romMode
    val on = S.romMode == "off"; S.set("romMode", if (on) lastRom else "off")
}

@Suppress("unused") private val keep = listOf(Server, ColumnScope::class)

/** Same condition for the displayed video and the shared glass/ambient sources. */
internal fun lyricsCanvasBlur() = S.lyrics && !E.wide && !S.low && !lyricBreakCover() && Lyr.lines > 0 && (E.screen == "lyrics" || E.inPip)
