package com.vozreader.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.data.net.CloudflareChallengeException
import com.vozreader.app.data.repo.VozRepository
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.PageResult
import com.vozreader.app.ui.PagedList
import com.vozreader.app.ui.VerificationBus
import com.vozreader.app.ui.components.Avatar
import com.vozreader.app.ui.components.ErrorView
import com.vozreader.app.ui.components.FooterLoading
import com.vozreader.app.ui.components.GroupGap
import com.vozreader.app.ui.components.GroupItem
import com.vozreader.app.ui.components.InfiniteScrollEffect
import com.vozreader.app.ui.components.ListSkeleton
import com.vozreader.app.ui.components.ScreenMargin
import com.vozreader.app.ui.feed.BookmarkAwareViewModel
import com.vozreader.app.ui.theme.card
import com.vozreader.app.ui.theme.page
import java.net.URLEncoder
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** [savedState] nhớ từ khoá đã tìm, để tìm lại sau khi hệ thống kill app dưới nền. */
class SearchViewModel(private val savedState: SavedStateHandle) : BookmarkAwareViewModel() {
    var query: String = ""
        private set
    private var resolvedUrl: String? = null
    var list: PagedList<ThreadSummary>? by mutableStateOf(null)
        private set

    fun search(q: String) {
        val text = q.trim()
        if (text.isEmpty()) return
        query = text
        savedState[QUERY] = text
        resolvedUrl = null
        list = PagedList<ThreadSummary>(viewModelScope, key = { it.id }) { page ->
            val r = repo.search(text, page, resolvedUrl)
            if (page <= 1) resolvedUrl = r.resolvedUrl
            PageResult(r.results, r.page, r.totalPages)
        }.also { it.refresh() }
    }

    init {
        savedState.get<String>(QUERY)?.let { search(it) }
        viewModelScope.launch {
            VerificationBus.passed.drop(1).collect {
                list?.takeIf { it.state.value.error is CloudflareChallengeException }?.retry()
            }
        }
    }

    private companion object {
        const val QUERY = "search_query"
    }
}

@Composable
fun SearchScreen(vm: SearchViewModel = viewModel { SearchViewModel(createSavedStateHandle()) }) {
    val navigator = LocalNavigator.current
    var text by rememberSaveable { mutableStateOf(vm.query) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) { if (vm.list == null) focus.requestFocus() }

    fun submit() {
        keyboard?.hide()
        vm.search(text)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.page,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = navigator::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
                },
                title = {
                    TextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = { Text("Tìm kiếm trên voz") },
                        singleLine = true,
                        shape = CircleShape,
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        trailingIcon = {
                            if (text.isNotEmpty()) {
                                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { text = "" }) { Icon(Icons.Filled.Clear, "Xoá") }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit() }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.card,
                            unfocusedContainerColor = MaterialTheme.colorScheme.card,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(end = 12.dp).focusRequester(focus),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.page),
            )
        },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            val list = vm.list
            if (list == null) {
                Text(
                    "Nhập từ khoá rồi bấm tìm. Lần đầu tìm kiếm, voz có thể yêu cầu xác minh Cloudflare.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                SearchResults(list, vm.query)
            }
        }
    }
}

@Composable
private fun SearchResults(list: PagedList<ThreadSummary>, query: String) {
    val navigator = LocalNavigator.current
    val state by list.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    InfiniteScrollEffect(listState) { list.loadMore() }

    val googleFallback: @Composable () -> Unit = {
        if (state.error !is CloudflareChallengeException) {
            OutlinedButton(
                shapes = ButtonDefaults.shapes(),
                onClick = {
                    navigator.openExternal(
                        "https://www.google.com/search?q=" + URLEncoder.encode("site:voz.vn $query", "UTF-8"),
                    )
                },
                modifier = Modifier.padding(top = 8.dp),
            ) { Text("Tìm bằng Google") }
        }
    }

    when {
        state.isInitialLoading -> ListSkeleton(8)
        state.items.isEmpty() && state.error != null ->
            ErrorView(state.error!!, onRetry = list::retry, extraAction = googleFallback)
        state.items.isEmpty() && state.page > 0 -> Text(
            "Không tìm thấy kết quả cho \"$query\"",
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = ScreenMargin,
                end = ScreenMargin,
                top = 8.dp,
                bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(GroupGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(state.items, key = { _, it -> it.id }) { i, r ->
                // Kết quả là một bài cụ thể (/post-123) thì mở đúng bài đó, là cả thread thì đọc tiếp chỗ dở.
                SearchRow(r, i, state.items.size) { navigator.openThread(r.url, resume = VozRepository.threadBase(r.url) == r.url) }
            }
            if (state.isLoading) item { FooterLoading() }
            if (state.error != null) item { ErrorView(state.error!!, onRetry = list::retry, compact = true) }
        }
    }
}

@Composable
private fun SearchRow(r: ThreadSummary, index: Int, count: Int, onClick: () -> Unit) {
    GroupItem(
        index = index,
        count = count,
        onClick = onClick,
        leading = { Avatar(r.authorAvatar, r.authorName.ifBlank { r.title }, 40.dp) },
        supporting = {
            Column {
                if (r.snippet != null) Text(r.snippet, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(r.authorName.ifBlank { null }, r.startTime, r.forumName).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) { Text(r.title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}
