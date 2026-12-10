package io.github.bozkow.vibevisualizer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.engine.E
import io.github.bozkow.vibevisualizer.engine.Images
import io.github.bozkow.vibevisualizer.engine.Lyr
import io.github.bozkow.vibevisualizer.lyrics.Credit
import io.github.bozkow.vibevisualizer.lyrics.Person
import io.github.bozkow.vibevisualizer.lyrics.attributionPeople
import io.github.bozkow.vibevisualizer.lyrics.attributionSources
import io.github.bozkow.vibevisualizer.lyrics.contributorUrl
import io.github.bozkow.vibevisualizer.lyrics.providerName
import kotlin.math.abs
import kotlin.math.roundToInt

/** A mask down the screen for the lyrics' ends: [ends] alpha above [a] and under [b], [middle] between them, eased over [rp]
 *  inside them, so the sharp lines melt into the blurred ones. */
private fun bandStops(a: Float, b: Float, rp: Float, ends: Float, middle: Float): Array<Pair<Float, Color>> {
    fun c(s: Float) = Color.Black.copy(alpha = ends + (middle - ends) * softStep(s))
    val out = ArrayList<Pair<Float, Color>>(2 * SOFT_STEPS + 4)
    out.add(0f to c(0f))
    for (k in 0..SOFT_STEPS) { val s = k / SOFT_STEPS.toFloat(); out.add(a + rp * s to c(s)) }
    for (k in SOFT_STEPS downTo 0) { val s = k / SOFT_STEPS.toFloat(); out.add(b - rp * s to c(s)) }
    out.add(1f to c(0f))
    return out.toTypedArray()
}

/** The lyrics area: the lyrics themselves (scroll with a finger, tap a line to jump there), or a message where they go
 *  (looking for them, none, an error, problems). [behind]: they run from the top of the screen to its foot, behind what's
 *  over and under this area (the sibling's zIndex puts them under it), blurred out there; this area stays where the lines are
 *  placed and where they're touched. Not the Focus style's: its lines fly in and out by themselves. */
