package com.vozreader.app.ui.feed

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.GroupGap
import com.vozreader.app.ui.components.GroupItem
import com.vozreader.app.ui.components.ScreenMargin
import com.vozreader.app.ui.components.SheetBlur
import com.vozreader.app.ui.components.blurDialogProperties
import com.vozreader.app.ui.theme.page
import kotlinx.coroutines.launch

/** Thao tác với box trong menu nhấn giữ một thread. */
sealed interface ForumAction {
    /** Bảng tin chung: ẩn box khỏi Bảng tin. */
    data class Hide(val url: String, val title: String) : ForumAction
    /** Mục "Của bạn": bỏ ghim để box không còn được gộp vào. */
    data class Unpin(val url: String, val title: String) : ForumAction
}

/** Ẩn box của thread; null nếu voz không ghi thread nằm ở box nào. */
fun hideAction(thread: ThreadSummary): ForumAction? =
    if (thread.forumUrl != null && thread.forumName != null) ForumAction.Hide(thread.forumUrl, thread.forumName) else null

private class SheetAction(val icon: ImageVector, val label: String, val run: () -> Unit)

/** Menu khi nhấn giữ một thread trong danh sách. [onPickWord]: mở hộp chọn từ khoá, true là quan tâm, false là chặn. */
@Composable
fun ThreadActionsSheet(
    thread: ThreadSummary,
    vm: BookmarkAwareViewModel,
    isSaved: Boolean,
    isFollowed: Boolean,
    forumAction: ForumAction?,
    onPickWord: (follow: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    // Như PostActionsSheet: API mới chưa rõ ngữ nghĩa tham số bỏ qua trạng thái.
    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss(); action() }
    }
    // Thread có thể biến mất khỏi danh sách ngay, nên nói rõ vừa làm gì và bỏ ở đâu.
    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    val author = thread.authorName
    val actions = buildList {
        add(
            SheetAction(
                if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                if (isSaved) "Bỏ lưu thread" else "Lưu thread",
            ) { vm.toggleSave(thread) },
        )
        add(SheetAction(Icons.Outlined.Share, "Chia sẻ") { navigator.share(thread.title, thread.url) })
        add(SheetAction(Icons.Outlined.StarBorder, "Quan tâm từ khoá…") { onPickWord(true) })
        add(
            if (isFollowed) SheetAction(Icons.Outlined.PersonRemove, "Bỏ theo dõi $author") { vm.unfollowUser(author) }
            else SheetAction(Icons.Outlined.PersonAdd, "Theo dõi $author") { vm.followUser(author) },
        )
        add(SheetAction(Icons.Outlined.FilterList, "Chặn từ khoá…") { onPickWord(false) })
        add(
            SheetAction(Icons.Outlined.VisibilityOff, "Ẩn bài của $author") {
                vm.hideUser(author)
                toast("Đã ẩn $author. Bỏ ẩn trong Menu > Người dùng đã ẩn")
            },
        )
        when (forumAction) {
            is ForumAction.Hide -> add(
                SheetAction(Icons.Outlined.VisibilityOff, "Ẩn box ${forumAction.title} khỏi Bảng tin") {
                    vm.hideForum(forumAction.url, forumAction.title)
                    toast("Đã ẩn box ${forumAction.title}. Bỏ ẩn trong Menu > Box đã ẩn khỏi Bảng tin")
                },
            )
            is ForumAction.Unpin -> add(
                SheetAction(Icons.Outlined.PushPin, "Bỏ ghim box ${forumAction.title}") {
                    vm.unpinForum(forumAction.url)
                    toast("Đã bỏ ghim ${forumAction.title}")
                },
            )
            null -> Unit
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.page,
    ) {
        SheetBlur(sheetState)
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = ScreenMargin)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(GroupGap),
        ) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                Text(
                    thread.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(author, thread.forumName).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            actions.forEachIndexed { i, a ->
                GroupItem(i, actions.size, onClick = { closeThen(a.run) }, leading = { Icon(a.icon, null) }) {
                    Text(a.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private val SPACES = Regex("""\s+""")

/** Các từ trong tiêu đề, bỏ dấu câu ở hai đầu ("[Xe]" -> "Xe") nhưng giữ dấu nối ở giữa ("RTX-4090"). */
internal fun titleWords(title: String): List<String> =
    title.split(SPACES).map { w -> w.trim { !it.isLetterOrDigit() } }.filter { it.isNotEmpty() }.distinct()

/** Chọn từ khoá từ tiêu đề thread: chạm lần lượt các từ để ghép thành cụm, hoặc tự gõ. */
@Composable
fun PickWordDialog(title: String, follow: Boolean, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val words = remember(title) { titleWords(title) }
    var text by rememberSaveable { mutableStateOf("") }
    fun confirm() {
        if (text.isBlank()) return
        onConfirm(text)
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = blurDialogProperties(),
        icon = { Icon(if (follow) Icons.Filled.Star else Icons.Outlined.FilterList, null) },
        title = { Text(if (follow) "Quan tâm từ khoá" else "Chặn từ khoá") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    if (follow) "Thread có từ này trong tiêu đề sẽ được gắn nhãn. Chạm các từ bên dưới để ghép, hoặc tự gõ."
                    else "Thread có từ này trong tiêu đề sẽ không hiện nữa. Chạm các từ bên dưới để ghép, hoặc tự gõ.",
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Từ khoá") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    words.forEach { w ->
                        SuggestionChip(onClick = { text = "$text $w".trim() }, label = { Text(w) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = ::confirm, enabled = text.isNotBlank()) {
                Text(if (follow) "Quan tâm" else "Chặn")
            }
        },
        dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Huỷ") } },
    )
}
