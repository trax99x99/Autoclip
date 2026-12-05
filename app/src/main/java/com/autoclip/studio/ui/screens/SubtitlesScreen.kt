package com.autoclip.studio.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoclip.studio.core.JobStore
import com.autoclip.studio.core.SubtitleCue
import com.autoclip.studio.subtitles.Srt
import com.autoclip.studio.ui.AppViewModel
import com.autoclip.studio.ui.SectionCard
import androidx.compose.runtime.collectAsState

@Composable
fun SubtitlesScreen(vm: AppViewModel) {
    val jobs by vm.jobs.collectAsState()
    val clips = jobs.flatMap { j -> j.clips.map { j.id to it } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Subtitle Editor", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Edit or paste SRT cues for any clip. Enable \"Burn subtitles\" and re-queue to render them into the video.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (clips.isEmpty()) {
            SectionCard("No clips yet") {
                Text("Create a split or AI job first.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }

        clips.forEach { (jobId, clip) ->
            var text by remember(clip.id, clip.cues.size) {
                mutableStateOf(cuesToSrt(clip.cues, clip.startMs))
            }
            SectionCard("${clip.title}  ·  ${clip.cues.size} cues") {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("SRT cues (00:00:00,000 --> 00:00:02,000)") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                    minLines = 4
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val parsed = Srt.parse(text).map {
                            it.copy(startMs = it.startMs + clip.startMs, endMs = it.endMs + clip.startMs)
                        }
                        JobStore.updateClip(jobId, clip.id) { c -> c.copy(cues = parsed, burnSubtitles = true) }
                    }) { Text("Save cues") }
                    OutlinedButton(onClick = {
                        JobStore.updateClip(jobId, clip.id) { c -> c.copy(cues = emptyList()) }
                        text = ""
                    }) { Text("Clear") }
                }
            }
        }
    }
}

private fun cuesToSrt(cues: List<SubtitleCue>, clipStartMs: Long): String {
    if (cues.isEmpty()) return ""
    val tmp = StringBuilder()
    var n = 1
    cues.forEach { c ->
        val s = (c.startMs - clipStartMs).coerceAtLeast(0)
        val e = (c.endMs - clipStartMs).coerceAtLeast(s + 200)
        tmp.append(n++).append('\n')
            .append(fmt(s)).append(" --> ").append(fmt(e)).append('\n')
            .append(c.text).append("\n\n")
    }
    return tmp.toString()
}

private fun fmt(ms: Long): String {
    val h = ms / 3_600_000; val mi = (ms % 3_600_000) / 60_000
    val se = (ms % 60_000) / 1000; val mil = ms % 1000
    return "%02d:%02d:%02d,%03d".format(h, mi, se, mil)
}
