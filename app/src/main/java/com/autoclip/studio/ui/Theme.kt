package com.autoclip.studio.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Bg = Color(0xFF0B0D12)
private val Surface = Color(0xFF151921)
private val SurfaceVariant = Color(0xFF1E2430)
private val Primary = Color(0xFF6B8AFF)
private val Secondary = Color(0xFF00D9A6)
private val OnDark = Color(0xFFE6EAF2)
private val Muted = Color(0xFF8A94A6)
private val Danger = Color(0xFFFF5C7A)

private val scheme = darkColorScheme(
    primary = Primary,
    onPrimary = Color(0xFF0B0D12),
    secondary = Secondary,
    onSecondary = Color(0xFF07130F),
    background = Bg,
    onBackground = OnDark,
    surface = Surface,
    onSurface = OnDark,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = Muted,
    error = Danger,
    outline = Color(0xFF2C3442)
)

@Composable
fun AutoClipTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
}
