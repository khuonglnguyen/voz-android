package com.vozreader.app.ui.feed

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vozreader.app.VozApp
import com.vozreader.app.data.filter.ThreadFilter
import com.vozreader.app.data.local.FeedStyle
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.data.repo.FeedKind
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.PagedList
import com.vozreader.app.ui.components.ConnectedButtons
import com.vozreader.app.ui.components.ErrorView
import com.vozreader.app.ui.components.FooterLoading
import com.vozreader.app.ui.components.InfiniteScrollEffect
import com.vozreader.app.ui.components.ListCacheWindow
import com.vozreader.app.ui.components.RefreshBox
import com.vozreader.app.ui.components.ScreenMargin
import com.vozreader.app.ui.components.ScrollFab
import com.vozreader.app.ui.components.ScrollToTopEffect
import com.vozreader.app.ui.components.ThreadCard
import com.vozreader.app.ui.components.ThreadCardSkeleton
import com.vozreader.app.ui.components.readStateOf

/** Từng này thread cuối danh sách đều bị lọc thì thôi tự tải thêm, để người dùng bấm. */
private const val MAX_HIDDEN_TAIL = 60

private const val PINNED_HINT =
    "Mục này gom thread của các box bạn ghim. Vào tab Box, nhấn giữ một box để ghim."

