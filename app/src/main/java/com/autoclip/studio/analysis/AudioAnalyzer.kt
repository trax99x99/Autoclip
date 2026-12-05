package com.autoclip.studio.analysis

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.sqrt

data class AudioEnergy(val windowMs: Int, val rms: FloatArray) {
    val count: Int get() = rms.size
    fun at(ms: Long): Float = rms.getOrElse((ms / windowMs).toInt()) { 0f }
}

object AudioAnalyzer {

    suspend fun analyze(
        context: Context,
        uri: Uri,
        durationMs: Long,
        windowMs: Int = 200,
        onProgress: (Int) -> Unit = {}
    ): AudioEnergy = withContext(Dispatchers.Default) {
        val slots = (durationMs / windowMs).toInt() + 2
        val sums = DoubleArray(slots)
        val counts = IntArray(slots)

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                extractor.setDataSource(pfd.fileDescriptor)
            } ?: return@withContext AudioEnergy(windowMs, FloatArray(0))

            var track = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    track = i; format = f; break
                }
            }
            if (track < 0 || format == null) return@withContext AudioEnergy(windowMs, FloatArray(0))

            extractor.selectTrack(track)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var pcmEncoding = 16
            var lastReported = -1

            while (!outputDone) {
                coroutineContext.ensureActive()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val size = extractor.readSampleData(buf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(
                                inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                when (val outIdx = codec.dequeueOutputBuffer(info, 10_000)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val of = codec.outputFormat
                        if (of.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = when (of.getInteger(MediaFormat.KEY_PCM_ENCODING)) {
                                4 -> 32  // ENCODING_PCM_FLOAT
                                else -> 16
                            }
                        }
                    }
                    MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit
                    else -> if (outIdx >= 0) {
                        if (info.size > 0) {
                            val out = codec.getOutputBuffer(outIdx)!!
                            out.position(info.offset)
                            out.limit(info.offset + info.size)
                            val slot = ((info.presentationTimeUs / 1000L) / windowMs).toInt()
                            if (slot in sums.indices) {
                                var sum = 0.0
                                var n = 0
                                if (pcmEncoding == 32) {
                                    val fb = out.order(ByteOrder.nativeOrder()).asFloatBuffer()
                                    while (fb.hasRemaining()) {
                                        val v = fb.get().toDouble(); sum += v * v; n++
                                    }
                                } else {
                                    val sb = out.order(ByteOrder.nativeOrder()).asShortBuffer()
                                    while (sb.hasRemaining()) {
                                        val v = sb.get() / 32768.0; sum += v * v; n++
                                    }
                                }
                                sums[slot] += sum
                                counts[slot] += n
                            }
                            if (durationMs > 0) {
                                val p = ((info.presentationTimeUs / 1000L) * 100 / durationMs)
                                    .toInt().coerceIn(0, 100)
                                if (p != lastReported) { lastReported = p; onProgress(p) }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            // A missing or broken audio track must not kill the whole analysis.
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }

        val rms = FloatArray(slots) { i ->
            if (counts[i] == 0) 0f else sqrt(sums[i] / counts[i]).toFloat()
        }
        onProgress(100)
        AudioEnergy(windowMs, rms)
    }
}
