package com.autoclip.studio.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.util.UnstableApi
import com.autoclip.studio.core.AppSettings
import com.autoclip.studio.core.ClipSpec
import com.autoclip.studio.core.Job
import com.autoclip.studio.core.JobStatus
import com.autoclip.studio.core.JobStore
import com.autoclip.studio.core.JobType
import com.autoclip.studio.core.QualityMode
import com.autoclip.studio.media.MediaInfo
import com.autoclip.studio.media.MediaProbe
import com.autoclip.studio.media.SegmentPlanner
import com.autoclip.studio.publish.CaptionFactory
import com.autoclip.studio.work.QueueManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.viewModelScope

@UnstableApi
class AppViewModel(app: Application) : AndroidViewModel(app) {

    val jobs: StateFlow<List<Job>> = JobStore.jobs

    private val _current = MutableStateFlow<MediaInfo?>(null)
    val current: StateFlow<MediaInfo?> = _current.asStateFlow()

    private val _currentUri = MutableStateFlow<Uri?>(null)
    val currentUri: StateFlow<Uri?> = _currentUri.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()
    fun clearToast() { _toast.value = null }

    fun onVideoPicked(uri: Uri) {
        val ctx = getApplication<Application>()
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        _currentUri.value = uri
        _busy.value = true
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { MediaProbe.probe(ctx, uri) }
            _current.value = info
            _busy.value = false
            _toast.value = if (info.durationMs > 0)
                "Loaded ${info.displayName} · ${formatDuration(info.durationMs)}"
            else "Could not read that file. Pick an MP4/MOV video."
        }
    }

    fun createSplitJob(segmentSeconds: Int, vertical: Boolean, quality: QualityMode) {
        val info = _current.value ?: run { _toast.value = "Import a video first."; return }
        val uri = _currentUri.value ?: return
        if (info.durationMs <= 0) { _toast.value = "This file has no readable duration."; return }
        val clips = SegmentPlanner.plan(info.durationMs, segmentSeconds * 1000L, vertical)
        val job = Job(
            id = JobStore.newId(),
            type = JobType.SPLIT,
            sourceUri = uri.toString(),
            projectName = uniqueProject(info.displayName),
            sourceDurationMs = info.durationMs,
            sourceBitrate = info.bitrate,
            quality = quality,
            clips = clips
        )
        JobStore.add(job)
        QueueManager.start(getApplication())
        _toast.value = "Queued ${clips.size} segments."
    }

    fun createSmartJob(vertical: Boolean, burnSubtitles: Boolean, quality: QualityMode) {
        val info = _current.value ?: run { _toast.value = "Import a video first."; return }
        val uri = _currentUri.value ?: return
        if (info.durationMs <= 0) { _toast.value = "This file has no readable duration."; return }
        val job = Job(
            id = JobStore.newId(),
            type = JobType.SMART_CLIPS,
            sourceUri = uri.toString(),
            projectName = uniqueProject(info.displayName + "_smart"),
            sourceDurationMs = info.durationMs,
            sourceBitrate = info.bitrate,
            quality = quality
        )
        JobStore.add(job)
        QueueManager.start(getApplication())
        _toast.value = "Analyzing video for the best moments…"
    }

    fun retryClip(jobId: String, clipId: String) {
        JobStore.updateClip(jobId, clipId) { it.copy(status = com.autoclip.studio.core.ClipStatus.PENDING, error = null) }
        JobStore.update(jobId) { if (it.status == JobStatus.FAILED) it.copy(status = JobStatus.QUEUED) else it }
        QueueManager.start(getApplication())
    }

    fun pause() { QueueManager.pauseAll(getApplication()); _toast.value = "Paused." }
    fun resume() { QueueManager.resumeAll(getApplication()); _toast.value = "Resumed." }
    fun cancel(jobId: String) { QueueManager.cancel(getApplication(), jobId); _toast.value = "Job cancelled." }
    fun deleteJob(jobId: String) { JobStore.remove(jobId) }

    fun updateClipCues(jobId: String, clipId: String, cues: List<com.autoclip.studio.core.SubtitleCue>) {
        JobStore.updateClip(jobId, clipId) { it.copy(cues = cues) }
    }

    fun captionFor(clip: ClipSpec, topic: String): String = CaptionFactory.build(clip, topic)

    fun markPublished(jobId: String, clipId: String) {
        JobStore.updateClip(jobId, clipId) { it.copy(publishState = com.autoclip.studio.core.PublishState.PUBLISHED) }
    }

    fun markShared(jobId: String, clipId: String) {
        JobStore.updateClip(jobId, clipId) {
            if (it.publishState == com.autoclip.studio.core.PublishState.NOT_SHARED)
                it.copy(publishState = com.autoclip.studio.core.PublishState.SHARED) else it
        }
    }

    private fun uniqueProject(base: String): String {
        val clean = base.ifBlank { "project" }.take(20)
        return "${clean}_${System.currentTimeMillis() % 100000}"
    }

    companion object {
        fun formatDuration(ms: Long): String {
            val s = ms / 1000
            return "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
        }
    }
}
