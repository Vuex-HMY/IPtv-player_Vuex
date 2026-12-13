package com.iptv.player.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7DB7FF),
    onPrimary = Color(0xFF00213F),
    primaryContainer = Color(0xFF1F3A5F),
    onPrimaryContainer = Color(0xFFD6E8FF),
    secondary = Color(0xFFFFC46B),
    onSecondary = Color(0xFF3A2600),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE6EDF7),
    surface = Color(0xFF0F1828),
    onSurface = Color(0xFFE6EDF7),
    surfaceVariant = Color(0xFF1A2436),
    onSurfaceVariant = Color(0xFFA9B6CC),
    outline = Color(0xFF3A4A66),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0A63C9),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E8FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFFD98200),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F8FC),
    onBackground = Color(0xFF0F1828),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1828),
    surfaceVariant = Color(0xFFE3E9F3),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF94A3B8),
)

/** [mode]: "system" (follow the device), "light" or "dark". */
@Composable
fun resolveDark(mode: String): Boolean = when (mode) {
    "light" -> false
    "dark" -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun IptvTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