@Composable
fun LyricsPane(modifier: Modifier = Modifier, areaHeightPx: Float = 0f, stablePlacementHeight: Boolean = false, compact: Boolean = false, padStart: Float = 22f, padEnd: Float = 30f, problems: Boolean = true, behind: Boolean = false,
               startRoom: androidx.compose.ui.unit.Dp = 40.dp, edgeFeather: androidx.compose.ui.unit.Dp = 0.dp) {
    val gc = LocalGraphicsContext.current
    val view = Lyr.view
    val dens = LocalDensity.current
    val conf = LocalConfiguration.current
    remember(gc) { view.releaser = { gc.releaseGraphicsLayer(it) }; 0 }
    val n = Lyr.lines
    // problems never sit on the lyrics: they're at the top of the screen; in picture-in-picture, without lyrics, here
    val prob = if (n == 0 && problems) E.problems(false).firstOrNull() else null
    val full = behind && !compact && (!S.xFocus || view.isStatic)
    var aboveArea by remember { mutableIntStateOf(0) }; var underArea by remember { mutableIntStateOf(0) }   // px of the screen
    var areaBottom by remember { mutableStateOf(0f) }
    val bleedBoundary = LocalLyricsBleedBoundary.current
    var leftOf by remember { mutableIntStateOf(0) }; var rightOf by remember { mutableIntStateOf(0) }
    // (Low performance mode: nothing shows out there, as they only fade: no bigger box, and no lines drawn there to be erased)
    val out = full && !S.low
    val bleedT = if (out) aboveArea else 0
    // This pane exists only for lyrics: let their softly faded overflow reach the controls again.
    val bleedB = if (out && n > 0) underArea else 0
    // room at the sides for the blur to fade by itself: on its side, cut off where this column ends, it showed as a sharp line
    // ([startRoom]: no further than the gap to what's on the left: on its side the blurred lines reached 20 dp over the cover)
    val sideRoom = with(dens) { 40.dp.roundToPx() }
    val bleedL = if (out) minOf(leftOf, sideRoom, with(dens) { startRoom.roundToPx() }) else 0; val bleedR = if (out) minOf(rightOf, sideRoom) else 0
    val soft = rememberGraphicsLayer()
    // [soft] on a picture of its own, drawn from there by all that show it: the lyrics here and what's frosted upright over them
    val softDone = rememberGraphicsLayer()
    androidx.compose.runtime.DisposableEffect(softDone) { onDispose { if (Frost.lyrics === softDone) Frost.lyrics = null } }
    val cheap = S.low || E.quiet   // (Low performance mode, and under Settings' blur: they only fade at the ends)
    // Resolve dp using the stable composition density, not a mutable nested recording DrawScope.
    val softFeatherPx = with(dens) { 64.dp.toPx() }
    val softFx = remember(dens) { val r = with(dens) { 14.dp.toPx() } / 8f; BlurEffect(r, r, TileMode.Decal) }
    BoxWithConstraints(modifier.onGloballyPositioned { c ->
        if (behind) {
            val at = c.positionInWindow(); val root = c.findRootCoordinates().size
            areaBottom = at.y + c.size.height
            val y = at.y.roundToInt().coerceAtLeast(0); aboveArea = y; underArea = (root.height - y - c.size.height).coerceAtLeast(0)
            val x = at.x.roundToInt().coerceAtLeast(0); leftOf = x; rightOf = (root.width - x - c.size.width).coerceAtLeast(0)
        }
    }) {
        val wDp = maxWidth.value
        // the lyrics' size: big and bold on a phone, as the web app sizes them on a computer (times Text size)
        val baseSp = when { compact -> 17f * S.i("aPipSize").coerceIn(60, 200) / 100f; wDp < 600 -> 30f; else -> (wDp * .033f).coerceIn(24f, 52f) }
        val fontPx = with(dens) { (baseSp * S.lsize / 100f).sp.toPx() }
        var placementWidth by remember { mutableIntStateOf(0) }
        // Footer measurements arrive after layout. Apply the latest logical viewport even if
        // only its compensation changed and the Canvas did not receive another size callback.
        androidx.compose.runtime.SideEffect {
            if (stablePlacementHeight && placementWidth > 0 && areaHeightPx > 0f)
                view.size(placementWidth.toFloat(), areaHeightPx, areaHeightPx,
                    conf.screenWidthDp * dens.density, conf.screenHeightDp * dens.density,
                    dens.density, fontPx, padStart * dens.density, padEnd * dens.density)
        }

        Box(
            Modifier.fillMaxSize()
                .layout { m, c ->
                    view.bleedTop = bleedT.toFloat(); view.bleedBot = bleedB.toFloat(); view.bleedLeft = bleedL.toFloat()
                    val p = m.measure(Constraints.fixed(c.maxWidth + bleedL + bleedR, c.maxHeight + bleedT + bleedB))
                    layout(c.maxWidth, c.maxHeight) { p.place(-bleedL, -bleedT) }
                }
                .onSizeChanged { sz ->
                    placementWidth = sz.width - bleedL - bleedR
                    if (!stablePlacementHeight) view.size(placementWidth.toFloat(), (sz.height - bleedT - bleedB).toFloat(), if (areaHeightPx > 0) areaHeightPx else sz.height.toFloat(),
                        conf.screenWidthDp * dens.density, conf.screenHeightDp * dens.density, dens.density, fontPx, padStart * dens.density, padEnd * dens.density)
                }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                view.tick.longValue
                val h = size.height
                if (full && h > 0) {
                    // sharp in this area, blurred from there to the screen's ends, soft where one becomes the other (Low
                    // performance mode: no blur, they only fade). The blur costs little: at an eighth of the size, one pass.
                    view.draw(this) { gc.createGraphicsLayer() }
                    val a = bleedT / h; val b = 1f - bleedB / h; val rp = minOf(80.dp.toPx() / h, (b - a) / 2.01f)
                    drawRect(Brush.verticalGradient(*bandStops(a, b, rp, 0f, 1f)), blendMode = BlendMode.DstIn)
                    if (cheap && S.low && Frost.lyrics === softDone) Frost.lyrics = null
                    if (!cheap) {
                        // an eighth of the size, one blur pass, locked to its own pixels: the lines are drawn at the same place among them
                        // whatever the scroll, and what's left of it moves the finished picture. Drawn in place they jumped 8 px at a time
                        // as they scrolled, however fast the frames came ("it looks like PowerPoint")
                        val f = 8f; val sw = (size.width / f).toInt() + 1; val sh = (h / f).toInt() + 3
                        val rem = ((view.drawnY % f) + f) % f
                        soft.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
                        if (soft.renderEffect !== softFx) soft.renderEffect = softFx
                        soft.record(dens, layoutDirection, IntSize(sw, sh)) {
                            scale(1f / f, 1f / f, pivot = Offset.Zero) { translate(0f, f - rem) { view.drawPlain(this, (a + rp) * h, (b - rp) * h) } }
                            // (.6: what's over them stays easy to read; the mask stays where it is on the screen)
                            val shh = sh.toFloat(); val up = (f - rem) / f / shh; val hk = h / f / shh
                            drawRect(Brush.verticalGradient(*bandStops(a * hk + up, b * hk + up, rp * hk, .6f, 0f)), blendMode = BlendMode.DstIn)
                        }
                        softDone.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
                        softDone.record(dens, layoutDirection, IntSize(sw, sh)) {
                            drawLayer(soft)
                            val edge = minOf(softFeatherPx / f, size.height * .25f).coerceAtLeast(1f)
                            val end = ((h + f - rem) / f / size.height).coerceIn(0f, 1f)
                            val start = (end - edge / size.height).coerceAtLeast(0f)
                            drawRect(Brush.verticalGradient(0f to Color.Black, start to Color.Black, end to Color.Transparent, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                        }
                        translate(0f, rem - f) { scale(f, f, pivot = Offset.Zero) { drawLayer(softDone) } }
                        Frost.lyrics = softDone; Frost.lyricsY = rem - f
                    }
                } else if (h > 0) {
                    if (Frost.lyrics === softDone) Frost.lyrics = null
                    view.draw(this) { gc.createGraphicsLayer() }
                    // the clear band: sharp between two fades (wider for a line too tall for it)
                    val t = (view.bandTop() / h).coerceIn(0.001f, .98f); val b = (view.bandBottom() / h).coerceIn(t + .001f, .999f)
                    drawRect(Brush.verticalGradient(0f to Color.Transparent, t to Color.Black, b to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                }
                // A tall active line can expand the clear band all the way to the viewport edge.
                // Keep a separate, bounded feather so it never becomes a hard cut above the AOD bars.
                if (h > 0 && edgeFeather > 0.dp) {
                    val feather = (edgeFeather.toPx() / h).coerceIn(.001f, .25f)
                    drawRect(Brush.verticalGradient(*bandStops(0f,1f,feather,0f,1f)), blendMode = BlendMode.DstIn)
                }
            }
            // the area itself, inside all that: where the lines are touched (out there they're only seen behind the rest, and the
            // sides would take touches from what's beside them) and where the credits under them show
            Box(Modifier.fillMaxSize().padding(start = with(dens) { bleedL.toDp() }, end = with(dens) { bleedR.toDp() }, top = with(dens) { bleedT.toDp() }, bottom = with(dens) { bleedB.toDp() })
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var dragged = false; var lastY = down.position.y; val slop = 8.dp.toPx()
                        // only a quick tap with one finger that stays put jumps to a line: not one held (the phone gripped), slid
                        // sideways, or with another finger or a palm on the screen too
                        var stray = false; var upAt = down.uptimeMillis
                        val idx = view.lineAt(down.position.y); view.pressed = idx; view.dragged = false; view.bump()
                        if (view.stopFling()) stray = true   // (a touch stops a fling under way, as in any list, without jumping to a line)
                        val vt = androidx.compose.ui.input.pointer.util.VelocityTracker(); vt.addPosition(down.uptimeMillis, down.position)
                        var lifted = false
                        while (true) {
                            val ev = awaitPointerEvent(); val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (ev.changes.count { it.pressed } > 1) stray = true
                            upAt = ch.uptimeMillis
                            vt.addPosition(ch.uptimeMillis, ch.position)
                            if (!ch.pressed) { lifted = true; break }
                            val dy = ch.position.y - lastY
                            if (!dragged && abs(ch.position.y - down.position.y) > slop) { dragged = true; view.dragged = true; view.pressed = -1; E.poke() }
                            if (!dragged && abs(ch.position.x - down.position.x) > slop * 2) { stray = true; view.pressed = -1 }
                            if (dragged) { view.freeBy(dy); lastY = ch.position.y; ch.consume() }
                        }
                        view.pressed = -1; view.bump()
                        // let go while moving: they carry on (they stopped dead the moment the finger lifted)
                        if (dragged && lifted) view.freeFling(vt.calculateVelocity().y)
                        val quick = upAt - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                        if (!dragged && !stray && quick && idx >= 0 && !E.wakeTap) Lyr.tap(idx)
                        view.dragged = false
                    }
                }) {
                // PiP always keeps attribution as the final lyric entry, independent of the full-screen preference.
                if (n > 0 && compact && E.inPip) Lyr.credit?.let { PipCreditsLayer(it,padStart,padEnd) }
                else if (n > 0 && !compact && !E.ambient && S.credPos == "lyrics" && S.b("xRefCred")) {
                    val c = Lyr.credit
                    if (c != null) {
                        RefinedCreditsLayer(c, padStart, padEnd)
                    }
                }
                    }
        }
        // where the lyrics go: messages and problems
        val m = Lyr.msg
        if (prob != null) ProblemState(prob, Modifier.align(Alignment.CenterStart).padding(start = padStart.dp, end = padEnd.dp))
        else if (n == 0 && m != null && (problems || !m.err)) LyricsMessage(m, Modifier.fillMaxSize().padding(start = padStart.dp, end = padEnd.dp), compact)
        AnimatedVisibility(view.lyFree, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it }) {
            VTonalButton(onClick = { view.freeEnd() }, shape = pillShape) {
                Icon(Icons.Rounded.ArrowDownward, null, Modifier.size(18.dp)); HSpace(6.dp); Text("Back to the lyrics being sung")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LyricsMessage(m: Lyr.Msg, modifier: Modifier, compact: Boolean) {
    Column(modifier, verticalArrangement = if (m.kind == "load" && S.b("xSkeleton")) Arrangement.Top else Arrangement.Center) {
        if (m.kind == "load" && S.b("xSkeleton")) {   // loading skeleton (Spicy Lyrics 6.4.0): faint placeholder lines and a small label
            val x = rememberSkeletonX()
            Box(Modifier.height(if (compact) 8.dp else 40.dp))
            Text("Loading lyrics", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = .5f), modifier = Modifier.padding(bottom = 8.dp))
            listOf(.78f, .62f, .88f, .54f, .7f).forEachIndexed { k, w -> SkeletonBar(Modifier.fillMaxWidth(w).padding(vertical = 7.dp).height(if (compact) 12.dp else 22.dp), k, x) }
        } else if (m.kind == "load") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LoadingIndicator(Modifier.size(36.dp), color = Color.White.copy(alpha = .7f))
                Spacer(Modifier.width(12.dp))
                Text(m.msg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = .7f))
            }
        } else EmptyLines(VIcons.lyrics, m.msg, m.sub, m.actions.firstOrNull { it.pri } ?: m.actions.firstOrNull(), m.actions.drop(1).firstOrNull()?.takeIf { m.actions.size > 1 }, compact)
    }
}

