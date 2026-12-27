package com.vozreader.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vozreader.app.data.filter.InterestMatch
import com.vozreader.app.data.local.HistoryEntity
import com.vozreader.app.data.local.exactCount
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.ui.theme.card
import com.vozreader.app.ui.theme.inset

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

/** Card của một thread trong bảng tin / box. [compact]: chỉ tiêu đề và số liệu, lưu/chia sẻ nằm trong menu nhấn giữ. */
@Composable
fun ThreadCard(
    thread: ThreadSummary,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onOpenForum: (() -> Unit)?,
    onToggleSave: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    readState: ReadState = ReadState.Unread,
    interest: InterestMatch? = null,
    compact: Boolean = false,
    onLongPress: () -> Unit,
) {
    // Thread đã đọc và không có gì mới thì làm mờ tiêu đề, như link đã bấm.
    val dimmed = readState == ReadState.Read
    val news = readState as? ReadState.HasNew
    Surface(
        color = MaterialTheme.colorScheme.card,
        shape = CardShape,
        modifier = modifier.clip(CardShape).combinedClickable(
            onLongClickLabel = "Thao tác với thread",
            onLongClick = onLongPress,
            onClick = onOpen,
        ),
    ) {
        if (compact) {
            CompactContent(thread, isSaved, dimmed, news, interest)
            return@Surface
        }
        Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
            CardHeader(thread, onOpenForum)
            Spacer(Modifier.size(10.dp))
            ThreadTitle(
                thread,
                Modifier.padding(horizontal = 16.dp),
                dimmed = dimmed,
                news = news,
                interest = interest,
            )
            thread.preview?.let { p ->
                if (!p.isLink && !p.text.isNullOrBlank()) {
                    Text(
                        p.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
                    )
                }
                val media = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp).clip(RoundedCornerShape(12.dp))
                if (p.isLink) {
                    LinkPreviewBox(imageUrl = p.imageUrl, siteName = p.siteName, text = p.text, modifier = media)
                } else if (p.imageUrl != null) {
                    FeedImage(p.imageUrl, media)
                }
            }
            CardActions(thread, isSaved, onToggleSave, onShare)
        }
    }
}

/** Nội dung card kiểu gọn: nhãn và tiêu đề, dưới là người lập, box, thời gian và số liệu. */
@Composable
private fun CompactContent(
    thread: ThreadSummary,
    isSaved: Boolean,
    dimmed: Boolean,
    news: ReadState.HasNew?,
    interest: InterestMatch?,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        ThreadTitle(thread, Modifier, dimmed = dimmed, news = news, interest = interest)
        Text(
            listOfNotNull(thread.authorName, thread.forumName).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatusLine(thread, Modifier.weight(1f))
            thread.replies?.let { Stat(Icons.Outlined.ChatBubbleOutline, it, "$it bình luận") }
            if (isSaved) {
                Icon(Icons.Filled.Bookmark, "Đã lưu", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun CardHeader(thread: ThreadSummary, onOpenForum: (() -> Unit)?) {
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(thread.authorAvatar, thread.authorName, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    thread.authorName,
                    style = MaterialTheme.typography.titleSmall,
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
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .then(if (onOpenForum != null) Modifier.clickable(onClick = onOpenForum) else Modifier),
                    )
                }
            }
            StatusLine(thread)
        }
    }
}

/** Dấu ghim, khoá và thời gian của thread. */
@Composable
private fun StatusLine(thread: ThreadSummary, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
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
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ThreadTitle(
    thread: ThreadSummary,
    modifier: Modifier,
    dimmed: Boolean,
    news: ReadState.HasNew?,
    interest: InterestMatch?,
) {
    Column(modifier) {
        if (thread.prefix != null || news != null || interest != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                if (news != null) {
                    Tag(
                        news.count?.let { "+$it bài mới" } ?: "Có bài mới",
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.onPrimary,
                    )
                }
                if (interest?.author == true) InterestTag("Đang theo dõi")
                interest?.word?.let { InterestTag("Quan tâm: $it") }
                if (thread.prefix != null) Tag(thread.prefix)
            }
        }
        Text(
            thread.title,
            style = MaterialTheme.typography.titleMedium,
            color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Nhãn của người, từ khoá đang theo dõi: màu riêng để không lẫn với prefix và số bài mới. */
@Composable
fun InterestTag(text: String) =
    Tag(text, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)

/** Nhãn nhỏ bo tròn (prefix của thread, "Thớt", số bài mới). */
@Composable
fun Tag(
    text: String,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = content,
        modifier = Modifier.clip(CircleShape).background(container).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Khung xem trước link: ảnh lớn, dưới là tên trang và mô tả. */
@Composable
fun LinkPreviewBox(
    imageUrl: String?,
    siteName: String?,
    text: String?,
    modifier: Modifier = Modifier,
    title: String? = null,
) {
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.inset)) {
        if (imageUrl != null) {
            FeedImage(imageUrl, defaultRatio = 1.91f, minRatio = 1.91f, maxRatio = 1.91f)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            if (siteName != null) {
                Text(
                    siteName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (title != null) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!text.isNullOrBlank()) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = if (title == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Hàng cuối card: số liệu của thread bên trái, nút lưu và chia sẻ bên phải. */
@Composable
private fun CardActions(thread: ThreadSummary, isSaved: Boolean, onToggleSave: () -> Unit, onShare: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val up = thread.upVotes ?: 0
            val down = thread.downVotes ?: 0
            if (up > 0) Stat(Icons.Outlined.ThumbUp, "$up", "$up lượt ưng", MaterialTheme.colorScheme.primary)
            if (down > 0) Stat(Icons.Outlined.ThumbDown, "$down", "$down lượt gạch", MaterialTheme.colorScheme.error)
            thread.replies?.let { Stat(Icons.Outlined.ChatBubbleOutline, "$it", "$it bình luận") }
            thread.views?.let { Stat(Icons.Outlined.Visibility, "$it", "$it lượt xem") }
        }
        IconToggleButton(
            checked = isSaved,
            onCheckedChange = { onToggleSave() },
            shapes = IconButtonDefaults.toggleableShapes(),
        ) {
            Icon(
                if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                if (isSaved) "Bỏ lưu" else "Lưu",
                Modifier.size(22.dp),
            )
        }
        IconButton(shapes = IconButtonDefaults.shapes(), onClick = onShare) {
            Icon(
                Icons.Outlined.Share,
                "Chia sẻ",
                Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Icon kèm một con số; [description] đọc cho TalkBack thay vì chỉ đọc số. */
@Composable
private fun Stat(
    icon: ImageVector,
    value: String,
    description: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        Modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = tint)
        Spacer(Modifier.width(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
