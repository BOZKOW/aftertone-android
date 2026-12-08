package io.github.bozkow.vibevisualizer.ui

import androidx.compose.foundation.clickable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.remember
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.now
import io.github.bozkow.vibevisualizer.engine.E
import io.github.bozkow.vibevisualizer.engine.Lyr
import io.github.bozkow.vibevisualizer.ui.theme.VibeTheme

@Composable
fun VibeRoot() {
    VibeTheme {
        if (io.github.bozkow.vibevisualizer.core.HostedConfig.updateRequired) {
            RequiredUpdateScreen(); return@VibeTheme
        }
        // the frame loop: one clock for everything (the same one the rest of the app reads)
        // paused and untouched, it waits a little between frames (about 30 a second): less battery when the app stays open
        LaunchedEffect(Unit) { while (true) { if (E.ambient && !E.ambientMoves()) kotlinx.coroutines.delay(240) else if (E.idle()) kotlinx.coroutines.delay(25); withFrameNanos { E.frame(now()) } } }
        Box(Modifier.fillMaxSize().onSizeChanged { Pop.root = it }.pointerInput(Unit) {
            awaitEachGesture {   // a touch brings the controls back; while they're hidden, the first tap only does that
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                Pop.touched(down.position)   // menus open out of where you touched
                // the seek bar, touched while the controls are hidden, only seeks (Ambient mode always wakes)
                if (!(E.sheet == "credits" || E.uiHidden && !E.ambient && Quiet.has(down.position))) {
                    E.wakeTap = E.uiHidden || E.ambient
                    E.poke()
                } else E.nudge()
            }
        }) {
            // while Settings or the setup guide cover the screen, the player isn't drawn at all (it would cost every frame)
            val setT = remember { MutableTransitionState(false) }; setT.targetState = E.settingsPage != null
            val wizT = remember { MutableTransitionState(false) }; wizT.targetState = E.wizard
            // Settings sit over the player as a blurred layer, live (Low performance mode: they cover it, and it isn't
            // drawn); the blur is drawn at an eighth of the size, which keeps them smooth
            val live = SettingsUi.live
            val covered = (!live && setT.currentState && setT.isIdle) || (wizT.currentState && wizT.isIdle)
            val sK by animateFloatAsState(if (live && E.settingsPage != null) 1f else 0f, tween(if (E.settingsPage != null) 320 else 240), label = "sblur")
            androidx.compose.runtime.SideEffect { E.quiet = live && sK >= .99f && E.settingsPage != null && !E.inPip }
            // Glass: the player blurs behind the sheets (and behind the heat warning)
            // (every window since 0.58.0: questions and the App updated card too, the owner: "blur behind every window")
            val win = E.sheet != null || E.noticeOpen != null || E.ask != null || io.github.bozkow.vibevisualizer.engine.Updates.updated != null
            val qK by animateFloatAsState(if (win && !S.low) 1f else 0f, tween(260), label = "qblur")
            // Settings blur too while a window is open over them (it blurred only the player, under Settings' own blur)
            val wK by animateFloatAsState(if (win && !S.low && E.settingsPage != null) 1f else 0f, tween(260), label = "wblur")
            val settingsBackground = rememberBackdrop()
            val homeBackground = rememberBackdrop()
            val windowBackdrop = rememberBackdrop()
            val noticeBackdrop = rememberBackdrop()
            val noticeHost = androidx.compose.runtime.remember(noticeBackdrop) { PlayerNoticeHost(noticeBackdrop) }
            if (E.inPip) { BackgroundLayer(); PipCanvas(); PipScreen() }
            else {
                Box(Modifier.fillMaxSize().backdropSource(windowBackdrop, !S.low && (win || qK > .001f))) {
                    if (!covered) Box(Modifier.fillMaxSize().backdropSource(settingsBackground, E.settingsPage != null && SettingsUi.live).cheapBlur(maxOf(sK, qK), if (sK >= qK) 32.dp else 22.dp, .4f * sK)) {
                        androidx.compose.runtime.CompositionLocalProvider(LocalPlayerNotices provides noticeHost) {
                            Box(Modifier.fillMaxSize().backdropSource(noticeBackdrop, !S.low && noticeHost.hasNotices())) {
                                Box(Modifier.fillMaxSize().backdropSource(homeBackground, (E.src == "none") && !S.low)) { BackgroundLayer() }
                                androidx.compose.runtime.CompositionLocalProvider(LocalGlassBackdrop provides if (E.src == "none") homeBackground else null) { PlayerScreen() }
                            }
                            PlayerNoticeOverlay(noticeHost)
                        }
                    }
                    if (S.b("fps")) Text(E.fpsText, Modifier.align(Alignment.TopEnd).statusBarsSpace().padding(top = 60.dp, end = 12.dp), fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color.White.copy(alpha = .7f))
                    // Ambient mode: the waking touch only wakes (nothing under it is tapped or seeked)
                    if (E.ambient) Box(Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume(); do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed }) }
                    })
                    // Settings and the setup guide grow out of the button that opened them, and shrink back into it
                    val setFrom = rememberPopOrigin(setT.targetState)
                    AnimatedVisibility(setT, enter = popIn(setFrom), exit = popOut(setFrom)) { Box(popClip().cheapBlur(wK, 22.dp, .25f * wK)) { SettingsScreen(settingsBackground) } }
                    val wizFrom = rememberPopOrigin(wizT.targetState)
                    AnimatedVisibility(wizT, enter = popIn(wizFrom), exit = popOut(wizFrom)) { Box(popClip()) { SetupWizard() } }
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalGlassBackdrop provides windowBackdrop) {
                    Sheets()
                    AskDialog()
                    NoticeDetail()
                    UpdatedCard()
                }
                Snacks(Modifier.align(Alignment.BottomCenter).navBarsSpace().padding(bottom = 8.dp))
            }
            // errors and warnings: in picture-in-picture too, so their time runs out
            TopNotes(Modifier.align(Alignment.TopCenter).statusBarsSpace().padding(top = 8.dp))
        }
    }
}

