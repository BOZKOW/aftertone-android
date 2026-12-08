package io.github.bozkow.vibevisualizer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bozkow.vibevisualizer.BuildConfig
import io.github.bozkow.vibevisualizer.core.HostedConfig
import io.github.bozkow.vibevisualizer.engine.Updates
import kotlinx.coroutines.launch

/** No normal player/settings route is composed while a valid server policy blocks this build. */
@Composable
fun RequiredUpdateScreen() {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Color(0xFF07070C)).systemBarsPadding()
        .verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("Update required", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Hint("This version of Aftertone is no longer supported. Install a supported update to continue. Your saved settings and files stay on this phone.")
        Hint("Installed: ${BuildConfig.VERSION_NAME}")
        if (Updates.downloading) Hint("${Updates.stage} ${(Updates.progress * 100).toInt()}%")
        else Updates.latest?.let { release -> VButton(onClick = { Updates.install(release) }) { Text("Install update") } }
        VOutlinedButton(onClick = { Updates.checkApp(true) }) { Text("Check for updates") }
        Hint(Updates.appStat)
        VOutlinedButton(onClick = { openUrl("https://github.com/BOZKOW/aftertone-android/releases") }) { Text("Open downloads") }
        VOutlinedButton(onClick = { scope.launch { HostedConfig.refresh(force = true) } }) { Text("Retry service check") }
        VOutlinedButton(onClick = { openUrl("https://status.bozkow.cz") }) { Text("Service status") }
    }
    AskDialog()
}
