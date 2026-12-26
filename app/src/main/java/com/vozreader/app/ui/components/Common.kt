package com.vozreader.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.vozreader.app.data.ai.AiException
import com.vozreader.app.data.net.CloudflareChallengeException
import com.vozreader.app.data.net.VozException
import com.vozreader.app.ui.LocalNavigator
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter

/** Cặp màu nền/chữ theo theme, chọn cố định theo [name] để mỗi tên luôn ra một màu. */
@Composable
fun tonalColors(name: String): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    return when (name.hashCode().mod(3)) {
        0 -> c.primaryContainer to c.onPrimaryContainer
        1 -> c.secondaryContainer to c.onSecondaryContainer
        else -> c.tertiaryContainer to c.onTertiaryContainer
    }
}

/** Ảnh đại diện tròn; không có ảnh thì hiện chữ cái đầu trên nền màu. */
@Composable
fun Avatar(url: String?, name: String, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val m = modifier.size(size).clip(CircleShape)
    if (url != null) {
        AsyncImage(
            model = url,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = m.background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
    } else {
        LetterBadge(name, size, modifier)
    }
}

/** Hình tròn có chữ cái đầu của [name]. */
@Composable
fun LetterBadge(name: String, size: Dp, modifier: Modifier = Modifier) {
    val (bg, fg) = tonalColors(name)
    Box(modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(
            name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
            color = fg,
            fontWeight = FontWeight.Medium,
            fontSize = (size.value * 0.42f).sp,
        )
    }
}

@Composable
fun FooterLoading() {
    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
}

fun Throwable.friendlyMessage(): String = when (this) {
    is CloudflareChallengeException -> "Voz đang yêu cầu xác minh bạn không phải robot."
    is VozException, is AiException -> message ?: "Có lỗi xảy ra"
    is IOException -> "Không kết nối được tới voz.vn. Kiểm tra mạng rồi thử lại."
    else -> message ?: toString()
}

/** Màn báo lỗi; nếu là Cloudflare thì có nút mở WebView để xác minh. */
@Composable
fun ErrorView(
    error: Throwable,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    extraAction: (@Composable () -> Unit)? = null,
) {
    val navigator = LocalNavigator.current
    val isCf = error is CloudflareChallengeException
    Column(
        modifier.fillMaxWidth().padding(if (compact) 16.dp else 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (!compact) {
            Icon(
                if (isCf) Icons.Outlined.VerifiedUser else Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
        Text(
            error.friendlyMessage(),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        if (isCf) {
            Button(shapes = ButtonDefaults.shapes(), onClick = { navigator.openVerify((error as CloudflareChallengeException).url) }) {
                Text("Xác minh")
            }
        } else {
            OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = onRetry) { Text("Thử lại") }
        }
        extraAction?.invoke()
    }
}

/**
 * Vùng dựng sẵn ngoài màn hình của các danh sách nặng (thread, bảng tin): trước một màn hình theo
 * hướng cuộn, và giữ lại nửa màn hình vừa cuộn qua để cuộn ngược không phải dựng lại.
 */
val ListCacheWindow = LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 0.5f)

/** Gọi [onLoadMore] khi cuộn gần cuối danh sách. */
@Composable
fun InfiniteScrollEffect(listState: LazyListState, threshold: Int = 4, onLoadMore: () -> Unit) {
    val callback by rememberUpdatedState(onLoadMore)
    LaunchedEffect(listState) {
        // Kèm tổng số item để khi tải xong một trang mà vẫn ở gần cuối thì tải tiếp.
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount to (info.totalItemsCount > 0 && last >= info.totalItemsCount - 1 - threshold)
        }
            .distinctUntilChanged()
            .filter { it.second }
            .collect { callback() }
    }
}

/** Khoảng hở giữa các card. */
@Composable
fun CardGap() {
    Spacer(Modifier.fillMaxWidth().height(8.dp))
}

/**
 * Tín hiệu "bấm lại tab đang chọn". Dùng flow không replay (không dùng bộ đếm + LaunchedEffect)
 * để khi màn hình quay lại composition sau khi back, danh sách không bị cuộn lên đầu ngoài ý muốn.
 */
val LocalScrollToTop = staticCompositionLocalOf<Flow<Unit>> { emptyFlow() }

/** Cuộn [listState] lên đầu mỗi khi người dùng bấm lại tab đang chọn. */
@Composable
fun ScrollToTopEffect(listState: LazyListState) {
    val events = LocalScrollToTop.current
    LaunchedEffect(events, listState) {
        events.collect {
            // Đang ở rất xa thì nhảy gần về trước rồi mới animate, khỏi phải dựng cả trăm item.
            if (listState.firstVisibleItemIndex > 8) listState.scrollToItem(8)
            listState.animateScrollToItem(0)
        }
    }
}