/** Picture-in-picture: the lyrics in a small window over your other apps, with the bars under them. */
@Composable
private fun PipScreen() {
    Column(Modifier.fillMaxSize()) {
        if (Lyr.lines > 0) {
            LyricsPane(Modifier.fillMaxWidth().weight(1f), compact = true, padStart = 12f, padEnd = 12f)
            // Attribution is visible in the window; Android's PiP menu supplies direct profile actions.
            Lyr.credit?.let { c ->
                val sources = io.github.bozkow.vibevisualizer.lyrics.attributionSources(c)
                Text(if (c.source == "file") "From your file" else sources.joinToString(" + ") {
                    io.github.bozkow.vibevisualizer.lyrics.providerName(it.source,Lyr.PROVIDERS)
                }, Modifier.padding(horizontal = 12.dp), fontSize = 9.sp, color = Color.White.copy(alpha=.65f))
                io.github.bozkow.vibevisualizer.lyrics.attributionPeople(c).forEach { (role, p) ->
                    Text("$role ${p.username}", Modifier.padding(horizontal = 12.dp).then(
                        io.github.bozkow.vibevisualizer.lyrics.contributorUrl(p)?.let { url -> Modifier.clickable { openUrl(url) } } ?: Modifier),
                        fontSize = 9.sp, color = Color.White.copy(alpha=.7f))
                }
            }
        }
        else Box(Modifier.fillMaxWidth().weight(1f).padding(12.dp), contentAlignment = Alignment.CenterStart) {
            Column {
                Text(E.title, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(E.byLine(), fontSize = 13.sp, color = Color.White.copy(alpha = .8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        BarsView(Modifier.fillMaxWidth().fillMaxHeight(.22f).padding(horizontal = 6.dp))
    }
}
