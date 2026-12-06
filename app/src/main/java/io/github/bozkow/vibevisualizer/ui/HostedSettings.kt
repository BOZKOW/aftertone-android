package io.github.bozkow.vibevisualizer.ui
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import io.github.bozkow.vibevisualizer.core.HostedBackend

@Composable
fun HostedSettings() {
    val context = LocalContext.current
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text("Enable Lyrics", modifier = androidx.compose.ui.Modifier.weight(1f))
        VSwitch(io.github.bozkow.vibevisualizer.core.S.lyrics, { io.github.bozkow.vibevisualizer.core.S.set("lyricsEnabled", it) })
    }
    if (!io.github.bozkow.vibevisualizer.core.S.lyrics) return
    Hint("Lyrics use Vibe Visualizer’s shared service over HTTPS. No account or personal server is needed. Provider keys stay on the server.")
    VButton(onClick = { HostedBackend.verify(context) }) {
        Text(if (HostedBackend.ready()) "Verify this installation again" else "Verify this installation")
    }
    VOutlinedButton(onClick = { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(HostedBackend.STATUS))) }) { Text("Service status") }
    Hint(if (HostedBackend.ready()) "This installation is verified." else "A browser check helps protect the service from automated abuse. Other sources and your lyrics files work without it.")
}
