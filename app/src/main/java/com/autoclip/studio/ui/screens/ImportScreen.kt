package com.autoclip.studio.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoclip.studio.publish.TikTokUrlValidator
import com.autoclip.studio.ui.AppViewModel
import com.autoclip.studio.ui.SectionCard
import com.autoclip.studio.ui.StatRow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Composable
fun ImportScreen(vm: AppViewModel, onPick: () -> Unit) {
    val info by vm.current.collectAsState()
    val busy by vm.busy.collectAsState()
    var url by remember { mutableStateOf("") }
    var urlResult by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Import Video", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        SectionCard("From your phone") {
            Text(
                "Pick any video from storage. Files are read in a stream, so 50-minute and longer videos load without filling memory.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = onPick, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                Text(if (busy) "Reading…" else "Choose video")
            }
        }

        info?.let { i ->
            SectionCard("Loaded video") {
                StatRow("Name", i.displayName)
                StatRow("Duration", AppViewModel.formatDuration(i.durationMs))
                StatRow("Resolution", "${i.width}×${i.height}")
                StatRow("Bitrate", if (i.bitrate > 0) "${i.bitrate / 1000} kbps" else "unknown")
                StatRow("Audio", if (i.hasAudio) "yes" else "no")
            }
        }

        SectionCard("Paste a TikTok link") {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("https://www.tiktok.com/@user/video/…") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { urlResult = TikTokUrlValidator.validate(url).message },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Check link") }
            urlResult?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
