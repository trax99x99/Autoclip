package com.autoclip.studio.subtitles

import com.autoclip.studio.core.SubtitleCue
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object SubtitleTranslator {

    class TranslationError(message: String) : Exception(message)

    fun code(lang: String): String = when (lang.lowercase()) {
        "ar", "arabic" -> TranslateLanguage.ARABIC
        "fr", "french" -> TranslateLanguage.FRENCH
        else -> TranslateLanguage.ENGLISH
    }

    suspend fun translate(
        cues: List<SubtitleCue>,
        sourceLang: String,
        targetLang: String,
        requireWifi: Boolean = true
    ): List<SubtitleCue> {
        val src = code(sourceLang)
        val tgt = code(targetLang)
        if (src == tgt) return cues

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(src)
            .setTargetLanguage(tgt)
            .build()
        val translator = Translation.getClient(options)
        try {
            val conditions = DownloadConditions.Builder().apply { if (requireWifi) requireWifi() }.build()
            awaitTask(translator.downloadModelIfNeeded(conditions))
            return cues.map { cue ->
                val translated = awaitTaskResult(translator.translate(cue.text))
                cue.copy(text = translated)
            }
        } catch (e: Exception) {
            throw TranslationError(e.message ?: "Translation failed. Connect to Wi-Fi to download the language model.")
        } finally {
            translator.close()
        }
    }

    private suspend fun awaitTask(task: com.google.android.gms.tasks.Task<Void>) =
        suspendCancellableCoroutine<Unit> { cont ->
            task.addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
                .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
        }

    private suspend fun awaitTaskResult(task: com.google.android.gms.tasks.Task<String>) =
        suspendCancellableCoroutine<String> { cont ->
            task.addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
        }
}
