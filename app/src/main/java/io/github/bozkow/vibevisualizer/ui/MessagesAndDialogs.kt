package io.github.bozkow.vibevisualizer.ui

import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.CloudOff
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextAlign
import io.github.bozkow.vibevisualizer.core.S
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.sp
import io.github.bozkow.vibevisualizer.engine.E

private class SnackLook(val s: E.Snack) : SnackbarVisuals {
    override val message = s.msg
    override val actionLabel = s.action?.label
    override val withDismissAction = false
    override val duration = if (s.long || s.action != null) SnackbarDuration.Long else SnackbarDuration.Short
}

/** One-off errors and warnings, one at a time: each stays a few seconds (ten with a button) unless its button is
 *  pressed. On the player they're in the top bar, where "Playing from …" goes; in Settings, in their header under the
 *  search (SettingsNote); over a sheet or the setup guide they come down from the top here. */
@Composable
fun TopNotes(modifier: Modifier = Modifier) {
    val cur = E.notes.firstOrNull()   // it stays until OK (or its detail screen's OK)
    val last = remember { arrayOfNulls<E.Snack>(1) }   // still shown while it slides away
    if (cur != null) last[0] = cur
    val over = E.wizard || E.sheet != null
    AnimatedVisibility(cur != null && over && !E.inPip, modifier, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
        val n = last[0] ?: return@AnimatedVisibility
        // centred on the screen, clear of a close button on both sides alike, as long as its words
        Box(Modifier.fillMaxWidth().padding(horizontal = 56.dp), contentAlignment = Alignment.TopCenter) {
            NotePill(n, null, Modifier.widthIn(max = 560.dp))
        }
    }
}

/** Settings' notice: in their header, under the search (or a page's title), as wide as the search, frosted glass over what
 *  scrolls behind it ([under]). As an overlay at the top it sat on Settings' title, or on the search when scrolled, and
 *  left of the middle (far left on a wide screen). */
