package com.vozreader.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

// Sepia: nền giấy ngả vàng, chữ nâu sẫm, dịu mắt khi đọc lâu.
private val SepiaColors = lightColorScheme(
    primary = Color(0xFF9C5B1F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF1DFC2),
    onPrimaryContainer = Color(0xFF7A4515),
    background = Color(0xFFEDE2C8),
    onBackground = Color(0xFF3B2F22),
    surface = Color(0xFFF8F0DD),
    onSurface = Color(0xFF3B2F22),
    surfaceVariant = Color(0xFFEDE2C8),
    onSurfaceVariant = Color(0xFF6E5F4B),
    surfaceContainer = Color(0xFFF8F0DD),
    surfaceContainerHigh = Color(0xFFEDE2C8),
    surfaceContainerHighest = Color(0xFFE2D4B5),
    surfaceContainerLow = Color(0xFFF8F0DD),
    surfaceContainerLowest = Color(0xFFFBF5E8),
    outline = Color(0xFFD3C29E),
    outlineVariant = Color(0xFFE2D4B5),
    secondaryContainer = Color(0xFFF1DFC2),
    onSecondaryContainer = Color(0xFF7A4515),
)

/** Nền đen tuyệt đối cho màn AMOLED; dải ngăn cách giữa các bài vẫn hơi xám để còn phân biệt. */
private fun ColorScheme.amoled() = copy(
    background = Color(0xFF121212),
    surface = Color.Black,
    surfaceContainer = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceVariant = Color(0xFF1C1C1C),
    surfaceContainerHigh = Color(0xFF1C1C1C),
    surfaceContainerHighest = Color(0xFF2A2A2A),
    outline = Color(0xFF2E2E2E),
    outlineVariant = Color(0xFF262626),
)

/**
 * Bảng màu động của Material You có background trùng surface, nên card và dải ngăn cách
 * không còn phân biệt được. Đổi lại để giữ bố cục kiểu Facebook: card sáng hơn nền (chế độ sáng).
 */
private fun ColorScheme.forCards(dark: Boolean) = if (dark) copy(
    background = surfaceContainerLowest,
    surface = surfaceContainer,
) else copy(
    background = surfaceContainer,
    surface = surfaceContainerLowest,
    surfaceContainer = surfaceContainerLowest,
)

/** Chế độ hiện tại có phải nền tối không. */
@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT, ThemeMode.SEPIA -> false
    ThemeMode.DARK -> true
}

@Composable
fun VozTheme(
    mode: ThemeMode,
    amoled: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = mode.isDark()
    val context = LocalContext.current
    val base = when {
        mode == ThemeMode.SEPIA -> SepiaColors
        dynamicColor && Build.VERSION.SDK_INT >= 31 ->
            (if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).forCards(dark)
        dark -> DarkColors
        else -> LightColors
    }
    val colors = if (dark && amoled) base.amoled() else base
    MaterialTheme(colorScheme = colors, content = content)
}
