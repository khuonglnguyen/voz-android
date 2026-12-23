package com.vozreader.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vozreader.app.data.local.HistoryEntity
import com.vozreader.app.data.local.exactCount
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.ui.theme.ReactionDown
import com.vozreader.app.ui.theme.ReactionUp

/** Trạng thái đọc của một thread trong danh sách, so với lịch sử đọc. */
@Immutable
sealed interface ReadState {
    data object Unread : ReadState
    data object Read : ReadState
    /** Đã đọc và có bài mới; [count] null khi không biết chính xác (chỉ biết có trang mới). */
    data class HasNew(val count: Int?) : ReadState
}

fun readStateOf(thread: ThreadSummary, h: HistoryEntity?): ReadState {
    if (h == null) return ReadState.Unread
    val replies = exactCount(thread.replies)
    val known = h.knownReplies
    if (replies != null && known != null) {
        return if (replies > known) ReadState.HasNew(replies - known) else ReadState.Read
    }
    // Số trả lời bị rút gọn (vd "1,2K") hoặc chưa biết: so số trang.
    val pages = thread.lastPage ?: return ReadState.Read
    return if (pages > h.totalPages) ReadState.HasNew(null) else ReadState.Read
}

/** Card kiểu bài đăng Facebook cho một thread trong bảng tin. */
@Composable
fun ThreadCard(
    thread: ThreadSummary,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onOpenForum: (() -> Unit)?,
    onToggleSave: () -> Unit,
    onShare: () -> Unit,
    readState: ReadState = ReadState.Unread,
) {
    // Thread đã đọc và không có gì mới thì làm mờ tiêu đề, như link đã bấm.
    val dimmed = readState == ReadState.Read
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.clickable(onClick = onOpen).padding(top = 12.dp)) {
                CardHeader(thread, onOpenForum)
                Spacer(Modifier.size(8.dp))
                ThreadTitle(thread, Modifier.padding(horizontal = 12.dp), dimmed = dimmed)
                thread.preview?.let { p ->
                    if (!p.isLink && !p.text.isNullOrBlank()) {
                        Text(
                            p.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                    if (p.isLink) {
                        Spacer(Modifier.size(8.dp))
                        LinkPreviewBox(
                            imageUrl = p.imageUrl,
                            siteName = p.siteName,
                            text = p.text,
                        )
                    } else if (p.imageUrl != null) {
                        Spacer(Modifier.size(8.dp))
                        FeedImage(p.imageUrl)
                    }
                }
                Spacer(Modifier.size(10.dp))
                StatsRow(thread, readState as? ReadState.HasNew)
            }
            HorizontalDivider(
                Modifier.padding(horizontal = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
                ActionButton(Icons.Outlined.ChatBubbleOutline, "Đọc", onOpen, Modifier.weight(1f))
                ActionButton(
                    if (isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    if (isSaved) "Đã lưu" else "Lưu",
                    onToggleSave,
                    Modifier.weight(1f),
                    tint = if (isSaved) MaterialTheme.colorScheme.primary else null,
                )
                ActionButton(Icons.Outlined.Share, "Chia sẻ", onShare, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CardHeader(thread: ThreadSummary, onOpenForum: (() -> Unit)?) {
    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(thread.authorAvatar, thread.authorName, 40.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    thread.authorName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (thread.forumName != null) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowRight,
                        null,
                        Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        thread.forumName,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .then(if (onOpenForum != null) Modifier.clickable(onClick = onOpenForum) else Modifier),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (thread.isSticky) {
                    Icon(Icons.Filled.PushPin, "Ghim", Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(4.dp))
                }
                if (thread.isLocked) {
                    Icon(Icons.Filled.Lock, "Khoá", Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    listOfNotNull(thread.startTime, thread.lastPostTime?.let { "trả lời $it" })
                        .joinToString(" · "),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ThreadTitle(thread: ThreadSummary, modifier: Modifier = Modifier, maxLines: Int = 4, dimmed: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.Top) {
        Column {
            if (thread.prefix != null) {
                PrefixChip(thread.prefix)
                Spacer(Modifier.size(4.dp))
            }
            Text(
                thread.title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PrefixChip(text: String) {
    Text(
        text,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** Khung xem trước link kiểu Facebook: ảnh lớn, dưới là dải xám có tên trang. */
@Composable
fun LinkPreviewBox(imageUrl: String?, siteName: String?, text: String?, title: String? = null) {
    Column(Modifier.fillMaxWidth()) {
        if (imageUrl != null) {
            FeedImage(imageUrl, defaultRatio = 1.91f, minRatio = 1.91f, maxRatio = 1.91f)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (siteName != null) {
                Text(
                    siteName.uppercase(),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (title != null) {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (!text.isNullOrBlank()) {
                Text(
                    text,
                    fontSize = 14.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = if (title == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (title == null) FontWeight.Medium else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun StatsRow(thread: ThreadSummary, news: ReadState.HasNew?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val up = thread.upVotes ?: 0
        val down = thread.downVotes ?: 0
        if (up > 0 || down > 0) {
            if (up > 0) ReactionBubble(Icons.Filled.ThumbUp, ReactionUp)
            if (down > 0) ReactionBubble(Icons.Filled.ThumbDown, ReactionDown)
            Spacer(Modifier.width(4.dp))
            Text(
                buildString {
                    if (up > 0) append(up)
                    if (down > 0) { if (up > 0) append(" · "); append("-$down") }
                },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.weight(1f))
        if (news != null) {
            Text(
                news.count?.let { "+$it bài mới" } ?: "Có bài mới",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            listOfNotNull(
                thread.replies?.let { "$it bình luận" },
                thread.views?.let { "$it lượt xem" },
            ).joinToString(" · "),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReactionBubble(icon: ImageVector, color: Color) {
    Box(
        Modifier.size(18.dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(10.dp), tint = Color.White)
    }
}

@Composable
fun ActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val color = tint ?: MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = color)
        Spacer(Modifier.width(6.dp))
        Text(label, color = color, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}
