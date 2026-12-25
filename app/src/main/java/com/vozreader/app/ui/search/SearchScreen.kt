package com.vozreader.app.ui.search

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.vozreader.app.ui.components.InfiniteScrollEffect
import com.vozreader.app.ui.components.ListRowSkeleton
import com.vozreader.app.ui.feed.BookmarkAwareViewModel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.net.URLEncoder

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

@OptIn(ExperimentalMaterial3Api::class)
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = navigator::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
                },
                title = {
                    TextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = { Text("Tìm kiếm trên voz") },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        trailingIcon = {
                            if (text.isNotEmpty()) {
                                IconButton(onClick = { text = "" }) { Icon(Icons.Filled.Clear, "Xoá") }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit() }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(end = 12.dp).focusRequester(focus),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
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
        state.isInitialLoading -> Column(Modifier.fillMaxSize()) {
            repeat(8) { ListRowSkeleton(rounded = false) }
        }
        state.items.isEmpty() && state.error != null ->
            ErrorView(state.error!!, onRetry = list::retry, extraAction = googleFallback)
        state.items.isEmpty() && state.page > 0 -> Text(
            "Không tìm thấy kết quả cho \"$query\"",
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            items(state.items, key = { it.id }) { r ->
                // Kết quả là một bài cụ thể (/post-123) thì mở đúng bài đó, là cả thread thì đọc tiếp chỗ dở.
                SearchRow(r) { navigator.openThread(r.url, resume = VozRepository.threadBase(r.url) == r.url) }
            }
            if (state.isLoading) item { FooterLoading() }
            if (state.error != null) item { ErrorView(state.error!!, onRetry = list::retry, compact = true) }
        }
    }
}

@Composable
private fun SearchRow(r: ThreadSummary, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.Top) {
                Avatar(r.authorAvatar, r.authorName.ifBlank { r.title }, 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (r.snippet != null) {
                        Spacer(Modifier.size(2.dp))
                        Text(r.snippet, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.size(2.dp))
                    Text(
                        listOfNotNull(r.authorName.ifBlank { null }, r.startTime, r.forumName).joinToString(" · "),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
