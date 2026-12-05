package com.autoclip.studio.work

import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.media3.common.util.UnstableApi
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.autoclip.studio.analysis.AudioAnalyzer
import com.autoclip.studio.analysis.ClipScorer
import com.autoclip.studio.analysis.SceneAnalyzer
import com.autoclip.studio.core.AppSettings
import com.autoclip.studio.core.ClipStatus
import com.autoclip.studio.core.Job
import com.autoclip.studio.core.JobStatus
import com.autoclip.studio.core.JobStore
import com.autoclip.studio.core.JobType
import com.autoclip.studio.media.VideoExporter
import com.autoclip.studio.subtitles.Srt
import com.autoclip.studio.subtitles.SubtitleTranslator
import com.autoclip.studio.subtitles.Transcriber
import kotlinx.coroutines.CancellationException
import java.io.File

@UnstableApi
class ProcessingWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val exporter = VideoExporter(appContext)

    override suspend fun getForegroundInfo(): ForegroundInfo = foreground("Preparing…", 0, true)

    override suspend fun doWork(): Result {
        setForeground(foreground("Starting", 0, true))
        try {
            while (true) {
                val job = JobStore.nextRunnable() ?: break
                if (job.status == JobStatus.PAUSED) break
                processJob(job)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            return Result.failure()
        }
        return Result.success()
    }

    private suspend fun processJob(initial: Job) {
        val id = initial.id
        JobStore.update(id) { it.copy(status = JobStatus.RUNNING, error = null) }
        val uri = Uri.parse(initial.sourceUri)

        // 1. Build the clip plan for smart jobs that have not been analysed yet.
        var job = JobStore.get(id) ?: return
        if (job.type == JobType.SMART_CLIPS && job.clips.isEmpty()) {
            setForeground(foreground("Analysing audio", 0, false))
            val energy = AudioAnalyzer.analyze(appContext, uri, job.sourceDurationMs) { p ->
                JobStore.update(id) { it.copy(analysisProgress = p / 2) }
            }
            setForeground(foreground("Analysing scenes", 50, false))
            val scenes = SceneAnalyzer.analyze(appContext, uri, job.sourceDurationMs) { p ->
                JobStore.update(id) { it.copy(analysisProgress = 50 + p / 2) }
            }
            val candidates = ClipScorer.findClips(
                energy, scenes, job.sourceDurationMs,
                AppSettings.smartClipSeconds * 1000L, AppSettings.smartClipCount
            )
            val specs = ClipScorer.toSpecs(
                candidates, AppSettings.verticalByDefault, AppSettings.burnSubtitles
            )
            JobStore.update(id) { it.copy(clips = specs, analysisProgress = 100) }
        }

        job = JobStore.get(id) ?: return
        val projectDir = File(outputRoot(), job.projectName).apply { mkdirs() }

        // 2. Export each pending clip.
        for (clip in job.clips) {
            val live = JobStore.get(id) ?: return
            if (live.status == JobStatus.PAUSED || live.status == JobStatus.CANCELLED) return
            if (clip.status == ClipStatus.DONE) continue

            JobStore.updateClip(id, clip.id) { it.copy(status = ClipStatus.RUNNING, error = null) }
            JobStore.update(id) { it.copy(currentClipIndex = clip.index, clipProgress = 0) }

            try {
                var cues = clip.cues

                // 2a. Optional transcription + translation.
                if (clip.burnSubtitles && cues.isEmpty() && Transcriber.isAvailable) {
                    setForeground(foreground("Transcribing clip ${clip.index}", percent(job, clip), false))
                    val audioFile = File(cacheDir(), "aud_${clip.id}.m4a")
                    runCatching {
                        exporter.extractAudio(uri, clip.startMs, clip.endMs, audioFile)
                        var t = Transcriber.transcribe(audioFile, clip.startMs, AppSettings.subtitleLanguage)
                        val target = AppSettings.subtitleLanguage
                        if (t.isNotEmpty()) {
                            t = SubtitleTranslator.translate(t, "auto", target, requireWifi = true)
                        }
                        cues = t
                    }
                    runCatching { audioFile.delete() }
                    if (cues.isNotEmpty()) JobStore.updateClip(id, clip.id) { it.copy(cues = cues) }
                }

                // 2b. Export the video.
                val name = "%s_%03d.mp4".format(job.projectName.take(16), clip.index)
                val outFile = File(projectDir, name)
                setForeground(foreground("Exporting clip ${clip.index}/${job.clips.size}", percent(job, clip), false))

                exporter.export(
                    source = uri,
                    startMs = clip.startMs,
                    endMs = clip.endMs,
                    output = outFile,
                    vertical = clip.vertical,
                    cues = cues,
                    mode = job.quality,
                    sourceBitrate = job.sourceBitrate
                ) { p ->
                    JobStore.update(id) { it.copy(clipProgress = p) }
                    runCatching {
                        setForegroundAsync(
                            foreground("Exporting clip ${clip.index}/${job.clips.size}", percent(job, clip, p), false)
                        )
                    }
                }

                // 2c. Sidecar SRT when we have cues.
                if (cues.isNotEmpty()) {
                    runCatching { Srt.write(cues, File(projectDir, name.removeSuffix(".mp4") + ".srt"), clip.startMs) }
                }

                JobStore.updateClip(id, clip.id) {
                    it.copy(status = ClipStatus.DONE, outputPath = outFile.absolutePath)
                }
            } catch (e: CancellationException) {
                JobStore.updateClip(id, clip.id) { it.copy(status = ClipStatus.PENDING) }
                throw e
            } catch (e: Throwable) {
                JobStore.updateClip(id, clip.id) {
                    it.copy(status = ClipStatus.FAILED, error = e.message ?: "Export failed")
                }
            }
        }

        val finished = JobStore.get(id) ?: return
        val anyFailed = finished.clips.any { it.status == ClipStatus.FAILED }
        JobStore.update(id) {
            it.copy(status = if (anyFailed) JobStatus.FAILED else JobStatus.DONE, clipProgress = 100)
        }
    }

    private fun percent(job: Job, clip: com.autoclip.studio.core.ClipSpec, clipP: Int = 0): Int {
        val total = job.clips.size.coerceAtLeast(1)
        val done = job.clips.count { it.status == ClipStatus.DONE }
        return ((done * 100 + clipP) / total).coerceIn(0, 100)
    }

    private fun outputRoot(): File =
        File(appContext.getExternalFilesDir(null), "AutoClip").apply { mkdirs() }

    private fun cacheDir(): File = File(appContext.cacheDir, "work").apply { mkdirs() }

    private fun foreground(text: String, progress: Int, indeterminate: Boolean): ForegroundInfo {
        val notif = Notifications.build(appContext, "AutoClip Studio", text, progress, indeterminate)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(Notifications.PROGRESS_NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(Notifications.PROGRESS_NOTIF_ID, notif)
        }
    }

    companion object {
        const val UNIQUE_WORK = "autoclip-queue"
    }
}
