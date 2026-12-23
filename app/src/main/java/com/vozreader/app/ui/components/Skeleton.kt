package com.vozreader.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Khung xương (skeleton) hiện trong lúc tải lần đầu, thay cho vòng xoay: người dùng thấy ngay bố cục
 * sắp hiện ra nên cảm giác nhanh hơn. Có một dải sáng quét ngang (shimmer).
 */

@Composable
private fun shimmerProgress(): State<Float> =
    rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_100, easing = LinearEasing)),
        label = "shimmer",
    )

/** Một khối xám. Đọc tiến độ animation trong lúc vẽ nên chỉ vẽ lại, không recompose mỗi khung hình. */
@Composable
private fun Bone(
    progress: State<Float>,
    modifier: Modifier,
    shape: Shape = RoundedCornerShape(6.dp),
) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val shine = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
    Box(
        modifier
            .clip(shape)
            .drawBehind {
                drawRect(base)
                val w = size.width
                val center = -0.4f * w + progress.value * 1.8f * w
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, shine, Color.Transparent),
                        start = Offset(center - w * 0.35f, 0f),
                        end = Offset(center + w * 0.35f, 0f),
                    ),
                )
            },
    )
}

@Composable
private fun Line(progress: State<Float>, fraction: Float, height: Dp = 12.dp) =
    Bone(progress, Modifier.fillMaxWidth(fraction).height(height))

/** Khung của một card thread trong bảng tin / box. */
@Composable
fun ThreadCardSkeleton() {
    val p = shimmerProgress()
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            AuthorRow(p, Modifier.padding(horizontal = 12.dp))
            Spacer(Modifier.size(12.dp))
            Column(Modifier.padding(horizontal = 12.dp)) {
                Line(p, 0.95f, 14.dp)
                Spacer(Modifier.size(6.dp))
                Line(p, 0.6f, 14.dp)
            }
            Spacer(Modifier.size(10.dp))
            Bone(p, Modifier.fillMaxWidth().height(170.dp), RoundedCornerShape(0.dp))
            Spacer(Modifier.size(10.dp))
            Row(Modifier.padding(horizontal = 12.dp)) {
                Bone(p, Modifier.width(60.dp).height(10.dp))
                Spacer(Modifier.weight(1f))
                Bone(p, Modifier.width(110.dp).height(10.dp))
            }
        }
    }
}

/** Khung trang thread: tiêu đề và vài bài viết. */
@Composable
fun ThreadSkeleton(modifier: Modifier = Modifier) {
    val p = shimmerProgress()
    Column(modifier) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Line(p, 0.9f, 18.dp)
                Spacer(Modifier.size(8.dp))
                Line(p, 0.5f, 18.dp)
                Spacer(Modifier.size(12.dp))
                Bone(p, Modifier.width(90.dp).height(20.dp))
            }
        }
        FeedDivider()
        repeat(3) { i ->
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    AuthorRow(p)
                    Spacer(Modifier.size(14.dp))
                    listOf(1f, 0.95f, 0.85f, if (i == 1) 0.4f else 0.7f).forEach {
                        Line(p, it, 13.dp)
                        Spacer(Modifier.size(8.dp))
                    }
                }
            }
            FeedDivider()
        }
    }
}

/** Khung một dòng danh sách (box, kết quả tìm kiếm): ảnh vuông bo góc và hai dòng chữ. */
@Composable
fun ListRowSkeleton(rounded: Boolean = true) {
    val p = shimmerProgress()
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Bone(p, Modifier.size(48.dp), if (rounded) RoundedCornerShape(12.dp) else CircleShape)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Line(p, 0.7f, 14.dp)
                Spacer(Modifier.size(8.dp))
                Line(p, 0.45f, 10.dp)
            }
        }
    }
}

@Composable
private fun AuthorRow(p: State<Float>, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Bone(p, Modifier.size(40.dp), CircleShape)
        Spacer(Modifier.width(8.dp))
        Column {
            Bone(p, Modifier.width(130.dp).height(12.dp))
            Spacer(Modifier.size(6.dp))
            Bone(p, Modifier.width(80.dp).height(10.dp))
        }
    }
}
