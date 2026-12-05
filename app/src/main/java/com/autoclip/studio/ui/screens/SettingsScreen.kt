package com.autoclip.studio.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.autoclip.studio.core.AppSettings
import com.autoclip.studio.ui.SectionCard

@Composable
fun SettingsScreen() {
    var apiKey by remember { mutableStateOf(AppSettings.transcribeApiKey) }
    var baseUrl by remember { mutableStateOf(AppSettings.transcribeBaseUrl) }
    var model by remember { mutableStateOf(AppSettings.transcribeModel) }
    var subLang by remember { mutableStateOf(AppSettings.subtitleLanguage) }
    var saved by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        SectionCard("Subtitle language") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ar" to "Arabic", "en" to "English", "fr" to "French").forEach { (code, name) ->
                    FilterChip(selected = subLang == code, onClick = { subLang = code }, label = { Text(name) })
                }
            }
        }

        SectionCard("Optional cloud transcription") {
            Text(
                "Speech-to-text needs an external service. Leave the key empty to keep everything offline — you can still add subtitles by hand in the Subtitle Editor. Translation to AR/EN/FR runs on-device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("API base URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model (e.g. whisper-1)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = apiKey, onValueChange = { apiKey = it },
                label = { Text("API key") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
        }

        SectionCard("Defaults") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("9:16 vertical by default", Modifier.weight(1f))
                var v by remember { mutableStateOf(AppSettings.verticalByDefault) }
                Switch(checked = v, onCheckedChange = { v = it; AppSettings.verticalByDefault = it })
            }
        }

        Button(
            onClick = {
                AppSettings.transcribeApiKey = apiKey
                AppSettings.transcribeBaseUrl = baseUrl
                AppSettings.transcribeModel = model
                AppSettings.subtitleLanguage = subLang
                saved = true
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save settings") }

        if (saved) Text("Saved.", color = MaterialTheme.colorScheme.secondary)

        SectionCard("About") {
            Text(
                "AutoClip Studio renders with AndroidX Media3 Transformer. No FFmpeg, no unofficial TikTok APIs. Clips are saved to Android/data/com.autoclip.studio/files/AutoClip/.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
