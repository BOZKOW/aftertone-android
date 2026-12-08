package io.github.bozkow.vibevisualizer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bozkow.vibevisualizer.audio.Audio
import io.github.bozkow.vibevisualizer.core.Config
import io.github.bozkow.vibevisualizer.core.Net
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.Server
import io.github.bozkow.vibevisualizer.core.Vibe
import io.github.bozkow.vibevisualizer.engine.E
import io.github.bozkow.vibevisualizer.engine.FilePicker
import io.github.bozkow.vibevisualizer.engine.Lyr
import io.github.bozkow.vibevisualizer.engine.Ping
import io.github.bozkow.vibevisualizer.engine.Sync
import io.github.bozkow.vibevisualizer.spotify.Spotify
import io.github.bozkow.vibevisualizer.spotify.SpotifyApp
import kotlinx.coroutines.launch
import org.json.JSONObject

/** The first-run setup guide: music sources, shared lyrics, sound for the bars, and a few choices. */
@Composable
fun SetupWizard() {
    var useFile by remember { mutableStateOf(true) }
    var useSp by remember { mutableStateOf(true) }
    // (no Spotify login step since 0.57.0: the Spotify app is followed through Android, with notification access in "sound")
    val steps = listOf("welcome", "server") + (if (S.lyrics) listOf("lyrics") else emptyList()) + listOf("sound", "finish")
    var i by remember { mutableIntStateOf(0) }
    val cur = steps[i.coerceIn(0, steps.size - 1)]
    val done = { Vibe.cfg.saveSetup(true); E.wizard = false }
    BackHandler { if (i > 0) i-- else done() }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout).union(WindowInsets.ime))) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { steps.indices.forEach { k -> Box(Modifier.size(if (k == i) 22.dp else 8.dp, 8.dp).clip(CircleShape).background(if (k <= i) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = .2f))) } }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = done) { Text("Skip setup") }
            }
            AnimatedContent(cur, Modifier.weight(1f), transitionSpec = { (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut()) }, label = "wz") { st ->
                Column(Modifier.fillMaxSize().fadeEdges(24.dp, 24.dp).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {   // at rest clear of the fades
                    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                        when (st) {
                            "welcome" -> Welcome(useFile, useSp, { useFile = it }, { useSp = it })
                            "server" -> ServerStep()
                            "lyrics" -> LyricsStep()
                            "sound" -> SoundStep()
                            else -> FinishStep()
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                if (cur == "finish" && (useFile || (useSp && !Spotify.connected))) Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (useFile) VTonalButton(onClick = { done(); FilePicker.pickAudio() }, Modifier.weight(1f)) { Text("Play songs", maxLines = 1) }
                    if (useSp && !Spotify.connected) VTonalButton(onClick = { done(); SpotifyApp.open(Vibe.app) }, Modifier.weight(1f)) { Text("Open Spotify", maxLines = 1) }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (i > 0) TextButton(onClick = { i-- }) { Text("Back") }
                    Spacer(Modifier.weight(1f))
                    VButton(onClick = { if (i >= steps.size - 1) { done(); if (Spotify.connected) E.setSource("spotify") } else i++ }, enabled = !(cur == "welcome" && !useFile && !useSp)) {
                        Text(if (i >= steps.size - 1) "Start" else "Next")
                    }
                }
            }
        }
    }
}

@Composable private fun H(t: String) = Text(t, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-.4).sp, color = Color.White, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
@Composable private fun P(t: String) = Text(t, fontSize = 15.sp, lineHeight = 21.sp, color = Color.White.copy(alpha = .78f), modifier = Modifier.padding(bottom = 8.dp))
@Composable private fun Step(n: Int, t: String, ok: Boolean = false, body: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(if (ok) Color(0xFF1ED760) else Color.White.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
            if (ok) Icon(Icons.Rounded.CheckCircle, null, Modifier.size(26.dp), tint = Color(0xFF0B3D1E)) else Text("$n", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(t, fontSize = 14.5.sp, lineHeight = 20.sp, color = Color.White); body() }
    }
}

@Composable
private fun Welcome(f: Boolean, s: Boolean, setF: (Boolean) -> Unit, setS: (Boolean) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) { AppLogo(80.dp, Modifier.padding(top = 20.dp)) }
    H("Welcome to Aftertone")
    P("Your music, brought to life with audio-reactive bars, moving backgrounds and album artwork. Add synced lyrics if you want them. No account or personal server needed.")
    @Composable fun opt(on: Boolean, t: String, d: String, set: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).choiceCard(on, RoundedCornerShape(20.dp), .06f).clickable { set(!on) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(t, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White); Text(d, fontSize = 13.sp, color = Color.White.copy(alpha = .7f)) }
            Checkbox(on, null)
        }
    }
    opt(f, "Your own audio files", "MP3, FLAC, WAV and more, with cover art and synced lyrics. They keep playing in the background.", setF)
    opt(s, "Music apps", "Follow Spotify and other Android music apps through their player controls. Spotify tracks can also show Canvas.", setS)
}

