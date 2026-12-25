package com.vozreader.app.ui.components

import android.view.WindowManager
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/*
 * Làm mờ nền phía sau hộp thoại và bottom sheet như Android 17. Hệ thống tự blur cả cửa sổ bên dưới
 * bằng GPU, chỉ trong lúc hộp thoại mở. Máy đang tắt blur (vd tiết kiệm pin) thì cờ này bị bỏ qua,
 * chỉ còn nền tối như thường.
 */

private val BlurRadius = 20.dp

/** Đã có blur tách lớp thì nền chỉ cần tối nhẹ, tối quá sẽ không còn thấy blur. */
private const val BLUR_SCRIM = 0.32f

/** Thuộc tính cho AlertDialog có nền mờ phía sau. */
@Composable
fun blurDialogProperties(dismissOnClickOutside: Boolean = true): DialogProperties {
    val context = LocalContext.current
    return remember(context, dismissOnClickOutside) {
        val blurOn = context.getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled
        DialogProperties(
            dismissOnClickOutside = dismissOnClickOutside,
            blurBehindRadius = if (blurOn) BlurRadius else Dp.Unspecified,
            scrimAlpha = if (blurOn) BLUR_SCRIM else Float.NaN,
        )
    }
}

/**
 * Làm mờ nền phía sau ModalBottomSheet, gọi bên trong nội dung của sheet. Sheet bắt đầu trượt xuống
 * là bỏ mờ luôn, không đợi đóng hẳn, để nền không bị rõ lại đột ngột.
 */
@Composable
fun SheetBlur(state: SheetState) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val radius = with(LocalDensity.current) { BlurRadius.roundToPx() }
    val hidden = state.targetValue == SheetValue.Hidden
    // Lúc mới mở sheet cũng ở trạng thái Hidden, chỉ tính là đang đóng khi nó đã từng mở lên.
    val opened = remember(window) { booleanArrayOf(false) }
    // Phải bật mờ ngay lần dựng đầu, trước khi cửa sổ vẽ: bật sau đó thì hệ thống có lúc không áp dụng.
    DisposableEffect(window, radius, hidden) {
        if (!hidden) opened[0] = true
        if (hidden && opened[0]) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        } else {
            window.attributes = window.attributes.apply { blurBehindRadius = radius }
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
        onDispose { }
    }
}
