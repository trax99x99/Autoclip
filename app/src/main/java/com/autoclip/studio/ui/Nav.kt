package com.autoclip.studio.ui

sealed class Screen(val route: String, val label: String) {
    data object Home : Screen("home", "Home")
    data object Import : Screen("import", "Import")
    data object Split : Screen("split", "Split")
    data object Smart : Screen("smart", "AI Clips")
    data object Subtitles : Screen("subtitles", "Subtitles")
    data object Queue : Screen("queue", "Export Queue")
    data object Publish : Screen("publish", "TikTok")
    data object Settings : Screen("settings", "Settings")

    companion object {
        val all = listOf(Home, Import, Split, Smart, Subtitles, Queue, Publish, Settings)
    }
}
