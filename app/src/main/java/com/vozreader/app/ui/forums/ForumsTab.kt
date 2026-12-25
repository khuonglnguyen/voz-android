package com.vozreader.app.ui.forums

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vozreader.app.VozApp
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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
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

@Composable
fun ForumsTab(vm: ForumsViewModel = viewModel()) {
    val navigator = LocalNavigator.current
    val state by vm.state.collectAsStateWithLifecycle()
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
                state.categories.forEach { cat ->
                    item(key = "h-${cat.title}", contentType = "label") { GroupLabel(cat.title) }
                    itemsIndexed(
                        cat.forums,
                        key = { _, f -> "f-${f.id}-${f.url}" },
                        contentType = { _, _ -> "forum" },
                    ) { i, forum ->
                        ForumRow(forum, i, cat.forums.size) { navigator.openForum(forum.url, forum.title) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumRow(forum: Forum, index: Int, count: Int, onClick: () -> Unit) {
    val stats = listOfNotNull(
        forum.threadCount?.let { "$it chủ đề" },
        forum.postCount?.let { "$it bài" },
    ).joinToString(" · ")
    GroupItem(
        index = index,
        count = count,
        onClick = onClick,
        leading = { LetterBadge(forum.title, 40.dp) },
        trailing = if (forum.isUnread) {
            { Badge(containerColor = MaterialTheme.colorScheme.primary) }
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
