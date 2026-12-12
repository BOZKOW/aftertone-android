package io.github.bozkow.vibevisualizer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bozkow.vibevisualizer.core.*
import io.github.bozkow.vibevisualizer.engine.*

private data class ServiceLink(val key: String, val name: String, val url: String, val label: String = "Provider website", val lyrics: Boolean = true)
private val serviceLinks = listOf(
    ServiceLink("helper", "Aftertone service", HostedBackend.STATUS, "Status page", false),
    ServiceLink("canvas", "Spicy Canvas", "https://status.spicylyrics.org/", "Status page", false),
    ServiceLink("avatar", "Creator profile pictures", "https://discordstatus.com/", "Discord status", false),
    ServiceLink("apple", "Apple Music artwork", "https://www.apple.com/support/systemstatus/", "Apple status", false),
    ServiceLink("spicy", "Spicy Lyrics", "https://status.spicylyrics.org/", "Status page"),
    ServiceLink("spotifylyr", "Musixmatch via Spotify", "https://community.spotify.com/t5/Ongoing-Issues/idb-p/ongoing_issues", "Spotify issues"),
    ServiceLink("lrclib", "LRCLIB", "https://lrclib.net/"),
    ServiceLink("amll", "AMLL TTML DB", "https://github.com/amll-dev/amll-ttml-db", "Project page"),
    ServiceLink("unison", "Unison", "https://unison.boidu.dev/"),
    ServiceLink("lrcmux", "LRCMux", "https://api.lrcmux.dev/"),
    ServiceLink("lrcred", "lrc.red", "https://lrc.red/"),
    ServiceLink("netease", "NetEase Cloud Music", "https://music.163.com/"),
    ServiceLink("kugou", "KuGou", "https://www.kugou.com/"),
    ServiceLink("qq", "QQ Music", "https://y.qq.com/"),
    ServiceLink("kuwo", "Kuwo", "https://www.kuwo.cn/"),
    ServiceLink("google", "Google Translate", "https://translate.google.com/"),
    ServiceLink("deepl", "DeepL", "https://www.deepl.com/"),
    ServiceLink("libre", "LibreTranslate", "https://github.com/LibreTranslate/LibreTranslate", "Project page"),
    ServiceLink("ai", "OpenAI / compatible translation", "https://status.openai.com/", "OpenAI status; custom hosts may differ"),
    ServiceLink("gemini", "Gemini translation", "https://aistudio.google.com/", "Provider website")
)

@Composable
internal fun ServiceStatusSheet() {
    E.sec.intValue
    DisposableEffect(Unit) { Ping.open = true; Ping.kick(); onDispose { Ping.open = false } }
    Text("Service status", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Hint("Request results are from this app, not a global outage check. Status links open the provider’s own page; other links are labeled as websites or project pages.")
    val problems = E.problems(false)
    val failures = Lyr.lookupLog.filter { it.st.startsWith("failed",true) }
    if (problems.isNotEmpty() || failures.isNotEmpty()) {
        Text("Current problems", color = Color(0xFFFFB4AB), fontWeight = FontWeight.Bold)
        for (problem in problems) StatusCard {
            Text(problem.t, color = Color.White, fontWeight = FontWeight.SemiBold)
            if (problem.s.isNotBlank()) Hint(problem.s)
            problem.act?.let { action -> VOutlinedButton(onClick = { action.fn?.invoke() }) { Text(action.label) } }
        }
        for (failure in failures) StatusCard {
            Text(Lyr.PROVIDERS[failure.p] ?: failure.p, color = Color.White, fontWeight = FontWeight.SemiBold)
            Hint(failure.st)
        }
    }
    val listed = serviceLinks.map { it.key }.toSet()
    val otherFailures = Net.stats.filter { (key, stat) -> key !in listed && (stat.status == null || stat.status >= 400 && stat.status != 404) }
    if (otherFailures.isNotEmpty()) {
        Text("Other recent request failures", color = Color(0xFFFFB4AB), fontWeight = FontWeight.Bold)
        for ((key, stat) in otherFailures) StatusCard {
            Text(key, color = Color.White, fontWeight = FontWeight.SemiBold)
            Hint(stat.status?.let { "Last request: HTTP $it" } ?: "Last request failed before an HTTP response.")
        }
    }
    for (service in serviceLinks.filter { S.lyrics || !it.lyrics }) StatusCard {
        Text(service.name, color = Color.White, fontWeight = FontWeight.SemiBold)
        val stat = Net.stats[service.key]
        val lookup = Lyr.lookupLog.lastOrNull { it.p == (if (service.key == "spotifylyr") "spotify" else service.key) }
        val detail = when {
            service.key == "spotifylyr" && !HostedConfig.spotifyLyricsAvailable -> "Not enabled on the hosted service. Spotify playback and detection do not grant access to Musixmatch lyrics."
            lookup != null && lookup.st.startsWith("failed",true) -> lookup.st
            stat == null -> "No request result recorded."
            stat.status == null -> "Last request failed before an HTTP response."
            stat.status == 404 -> "Last request returned no matching content (HTTP 404)."
            stat.status == 429 -> "Last request was rate limited (HTTP 429)."
            stat.status !in 200..299 -> "Last request failed: HTTP ${stat.status}."
            else -> "Last request succeeded · ${stat.ms ?: 0} ms."
        }
        Hint(detail)
        VOutlinedButton(onClick = { openUrl(service.url) }) { Text(service.label) }
    }
    if (S.lyrics) Hint("Local LRC and TTML files are read on this phone and have no external status page.")
    VOutlinedButton(onClick = { E.closeSheet(); E.openSettings(); E.settingsPage = "help" }) { Text("Help & about") }
}

@Composable
private fun StatusCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).glass(RoundedCornerShape(22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
}
