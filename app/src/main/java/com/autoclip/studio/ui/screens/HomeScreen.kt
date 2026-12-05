package com.autoclip.studio.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import com.autoclip.studio.core.JobStatus
import com.autoclip.studio.ui.AppViewModel
import com.autoclip.studio.ui.Screen
import com.autoclip.studio.ui.SectionCard
import com.autoclip.studio.ui.StatRow

@UnstableApi
@Composable
fun HomeScreen(vm: AppViewModel, nav: NavHostController) {
    val jobs by vm.jobs.collectAsState()
    val active = jobs.count { it.status == JobStatus.RUNNING || it.status == JobStatus.QUEUED }
    val done = jobs.count { it.status == JobStatus.DONE }
    val clips = jobs.sumOf { it.doneCount }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("AutoClip Studio", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Turn long videos into vertical clips ready for TikTok.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionCard("At a glance") {
            StatRow("Active jobs", active.toString())
            StatRow("Finished jobs", done.toString())
            StatRow("Clips produced", clips.toString())
        }

        SectionCard("Start here") {
            Button(onClick = { nav.navigate(Screen.Import.route) }, modifier = Modifier.fillMaxWidth()) {
                Text("Import a video")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { nav.navigate(Screen.Smart.route) }, modifier = Modifier.fillMaxWidth()) {
                Text("Auto-detect viral moments")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { nav.navigate(Screen.Queue.route) }, modifier = Modifier.fillMaxWidth()) {
                Text("View export queue")
            }
        }

        SectionCard("How it works") {
            Text(
                "1. Import a long video (50+ min supported).\n" +
                    "2. Split it into fixed segments, or let AI Clips find the best moments.\n" +
                    "3. Clips export as 9:16 MP4 in the background.\n" +
                    "4. Send each clip to TikTok from the TikTok tab — no API key needed.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
