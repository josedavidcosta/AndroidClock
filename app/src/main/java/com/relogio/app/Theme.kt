package com.relogio.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RelogioColors = darkColorScheme(
    primary = Color(0xFF69F0AE),
    onPrimary = Color(0xFF00210F),
    secondary = Color(0xFF58CC02),
    background = Color(0xFF050505),
    onBackground = Color.White,
    surface = Color(0xFF121217),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1B1B22),
    onSurfaceVariant = Color(0xFFCFCFD6),
    outline = Color(0xFF5A5A66),
)

@Composable
fun RelogioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RelogioColors, content = content)
}
