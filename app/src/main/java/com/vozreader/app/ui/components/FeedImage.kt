package com.vozreader.app.ui.components

import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.vozreader.app.ui.theme.LocalDataSaver

/**
 * Nhớ tỉ lệ (rộng/cao) của ảnh đã tải. Lần sau vẽ lại (cuộn ngược lên, mở lại thread),
 * khung ảnh có đúng kích thước ngay từ đầu nên danh sách không bị nhảy.
 */
object ImageRatios {
    private val cache = LruCache<String, Float>(3000)
    operator fun get(url: String): Float? = cache.get(url)
    operator fun set(url: String, ratio: Float) { cache.put(url, ratio) }
}

/**
 * Ảnh kéo hết chiều ngang, cắt theo tỉ lệ ảnh thật (giới hạn trong [minRatio]..[maxRatio]).
 * Khi chưa biết tỉ lệ thì giữ chỗ bằng [defaultRatio] trên nền xám.
 */
@Composable
fun FeedImage(
    url: String,
    modifier: Modifier = Modifier,
    defaultRatio: Float = 16f / 9f,
    minRatio: Float = 1f,
    maxRatio: Float = 2f,
) {
    // Tiết kiệm dữ liệu trên mạng di động: bỏ hẳn ảnh xem trước.
    if (LocalDataSaver.current) return
    var ratio by remember(url) { mutableStateOf(ImageRatios[url]) }
    var loaded by remember(url) { mutableStateOf(false) }
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onSuccess = { s ->
            loaded = true
            val img = s.result.image
            if (ratio == null && img.width > 0 && img.height > 0) {
                val r = img.width.toFloat() / img.height
                ImageRatios[url] = r
                ratio = r
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio((ratio ?: defaultRatio).coerceIn(minRatio, maxRatio))
            .then(if (loaded) Modifier else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)),
    )
}
