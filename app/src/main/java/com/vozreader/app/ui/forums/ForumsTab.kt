package com.vozreader.app.ui.forums

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vozreader.app.VozApp
import com.vozreader.app.data.local.PinnedForumEntity
import com.vozreader.app.data.local.forumKey
import com.vozreader.app.data.model.Forum
import com.vozreader.app.data.model.ForumCategory
import com.vozreader.app.data.net.CloudflareChallengeException
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.VerificationBus
import com.vozreader.app.ui.components.ErrorView
import com.vozreader.app.ui.components.GroupGap
import com.vozreader.app.ui.components.GroupItem
import com.vozreader.app.ui.components.GroupLabel
import com.vozreader.app.ui.components.LetterBadge
import com.vozreader.app.ui.components.ListSkeleton
import com.vozreader.app.ui.components.RefreshBox
import com.vozreader.app.ui.components.ScreenMargin
import com.vozreader.app.ui.components.ScrollToTopEffect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ForumsState(
    val categories: List<ForumCategory> = emptyList(),
    val loading: Boolean = true,
    val error: Throwable? = null,
)

class ForumsViewModel : ViewModel() {
    private val repo = VozApp.instance.repository
    private val _state = MutableStateFlow(ForumsState())
    val state: StateFlow<ForumsState> = _state.asStateFlow()

    val pinned = repo.pinnedForums().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setPinned(forum: Forum, pinned: Boolean) =
        if (pinned) repo.pinForum(forum.url, forum.title) else repo.unpinForum(forum.url)

    init {
        load()
        viewModelScope.launch {
            VerificationBus.passed.drop(1).collect {
                if (_state.value.error is CloudflareChallengeException) load()
            }
        }
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runCatching { repo.forums() }
                .onSuccess { cats -> _state.value = ForumsState(cats, loading = false) }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e) } }
        }
    }
}

/** Box đã ghim kèm số liệu mới nhất nếu có trong danh sách vừa tải, không thì chỉ có tên (vd. box con). */
private fun pinnedForums(pinned: List<PinnedForumEntity>, categories: List<ForumCategory>): List<Forum> {
    if (pinned.isEmpty()) return emptyList()
    val byKey = categories.flatMap { it.forums }.associateBy { forumKey(it.url) }
    return pinned.map { p ->
        byKey[p.id] ?: Forum(
            id = p.id, title = p.title, url = p.url, threadCount = null, postCount = null, lastThreadTitle = null,
            lastPostUser = null, lastPostTime = null, lastPostAvatar = null, isUnread = false,
        )
    }
}

@Composable
fun ForumsTab(vm: ForumsViewModel = viewModel()) {
    val navigator = LocalNavigator.current
    val state by vm.state.collectAsStateWithLifecycle()
    val pinned by vm.pinned.collectAsStateWithLifecycle()
    val pinnedForums = remember(pinned, state.categories) { pinnedForums(pinned, state.categories) }
    val pinnedKeys = remember(pinned) { pinned.mapTo(HashSet()) { it.id } }
    val context = LocalContext.current
    // Nhóm "Đã ghim" có thể đang nằm ngoài màn hình nên phải báo bằng chữ.
    fun togglePin(forum: Forum, isPinned: Boolean) {
        vm.setPinned(forum, !isPinned)
        val message = if (isPinned) "Đã bỏ ghim ${forum.title}" else "Đã ghim ${forum.title} lên đầu"
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
    val listState = rememberLazyListState()
    ScrollToTopEffect(listState)

    when {
        state.categories.isEmpty() && state.loading -> ListSkeleton(10)
        state.categories.isEmpty() && state.error != null -> ErrorView(state.error!!, onRetry = vm::load)
        else -> RefreshBox(isRefreshing = state.loading, onRefresh = vm::load) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(GroupGap),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (pinnedForums.isNotEmpty()) {
                    item(key = "pinned", contentType = "label") { GroupLabel("Đã ghim") }
                    itemsIndexed(
                        pinnedForums,
                        key = { _, f -> "p-${forumKey(f.url)}" },
                        contentType = { _, _ -> "forum" },
                    ) { i, forum ->
                        ForumRow(
                            forum, i, pinnedForums.size,
                            onTogglePin = { togglePin(forum, true) },
                            isPinned = true,
                            showPin = false,
                        ) { navigator.openForum(forum.url, forum.title) }
                    }
                }
                state.categories.forEach { cat ->
                    item(key = "h-${cat.title}", contentType = "label") { GroupLabel(cat.title) }
                    itemsIndexed(
                        cat.forums,
                        key = { _, f -> "f-${f.id}-${f.url}" },
                        contentType = { _, _ -> "forum" },
                    ) { i, forum ->
                        val isPinned = remember(forum.url, pinnedKeys) { forumKey(forum.url) in pinnedKeys }
                        ForumRow(
                            forum, i, cat.forums.size,
                            onTogglePin = { togglePin(forum, isPinned) },
                            isPinned = isPinned,
                        ) { navigator.openForum(forum.url, forum.title) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumRow(
    forum: Forum,
    index: Int,
    count: Int,
    onTogglePin: () -> Unit,
    isPinned: Boolean,
    showPin: Boolean = isPinned,
    onClick: () -> Unit,
) {
    val stats = listOfNotNull(
        forum.threadCount?.let { "$it chủ đề" },
        forum.postCount?.let { "$it bài" },
    ).joinToString(" · ")
    GroupItem(
        index = index,
        count = count,
        onClick = onClick,
        onLongClick = onTogglePin,
        onLongClickLabel = if (isPinned) "Bỏ ghim" else "Ghim lên đầu",
        leading = { LetterBadge(forum.title, 40.dp) },
        trailing = if (forum.isUnread || showPin) {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (showPin) {
                        Icon(
                            Icons.Filled.PushPin,
                            "Đã ghim",
                            Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (forum.isUnread) Badge(containerColor = MaterialTheme.colorScheme.primary)
                }
            }
        } else null,
        supporting = if (stats.isNotEmpty() || forum.lastThreadTitle != null) {
            {
                Column {
                    if (stats.isNotEmpty()) Text(stats)
                    if (forum.lastThreadTitle != null) {
                        Text(
                            listOfNotNull(forum.lastThreadTitle, forum.lastPostTime).joinToString(" · "),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else null,
    ) { Text(forum.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}
