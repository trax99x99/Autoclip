package com.autoclip.studio.publish

object TikTokUrlValidator {

    data class Result(val valid: Boolean, val normalized: String?, val message: String)

    private val patterns = listOf(
        Regex("^https?://(www\\.)?tiktok\\.com/@[\\w.-]+/video/(\\d+)"),
        Regex("^https?://(vm|vt)\\.tiktok\\.com/[\\w]+"),
        Regex("^https?://(www\\.)?tiktok\\.com/t/[\\w]+")
    )

    fun validate(input: String): Result {
        val url = input.trim()
        if (url.isEmpty()) return Result(false, null, "Paste a TikTok link.")
        val match = patterns.any { it.containsMatchIn(url) }
        return if (match) {
            Result(
                true, url,
                "Valid TikTok link. For copyright and privacy reasons AutoClip does not download " +
                    "TikTok videos. If you own this video, save it to your phone from the TikTok app " +
                    "(Share → Save video), then use Import Video to load the local file."
            )
        } else {
            Result(false, null, "That does not look like a TikTok video URL.")
        }
    }
}