@Composable
fun FeedTab(vm: FeedViewModel = viewModel { FeedViewModel(createSavedStateHandle()) }) {
    val kind by vm.kind.collectAsStateWithLifecycle()
    val savedNews by vm.savedNews.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    // Vào app, hoặc quay lại app sau một lúc: xem thread đã lưu có bài mới không.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.checkSaved() }
    // Mỗi loại bảng tin giữ vị trí cuộn riêng. Dùng SaveableStateHolder (không phải remember)
    // để vị trí cuộn còn nguyên khi mở bài viết rồi back về, lúc đó màn chính đã rời composition.
    val kindStates = rememberSaveableStateHolder()
    // Hàng nút thì chung một vị trí cuộn cho mọi mục, để nút vừa bấm không chạy khỏi màn hình. Mở app ở mục nằm
    // cuối hàng thì cuộn sẵn tới cuối (ScrollState tự giới hạn lại theo chiều rộng thật).
    val buttonsScroll = rememberScrollState(if (kind.ordinal > FeedKind.entries.size / 2) Int.MAX_VALUE else 0)
    val pinnedFeed = kind == FeedKind.PINNED
    val pinnedIds by vm.pinnedIds.collectAsStateWithLifecycle()
    LaunchedEffect(pinnedFeed, pinnedIds) {
        if (pinnedFeed) pinnedIds?.let(vm::syncPinned)
    }
    kindStates.SaveableStateProvider(kind) {
        val listState = rememberLazyListState()
        ScrollToTopEffect(listState)
        ThreadFeed(
            list = vm.list(kind),
            listState = listState,
            vm = vm,
            filter = (if (pinnedFeed) vm.threadFilter else vm.feedFilter).collectAsStateWithLifecycle().value,
            forumAction = if (pinnedFeed) vm::unpinAction else ::hideAction,
            emptyText = if (pinnedFeed && pinnedIds.isNullOrEmpty()) PINNED_HINT else "Chưa có chủ đề nào",
            onRefresh = {
                vm.list(kind).refresh()
                vm.checkSaved(force = true)
            },
            // Chung một item với hàng nút: kiểm tra xong thì nhóm này nở ra ngay dưới nút, không bị khuất phía trên.
            header = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KindButtons(kind, buttonsScroll, vm::select)
                    if (savedNews.isNotEmpty()) {
                        SavedNewsSection(savedNews) { news ->
                            vm.markOpened(news.thread)
                            navigator.openThread(news.thread.url, resume = true)
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun KindButtons(selected: FeedKind, scroll: ScrollState, onSelect: (FeedKind) -> Unit) {
    ConnectedButtons(
        options = FeedKind.entries,
        selected = selected,
        label = { it.label },
        onSelect = onSelect,
        modifier = Modifier.horizontalScroll(scroll).padding(horizontal = ScreenMargin),
    )
}

/**
 * Danh sách thread dạng card, có kéo để làm mới và cuộn vô tận. Dùng lại cho màn box.
 * [vm]: danh sách đã lưu, lịch sử đọc, và các thao tác trong menu nhấn giữ.
 * [bottomInset]: phần đáy bị thanh điều hướng của hệ thống che, để danh sách chạy xuống tận mép màn hình.
 */
@Composable
fun ThreadFeed(
    list: PagedList<ThreadSummary>,
    vm: BookmarkAwareViewModel,
    filter: ThreadFilter,
    forumAction: (ThreadSummary) -> ForumAction?,
    listState: LazyListState = rememberLazyListState(),
    showForum: Boolean = true,
    bottomInset: Dp = 0.dp,
    emptyText: String = "Chưa có chủ đề nào",
    onRefresh: () -> Unit = list::refresh,
    header: (@Composable () -> Unit)? = null,
) {
    val navigator = LocalNavigator.current
    val state by list.state.collectAsStateWithLifecycle()
    val savedIds by vm.savedIds.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val interest by vm.interest.collectAsStateWithLifecycle()
    val compact = VozApp.instance.settings.feedStyle.flow.collectAsStateWithLifecycle().value == FeedStyle.COMPACT
    var actionThread by remember { mutableStateOf<ThreadSummary?>(null) }
    // Tiêu đề thread đang chọn từ khoá, và là để quan tâm (true) hay để chặn.
    var pickWord by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    val shown = remember(state.items, filter) { filter.apply(state.items) }
    val pausedByFilter = shown.hiddenTail >= MAX_HIDDEN_TAIL
    InfiniteScrollEffect(listState) { if (!pausedByFilter) list.loadMore() }

    RefreshBox(
        isRefreshing = state.isRefreshing && state.items.isNotEmpty(),
        onRefresh = onRefresh,
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 16.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
            modifier = Modifier.fillMaxSize(),
            cacheWindow = ListCacheWindow,
        ) {
            if (header != null) item(key = "header", contentType = "header") { header() }
            when {
                state.isInitialLoading -> items(
                    if (compact) 8 else 4,
                    key = { "skeleton-$it" },
                    contentType = { "skeleton" },
                ) {
                    ThreadCardSkeleton(compact)
                }
                state.items.isEmpty() && state.error != null -> item {
                    ErrorView(state.error!!, onRetry = list::retry, modifier = Modifier.padding(top = 60.dp))
                }
                state.items.isEmpty() && state.page > 0 -> item {
                    Text(
                        emptyText,
                        modifier = Modifier.padding(32.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(shown.threads, key = { it.id }, contentType = { if (compact) "thread-compact" else "thread" }) { thread ->
                val h = history[thread.id]
                val readState = remember(thread, h) { readStateOf(thread, h) }
                ThreadCard(
                    thread = thread,
                    compact = compact,
                    interest = remember(thread, interest) { interest.match(thread) },
                    onLongPress = { actionThread = thread },
                    isSaved = thread.id in savedIds,
                    readState = readState,
                    onOpen = {
                        vm.markOpened(thread)
                        navigator.openThread(thread.url, resume = true)
                    },
                    onOpenForum = if (showForum && thread.forumUrl != null) {
                        { navigator.openForum(thread.forumUrl, thread.forumName.orEmpty()) }
                    } else null,
                    onToggleSave = { vm.toggleSave(thread) },
                    onShare = { navigator.share(thread.title, thread.url) },
                    modifier = Modifier.padding(horizontal = ScreenMargin),
                )
            }
            if (shown.hiddenCount > 0) {
                item(key = "filtered", contentType = "filtered") {
                    Text(
                        "Đã ẩn ${shown.hiddenCount} chủ đề theo bộ lọc của bạn",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            if (state.items.isNotEmpty()) {
                when {
                    state.isLoading -> item(contentType = "loading") { FooterLoading() }
                    state.error != null -> item {
                        ErrorView(state.error!!, onRetry = list::retry, compact = true)
                    }
                    pausedByFilter && state.canLoadMore -> item(contentType = "more") {
                        OutlinedButton(
                            shapes = ButtonDefaults.shapes(),
                            onClick = list::loadMore,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenMargin),
                        ) { Text("Tải thêm") }
                    }
                }
            }
        }
        ScrollFab(listState, Modifier.align(Alignment.BottomEnd).padding(bottom = bottomInset).padding(16.dp))
    }

    actionThread?.let { thread ->
        ThreadActionsSheet(
            thread = thread,
            vm = vm,
            isSaved = thread.id in savedIds,
            isFollowed = interest.follows(thread.authorName),
            forumAction = remember(thread) { forumAction(thread) },
            onPickWord = { follow -> pickWord = thread.title to follow },
            onDismiss = { actionThread = null },
        )
    }
    pickWord?.let { (title, follow) ->
        PickWordDialog(
            title = title,
            follow = follow,
            onConfirm = if (follow) vm::followWord else vm::blockWord,
            onDismiss = { pickWord = null },
        )
    }
}