@Composable
fun SettingsNote(under: Backdrop?, modifier: Modifier = Modifier) {
    val cur = E.notes.firstOrNull()
    val last = remember { arrayOfNulls<E.Snack>(1) }
    if (cur != null) last[0] = cur
    AnimatedVisibility(cur != null && !E.wizard && E.sheet == null && !E.inPip, modifier, enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(), exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()) {
        val n = last[0] ?: return@AnimatedVisibility
        NotePill(n, under, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
    }
}

/** A one-off notice on frosted glass ([under] blurred behind it, when given): its kind's icon, its words in the middle in the
 *  kind's colour; tapped, its detail screen, whose OK puts it away. */
@Composable
private fun NotePill(n: E.Snack, under: Backdrop?, modifier: Modifier) {
    val q = E.notices().firstOrNull { it.id == "note" + n.id } ?: E.Prob(0, if (n.kind == "err") "err" else if (n.kind == "ok") "ok" else "wait", "note" + n.id, n.msg, n.sub)
    val shape = RoundedCornerShape(18.dp)
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(modifier.pressScale(press, .97f).glassIsland(under, 1f, shape, tint = .5f)
        .clickable(press, androidx.compose.material3.ripple()) { E.haptic(); E.noticeOpen = q }, contentAlignment = Alignment.Center) {
        Row(Modifier.padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            NoticeIcon(q.k, 28.dp)
            Column(Modifier.weight(1f, fill = false).padding(start = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) { NoticeLines(q, live = true) }
        }
    }
}

/** Good news (an update, "Copied"), one at a time, at the bottom: Android's snackbar. Swipe one away to dismiss it. */
@Composable
fun Snacks(modifier: Modifier = Modifier) {
    val host = remember { SnackbarHostState() }
    val cur = E.snacks.firstOrNull()
    LaunchedEffect(cur?.id) {
        val s = cur ?: return@LaunchedEffect
        val r = host.showSnackbar(SnackLook(s))
        E.snacks.remove(s)
        if (r == SnackbarResult.ActionPerformed) s.action?.fn?.invoke() else s.onDismiss?.invoke()
    }
    SnackbarHost(host, modifier) { data ->
        val st = rememberSwipeToDismissBoxState()
        SwipeToDismissBox(st, backgroundContent = {}, onDismiss = { data.dismiss() }) {
            Snackbar(
                Modifier.padding(horizontal = 12.dp).widthIn(max = 560.dp),
                action = data.visuals.actionLabel?.let { l -> { TextButton(onClick = { E.haptic(); data.performAction() }) { Text(l, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) } } },
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = Color.White,
            ) { Text(data.visuals.message, fontSize = 14.sp) }
        }
    }
}

/** A question you asked for (allow installs, forget this device, reconnect Spotify): Android's dialog. */
@Composable
fun AskDialog() {
    val a = E.ask
    val pri = a?.actions?.firstOrNull { it.pri }
    val other = a?.actions?.firstOrNull { !it.pri }
    // the app's own dialog (Android's can't open out of the button that asked)
    PopDialog(a != null, onDismiss = { E.ask = null }, title = a?.title ?: "", text = a?.msg ?: "",
        confirm = pri?.let { it.label to { E.ask = null; it.fn?.invoke(); Unit } }, dismiss = other?.let { it.label to { E.ask = null; it.fn?.invoke(); Unit } })
}

/** A notice tapped at the top: over the whole screen: what it says, what to do about it (its
 *  steps), the button that fixes it (when there is one) and OK, which puts it away. Back closes it as it is. */
@Composable
fun NoticeDetail() {
    val p = E.noticeOpen
    val vis = androidx.compose.runtime.remember { androidx.compose.animation.core.MutableTransitionState(false) }; vis.targetState = p != null
    val last = androidx.compose.runtime.remember { arrayOfNulls<E.Prob>(1) }; if (p != null) last[0] = p
    if (p != null) androidx.activity.compose.BackHandler { E.noticeOpen = null }
    if (!vis.currentState && !vis.targetState) return
    val q = last[0] ?: return
    val close = { E.noticeOpen = null }
    // it grows out of the notice tapped and shrinks back into it; its parts come in one after another, the icon with
    // a little bounce (only a fade with animations off)
    val o = rememberPopOrigin(p != null)
    val appear = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    val pop = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(.5f) }
    androidx.compose.runtime.LaunchedEffect(p != null) {
        if (p == null) return@LaunchedEffect
        if (Pop.calm) { appear.snapTo(1f); pop.snapTo(1f); return@LaunchedEffect }
        appear.snapTo(0f); pop.snapTo(.5f)
        kotlinx.coroutines.coroutineScope {
            launch { appear.animateTo(1f, androidx.compose.animation.core.tween(720, easing = androidx.compose.animation.core.LinearEasing)) }
            launch { kotlinx.coroutines.delay(60); pop.animateTo(1f, androidx.compose.animation.core.spring(.42f, androidx.compose.animation.core.Spring.StiffnessMediumLow)) }
        }
    }
    val d = androidx.compose.ui.platform.LocalDensity.current
    /** Part [k] of the screen: in after the ones before it, rising a little. */
    fun Modifier.part(k: Int): Modifier = graphicsLayer {
        val t = ((appear.value - k * .1f) / .45f).coerceIn(0f, 1f); val e = 1f - (1f - t) * (1f - t) * (1f - t)
        alpha = e; translationY = (1f - e) * with(d) { 18.dp.toPx() }
    }
    androidx.compose.animation.AnimatedVisibility(vis, enter = androidx.compose.animation.EnterTransition.None, exit = androidx.compose.animation.ExitTransition.None) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().animateEnterExit(enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(220)))
                .background(Color.Black.copy(alpha = if (E.wizard || E.settingsPage != null) .86f else .62f)).clickable(androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { close() })
            val short = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 520
            Column(Modifier.animateEnterExit(enter = popIn(o, .3f), exit = popOut(o, .3f))
                .statusBarsSpace().navBarsSpace().verticalScroll(rememberScrollState()).padding(if (short) 16.dp else 32.dp).widthIn(max = if (short) 560.dp else 420.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val tint = when (q.k) { "err" -> Color(0xFFFF5449); "ok", "next" -> Color.White; else -> Color(0xFFFFD27A) }
                val icon = when (q.id) {
                    "offline" -> androidx.compose.material.icons.Icons.Rounded.WifiOff
                    "spicy" -> androidx.compose.material.icons.Icons.Rounded.CloudOff
                    "server" -> androidx.compose.material.icons.Icons.Rounded.Dns
                    "spotify" -> VIcons.spotify
                    "wait" -> androidx.compose.material.icons.Icons.Rounded.HourglassTop
                    "lyrics" -> VIcons.lyrics
                    "update" -> androidx.compose.material.icons.Icons.Rounded.Download
                    else -> if (q.k == "err") androidx.compose.material.icons.Icons.Rounded.ErrorOutline else if (q.k == "ok") androidx.compose.material.icons.Icons.Rounded.CheckCircleOutline else androidx.compose.material.icons.Icons.Rounded.Info
                }
                if (q.k == "next") Box(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = (pop.value - .5f) * 2f }) { NoticeCover(q.img, if (short) 72.dp else 120.dp) }   // Up next: its cover
                else Box(Modifier.size(if (short) 56.dp else 96.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = (pop.value - .5f) * 2f }
                    .clip(CircleShape).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(if (short) 32.dp else 52.dp), tint = tint)
                }
                Text(q.t, Modifier.part(1).padding(top = if (short) 10.dp else 24.dp), fontSize = if (short) 22.sp else 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center)
                val sub = if (q.k == "next") "Up next" + (if (q.s.isNotEmpty()) " · " + q.s else "") else q.s
                if (sub.isNotEmpty()) Text(sub, Modifier.part(2).padding(top = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = tint, textAlign = TextAlign.Center)
                if (q.steps.isNotEmpty()) Column(Modifier.part(3).padding(top = if (short) 10.dp else 18.dp).fillMaxWidth().glassCard().padding(16.dp)) {
                    Text(if (q.k == "next") "Good to know" else "What to do", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = .6f), letterSpacing = 1.sp)
                    q.steps.forEachIndexed { i, st ->
                        // each step after the one before
                        Row(Modifier.part(4 + i).padding(top = 8.dp)) {
                            Text("${i + 1}", Modifier.width(22.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = tint)
                            Text(st, fontSize = 15.sp, lineHeight = 21.sp, color = Color.White.copy(alpha = .85f))
                        }
                    }
                }
                val after = 4 + q.steps.size
                q.act?.let { a -> VButton(onClick = { E.haptic(); close(); a.fn?.invoke() }, Modifier.part(after).padding(top = if (short) 14.dp else 24.dp).fillMaxWidth().height(if (short) 46.dp else 54.dp)) { Text(a.label, fontSize = 16.sp) } }
                VTonalButton(onClick = { E.haptic(); close(); q.ok?.invoke() }, Modifier.part(after + 1).padding(top = if (q.act != null) 8.dp else if (short) 14.dp else 24.dp).fillMaxWidth().height(if (short) 44.dp else 50.dp)) { Text("OK", fontSize = 16.sp) }
            }
        }
    }
}

