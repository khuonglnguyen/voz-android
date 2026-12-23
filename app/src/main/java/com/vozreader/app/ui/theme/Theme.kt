package com.vozreader.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.vozreader.app.data.local.ThemeMode

// Bảng màu lấy cảm hứng từ Facebook: nền xám nhạt, card trắng, xanh dương làm điểm nhấn.
val FbBlue = Color(0xFF1877F2)
val FbBlueDark = Color(0xFF2D88FF)
val ReactionUp = Color(0xFF1877F2)
val ReactionDown = Color(0xFFE41E3F)

private val LightColors = lightColorScheme(
    primary = FbBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7F3FF),
    onPrimaryContainer = FbBlue,
    background = Color(0xFFF0F2F5),
    onBackground = Color(0xFF050505),
    surface = Color.White,
    onSurface = Color(0xFF050505),
    surfaceVariant = Color(0xFFF0F2F5),
    onSurfaceVariant = Color(0xFF65676B),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF0F2F5),
    surfaceContainerHighest = Color(0xFFE4E6EB),
    outline = Color(0xFFCED0D4),
    outlineVariant = Color(0xFFE4E6EB),
    secondaryContainer = Color(0xFFE7F3FF),
    onSecondaryContainer = FbBlue,
)

private val DarkColors = darkColorScheme(
    primary = FbBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF263951),
    onPrimaryContainer = FbBlueDark,
    background = Color(0xFF18191A),
    onBackground = Color(0xFFE4E6EB),
    surface = Color(0xFF242526),
    onSurface = Color(0xFFE4E6EB),
    surfaceVariant = Color(0xFF3A3B3C),
    onSurfaceVariant = Color(0xFFB0B3B8),
    surfaceContainer = Color(0xFF242526),
    surfaceContainerHigh = Color(0xFF3A3B3C),
    surfaceContainerHighest = Color(0xFF4E4F50),
    outline = Color(0xFF3E4042),
    outlineVariant = Color(0xFF3E4042),
    secondaryContainer = Color(0xFF263951),
    onSecondaryContainer = FbBlueDark,
)

@Composable
fun VozTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
