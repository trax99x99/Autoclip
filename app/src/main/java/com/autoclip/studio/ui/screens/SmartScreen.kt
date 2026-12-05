package com.autoclip.studio.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import com.autoclip.studio.core.AppSettings
import com.autoclip.studio.core.QualityMode
import com.autoclip.studio.ui.AppViewModel
import com.autoclip.studio.ui.Screen
import com.autoclip.studio.ui.SectionCard

@UnstableApi
@Composable
fun SmartScreen(vm: AppViewModel, nav: NavHostController) {
    val info by vm.current.collectAsState()
    var clipLen by remember { mutableStateOf(AppSettings.smartClipSeconds.toFloat()) }
    var clipCount by remember { mutableStateOf(AppSettings.smartClipCount.toFloat()) }
    var vertical by remember { mutableStateOf(AppSettings.verticalByDefault) }
    var burn by remember { mutableStateOf(AppSettings.burnSubtitles) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("AI Clip Finder", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Scores the video on speech density, audio peaks and scene changes, then exports the top moments. Runs fully offline.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (info == null) {
            SectionCard("No video loaded") {
                Text("Import a video first from the Import tab.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }

        SectionCard("Clip length: ${clipLen.toInt()}s") {
            Slider(value = clipLen, onValueChange = { clipLen = it }, valueRange = 10f..90f, steps = 7)
        }
        SectionCard("How many clips: ${clipCount.toInt()}") {
            Slider(value = clipCount, onValueChange = { clipCount = it }, valueRange = 2f..20f, steps = 17)
        }
        SectionCard("Options") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("9:16 vertical", Modifier.weight(1f))
                Switch(checked = vertical, onCheckedChange = { vertical = it })
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Burn subtitles")
                    Text(
                        if (com.autoclip.studio.subtitles.Transcriber.isAvailable)
                            "Transcription key set — subtitles will be generated."
                        else "Needs a transcription key in Settings, or add cues in Subtitles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = burn, onCheckedChange = { burn = it })
            }
        }

        Button(
            onClick = {
                AppSettings.smartClipSeconds = clipLen.toInt()
                AppSettings.smartClipCount = clipCount.toInt()
                vm.createSmartJob(vertical, burn, QualityMode.PRECISE)
                nav.navigate(Screen.Queue.route)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Find best moments & queue") }
    }
}
