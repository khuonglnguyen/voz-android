package com.vozreader.app.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.bookmarks.BookmarksTab
import com.vozreader.app.ui.components.LocalExpandTopBar
import com.vozreader.app.ui.components.LocalScrollToTop
import com.vozreader.app.ui.feed.FeedTab
import com.vozreader.app.ui.forums.ForumsTab
import com.vozreader.app.ui.menu.MenuTab
import com.vozreader.app.ui.theme.page
import kotlinx.coroutines.flow.MutableSharedFlow

private data class MainTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    MainTab("Bảng tin", Icons.Outlined.Home, Icons.Filled.Home),
    MainTab("Box", Icons.Outlined.Groups, Icons.Filled.Groups),
    MainTab("Đã lưu", Icons.Outlined.BookmarkBorder, Icons.Filled.Bookmark),
    MainTab("Menu", Icons.Outlined.Menu, Icons.Filled.Menu),
)

@Composable
fun MainScreen() {
    val navigator = LocalNavigator.current
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val stateHolder = rememberSaveableStateHolder()
    val reselect = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    // Thanh tiêu đề trượt đi khi cuộn xuống, thanh điều hướng dưới đáy thì ghim lại.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val expandTopBar: () -> Unit = remember(scrollBehavior) { { scrollBehavior.state.heightOffset = 0f } }
    // Đang ở tab khác thì Back về Bảng tin trước, ở Bảng tin rồi mới thoát app.
    BackHandler(enabled = selected != 0) {
        selected = 0
        expandTopBar()
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.page,
        topBar = {
            TopAppBar(
                title = { Text(if (selected == 0) "Voz" else tabs[selected].label) },
                actions = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = navigator::openSearch) { Icon(Icons.Filled.Search, "Tìm kiếm") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.page,
                    scrolledContainerColor = MaterialTheme.colorScheme.page,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            ShortNavigationBar {
                tabs.forEachIndexed { i, tab ->
                    val isSel = i == selected
                    ShortNavigationBarItem(
                        selected = isSel,
                        // Bấm lại tab đang mở thì cuộn danh sách lên đầu.
                        onClick = {
                            if (isSel) reselect.tryEmit(Unit) else selected = i
                            expandTopBar()
                        },
                        icon = { Icon(if (isSel) tab.selectedIcon else tab.icon, null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            // Giữ trạng thái (vị trí cuộn...) của từng tab khi chuyển qua lại.
            CompositionLocalProvider(LocalScrollToTop provides reselect, LocalExpandTopBar provides expandTopBar) {
                stateHolder.SaveableStateProvider(selected) {
                    when (selected) {
                        0 -> FeedTab()
                        1 -> ForumsTab()
                        2 -> BookmarksTab()
                        else -> MenuTab()
                    }
                }
            }
        }
    }
}
