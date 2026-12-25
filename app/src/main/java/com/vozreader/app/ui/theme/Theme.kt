package com.vozreader.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.vozreader.app.data.local.ThemeMode

/*
 * Bố cục màu giống Cài đặt của Android: nền màn hình là surfaceContainer, nội dung nằm trong các
 * card surfaceBright. Dùng ba tên dưới đây thay vì gọi thẳng vai trò màu để cả app đồng nhất.
 */

/** Nền màn hình, thanh tiêu đề, khoảng hở giữa các card. */
val ColorScheme.page: Color get() = surfaceContainer

/** Nền card và các nhóm dòng. */
val ColorScheme.card: Color get() = surfaceBright

/** Khung nằm trong card (quote, code, xem trước link): lõm xuống bằng màu nền màn hình. */
val ColorScheme.inset: Color get() = surfaceContainer

// Bảng màu xanh, dùng khi tắt màu theo hình nền.
private val LightColors = lightColorScheme(
    primary = Color(0xFF415F91),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E3FF),
    onPrimaryContainer = Color(0xFF284777),
    inversePrimary = Color(0xFFAAC7FF),
    secondary = Color(0xFF565F71),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDAE2F9),
    onSecondaryContainer = Color(0xFF3E4759),
    tertiary = Color(0xFF705575),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFAD8FD),
    onTertiaryContainer = Color(0xFF573E5C),
    background = Color(0xFFF9F9FF),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF9F9FF),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE0E2EC),
    onSurfaceVariant = Color(0xFF44474E),
    inverseSurface = Color(0xFF2E3036),
    inverseOnSurface = Color(0xFFF0F0F7),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0),
    surfaceBright = Color(0xFFF9F9FF),
    surfaceDim = Color(0xFFD9D9E0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3F3FA),
    surfaceContainer = Color(0xFFEDEDF4),
    surfaceContainerHigh = Color(0xFFE7E8EE),
    surfaceContainerHighest = Color(0xFFE2E2E9),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAAC7FF),
    onPrimary = Color(0xFF0A305F),
    primaryContainer = Color(0xFF284777),
    onPrimaryContainer = Color(0xFFD6E3FF),
    inversePrimary = Color(0xFF415F91),
    secondary = Color(0xFFBEC6DC),
    onSecondary = Color(0xFF283141),
    secondaryContainer = Color(0xFF3E4759),
    onSecondaryContainer = Color(0xFFDAE2F9),
    tertiary = Color(0xFFDDBCE0),
    onTertiary = Color(0xFF3F2844),
    tertiaryContainer = Color(0xFF573E5C),
    onTertiaryContainer = Color(0xFFFAD8FD),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF44474E),
    onSurfaceVariant = Color(0xFFC4C6D0),
    inverseSurface = Color(0xFFE2E2E9),
    inverseOnSurface = Color(0xFF2E3036),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF44474E),
    surfaceBright = Color(0xFF37393E),
    surfaceDim = Color(0xFF111318),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF191C20),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF282A2F),
    surfaceContainerHighest = Color(0xFF33353A),
)

// Sepia: nền giấy ngả vàng, chữ nâu sẫm, dịu mắt khi đọc lâu.
private val SepiaColors = lightColorScheme(
    primary = Color(0xFF8A4F1A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF1DFC2),
    onPrimaryContainer = Color(0xFF6B3B10),
    inversePrimary = Color(0xFFF0BD8B),
    secondary = Color(0xFF6E5F4B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9D8B4),
    onSecondaryContainer = Color(0xFF4E3B22),
    tertiary = Color(0xFF5D6638),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E4BC),
    onTertiaryContainer = Color(0xFF434B22),
    background = Color(0xFFF8F0DD),
    onBackground = Color(0xFF3B2F22),
    surface = Color(0xFFF8F0DD),
    onSurface = Color(0xFF3B2F22),
    surfaceVariant = Color(0xFFE6D9BC),
    onSurfaceVariant = Color(0xFF65563F),
    inverseSurface = Color(0xFF3B2F22),
    inverseOnSurface = Color(0xFFF8F0DD),
    outline = Color(0xFF93825F),
    outlineVariant = Color(0xFFD3C29E),
    surfaceBright = Color(0xFFF8F0DD),
    surfaceDim = Color(0xFFDDCFAF),
    surfaceContainerLowest = Color(0xFFFBF5E8),
    surfaceContainerLow = Color(0xFFF3E9D2),
    surfaceContainer = Color(0xFFEDE2C8),
    surfaceContainerHigh = Color(0xFFE8DBBE),
    surfaceContainerHighest = Color(0xFFE2D4B5),
)

/** Card đen tuyệt đối cho màn AMOLED; nền giữa các card hơi xám để còn phân biệt. */
private fun ColorScheme.amoled() = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceBright = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF101010),
    surfaceContainer = Color(0xFF171717),
    surfaceContainerHigh = Color(0xFF1F1F1F),
    surfaceContainerHighest = Color(0xFF2A2A2A),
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
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = mode.isDark()
    val context = LocalContext.current
    val base = when {
        mode == ThemeMode.SEPIA -> SepiaColors
        dynamicColor -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialExpressiveTheme(
        colorScheme = if (dark && amoled) base.amoled() else base,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
