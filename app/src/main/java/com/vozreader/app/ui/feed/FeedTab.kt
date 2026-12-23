package com.vozreader.app.ui.feed

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.data.repo.FeedKind
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.PagedList
import com.vozreader.app.ui.components.ErrorView
import com.vozreader.app.ui.components.FeedDivider
import com.vozreader.app.ui.components.FooterLoading
import com.vozreader.app.ui.components.InfiniteScrollEffect
import com.vozreader.app.ui.components.LoadingBox
import com.vozreader.app.ui.components.ScrollToTopEffect
import com.vozreader.app.ui.components.ThreadCard

@Composable
fun FeedTab(vm: FeedViewModel = viewModel()) {
    val kind by vm.kind.collectAsStateWithLifecycle()
    // Mỗi loại bảng tin giữ vị trí cuộn riêng. Dùng SaveableStateHolder (không phải remember)
    // để vị trí cuộn còn nguyên khi mở bài viết rồi back về, lúc đó màn chính đã rời composition.
    val kindStates = rememberSaveableStateHolder()
    kindStates.SaveableStateProvider(kind) {
        val listState = rememberLazyListState()
        ScrollToTopEffect(listState)
        ThreadFeed(
            list = vm.list(kind),
            listState = listState,
            savedIds = vm.savedIds.collectAsStateWithLifecycle().value,
            onToggleSave = vm::toggleSave,
            header = { KindChips(kind, vm::select) },
        )
    }
}

@Composable
private fun KindChips(selected: FeedKind, onSelect: (FeedKind) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FeedKind.entries.forEach { k ->
                FilterChip(
                    selected = k == selected,
                    onClick = { onSelect(k) },
                    label = { Text(k.label, fontWeight = FontWeight.SemiBold) },
                    shape = MaterialTheme.shapes.extraLarge,
                    border = null,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
        }
    }
}

/** Danh sách thread dạng card, có kéo để làm mới và cuộn vô tận. Dùng lại cho màn box. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadFeed(
    list: PagedList<ThreadSummary>,
    savedIds: Set<String>,
    onToggleSave: (ThreadSummary) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    showForum: Boolean = true,
    header: (@Composable () -> Unit)? = null,
) {
    val navigator = LocalNavigator.current
    val state by list.state.collectAsStateWithLifecycle()
    InfiniteScrollEffect(listState) { list.loadMore() }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing && state.items.isNotEmpty(),
        onRefresh = list::refresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            if (header != null) item(key = "header", contentType = "header") {
                Column { header(); FeedDivider() }
            }
            when {
                state.isInitialLoading -> item { LoadingBox(Modifier.padding(top = 120.dp)) }
                state.items.isEmpty() && state.error != null -> item {
                    ErrorView(state.error!!, onRetry = list::retry, modifier = Modifier.padding(top = 60.dp))
                }
                state.items.isEmpty() && state.page > 0 -> item {
                    Text(
                        "Chưa có chủ đề nào",
                        modifier = Modifier.padding(32.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(state.items, key = { it.id }, contentType = { "thread" }) { thread ->
                ThreadCard(
                    thread = thread,
                    isSaved = thread.id in savedIds,
                    onOpen = { navigator.openThread(thread.url) },
                    onOpenForum = if (showForum && thread.forumUrl != null) {
                        { navigator.openForum(thread.forumUrl, thread.forumName.orEmpty()) }
                    } else null,
                    onToggleSave = { onToggleSave(thread) },
                    onShare = { navigator.share(thread.title, thread.url) },
                )
                FeedDivider()
            }
            if (state.items.isNotEmpty()) {
                when {
                    state.isLoading -> item(contentType = "loading") { FooterLoading() }
                    state.error != null -> item {
                        ErrorView(state.error!!, onRetry = list::retry, compact = true)
                    }
                }
            }
        }
    }
}
