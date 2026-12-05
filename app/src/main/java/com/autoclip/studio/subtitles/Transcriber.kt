package com.autoclip.studio.subtitles

import com.autoclip.studio.core.AppSettings
import com.autoclip.studio.core.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object Transcriber {

    class TranscriptionError(message: String) : Exception(message)

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(300, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .build()

    val isAvailable: Boolean get() = AppSettings.transcriptionEnabled

    /** Returns cues offset to the absolute timeline by [clipStartMs]. */
    suspend fun transcribe(
        audio: File,
        clipStartMs: Long,
        language: String?
    ): List<SubtitleCue> = withContext(Dispatchers.IO) {
        val key = AppSettings.transcribeApiKey
        if (key.isBlank()) throw TranscriptionError("No transcription API key set in Settings.")
        if (!audio.exists() || audio.length() == 0L) throw TranscriptionError("Audio extraction produced no data.")

        val url = AppSettings.transcribeBaseUrl.trimEnd('/') + "/audio/transcriptions"
        val bodyBuilder = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("model", AppSettings.transcribeModel)
            .addFormDataPart("response_format", "verbose_json")
            .addFormDataPart(
                "file", audio.name,
                audio.asRequestBody("audio/mp4".toMediaType())
            )
        if (!language.isNullOrBlank() && language != "auto") {
            bodyBuilder.addFormDataPart("language", language)
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $key")
            .post(bodyBuilder.build())
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw TranscriptionError("Transcription failed (${resp.code}): ${raw.take(300)}")
            }
            parseVerbose(raw, clipStartMs)
        }
    }

    private fun parseVerbose(raw: String, clipStartMs: Long): List<SubtitleCue> {
        val json = JSONObject(raw)
        val segments = json.optJSONArray("segments")
        if (segments == null) {
            val text = json.optString("text").trim()
            return if (text.isEmpty()) emptyList()
            else listOf(SubtitleCue(clipStartMs, clipStartMs + 4000, text))
        }
        val cues = mutableListOf<SubtitleCue>()
        for (i in 0 until segments.length()) {
            val seg = segments.getJSONObject(i)
            val start = (seg.optDouble("start", 0.0) * 1000).toLong() + clipStartMs
            val end = (seg.optDouble("end", 0.0) * 1000).toLong() + clipStartMs
            val text = seg.optString("text").trim()
            if (text.isNotEmpty()) cues += SubtitleCue(start, end.coerceAtLeast(start + 200), text)
        }
        return cues
    }
}