/** Where the light running along the loading skeleton's lines is (0-1), one for lines drawn together. */
@Composable
fun rememberSkeletonX(): Float {
    val tr = rememberInfiniteTransition(label = "skel")
    val x by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Restart), label = "skx")
    return x
}

/** One faint placeholder line of the loading skeleton, with the light running along it; [k] lets it follow the line
 *  above a little later. Where the lyrics go and under the big cover alike, so loading looks the same everywhere. */
@Composable
fun SkeletonBar(modifier: Modifier, k: Int = 0, x: Float = rememberSkeletonX()) {
    Box(modifier.clip(RoundedCornerShape(10.dp))
        .background(Brush.horizontalGradient(listOf(Color.White.copy(alpha = .07f), Color.White.copy(alpha = .14f), Color.White.copy(alpha = .07f)), startX = (x * 2 - 1 - k * .12f) * 900f, endX = (x * 2 - k * .12f) * 900f)))
}

/** The empty state where the lyrics go: an icon, a few words, and the one thing to do about it (as Android apps do). */
@Composable
fun ProblemState(p: E.Prob, modifier: Modifier = Modifier, compact: Boolean = false) {
    val icon = when (p.id) { "offline", "spicy" -> Icons.Rounded.CloudOff; "server" -> Icons.Rounded.Dns; "wait" -> Icons.Rounded.HourglassTop; else -> VIcons.spotify }
    Column(modifier) { EmptyLines(icon, p.t, p.s, p.act, null, compact, tint = if (p.k == "err") Color(0xFFFFB4AB) else Color(0xFFFFD27A)) }
}

