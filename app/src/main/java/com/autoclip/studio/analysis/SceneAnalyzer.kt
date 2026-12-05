package com.autoclip.studio.analysis

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

data class SceneTrack(val stepMs: Long, val change: FloatArray) {
    fun at(ms: Long): Float = change.getOrElse((ms / stepMs).toInt()) { 0f }
}

object SceneAnalyzer {

    private const val W = 64
    private const val H = 36
    private const val MAX_SAMPLES = 1200

    suspend fun analyze(
        context: Context,
        uri: Uri,
        durationMs: Long,
        onProgress: (Int) -> Unit = {}
    ): SceneTrack = withContext(Dispatchers.Default) {
        if (durationMs <= 0) return@withContext SceneTrack(2000L, FloatArray(0))
        var stepMs = 2000L
        if (durationMs / stepMs > MAX_SAMPLES) stepMs = durationMs / MAX_SAMPLES
        val samples = (durationMs / stepMs).toInt().coerceAtLeast(1)
        val change = FloatArray(samples)

        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            var prev: IntArray? = null
            val pixels = IntArray(W * H)
            for (i in 0 until samples) {
                coroutineContext.ensureActive()
                val timeUs = i * stepMs * 1000L
                val bmp = runCatching { grabFrame(mmr, timeUs) }.getOrNull()
                if (bmp == null) { change[i] = 0f; continue }
                bmp.getPixels(pixels, 0, W, 0, 0, W, H)
                val hist = IntArray(16)
                for (p in pixels) {
                    val lum = ((p shr 16 and 0xFF) * 299 + (p shr 8 and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
                    hist[(lum shr 4).coerceIn(0, 15)]++
                }
                bmp.recycle()
                val p0 = prev
                change[i] = if (p0 == null) 0f else {
                    var d = 0
                    for (b in 0 until 16) d += abs(hist[b] - p0[b])
                    (d.toFloat() / (W * H * 2f)).coerceIn(0f, 1f)
                }
                prev = hist
                onProgress((i + 1) * 100 / samples)
            }
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
        } finally {
            runCatching { mmr.release() }
        }
        SceneTrack(stepMs, change)
    }

    private fun grabFrame(mmr: MediaMetadataRetriever, timeUs: Long): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            return mmr.getScaledFrameAtTime(
                timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, W, H
            )
        }
        val full = mmr.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: return null
        val scaled = Bitmap.createScaledBitmap(full, W, H, true)
        if (scaled !== full) full.recycle()
        return scaled
    }
}