/** A card of frosted glass (the steps on a notice's detail screen). */
@Composable
private fun Modifier.glassCard(): Modifier = this.glass(RoundedCornerShape(20.dp))

/** Just updated (0.58.0, the owner's pick: a card at once, not a notice): the version and what's new in it, from the notes that
 *  come with the app; OK closes it, and it doesn't come again until the next update. */
@Composable
fun UpdatedCard() {
    val u = io.github.bozkow.vibevisualizer.engine.Updates.updated
    androidx.compose.animation.AnimatedVisibility(u != null, enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = .96f),
        exit = androidx.compose.animation.fadeOut()) {
        val last = androidx.compose.runtime.remember { arrayOfNulls<Pair<String, List<String>>>(1) }
        if (u != null) last[0] = u
        val (v, pts) = last[0] ?: return@AnimatedVisibility
        val close = { io.github.bozkow.vibevisualizer.engine.Updates.updated = null }
        androidx.activity.compose.BackHandler { close() }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f)).clickable(androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { close() },
            contentAlignment = Alignment.Center) {
            // (glass over the screen, which blurs behind it: the real thing behind, blurred, as every window since 0.58.0)
            Column(Modifier.statusBarsSpace().navBarsSpace().padding(24.dp).widthIn(max = 460.dp).fillMaxWidth().glass(RoundedCornerShape(28.dp), strong = true)
                .clickable(androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}.padding(24.dp)) {
                Text("App updated", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = .6f), letterSpacing = 1.sp)
                Text("Aftertone $v", Modifier.padding(top = 4.dp), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                if (pts.isNotEmpty()) Column(Modifier.padding(top = 12.dp).weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    pts.forEach { NotePoint(it, 14.sp) }
                }
                VButton(onClick = { close() }, Modifier.padding(top = 18.dp).fillMaxWidth().height(50.dp)) { Text("OK", fontSize = 16.sp) }
            }
        }
    }
}
