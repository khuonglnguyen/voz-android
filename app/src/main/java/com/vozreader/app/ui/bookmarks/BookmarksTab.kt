package com.vozreader.app.ui.bookmarks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vozreader.app.VozApp
import com.vozreader.app.data.local.BookmarkEntity
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.Avatar
import com.vozreader.app.ui.components.ScrollToTopEffect
import com.vozreader.app.ui.thread.ReadAnchor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookmarksViewModel : ViewModel() {
    private val repo = VozApp.instance.repository
    val items = repo.bookmarks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun remove(id: String) = viewModelScope.launch { repo.removeBookmark(id) }
}

@Composable
fun BookmarksTab(vm: BookmarksViewModel = viewModel()) {
    val navigator = LocalNavigator.current
    val items by vm.items.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    ScrollToTopEffect(listState)
    val list = items ?: return

    if (list.isEmpty()) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Outlined.BookmarkBorder, null,
                Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(12.dp))
            Text("Chưa lưu thread nào", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                "Bấm \"Lưu\" trên bảng tin hoặc biểu tượng dấu trang trong thread để đọc lại sau. " +
                    "App nhớ trang bạn đang đọc dở.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        item {
            Text(
                "Đã lưu",
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                modifier = Modifier.padding(16.dp),
            )
        }
        items(list, key = { it.threadId }) { b ->
            BookmarkRow(
                b,
                onOpen = {
                    navigator.openThread(b.url, b.lastPage, b.lastReadKey?.let { ReadAnchor(it, b.lastReadOffset) })
                },
                onRemove = { vm.remove(b.threadId) },
            )
        }
    }
}

@Composable
private fun BookmarkRow(b: BookmarkEntity, onOpen: () -> Unit, onRemove: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(b.authorAvatar, b.authorName ?: b.title, 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(b.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(b.forumName, b.authorName).joinToString(" · "),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        "Đang đọc trang ${b.lastPage}/${maxOf(b.totalPages, b.lastPage)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Outlined.DeleteOutline, "Bỏ lưu", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(Modifier.padding(start = 76.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
