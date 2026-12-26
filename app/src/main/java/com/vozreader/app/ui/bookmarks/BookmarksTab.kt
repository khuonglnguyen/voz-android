package com.vozreader.app.ui.bookmarks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vozreader.app.VozApp
import com.vozreader.app.data.filter.LocalQuery
import com.vozreader.app.data.local.BookmarkEntity
import com.vozreader.app.data.local.HistoryEntity
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.Avatar
import com.vozreader.app.ui.components.ConnectedButtons
import com.vozreader.app.ui.components.GroupGap
import com.vozreader.app.ui.components.GroupItem
import com.vozreader.app.ui.components.ScreenMargin
import com.vozreader.app.ui.components.ScrollFab
import com.vozreader.app.ui.components.ScrollToTopEffect
import com.vozreader.app.ui.components.SearchField
import com.vozreader.app.ui.components.groupShape
import com.vozreader.app.ui.thread.ReadAnchor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Danh sách [all] và phần khớp với ô tìm ([shown]). */
data class Searched<T>(val all: List<T>, val shown: List<T>, val filtering: Boolean)

class BookmarksViewModel : ViewModel() {
    private val repo = VozApp.instance.repository
    private val query = MutableStateFlow("")
    val items = repo.bookmarks().searched { q, b -> q.matches(b.title, b.forumName, b.authorName) }
    val history = repo.history().searched { q, h -> q.matches(h.title, h.forumName, h.authorName) }

    fun search(text: String) { query.value = text }

