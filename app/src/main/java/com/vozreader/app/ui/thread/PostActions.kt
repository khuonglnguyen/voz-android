package com.vozreader.app.ui.thread

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vozreader.app.data.model.ContentBlock
import com.vozreader.app.data.model.Post
import com.vozreader.app.data.net.VOZ_BASE
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.Avatar
import com.vozreader.app.ui.components.GroupGap
import com.vozreader.app.ui.components.GroupItem
import com.vozreader.app.ui.components.ScreenMargin
import com.vozreader.app.ui.components.SheetBlur
import com.vozreader.app.ui.components.blurDialogProperties
import com.vozreader.app.ui.theme.page
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** Link tới đúng bài viết: lấy từ HTML, không có thì dùng /goto/post của XenForo. */
val Post.link: String get() = permalink ?: "$VOZ_BASE/goto/post?id=$id"

/** Nội dung bài dạng chữ thuần để sao chép: quote thành dòng "> ", ảnh/video thành link. */
fun List<ContentBlock>.plainText(): String = joinToString("\n\n") { b ->
    when (b) {
        // Smilie inline được chèn bằng alt text của nó (vd ":big_smile:").
        is ContentBlock.Text -> b.text.text.replace("\uFFFD", "")
        is ContentBlock.Image -> b.url
        is ContentBlock.Quote -> {
            val inner = b.blocks.plainText().lines().joinToString("\n") { "> $it" }
            if (b.author != null) "${b.author} viết:\n$inner" else inner
        }
        is ContentBlock.Spoiler -> "[${b.title}]\n${b.blocks.plainText()}"
        is ContentBlock.Code -> b.code
        is ContentBlock.Video -> b.url
        is ContentBlock.LinkCard -> listOfNotNull(b.title, b.url).joinToString("\n")
    }
}.trim()

/** Chép chữ vào clipboard. Hệ thống tự hiện thông báo đã chép. */
@Composable
internal fun rememberCopier(): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(clipboard, scope) {
        { text ->
            // UNDISPATCHED: chép ngay, vì sheet gọi hàm này rồi đóng luôn và scope của nó bị huỷ theo.
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Voz", text)))
            }
        }
    }
}

/** Menu khi nhấn giữ một bài viết (hoặc bấm nút ⋮ trên đầu bài). */
@Composable
fun PostActionsSheet(
    post: Post,
    threadTitle: String,
    onSelectText: () -> Unit,
    onFilterAuthor: () -> Unit,
    authorFollowed: Boolean,
    onToggleFollowed: () -> Unit,
    authorHidden: Boolean,
    onToggleHidden: () -> Unit,
    onDismiss: () -> Unit,
) {
    val navigator = LocalNavigator.current
    val copy = rememberCopier()
    // API mới (rememberBottomSheetState) chưa rõ ngữ nghĩa tham số bỏ qua trạng thái; dùng bản cũ cho chắc.
    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Đóng sheet có animation rồi mới làm việc tiếp (mở dialog, mở app khác...).
    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss(); action() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.page,
    ) {
        SheetBlur(sheetState)
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = ScreenMargin).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(GroupGap),
        ) {
            Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(post.authorAvatar, post.authorName, 36.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(post.authorName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(post.number, post.time).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val count = if (post.authorUrl != null) 8 else 7
            SheetItem(0, count, Icons.Outlined.ContentCopy, "Sao chép nội dung") {
                closeThen { copy(post.blocks.plainText()) }
            }
            SheetItem(1, count, Icons.Outlined.TextFields, "Chọn văn bản để sao chép") { closeThen(onSelectText) }
            SheetItem(2, count, Icons.Outlined.Link, "Sao chép link bài viết") { closeThen { copy(post.link) } }
            SheetItem(3, count, Icons.Outlined.Share, "Chia sẻ bài viết") {
                closeThen { navigator.share("${post.authorName} · $threadTitle", post.link) }
            }
            SheetItem(4, count, Icons.Outlined.FilterList, "Chỉ xem bài của ${post.authorName}") {
                closeThen(onFilterAuthor)
            }
            SheetItem(
                5, count,
                if (authorFollowed) Icons.Outlined.PersonRemove else Icons.Outlined.PersonAdd,
                if (authorFollowed) "Bỏ theo dõi ${post.authorName}" else "Theo dõi ${post.authorName}",
            ) { closeThen(onToggleFollowed) }
            SheetItem(
                6, count,
                if (authorHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                if (authorHidden) "Bỏ ẩn ${post.authorName}" else "Ẩn bài của ${post.authorName}",
            ) { closeThen(onToggleHidden) }
            if (post.authorUrl != null) {
                SheetItem(7, count, Icons.Outlined.Person, "Xem trang cá nhân của ${post.authorName}") {
                    closeThen { navigator.openExternal(post.authorUrl) }
                }
            }
        }
    }
}

@Composable
private fun SheetItem(index: Int, count: Int, icon: ImageVector, label: String, onClick: () -> Unit) {
    GroupItem(index, count, onClick, leading = { Icon(icon, null) }) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Hiện nội dung bài dạng chữ để bôi đen chọn một phần rồi sao chép. */
@Composable
fun SelectTextDialog(post: Post, onDismiss: () -> Unit) {
    val text = remember(post) { post.blocks.plainText() }
    val copy = rememberCopier()
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = blurDialogProperties(),
        title = { Text("Bài của ${post.authorName}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            SelectionContainer {
                Text(
                    text,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                )
            }
        },
        confirmButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = { copy(text); onDismiss() }) { Text("Sao chép tất cả") }
        },
        dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Đóng") } },
    )
}
