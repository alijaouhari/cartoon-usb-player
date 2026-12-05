package com.cartoonplayer.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Background = Color(0xFF12121C)
val Surface = Color(0xFF1E1E2C)
val Accent = Color(0xFFFFB300)

private val Colors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF1B1200),
    secondary = Color(0xFF4FC3F7),
    background = Background,
    surface = Surface,
    onBackground = Color.White,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2A2A3D),
    onSurfaceVariant = Color(0xFFD0D0E0),
    errorContainer = Color(0xFF5A1E1E),
    onErrorContainer = Color.White,
)

@Composable
fun CartoonTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
