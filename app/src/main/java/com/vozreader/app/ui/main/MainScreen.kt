package com.vozreader.app.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.bookmarks.BookmarksTab
import com.vozreader.app.ui.components.LocalExpandTopBar
import com.vozreader.app.ui.components.LocalScrollToTop
import com.vozreader.app.ui.feed.FeedTab
import com.vozreader.app.ui.forums.ForumsTab
import com.vozreader.app.ui.menu.MenuTab
import kotlinx.coroutines.flow.MutableSharedFlow

private data class MainTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    MainTab("Bảng tin", Icons.Outlined.Home, Icons.Filled.Home),
    MainTab("Box", Icons.Outlined.Groups, Icons.Filled.Groups),
    MainTab("Đã lưu", Icons.Outlined.BookmarkBorder, Icons.Filled.Bookmark),
    MainTab("Menu", Icons.Outlined.Menu, Icons.Filled.Menu),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val navigator = LocalNavigator.current
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val stateHolder = rememberSaveableStateHolder()
    val reselect = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    // Thanh "voz" + tìm kiếm trượt đi khi cuộn xuống, hàng tab vẫn ghim lại phía trên.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val expandTopBar: () -> Unit = remember(scrollBehavior) { { scrollBehavior.state.heightOffset = 0f } }
    // Đang ở tab khác thì Back về Bảng tin trước, ở Bảng tin rồi mới thoát app.
    BackHandler(enabled = selected != 0) {
        selected = 0
        expandTopBar()
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                "voz",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 30.sp,
                                letterSpacing = (-1).sp,
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = navigator::openSearch,
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                                modifier = Modifier.padding(end = 8.dp).size(40.dp).clip(CircleShape),
                            ) { Icon(Icons.Filled.Search, "Tìm kiếm") }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            scrolledContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        scrollBehavior = scrollBehavior,
                    )
                    TabRow(
                        selectedTabIndex = selected,
                        containerColor = MaterialTheme.colorScheme.surface,
                        indicator = { positions ->
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(positions[selected]),
                                height = 3.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                        divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
                    ) {
                        tabs.forEachIndexed { i, tab ->
                            val isSel = i == selected
                            Tab(
                                selected = isSel,
                                // Bấm lại tab đang mở thì cuộn danh sách lên đầu.
                                onClick = {
                                    if (isSel) reselect.tryEmit(Unit) else selected = i
                                    expandTopBar()
                                },
                                icon = {
                                    Icon(
                                        if (isSel) tab.selectedIcon else tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(26.dp),
                                    )
                                },
                                selectedContentColor = MaterialTheme.colorScheme.primary,
                                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize().background(MaterialTheme.colorScheme.background)) {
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
