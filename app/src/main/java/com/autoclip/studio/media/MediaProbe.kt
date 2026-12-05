package com.autoclip.studio.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri

data class MediaInfo(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val bitrate: Int,
    val hasAudio: Boolean,
    val displayName: String
)

object MediaProbe {
    fun probe(context: Context, uri: Uri): MediaInfo {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            fun m(key: Int) = mmr.extractMetadata(key)
            val duration = m(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = m(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = m(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = m(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val br = m(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            val audio = m(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            return MediaInfo(duration, w, h, rot, br, audio, queryName(context, uri))
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun queryName(context: Context, uri: Uri): String {
        var name = "video"
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
            }
        }
        return name.substringBeforeLast('.').take(40).replace(Regex("[^A-Za-z0-9_\\-]"), "_")
    }
}
