package com.autoclip.studio.core

import kotlinx.serialization.Serializable

enum class JobType { SPLIT, SMART_CLIPS }
enum class JobStatus { QUEUED, RUNNING, PAUSED, DONE, FAILED, CANCELLED }
enum class QualityMode { FAST, PRECISE }
enum class ClipStatus { PENDING, RUNNING, DONE, FAILED }
enum class PublishState { NOT_SHARED, SHARED, PUBLISHED }

@Serializable
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

@Serializable
data class ClipSpec(
    val id: String,
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val title: String,
    val score: Float = 0f,
    val vertical: Boolean = false,
    val burnSubtitles: Boolean = false,
    val cues: List<SubtitleCue> = emptyList(),
    val status: ClipStatus = ClipStatus.PENDING,
    val outputPath: String? = null,
    val caption: String? = null,
    val publishState: PublishState = PublishState.NOT_SHARED,
    val error: String? = null
) {
    val durationMs: Long get() = endMs - startMs
}

@Serializable
data class Job(
    val id: String,
    val type: JobType,
    val sourceUri: String,
    val projectName: String,
    val sourceDurationMs: Long,
    val sourceBitrate: Int,
    val quality: QualityMode = QualityMode.PRECISE,
    val status: JobStatus = JobStatus.QUEUED,
    val analysisProgress: Int = 0,
    val currentClipIndex: Int = 0,
    val clipProgress: Int = 0,
    val clips: List<ClipSpec> = emptyList(),
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val doneCount: Int get() = clips.count { it.status == ClipStatus.DONE }
    val overallProgress: Int
        get() = if (clips.isEmpty()) analysisProgress
        else ((doneCount * 100 + clipProgress) / clips.size).coerceIn(0, 100)
}

@Serializable
data class Snapshot(val jobs: List<Job> = emptyList())
