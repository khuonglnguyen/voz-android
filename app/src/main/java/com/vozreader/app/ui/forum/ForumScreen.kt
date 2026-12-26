package com.vozreader.app.ui.forum

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vozreader.app.data.local.forumKey
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.PageResult
import com.vozreader.app.ui.PagedList
import com.vozreader.app.ui.components.LocalExpandTopBar
import com.vozreader.app.ui.feed.BookmarkAwareViewModel
import com.vozreader.app.ui.feed.ThreadFeed
import com.vozreader.app.ui.theme.page
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class ForumViewModel(val url: String, initialTitle: String) : BookmarkAwareViewModel() {
    private val _title = MutableStateFlow(initialTitle)
    val title = _title.asStateFlow()

    val list = PagedList<ThreadSummary>(viewModelScope, key = { it.id }) { page ->
        val r = repo.forum(url, page)
        r.title?.let { _title.value = it }
        PageResult(r.threads, r.page, r.totalPages)
    }

    private val key = forumKey(url)
    val isPinned = repo.pinnedForums().map { list -> list.any { it.id == key } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setPinned(pinned: Boolean) = if (pinned) repo.pinForum(url, title.value) else repo.unpinForum(url)

    init {
        list.ensureLoaded()
        retryAfterVerification(list)
    }
}

@Composable
fun ForumScreen(url: String, initialTitle: String) {
    val navigator = LocalNavigator.current
    val vm: ForumViewModel = viewModel(key = url) { ForumViewModel(url, initialTitle) }
    val title by vm.title.collectAsStateWithLifecycle()
    val saved by vm.savedIds.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val filter by vm.threadFilter.collectAsStateWithLifecycle()
    val pinned by vm.isPinned.collectAsStateWithLifecycle()
    // Cuộn xuống thì thanh tiêu đề trượt đi cho rộng chỗ đọc, cuộn lên một chút là hiện lại.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.page,
        // Lề đáy để danh sách tự chừa (bottomInset), cho card chạy xuống dưới vạch cử chỉ.
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets
            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = navigator::back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại")
                    }
                },
                actions = {
                    // Mở từ link thì chưa có tên box, đợi tải xong mới ghim được.
                    IconToggleButton(
                        checked = pinned,
                        onCheckedChange = vm::setPinned,
                        enabled = title.isNotBlank(),
                        shapes = IconButtonDefaults.toggleableShapes(),
                    ) {
                        Icon(
                            if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            if (pinned) "Bỏ ghim box" else "Ghim box",
                        )
                    }
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = { navigator.openExternal(url) }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Mở trên trình duyệt")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.page,
                    scrolledContainerColor = MaterialTheme.colorScheme.page,
                ),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            CompositionLocalProvider(LocalExpandTopBar provides { scrollBehavior.state.heightOffset = 0f }) {
                ThreadFeed(
                    list = vm.list,
                    savedIds = saved,
                    history = history,
                    filter = filter,
                    onToggleSave = vm::toggleSave,
                    onOpened = vm::markOpened,
                    showForum = false,
                    bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                )
            }
        }
    }
}
