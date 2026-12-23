package com.vozreader.app.ui.images

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vozreader.app.ui.LocalNavigator
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage

/** Xem ảnh toàn màn hình: vuốt ngang chuyển ảnh, chụm/nhấp đúp để phóng to. */
@Composable
fun ImageViewerScreen(images: List<String>, start: Int) {
    val navigator = LocalNavigator.current
    if (images.isEmpty()) {
        LaunchedEffect(Unit) { navigator.back() }
        return
    }
    val pager = rememberPagerState(initialPage = start.coerceIn(0, images.lastIndex)) { images.size }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { index ->
            ZoomableAsyncImage(
                model = images[index],
                contentDescription = "Ảnh ${index + 1}",
                modifier = Modifier.fillMaxSize(),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.4f))
                .statusBarsPadding()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = navigator::back) { Icon(Icons.Filled.Close, "Đóng", tint = Color.White) }
            Text(
                "${pager.currentPage + 1} / ${images.size}",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { navigator.share("Ảnh từ voz", images[pager.currentPage]) }) {
                Icon(Icons.Outlined.Share, "Chia sẻ", tint = Color.White)
            }
            IconButton(onClick = { navigator.openExternal(images[pager.currentPage]) }) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Mở trình duyệt", tint = Color.White)
            }
        }
    }
}
