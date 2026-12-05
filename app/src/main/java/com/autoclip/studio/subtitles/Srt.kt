package com.autoclip.studio.subtitles

import com.autoclip.studio.core.SubtitleCue
import java.io.File
import java.util.Locale

object Srt {

    fun write(cues: List<SubtitleCue>, file: File, clipStartMs: Long = 0L) {
        file.parentFile?.mkdirs()
        val sb = StringBuilder()
        var n = 1
        for (c in cues) {
            val s = (c.startMs - clipStartMs).coerceAtLeast(0)
            val e = (c.endMs - clipStartMs).coerceAtLeast(s + 200)
            sb.append(n).append('\n')
                .append(ts(s)).append(" --> ").append(ts(e)).append('\n')
                .append(c.text.trim()).append("\n\n")
            n++
        }
        file.writeText(sb.toString())
    }

    fun parse(text: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val blocks = text.replace("\r\n", "\n").split(Regex("\n\\s*\n"))
        for (block in blocks) {
            val lines = block.trim().split('\n')
            if (lines.size < 2) continue
            val timeLine = lines.firstOrNull { it.contains("-->") } ?: continue
            val idx = lines.indexOf(timeLine)
            val (start, end) = parseTimeLine(timeLine) ?: continue
            val body = lines.drop(idx + 1).joinToString(" ").trim()
            if (body.isNotEmpty()) cues += SubtitleCue(start, end, body)
        }
        return cues
    }

    private fun parseTimeLine(line: String): Pair<Long, Long>? {
        val parts = line.split("-->")
        if (parts.size != 2) return null
        val s = parseTs(parts[0].trim()) ?: return null
        val e = parseTs(parts[1].trim().substringBefore(' ')) ?: return null
        return s to e
    }

    private fun parseTs(s: String): Long? {
        val m = Regex("(\\d+):(\\d{2}):(\\d{2})[,.](\\d{1,3})").find(s) ?: return null
        val (h, mi, se, ms) = m.destructured
        return h.toLong() * 3_600_000 + mi.toLong() * 60_000 + se.toLong() * 1000 +
                ms.padEnd(3, '0').toLong()
    }

    private fun ts(ms: Long): String {
        val h = ms / 3_600_000
        val mi = (ms % 3_600_000) / 60_000
        val se = (ms % 60_000) / 1000
        val mil = ms % 1000
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, mi, se, mil)
    }
}
