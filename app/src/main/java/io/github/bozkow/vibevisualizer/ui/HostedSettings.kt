package io.github.bozkow.vibevisualizer.ui
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import io.github.bozkow.vibevisualizer.core.HostedBackend

@Composable
fun HostedSettings() {
    val context = LocalContext.current
    Hint("Community lyrics use Vibe Visualizer’s shared service over HTTPS. No account, personal server, or Tailscale is needed. Provider keys stay on the server.")
    VButton(onClick = { HostedBackend.verify(context) }) {
        Text(if (HostedBackend.ready()) "Verify this installation again" else "Enable community lyrics")
    }
    Hint(if (HostedBackend.ready()) "This installation is verified." else "A browser check helps protect the service from automated abuse. Other sources and your lyrics files work without it.")
}