@Composable
private fun EmptyLines(icon: ImageVector, title: String, sub: String, act: E.Act?, act2: E.Act?, compact: Boolean, tint: Color = Color.White.copy(alpha = .6f)) {
    Icon(icon, null, Modifier.size(if (compact) 24.dp else 34.dp), tint = tint)
    Spacer(Modifier.height(10.dp))
    Text(title, fontSize = if (compact) 16.sp else 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
    if (sub.isNotEmpty()) Text(sub, Modifier.padding(top = 4.dp).widthIn(max = 460.dp), fontSize = if (compact) 13.sp else 15.sp, color = Color.White.copy(alpha = .65f))
    if (act != null || act2 != null) Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        act?.let { a -> VTonalButton(onClick = { E.haptic(); a.fn?.invoke() }) { Text(a.label) } }
        act2?.let { a -> TextButton(onClick = { E.haptic(); a.fn?.invoke() }) { Text(a.label) } }
    }
}

/* ---- credits, as Spicy Lyrics lays them out (its attribution rules want them on screen with the lyrics) ---- */

fun profileUrl(x: Person): String? = io.github.bozkow.vibevisualizer.lyrics.contributorUrl(x)

@Composable
fun Avatar(url: String?, size: Int) {
    val address = url?.takeIf { it.startsWith("https://") }
    val online = io.github.bozkow.vibevisualizer.core.Net.online.value
    val revision = address?.let { Images.avatarRevision(it) } ?: 0
    val visible = E.visible
    val bm by produceState<android.graphics.Bitmap?>(address?.let { Images.cachedAvatar(it, 96) }, address, online, revision, visible) {
        value = address?.let { Images.cachedAvatar(it, 96) }
        if (value != null || address == null || !online || !visible) return@produceState
        repeat(3) { attempt ->
            value = Images.loadAvatar(address, 96)
            if (value != null) return@produceState
            if (attempt < 2) kotlinx.coroutines.delay(1000L shl attempt)
        }
    }
    // a GIF moves, once the still is in (so the file is cached and isn't downloaded twice). Not in Low performance mode, and
    // not under Settings or in Ambient mode: there its first frame saves the frames it would keep asking for.
    val moving by produceState(address?.let { Images.cachedMoving(it, 96) }, address, S.low, bm != null) {
        value = if (S.low || bm == null) null else address?.let { Images.loadMoving(it, 96) }
    }
    val d = moving
    if (d != null && !S.low && !E.quiet && !E.ambient) Canvas(Modifier.size(size.dp).clip(CircleShape)) {
        // filling the circle, as the still does. Android moves it on by itself from here, on the render thread.
        val w = this.size.width; val h = this.size.height
        val s = maxOf(w / d.intrinsicWidth, h / d.intrinsicHeight)
        val dw = d.intrinsicWidth * s; val dh = d.intrinsicHeight * s
        d.setBounds(((w - dw) / 2).toInt(), ((h - dh) / 2).toInt(), ((w + dw) / 2).toInt(), ((h + dh) / 2).toInt())
        d.draw(drawContext.canvas.nativeCanvas)
    }
    else if (bm != null) Image(bm!!.asImageBitmap(), null, Modifier.size(size.dp).clip(CircleShape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    else Canvas(Modifier.size(size.dp).clip(CircleShape)) {
        drawCircle(Color.White.copy(alpha = .12f))
        drawCircle(Color.White.copy(alpha = .5f), this.size.width * .17f, androidx.compose.ui.geometry.Offset(this.size.width*.5f,this.size.height*.35f))
        drawOval(Color.White.copy(alpha = .5f), androidx.compose.ui.geometry.Offset(this.size.width*.2f,this.size.height*.6f), androidx.compose.ui.geometry.Size(this.size.width*.6f,this.size.height*.55f))
    }
}

@Composable
private fun Who(x: Person, prefix: String, linked: Boolean = true) {
    val u = profileUrl(x)
    Row(Modifier.then(if (linked && u != null) Modifier.clickable { openUrl(u) } else Modifier), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(prefix, color = Color.White.copy(alpha = .6f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Avatar(x.avatar, 16)
            Text("@" + x.username.removePrefix("@"), color = Color.White.copy(alpha = .85f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** The small credit (bottom-left corner, or under the lyrics): the provider, and who made and uploaded community lyrics. */
@Composable
fun CornerCredits(c: Credit, modifier: Modifier = Modifier, alignEnd: Boolean = false) {
    CompactCredits(c, modifier, alignEnd)
}

@Composable
fun CreditsLine(c: Credit, modifier: Modifier = Modifier) {
    CompactCredits(c, modifier)
}

/** A compact writer/provider/contributor block; timing and server diagnostics stay outside the player. */
@Composable
private fun CompactCredits(c: Credit, modifier: Modifier = Modifier, right: Boolean = false) {
    val soft = Color.White.copy(alpha = .65f)
    Column(modifier.fillMaxWidth().quietTouch().clickable { CreditDetail.selected = c; E.openSheet("credits") }, verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = if (right) Alignment.End else Alignment.Start) {
        if (c.source == "file") {
            Text("From your file: " + c.name, color = soft, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            return@Column
        }
        if (c.writers.isNotEmpty()) Text("Written by " + c.writers.joinToString(", "), color = Color.White.copy(alpha = .8f), fontSize = 13.sp,
            modifier = Modifier.fillMaxWidth().pingPong(Int.MAX_VALUE, fadeStart = 12.dp, fadeEnd = 18.dp), fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            textAlign = if (right) TextAlign.End else TextAlign.Start)
        // Provider and directly linked contributors share one scrolling attribution line.
        // The detail sheet supplements it, rather than hiding required credits behind a tap.
        Row(Modifier.fillMaxWidth().pingPong(Int.MAX_VALUE, fadeStart = 12.dp, fadeEnd = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            io.github.bozkow.vibevisualizer.lyrics.attributionSources(c).forEachIndexed { index, source ->
                if (index > 0) Text("+", color = soft)
                Text(io.github.bozkow.vibevisualizer.lyrics.providerName(source.source, Lyr.PROVIDERS), color = soft, fontSize = 12.sp)
            }
            io.github.bozkow.vibevisualizer.lyrics.attributionPeople(c).forEach { (role, person) ->
                Text("·", color = soft); Who(person, role)
            }
        }
    }
}

internal object CreditDetail { var selected: Credit? = null }

@Composable
internal fun CreditDetails() {
    val c = CreditDetail.selected ?: return
    Text("Credits", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    if (c.writers.isNotEmpty()) Text("Written by " + c.writers.joinToString(", "), color = Color.White.copy(alpha = .8f))
    Text(io.github.bozkow.vibevisualizer.lyrics.attributionSources(c).joinToString(" + ") {
        io.github.bozkow.vibevisualizer.lyrics.providerName(it.source,Lyr.PROVIDERS)
    }, color = Color.White)
    io.github.bozkow.vibevisualizer.lyrics.attributionPeople(c).forEach { (role, person) -> Who(person, role) }
    c.via?.let { Text("Additional sources: $it", color = Color.White.copy(alpha = .7f)) }
}

/** Keep pinned attribution until this measured block is actually readable, rather than guessing from song state. */
@Composable
private fun PipCreditsLayer(c: Credit, padStart: Float, padEnd: Float) {
    val view = Lyr.view
    val owner = remember(c) { Any() }
    var height by remember(c) { mutableIntStateOf(0) }
    androidx.compose.runtime.DisposableEffect(owner) { onDispose { view.clearCredits(owner) } }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val viewport = with(LocalDensity.current) { maxHeight.toPx() }
        val readable by remember(view,height,viewport) { androidx.compose.runtime.derivedStateOf {
            io.github.bozkow.vibevisualizer.lyrics.creditsReadable(view.creditsY,height.toFloat(),viewport,view.creditsOpacity)
        } }
        androidx.compose.runtime.SideEffect { view.reportCredits(owner,height.toFloat(),readable) }
        Column(Modifier.fillMaxWidth().offset { IntOffset(view.creditsX.roundToInt(),view.creditsY.roundToInt()) }
            .wrapContentHeight(unbounded=true).onSizeChanged { height=it.height }
            .padding(start=padStart.dp,end=padEnd.dp).graphicsLayer { alpha=view.creditsOpacity },
            verticalArrangement=Arrangement.spacedBy(1.dp)) {
            if (c.writers.isNotEmpty()) Text("Written by " + c.writers.joinToString(", "),fontSize=9.sp,color=Color.White.copy(alpha=.65f))
            Text(if(c.source=="file") "From your file" else attributionSources(c).joinToString(" + ") { providerName(it.source,Lyr.PROVIDERS) },fontSize=9.sp,color=Color.White.copy(alpha=.7f))
            attributionPeople(c).forEach { (role,person) ->
                val link=contributorUrl(person)
                Text("$role ${person.username}",Modifier.then(if(link!=null) Modifier.clickable { openUrl(link) } else Modifier),fontSize=9.sp,color=Color.White.copy(alpha=.7f))
            }
        }
    }
}

@Composable
private fun RefinedCreditsLayer(c: Credit, padStart: Float, padEnd: Float) {
    val view = Lyr.view
    val owner = remember(c) { Any() }
    var height by remember(c) { mutableIntStateOf(0) }
    val focus = S.xFocus && !view.isStatic
    val a by animateFloatAsState(if (focus && !view.allsung) 0f else if (view.allsung || view.isStatic) 1f else .55f,
        tween(if (S.low || E.reduceMotion()) 0 else 600), label = "lcr")
    androidx.compose.runtime.DisposableEffect(owner) { onDispose { view.clearCredits(owner) } }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val viewport = with(LocalDensity.current) { maxHeight.toPx() }
        val top = if (focus) (viewport - height) / 2f else view.creditsY.roundToInt().toFloat()
        androidx.compose.runtime.SideEffect {
            view.reportCredits(owner, height.toFloat(), io.github.bozkow.vibevisualizer.lyrics.creditsReadable(top, height.toFloat(), viewport, a))
        }
        // Measure even while Focus waits for the final line, so the footer's space is known before revealing it.
        Box(Modifier.fillMaxWidth().then(if (focus) Modifier.align(Alignment.CenterStart) else Modifier.offset { IntOffset(0, view.creditsY.roundToInt()) })
            .wrapContentHeight(unbounded = true).onSizeChanged { height = it.height }
            .padding(start = padStart.dp, end = padEnd.dp).alpha(a)) {
            RefinedCredits(c, view.lineCount() > 0 && Lyr.L.lastOrNull { !it.dots }?.opp == true && S.b("lcredLast"))
        }
    }
}

@Composable
private fun RefinedCredits(c: Credit, right: Boolean) {
    Column(Modifier.fillMaxWidth()) {
        CompactCredits(c, Modifier.fillMaxWidth(), right)
        Box(Modifier.height(24.dp))
    }
}

@Suppress("unused") private val keepFull = Modifier.fillMaxHeight()
