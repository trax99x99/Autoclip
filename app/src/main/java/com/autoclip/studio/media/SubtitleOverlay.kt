package com.autoclip.studio.media

import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import com.autoclip.studio.core.SubtitleCue

/** Burns cues into the frame. [clipStartMs] maps clip-relative presentation time back to
 *  absolute source time, because cues are stored against the original timeline. */
@UnstableApi
class SubtitleOverlay(
    private val cues: List<SubtitleCue>,
    private val clipStartMs: Long,
    private val textSizePx: Int = 56
) : TextOverlay() {

    private val settings: OverlaySettings = StaticOverlaySettings.Builder()
        .setOverlayFrameAnchor(0f, -1f)      // anchor bottom edge of the text bitmap
        .setBackgroundFrameAnchor(0f, -0.70f) // sit above the lower safe area
        .build()

    private val empty = SpannableString("")

    override fun getText(presentationTimeUs: Long): SpannableString {
        val t = clipStartMs + presentationTimeUs / 1000L
        val cue = cues.firstOrNull { t >= it.startMs && t <= it.endMs } ?: return empty
        val s = SpannableString(wrap(cue.text, 34))
        val all = Spanned.SPAN_INCLUSIVE_INCLUSIVE
        s.setSpan(ForegroundColorSpan(Color.WHITE), 0, s.length, all)
        s.setSpan(BackgroundColorSpan(Color.argb(170, 0, 0, 0)), 0, s.length, all)
        s.setSpan(AbsoluteSizeSpan(textSizePx), 0, s.length, all)
        s.setSpan(StyleSpan(android.graphics.Typeface.BOLD), 0, s.length, all)
        return s
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = settings

    private fun wrap(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text
        val words = text.split(' ')
        val sb = StringBuilder()
        var lineLen = 0
        for (w in words) {
            if (lineLen + w.length + 1 > maxChars) {
                sb.append('\n'); lineLen = 0
            } else if (lineLen > 0) {
                sb.append(' '); lineLen++
            }
            sb.append(w); lineLen += w.length
        }
        return sb.toString()
    }
}