    private fun <T> Flow<List<T>>.searched(matches: (LocalQuery, T) -> Boolean) =
        combine(query) { list, text ->
            val q = LocalQuery(text)
            Searched(list, if (q.isEmpty) list else list.filter { matches(q, it) }, !q.isEmpty)
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun remove(b: BookmarkEntity) = viewModelScope.launch { repo.removeBookmark(b.threadId) }
    /** Hoàn tác: ghi lại nguyên bản ghi cũ nên giữ đúng vị trí trong danh sách và chỗ đọc dở. */
    fun restore(b: BookmarkEntity) = viewModelScope.launch { repo.saveBookmark(b) }

    fun removeHistory(h: HistoryEntity) = repo.removeHistory(h.threadId)
    fun restoreHistory(items: List<HistoryEntity>) = repo.restoreHistory(items)
    fun clearHistory() = repo.clearHistory()
}

private enum class Section(val label: String) { SAVED("Đã lưu"), HISTORY("Lịch sử") }

@Composable
fun BookmarksTab(vm: BookmarksViewModel = viewModel()) {
    val saved by vm.items.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableIntStateOf(Section.SAVED.ordinal) }
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query) { vm.search(query) }
    val searchField: @Composable () -> Unit = {
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = if (section == Section.SAVED.ordinal) "Tìm trong thread đã lưu" else "Tìm trong lịch sử",
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
    val sectionStates = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    /** Báo đã xoá, có nút Hoàn tác. Xoá liên tiếp thì thay thông báo cũ bằng cái mới. */
    fun undoable(message: String, undo: () -> Unit) {
        snackbar.currentSnackbarData?.dismiss()
        scope.launch {
            val r = snackbar.showSnackbar(message, actionLabel = "Hoàn tác", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) undo()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ConnectedButtons(
                options = Section.entries,
                selected = Section.entries[section],
                label = { it.label },
                onSelect = { section = it.ordinal },
                modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenMargin),
                fill = true,
            )
            // Mỗi mục giữ vị trí cuộn riêng.
            sectionStates.SaveableStateProvider(section) {
                when (Section.entries[section]) {
                    Section.SAVED -> saved?.let { list ->
                        SavedList(list, searchField) { b ->
                            vm.remove(b)
                            undoable("Đã bỏ lưu thread") { vm.restore(b) }
                        }
                    }
                    Section.HISTORY -> history?.let { list ->
                        HistoryList(
                            list,
                            searchField,
                            onRemove = { h ->
                                vm.removeHistory(h)
                                undoable("Đã xoá khỏi lịch sử") { vm.restoreHistory(listOf(h)) }
                            },
                            onClear = {
                                val snapshot = list.all
                                vm.clearHistory()
                                undoable("Đã xoá toàn bộ lịch sử") { vm.restoreHistory(snapshot) }
                            },
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(8.dp))
    }
}

@Composable
private fun SavedList(
    result: Searched<BookmarkEntity>,
    searchField: @Composable () -> Unit,
    onRemove: (BookmarkEntity) -> Unit,
) {
    val list = result.shown
    val navigator = LocalNavigator.current
    val listState = rememberLazyListState()
    ScrollToTopEffect(listState)

    if (result.all.isEmpty()) {
        EmptyState(
            Icons.Outlined.BookmarkBorder,
            "Chưa lưu thread nào",
            "Bấm \"Lưu\" trên bảng tin hoặc biểu tượng dấu trang trong thread để đọc lại sau. " +
                "App nhớ trang bạn đang đọc dở.",
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(GroupGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "search", contentType = "search") { searchField() }
            item(key = "hint", contentType = "hint") {
                if (result.filtering) MatchCount(list.size) else SwipeHint()
            }
            itemsIndexed(list, key = { _, it -> it.threadId }) { i, b ->
                SwipeToDelete(groupShape(i, list.size), onDelete = { onRemove(b) }, modifier = Modifier.animateItem()) {
                    ThreadRow(
                        index = i,
                        count = list.size,
                        avatar = b.authorAvatar,
                        name = b.authorName ?: b.title,
                        title = b.title,
                        meta = listOfNotNull(b.forumName, b.authorName).joinToString(" · "),
                        progress = "Đang đọc trang ${b.lastPage}/${maxOf(b.totalPages, b.lastPage)}",
                        onOpen = {
                            navigator.openThread(b.url, b.lastPage, b.lastReadKey?.let { ReadAnchor(it, b.lastReadOffset) })
                        },
                        trailing = {
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onRemove(b) }) {
                                Icon(Icons.Outlined.DeleteOutline, "Bỏ lưu", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                    )
                }
            }
        }
        ScrollFab(listState, Modifier.align(Alignment.BottomEnd).padding(16.dp))
    }
}

@Composable
private fun HistoryList(
    result: Searched<HistoryEntity>,
    searchField: @Composable () -> Unit,
    onRemove: (HistoryEntity) -> Unit,
    onClear: () -> Unit,
) {
    val list = result.shown
    val navigator = LocalNavigator.current
    val listState = rememberLazyListState()
    ScrollToTopEffect(listState)

    if (result.all.isEmpty()) {
        EmptyState(
            Icons.Outlined.History,
            "Chưa có lịch sử đọc",
            "Các thread bạn đã mở sẽ hiện ở đây, kèm trang đang đọc dở để đọc tiếp.",
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(GroupGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "search", contentType = "search") { searchField() }
            item(key = "header", contentType = "hint") {
                // Đang tìm thì giấu nút xoá, kẻo tưởng chỉ xoá các kết quả đang hiện.
                if (result.filtering) MatchCount(list.size) else Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { SwipeHint() }
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = onClear, modifier = Modifier.padding(end = 4.dp)) { Text("Xoá tất cả") }
                }
            }
            itemsIndexed(list, key = { _, it -> it.threadId }) { i, h ->
                SwipeToDelete(groupShape(i, list.size), onDelete = { onRemove(h) }, modifier = Modifier.animateItem()) {
                    ThreadRow(
                        index = i,
                        count = list.size,
                        avatar = h.authorAvatar,
                        name = h.authorName ?: h.title,
                        title = h.title,
                        meta = listOfNotNull(h.forumName, h.authorName).joinToString(" · "),
                        progress = "Trang ${h.lastPage}/${maxOf(h.totalPages, h.lastPage)} · ${relativeTime(h.readAt)}",
                        onOpen = {
                            navigator.openThread(h.url, h.lastPage, h.lastReadKey?.let { ReadAnchor(it, h.lastReadOffset) })
                        },
                        trailing = {
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onRemove(h) }) {
                                Icon(Icons.Outlined.Close, "Xoá khỏi lịch sử", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                    )
                }
            }
        }
        ScrollFab(listState, Modifier.align(Alignment.BottomEnd).padding(16.dp))
    }
}

@Composable
private fun SwipeHint() = HintText("Vuốt sang ngang để xoá")

@Composable
private fun MatchCount(count: Int) = HintText(if (count == 0) "Không tìm thấy thread nào" else "$count kết quả")

@Composable
private fun HintText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
    )
}

/** Vuốt sang trái hoặc phải để xoá, nền đỏ có icon thùng rác hiện ra theo hướng vuốt. */
@Composable
private fun SwipeToDelete(
    shape: Shape,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState()
    // State vuốt được lưu theo key của item: hoàn tác thì item quay lại với state "đã vuốt đi",
    // nên đưa nó về vị trí cũ mỗi khi item hiện lại.
    LaunchedEffect(Unit) {
        if (state.currentValue != SwipeToDismissBoxValue.Settled) state.snapTo(SwipeToDismissBoxValue.Settled)
    }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        onDismiss = { onDelete() },
        backgroundContent = {
            val dir = state.dismissDirection
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        if (dir == SwipeToDismissBoxValue.Settled) Color.Transparent
                        else MaterialTheme.colorScheme.errorContainer,
                        shape,
                    )
                    .padding(horizontal = 24.dp),
                contentAlignment = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                if (dir != SwipeToDismissBoxValue.Settled) {
                    Icon(Icons.Outlined.DeleteOutline, "Xoá", tint = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        },
    ) { content() }
}

@Composable
private fun ThreadRow(
    index: Int,
    count: Int,
    avatar: String?,
    name: String,
    title: String,
    meta: String,
    progress: String,
    onOpen: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    GroupItem(
        index = index,
        count = count,
        onClick = onOpen,
        leading = { Avatar(avatar, name, 40.dp) },
        trailing = trailing,
        supporting = {
            Column {
                if (meta.isNotEmpty()) Text(meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    progress,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
    ) { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun EmptyState(icon: ImageVector, title: String, message: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.size(4.dp))
        Text(message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "vừa xong", "5 phút trước", "hôm qua"... */
private fun relativeTime(ms: Long, now: Long = System.currentTimeMillis()): String {
    val minutes = (now - ms) / 60_000
    if (minutes < 1) return "vừa xong"
    if (minutes < 60) return "$minutes phút trước"
    val hours = minutes / 60
    val today = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    if (ms >= today) return "$hours giờ trước"
    if (ms >= today - 86_400_000L) return "hôm qua"
    val days = (today - ms) / 86_400_000L + 1
    if (days < 7) return "$days ngày trước"
    return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(ms))
}