@Composable
private fun ServerStep() {
    H("Optional lyrics")
    P("Music visualization works without this step. Enable Lyrics if you want them, then verify this installation for the shared service. No login or API key needed; you can also do this later.")
    HostedSettings()
}

@Composable
private fun LyricsStep() {
    H("Lyrics sources")
    P("Your source order sets the preference. A slow source does not have to hold back another answer, and better word timing can replace it. Choose sources and optional source merging in Settings → Lyrics.")
    Step(1, "Spicy Lyrics: verify this installation in Enable Lyrics. No account or personal server is needed.", ok = io.github.bozkow.vibevisualizer.core.HostedBackend.ready())
    Step(2, "LRCLIB and NetEase Cloud Music: no setup. AMLL TTML DB too. You can also add your own .lrc or .ttml files.", ok = true)
    Step(3, "Translation and romanization: extra buttons appear when available. Choose your language and service in Settings → Translation.", ok = true)
    Step(4, "Timing follows Android’s player position, including pause and seek. Adjust a song, music app or audio output in Settings → Lyrics timing.", ok = true)
}

@Composable
private fun SoundStep() {
    H("Sound for the bars")
    P("Bass, mids and treble react independently to local audio. Your own files work straight away; music apps need the permissions below. Audio is not uploaded.")
    val perm = remember { mutableStateOf(Audio.permitted()) }
    Step(1, "Phone audio: allow microphone permission so Android’s Visualizer can provide the spectrum. Availability depends on the music app and device. Microphone input is a separate choice in Settings → Visualizer.", ok = perm.value) {
        if (!perm.value) VTonalButton(onClick = { Perms.mic { ok -> perm.value = ok; if (ok) S.set("aCap", "phone") } }, Modifier.padding(top = 6.dp)) { Text("Allow") }
    }
    val acc = SpotifyApp.access.value
    Step(2, "Song detection, playback timing and controls: allow notification access to discover Android media sessions from Spotify and other music apps. Aftertone does not read notification contents. Available controls depend on the music app.", ok = acc) {
        if (!acc) VTonalButton(onClick = { Perms.notificationAccess() }, Modifier.padding(top = 6.dp)) { Text("Open notification access") }
    }
    P("Playing on another device? The bars stay off without local audio. Lyrics, timing and controls can continue while Spotify exposes a usable Android session; otherwise open Spotify to reconnect.")
    LaunchedEffect(Unit) { SpotifyApp.refresh(Vibe.app) }
}

@Composable
private fun FinishStep() {
    H("You’re all set")
    P("Choose a few preferences. Everything remains available in Settings.")
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text("The bars", fontWeight = FontWeight.Bold, color = Color.White); Text("A strip of bars moving with the music, under the lyrics and the cover.", fontSize = 13.sp, color = Color.White.copy(alpha = .65f)) }
        Icon(Icons.Rounded.CheckCircle, "Always enabled", tint = MaterialTheme.colorScheme.primary)
    }
    Text("Lyrics credits", fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(top = 8.dp))
    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("corner" to "Bottom-left corner", "lyrics" to "Under the lyrics").forEach { (k, l) ->
            if (S.credPos == k) VButton(onClick = {}) { Text(l) } else VTonalButton(onClick = { S.set("credPos", k) }) { Text(l) }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text("Low performance mode", fontWeight = FontWeight.Bold, color = Color.White); Text("Disables blur and interface animations while keeping the bars, video and lyric word fill.", fontSize = 13.sp, color = Color.White.copy(alpha = .65f)) }
        VSwitch(S.low, { S.set("low", it) })
    }
    Text("Good to know", fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(top = 16.dp))
    Hint("Tap the screen to show playback controls. Customize four shortcuts beside Settings in the bottom island. Tap a lyric line to seek, or scroll to look around.")
    Hint("Spotify Canvas and animated album artwork are available when a matching video exists. Portrait Canvas softens while lyrics are active and clears during supported lyric breaks; landscape keeps its sharp stage. Adjust these in Settings → Canvas and Player screen.")
    Hint("Try picture-in-picture, the in-app always-on display (AOD) or the home screen widget. Change glass and background styles in Settings. If something fails, Help & about has a local error log, Copy debug info and Report a problem. Service status: status.bozkow.cz.")
}

@Suppress("unused") private val keepCfg = Config
