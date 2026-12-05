package com.autoclip.studio.analysis

import com.autoclip.studio.core.ClipSpec
import com.autoclip.studio.core.JobStore
import kotlin.math.max

object ClipScorer {

    data class Candidate(val startMs: Long, val endMs: Long, val score: Float, val reason: String)

    /**
     * Scores every [clipMs] window (1 s stride) on:
     *   0.50  speech/energy density   - loud, continuous talking beats silence
     *   0.22  energy peak             - rewards one standout moment inside the window
     *   0.18  visual activity         - scene cuts and motion inside the window
     *   0.10  clean entry             - starts just after a scene cut or a pause
     * Then non-maximum suppression keeps the best non-overlapping [count] windows and
     * snaps each boundary to the quietest point within 1.5 s so clips do not cut words.
     */
    fun findClips(
        audio: AudioEnergy,
        scene: SceneTrack,
        durationMs: Long,
        clipMs: Long,
        count: Int
    ): List<Candidate> {
        if (durationMs < clipMs) {
            return listOf(Candidate(0, durationMs, 1f, "Whole video"))
        }

        val loud = loudnessFloor(audio)
        val stride = 1000L
        val starts = ArrayList<Long>()
        var s = 0L
        while (s + clipMs <= durationMs) { starts += s; s += stride }

        val scored = starts.map { start ->
            val end = start + clipMs
            var sum = 0f
            var peak = 0f
            var voiced = 0
            var frames = 0
            var t = start
            while (t < end) {
                val v = audio.at(t)
                sum += v
                peak = max(peak, v)
                if (v > loud) voiced++
                frames++
                t += audio.windowMs
            }
            val density = if (frames == 0) 0f else voiced.toFloat() / frames
            val mean = if (frames == 0) 0f else sum / frames
            var visual = 0f
            var ts = start
            while (ts < end) { visual += scene.at(ts); ts += scene.stepMs }
            val visualNorm = (visual / max(1f, (clipMs / scene.stepMs).toFloat()) * 6f).coerceIn(0f, 1f)
            val entry = (scene.at(start) * 4f).coerceIn(0f, 1f)
            val quietStart = if (audio.at(start) < loud) 1f else 0f

            val score = 0.50f * density +
                    0.22f * (peak / max(0.0001f, loudnessMax(audio))) +
                    0.18f * visualNorm +
                    0.10f * max(entry, quietStart * 0.6f)

            val reason = buildString {
                append("talk %d%%".format((density * 100).toInt()))
                if (visualNorm > 0.4f) append(" · high motion")
                if (entry > 0.5f) append(" · scene cut entry")
                append(" · mean %.3f".format(mean))
            }
            Candidate(start, end, score, reason)
        }.sortedByDescending { it.score }

        val picked = mutableListOf<Candidate>()
        for (c in scored) {
            if (picked.size >= count) break
            if (picked.none { c.startMs < it.endMs && it.startMs < c.endMs }) picked += c
        }

        return picked
            .map { snapToSilence(it, audio, loud, durationMs) }
            .sortedBy { it.startMs }
    }

    fun toSpecs(candidates: List<Candidate>, vertical: Boolean, burn: Boolean): List<ClipSpec> =
        candidates.mapIndexed { i, c ->
            ClipSpec(
                id = JobStore.newId(),
                index = i + 1,
                startMs = c.startMs,
                endMs = c.endMs,
                title = "Clip %02d (%d%%)".format(i + 1, (c.score * 100).toInt().coerceIn(0, 100)),
                score = c.score,
                vertical = vertical,
                burnSubtitles = burn
            )
        }

    /** Median of the non-zero RMS values, used as a speech floor so music-only
     *  or hiss sections do not read as "talking". */
    private fun loudnessFloor(audio: AudioEnergy): Float {
        val nz = audio.rms.filter { it > 0.0005f }.sorted()
        if (nz.isEmpty()) return 0.01f
        val median = nz[nz.size / 2]
        return (median * 0.9f).coerceAtLeast(0.01f)
    }

    private fun loudnessMax(audio: AudioEnergy): Float =
        audio.rms.maxOrNull()?.coerceAtLeast(0.0001f) ?: 0.0001f

    /** Nudges both boundaries to the quietest window within ±1.5 s so cuts land in a
     *  pause instead of mid-word. Never lets a clip grow past the source or shrink below 60%. */
    private fun snapToSilence(
        c: Candidate,
        audio: AudioEnergy,
        floor: Float,
        durationMs: Long
    ): Candidate {
        val radius = 1500L
        val step = audio.windowMs.toLong()

        fun quietestNear(centre: Long): Long {
            var best = centre
            var bestV = Float.MAX_VALUE
            var t = (centre - radius).coerceAtLeast(0)
            val limit = (centre + radius).coerceAtMost(durationMs)
            while (t <= limit) {
                val v = audio.at(t)
                if (v < bestV) { bestV = v; best = t }
                t += step
            }
            return best
        }

        val minLen = ((c.endMs - c.startMs) * 0.6f).toLong()
        var start = quietestNear(c.startMs)
        var end = quietestNear(c.endMs)
        if (end - start < minLen) { start = c.startMs; end = c.endMs }
        start = start.coerceIn(0, durationMs)
        end = end.coerceIn(start + minLen, durationMs)
        return c.copy(startMs = start, endMs = end)
    }
}
