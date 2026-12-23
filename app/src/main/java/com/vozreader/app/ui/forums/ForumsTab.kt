package com.vozreader.app.ui.forums

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.vozreader.app.ui.components.FeedDivider
import com.vozreader.app.ui.components.ListRowSkeleton
import com.vozreader.app.ui.components.ScrollToTopEffect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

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

private val iconColors = listOf(
    Color(0xFF1877F2), Color(0xFF45BD62), Color(0xFFF3425F), Color(0xFFF7B928),
    Color(0xFF9360F7), Color(0xFF2ABBA7), Color(0xFFFB724B), Color(0xFF54C7EC),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumsTab(vm: ForumsViewModel = viewModel()) {
    val navigator = LocalNavigator.current
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    ScrollToTopEffect(listState)

    when {
        state.categories.isEmpty() && state.loading -> Column(Modifier.fillMaxSize()) {
            repeat(10) { ListRowSkeleton() }
        }
        state.categories.isEmpty() && state.error != null -> ErrorView(state.error!!, onRetry = vm::load)
        else -> PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = vm::load,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                state.categories.forEach { cat ->
                    item(key = "h-${cat.title}") {
                        Surface(color = MaterialTheme.colorScheme.surface) {
                            Text(
                                cat.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, bottom = 4.dp),
                            )
                        }
                    }
                    items(cat.forums, key = { "f-${it.id}-${it.url}" }) { forum ->
                        ForumRow(forum) { navigator.openForum(forum.url, forum.title) }
                    }
                    item(key = "d-${cat.title}") { FeedDivider() }
                }
            }
        }
    }
}

/** Một box, trình bày như mục "Nhóm" của Facebook. */
@Composable
private fun ForumRow(forum: Forum, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconColors[abs(forum.title.hashCode()) % iconColors.size]),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    forum.title.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "#",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(forum.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val stats = listOfNotNull(
                    forum.threadCount?.let { "$it chủ đề" },
                    forum.postCount?.let { "$it bài" },
                ).joinToString(" · ")
                if (stats.isNotEmpty()) {
                    Text(stats, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (forum.lastThreadTitle != null) {
                    Text(
                        listOfNotNull(forum.lastThreadTitle, forum.lastPostTime).joinToString(" · "),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (forum.isUnread) {
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}
