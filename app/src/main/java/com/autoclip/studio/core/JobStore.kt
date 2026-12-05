package com.autoclip.studio.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

object JobStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private lateinit var file: File
    private val _jobs = MutableStateFlow<List<Job>>(emptyList())
    val jobs: StateFlow<List<Job>> = _jobs.asStateFlow()
    private val lock = Any()

    fun init(context: Context) {
        file = File(context.filesDir, "jobs.json")
        if (file.exists()) {
            runCatching { json.decodeFromString<Snapshot>(file.readText()).jobs }
                .onSuccess { restored ->
                    _jobs.value = restored.map {
                        if (it.status == JobStatus.RUNNING) it.copy(status = JobStatus.QUEUED) else it
                    }
                }
        }
    }

    fun newId(): String = UUID.randomUUID().toString()

    fun add(job: Job) = synchronized(lock) {
        _jobs.value = _jobs.value + job
        persist()
    }

    fun get(id: String): Job? = _jobs.value.firstOrNull { it.id == id }

    fun update(id: String, block: (Job) -> Job) = synchronized(lock) {
        _jobs.value = _jobs.value.map { if (it.id == id) block(it) else it }
        persist()
    }

    fun updateClip(jobId: String, clipId: String, block: (ClipSpec) -> ClipSpec) =
        update(jobId) { job ->
            job.copy(clips = job.clips.map { if (it.id == clipId) block(it) else it })
        }

    fun remove(id: String) = synchronized(lock) {
        _jobs.value = _jobs.value.filterNot { it.id == id }
        persist()
    }

    fun nextRunnable(): Job? =
        _jobs.value.firstOrNull { it.status == JobStatus.QUEUED || it.status == JobStatus.RUNNING }

    fun allClips(): List<Pair<Job, ClipSpec>> =
        _jobs.value.flatMap { j -> j.clips.map { j to it } }

    private fun persist() {
        runCatching { file.writeText(json.encodeToString(Snapshot(_jobs.value))) }
    }
}
