package com.autoclip.studio.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.autoclip.studio.core.QualityMode
import com.autoclip.studio.core.SubtitleCue
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@UnstableApi
class VideoExporter(private val context: Context) {

    class ExportFailed(message: String, cause: Throwable?) : Exception(message, cause)

    /**
     * Exports [startMs, endMs) of [source] to [output].
     *
     * FAST    -> no re-encode (stream copy). Cut points snap to the nearest keyframe,
     *            so a cut can land up to ~2 s early. Zero quality loss, ~20x realtime.
     * PRECISE -> re-encode H.264/AAC at [sourceBitrate], frame-accurate cuts.
     * Any effect (9:16 reframe or burned subtitles) forces PRECISE.
     */
    suspend fun export(
        source: Uri,
        startMs: Long,
        endMs: Long,
        output: File,
        vertical: Boolean,
        cues: List<SubtitleCue>,
        mode: QualityMode,
        sourceBitrate: Int,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.Main) {
        output.parentFile?.mkdirs()
        if (output.exists()) output.delete()

        val videoEffects = buildList<Effect> {
            if (vertical) {
                add(
                    Presentation.createForWidthAndHeight(
                        1080, 1920, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                    )
                )
            }
            if (cues.isNotEmpty()) {
                val overlay: TextureOverlay = SubtitleOverlay(cues, startMs)
                add(OverlayEffect(ImmutableList.of(overlay)))
            }
        }

        val transmux = mode == QualityMode.FAST && videoEffects.isEmpty()

        val clipping = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .setStartsAtKeyFrame(transmux)
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(source)
            .setClippingConfiguration(clipping)
            .build()

        val edited = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(emptyList<AudioProcessor>(), videoEffects))
            .build()

        val composition = Composition.Builder(EditedMediaItemSequence(ImmutableList.of(edited)))
            .setTransmuxVideo(transmux)
            .setTransmuxAudio(transmux)
            .build()

        val bitrate = pickBitrate(sourceBitrate, vertical)
        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder().setBitrate(bitrate).build()
            )
            .setEnableFallback(true)
            .build()

        coroutineScope {
            suspendCancellableCoroutine { cont ->
                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactory)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(c: Composition, result: ExportResult) {
                            onProgress(100)
                            if (cont.isActive) cont.resume(output)
                        }

                        override fun onError(
                            c: Composition,
                            result: ExportResult,
                            e: ExportException
                        ) {
                            if (cont.isActive) {
                                cont.resumeWithException(
                                    ExportFailed(friendly(e), e)
                                )
                            }
                        }
                    })
                    .build()

                val poller = launch {
                    val holder = ProgressHolder()
                    while (cont.isActive) {
                        val state = transformer.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress)
                        delay(300)
                    }
                }

                cont.invokeOnCancellation {
                    poller.cancel()
                    runCatching { transformer.cancel() }
                    runCatching { if (output.exists()) output.delete() }
                }

                runCatching { transformer.start(composition, output.absolutePath) }
                    .onFailure { e ->
                        poller.cancel()
                        if (cont.isActive) cont.resumeWithException(ExportFailed(e.message ?: "start failed", e))
                    }
            }
        }
    }

    /** Extracts the clip's audio as M4A for transcription. Audio-only, no video decode. */
    suspend fun extractAudio(source: Uri, startMs: Long, endMs: Long, output: File): File =
        withContext(Dispatchers.Main) {
            output.parentFile?.mkdirs()
            if (output.exists()) output.delete()
            val clipping = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(startMs).setEndPositionMs(endMs).build()
            val item = MediaItem.Builder().setUri(source).setClippingConfiguration(clipping).build()
            val edited = EditedMediaItem.Builder(item).setRemoveVideo(true).build()
            val composition =
                Composition.Builder(EditedMediaItemSequence(ImmutableList.of(edited))).build()

            suspendCancellableCoroutine { cont ->
                val t = Transformer.Builder(context)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(c: Composition, r: ExportResult) {
                            if (cont.isActive) cont.resume(output)
                        }

                        override fun onError(c: Composition, r: ExportResult, e: ExportException) {
                            if (cont.isActive) cont.resumeWithException(ExportFailed(friendly(e), e))
                        }
                    }).build()
                cont.invokeOnCancellation { runCatching { t.cancel() } }
                t.start(composition, output.absolutePath)
            }
        }

    private fun pickBitrate(sourceBitrate: Int, vertical: Boolean): Int {
        val base = if (sourceBitrate in 500_000..60_000_000) sourceBitrate else 8_000_000
        // A 9:16 crop throws away pixels, so the same bitrate would waste space.
        return if (vertical) (base * 0.75).toInt().coerceIn(3_000_000, 16_000_000)
        else base.coerceAtMost(24_000_000)
    }

    private fun friendly(e: ExportException): String = when (e.errorCode) {
        ExportException.ERROR_CODE_DECODER_INIT_FAILED,
        ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
            "This device cannot decode that video format. Try Precise mode or convert the source."
        ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
        ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED ->
            "The hardware encoder refused these settings. Lower the resolution in Settings."
        ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
        ExportException.ERROR_CODE_IO_NO_PERMISSION ->
            "The source video is no longer accessible. Re-import it."
        ExportException.ERROR_CODE_MUXING_FAILED ->
            "Writing the output file failed. Free up storage and retry."
        else -> e.message ?: "Export failed (code ${e.errorCode})."
    }
}
