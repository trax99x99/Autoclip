package com.autoclip.studio.publish

import com.autoclip.studio.core.ClipSpec

object CaptionFactory {

    private val baseTags = listOf(
        "#fyp", "#foryou", "#viral", "#clips", "#trending", "#edit", "#reels", "#shorts"
    )

    /** Builds a caption from the clip title plus a trimmed hashtag set. [extraTopic] lets the
     *  user bias tags toward a niche (e.g. "podcast", "gaming"). */
    fun build(clip: ClipSpec, extraTopic: String = ""): String {
        val hook = clip.title.substringAfter("·").trim().ifBlank { clip.title }
        val topicTags = extraTopic.split(Regex("[,\\s]+"))
            .filter { it.isNotBlank() }
            .map { "#" + it.trim().lowercase().removePrefix("#") }
        val tags = (topicTags + baseTags).distinct().take(10).joinToString(" ")
        return buildString {
            append(hook)
            append("\n\n")
            append(tags)
        }.trim()
    }
}
