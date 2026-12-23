package com.vozreader.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Hiện lại thanh tiêu đề đang bị ẩn do cuộn. Cuộn bằng code (nút lên đầu, bấm lại tab) không đi qua
 * nested scroll nên thanh không tự hiện lại; màn hình có thanh ẩn được thì cung cấp hàm này.
 */
val LocalExpandTopBar = staticCompositionLocalOf<() -> Unit> { {} }

private const val UP = -1
private const val DOWN = 1

/**
 * Nút nổi cuộn nhanh: đang cuộn lên (đã xa đầu danh sách) thì hiện "Lên đầu", đang cuộn xuống thì
 * hiện "Xuống cuối" nếu [allowDown]. Ngừng cuộn một lúc thì tự ẩn để không che nội dung.
 */
@Composable
fun ScrollFab(listState: LazyListState, modifier: Modifier = Modifier, allowDown: Boolean = false) {
    val scope = rememberCoroutineScope()
    val expandTopBar = LocalExpandTopBar.current
    var dir by remember(listState) { mutableIntStateOf(0) }
    // Giữ hướng cũ trong lúc nút đang mờ dần, để icon không bị đổi giữa chừng.
    var shownDir by remember(listState) { mutableIntStateOf(UP) }

    LaunchedEffect(listState, allowDown) {
        var lastIdx = listState.firstVisibleItemIndex
        var lastOff = listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collectLatest { (idx, off) ->
                // Nhảy xa một lúc là cuộn bằng code (sang trang, về chỗ đọc dở): không hiện nút.
                val jump = abs(idx - lastIdx) > 10
                val delta = if (idx != lastIdx) idx - lastIdx else off - lastOff
                lastIdx = idx
                lastOff = off
                dir = when {
                    jump -> 0
                    delta < 0 && idx >= 3 -> UP
                    delta > 0 && allowDown && listState.canScrollForward -> DOWN
                    delta == 0 -> dir
                    else -> 0
                }
                if (dir != 0) {
                    shownDir = dir
                    delay(2_000)
                    dir = 0
                }
            }
    }

    AnimatedVisibility(
        visible = dir != 0,
        enter = scaleIn() + fadeIn(),
        exit = scaleOut() + fadeOut(),
        modifier = modifier,
    ) {
        val up = shownDir == UP
        SmallFloatingActionButton(
            onClick = {
                dir = 0
                scope.launch {
                    if (up) {
                        // Đang ở rất xa thì nhảy gần về trước rồi mới animate, khỏi phải dựng cả trăm item.
                        if (listState.firstVisibleItemIndex > 8) listState.scrollToItem(8)
                        listState.animateScrollToItem(0)
                        expandTopBar()
                    } else {
                        val last = listState.layoutInfo.totalItemsCount - 1
                        if (last < 0) return@launch
                        if (last - listState.firstVisibleItemIndex > 8) listState.scrollToItem(last - 8)
                        listState.animateScrollToItem(last)
                    }
                    dir = 0
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Icon(
                if (up) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                if (up) "Lên đầu trang" else "Xuống cuối trang",
            )
        }
    }
}
