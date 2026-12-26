package com.vozreader.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vozreader.app.ui.theme.card

/*
 * Các mảnh giao diện Material 3 Expressive dùng chung: nhóm dòng bo góc như Cài đặt của Android,
 * nhóm nút chọn liền nhau, kéo để làm mới.
 */

/** Khe hở giữa các dòng trong cùng một nhóm. */
val GroupGap = 2.dp

/** Lề trái/phải của các card và nhóm dòng. */
val ScreenMargin = 12.dp

/** Lề trái/phải của card bài viết trong thread: hẹp hơn để chừa chỗ cho chữ. */
val PostInset = 8.dp

/** Bo góc của card đứng riêng (thread trong bảng tin, bài viết). */
val CardCorner = 20.dp
val CardShape = RoundedCornerShape(CardCorner)

/** Dạng góc của dòng thứ [index] trong nhóm [count] dòng: bo lớn ở hai đầu nhóm, nhỏ ở giữa. */
fun groupShape(index: Int, count: Int): Shape {
    val top = if (index == 0) 16.dp else 4.dp
    val bottom = if (index == count - 1) 16.dp else 4.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}

@Composable
fun groupColors(): ListItemColors =
    ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.card)

/** Một dòng bấm được trong nhóm. */
@Composable
fun GroupItem(
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    /** TalkBack đọc nhãn này cho thao tác nhấn giữ. */
    onLongClickLabel: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = modifier,
        leadingContent = leading,
        trailingContent = trailing,
        supportingContent = supporting,
        onLongClick = onLongClick,
        onLongClickLabel = onLongClickLabel,
        verticalAlignment = Alignment.CenterVertically,
        colors = groupColors(),
        content = content,
    )
}

/** Tiêu đề nhỏ phía trên một nhóm. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

/**
 * Nhóm nút liền nhau để chọn một trong [options]. [fill]: chia đều hết chiều ngang, không thì rộng
 * theo chữ (để đặt trong hàng cuộn ngang).
 */
@Composable
fun <T> ConnectedButtons(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
    container: Color = MaterialTheme.colorScheme.card,
    fontFamily: (T) -> FontFamily? = { null },
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, option ->
            ToggleButton(
                checked = option == selected,
                onCheckedChange = { onSelect(option) },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(containerColor = container),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier
                    .then(if (fill) Modifier.weight(1f) else Modifier)
                    .semantics { role = Role.RadioButton },
            ) {
                Text(label(option), fontFamily = fontFamily(option), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Kéo để làm mới với hình biến dạng (loading indicator) của Material 3 Expressive. */
@Composable
fun RefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}
