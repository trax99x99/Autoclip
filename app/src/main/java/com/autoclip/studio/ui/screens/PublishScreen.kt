package com.autoclip.studio.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoclip.studio.core.ClipStatus
import com.autoclip.studio.core.PublishState
import com.autoclip.studio.share.TikTokShare
import com.autoclip.studio.ui.AppViewModel
import com.autoclip.studio.ui.SectionCard
import java.io.File

@Composable
fun PublishScreen(vm: AppViewModel) {
    val jobs by vm.jobs.collectAsState()
    val context = LocalContext.current
    var topic by remember { mutableStateOf("") }
    val ready = jobs.flatMap { j -> j.clips.filter { it.status == ClipStatus.DONE }.map { j.id to it } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("TikTok Publishing", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            if (TikTokShare.isTikTokInstalled(context))
                "TikTok is installed. Each clip opens the TikTok editor with its caption copied to the clipboard."
            else "TikTok not detected. Clips open the system share sheet instead.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionCard("Hashtag topic (optional)") {
            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                label = { Text("e.g. podcast, football, comedy") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        if (ready.isEmpty()) {
            SectionCard("Nothing to publish") {
                Text("Finished clips will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }

        ready.forEach { (jobId, clip) ->
            val caption = remember(clip.id, topic) { vm.captionFor(clip, topic) }
            SectionCard(clip.title) {
                Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(
                    when (clip.publishState) {
                        PublishState.PUBLISHED -> "Marked published ✓"
                        PublishState.SHARED -> "Sent to TikTok — confirm after posting"
                        PublishState.NOT_SHARED -> "Not shared yet"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (clip.publishState == PublishState.PUBLISHED) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = {
                        clip.outputPath?.let {
                            TikTokShare.shareToTikTok(context, File(it), caption)
                            vm.markShared(jobId, clip.id)
                        }
                    }) { Text("Send to TikTok") }
                    OutlinedButton(onClick = { vm.markPublished(jobId, clip.id) }) { Text("Mark posted") }
                }
            }
        }
    }
}
