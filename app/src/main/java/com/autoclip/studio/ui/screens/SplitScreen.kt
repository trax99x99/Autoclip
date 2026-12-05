package com.autoclip.studio.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
fun SplitScreen(vm: AppViewModel, nav: NavHostController, onPick: () -> Unit) {
    val info by vm.current.collectAsState()
    var seconds by remember { mutableStateOf(AppSettings.defaultSegmentSeconds) }
    var custom by remember { mutableStateOf("") }
    var vertical by remember { mutableStateOf(AppSettings.verticalByDefault) }
    var precise by remember { mutableStateOf(AppSettings.quality == QualityMode.PRECISE) }

    val presets = listOf(15, 30, 60, 90, 180)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Split Video", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        if (info == null) {
            SectionCard("No video loaded") {
                Button(onClick = onPick, modifier = Modifier.fillMaxWidth()) { Text("Choose video") }
            }
            return@Column
        }

        val i = info!!
        SectionCard("Source") {
            Text(
                "${i.displayName} · ${AppViewModel.formatDuration(i.durationMs)} · ${i.width}×${i.height}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard("Segment length") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { p ->
                    FilterChip(
                        selected = seconds == p && custom.isBlank(),
                        onClick = { seconds = p; custom = "" },
                        label = { Text("${p}s") }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = custom,
                onValueChange = { custom = it.filter { c -> c.isDigit() }.take(4) },
                label = { Text("Custom seconds") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            val effective = custom.toIntOrNull()?.coerceAtLeast(1) ?: seconds
            Spacer(Modifier.height(6.dp))
            val count = if (i.durationMs > 0) (i.durationMs / (effective * 1000L) + 1).toInt() else 0
            Text(
                "≈ $count segments of ${effective}s",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard("Output") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("9:16 vertical (TikTok)", Modifier.weight(1f))
                Switch(checked = vertical, onCheckedChange = { vertical = it })
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Precise cuts")
                    Text(
                        if (precise) "Frame-accurate, re-encodes (slower)"
                        else "Fast keyframe cuts, no re-encode",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = precise, onCheckedChange = { precise = it })
            }
            if (vertical && !precise) {
                Text(
                    "Vertical reframing always re-encodes, so Precise is used automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        Button(
            onClick = {
                val effective = custom.toIntOrNull()?.coerceAtLeast(1) ?: seconds
                vm.createSplitJob(
                    effective, vertical,
                    if (precise || vertical) QualityMode.PRECISE else QualityMode.FAST
                )
                nav.navigate(Screen.Queue.route)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Split & queue") }
    }
}
