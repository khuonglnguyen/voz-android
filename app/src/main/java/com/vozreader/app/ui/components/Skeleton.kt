package com.vozreader.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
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
import com.vozreader.app.ui.theme.card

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
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val shine = MaterialTheme.colorScheme.card.copy(alpha = 0.55f)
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

/** Khung của một card thread trong bảng tin / box. [compact]: kiểu gọn, không có avatar và ảnh. */
@Composable
fun ThreadCardSkeleton(compact: Boolean = false) {
    val p = shimmerProgress()
    Surface(
        color = MaterialTheme.colorScheme.card,
        shape = CardShape,
        modifier = Modifier.padding(horizontal = ScreenMargin),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            if (compact) {
                Line(p, 0.9f, 14.dp)
                Spacer(Modifier.size(10.dp))
                Line(p, 0.5f, 10.dp)
                return@Column
            }
            AuthorRow(p)
            Spacer(Modifier.size(14.dp))
            Line(p, 0.95f, 14.dp)
            Spacer(Modifier.size(6.dp))
            Line(p, 0.6f, 14.dp)
            Spacer(Modifier.size(12.dp))
            Bone(p, Modifier.fillMaxWidth().height(160.dp), RoundedCornerShape(12.dp))
            Spacer(Modifier.size(16.dp))
            Bone(p, Modifier.width(140.dp).height(12.dp))
        }
    }
}

/** Khung trang thread: tiêu đề và vài bài viết. */
@Composable
fun ThreadSkeleton(modifier: Modifier = Modifier) {
    val p = shimmerProgress()
    Column(modifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Line(p, 0.9f, 20.dp)
            Spacer(Modifier.size(8.dp))
            Line(p, 0.5f, 20.dp)
            Spacer(Modifier.size(14.dp))
            Bone(p, Modifier.width(110.dp).height(28.dp), CircleShape)
        }
        repeat(3) { i ->
            Surface(
                color = MaterialTheme.colorScheme.card,
                shape = CardShape,
                modifier = Modifier.padding(horizontal = PostInset),
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    AuthorRow(p)
                    Spacer(Modifier.size(14.dp))
                    listOf(1f, 0.95f, 0.85f, if (i == 1) 0.4f else 0.7f).forEach {
                        Line(p, it, 13.dp)
                        Spacer(Modifier.size(8.dp))
                    }
                }
            }
            CardGap()
        }
    }
}

/** Khung một nhóm [count] dòng (box, kết quả tìm kiếm): hình tròn và hai dòng chữ. */
@Composable
fun ListSkeleton(count: Int) {
    val p = shimmerProgress()
    Column(
        Modifier.padding(horizontal = ScreenMargin, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(GroupGap),
    ) {
        repeat(count) { i ->
            Surface(color = MaterialTheme.colorScheme.card, shape = groupShape(i, count)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Bone(p, Modifier.size(40.dp), CircleShape)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Line(p, 0.7f, 14.dp)
                        Spacer(Modifier.size(8.dp))
                        Line(p, 0.45f, 10.dp)
                    }
                }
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
