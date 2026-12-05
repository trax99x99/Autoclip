package com.autoclip.studio.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.autoclip.studio.core.ClipStatus
import com.autoclip.studio.core.JobStatus
import com.autoclip.studio.ui.AppViewModel
import com.autoclip.studio.ui.LabeledProgress
import com.autoclip.studio.ui.SectionCard

@UnstableApi
@Composable
fun QueueScreen(vm: AppViewModel) {
    val jobs by vm.jobs.collectAsState()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Export Queue", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.pause() }) { Text("Pause") }
            TextButton(onClick = { vm.resume() }) { Text("Resume") }
        }

        if (jobs.isEmpty()) {
            SectionCard("Empty") {
                Text("No jobs yet. Split a video or run the AI clip finder.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }

        jobs.sortedByDescending { it.createdAt }.forEach { job ->
            SectionCard("${job.projectName}  ·  ${job.type.name}") {
                Text(
                    "Status: ${job.status.name.lowercase()}" +
                        if (job.clips.isNotEmpty()) "  ·  ${job.doneCount}/${job.clips.size} clips" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                if (job.clips.isEmpty() && job.status == JobStatus.RUNNING) {
                    LabeledProgress("Analyzing", job.analysisProgress)
                } else {
                    LabeledProgress("Overall", job.overallProgress)
                }
                job.error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                job.clips.forEach { clip ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(clip.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        when (clip.status) {
                            ClipStatus.DONE -> Text("✓ done", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                            ClipStatus.RUNNING -> Text("${job.clipProgress}%", style = MaterialTheme.typography.bodySmall)
                            ClipStatus.FAILED -> TextButton(onClick = { vm.retryClip(job.id, clip.id) }) { Text("Retry") }
                            ClipStatus.PENDING -> Text("queued", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    clip.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (job.status == JobStatus.RUNNING || job.status == JobStatus.QUEUED) {
                        OutlinedButton(onClick = { vm.cancel(job.id) }) { Text("Cancel") }
                    }
                    OutlinedButton(onClick = { vm.deleteJob(job.id) }) { Text("Remove") }
                }
            }
        }
    }
}
