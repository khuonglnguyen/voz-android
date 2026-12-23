package com.vozreader.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Tuỳ chỉnh đọc bài viết: khoảng cách dòng, font, lề trái/phải. */
@Immutable
data class ReadingStyle(
    val lineSpacing: Float = 1.4f,
    val serif: Boolean = false,
    val margin: Dp = 12.dp,
) {
    val fontFamily: FontFamily get() = if (serif) FontFamily.Serif else FontFamily.Default
}

val LocalReadingStyle = staticCompositionLocalOf { ReadingStyle() }

/** true khi bật tiết kiệm dữ liệu và đang dùng mạng tính phí (4G...): ảnh chỉ tải khi chạm. */
val LocalDataSaver = compositionLocalOf { false }
