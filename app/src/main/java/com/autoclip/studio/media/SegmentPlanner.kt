package com.autoclip.studio.media

import com.autoclip.studio.core.ClipSpec
import com.autoclip.studio.core.JobStore

object SegmentPlanner {
    /** Splits [durationMs] into numbered segments of [segmentMs]. A trailing piece shorter
     *  than [minTailMs] is merged into the previous segment instead of producing a stub. */
    fun plan(
        durationMs: Long,
        segmentMs: Long,
        vertical: Boolean,
        minTailMs: Long = 3_000L
    ): List<ClipSpec> {
        require(segmentMs > 0) { "segment length must be positive" }
        val out = mutableListOf<ClipSpec>()
        var start = 0L
        var index = 1
        while (start < durationMs) {
            var end = minOf(start + segmentMs, durationMs)
            val remaining = durationMs - end
            if (remaining in 1 until minTailMs) end = durationMs
            out += ClipSpec(
                id = JobStore.newId(),
                index = index,
                startMs = start,
                endMs = end,
                title = "Part %03d".format(index),
                vertical = vertical
            )
            start = end
            index++
        }
        return out
    }
}
