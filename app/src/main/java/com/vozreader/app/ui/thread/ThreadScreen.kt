package com.vozreader.app.ui.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.vozreader.app.VozApp
import com.vozreader.app.data.model.ContentBlock
import com.vozreader.app.data.model.Post
import com.vozreader.app.data.model.ThreadPage
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.Avatar
import com.vozreader.app.ui.components.ErrorView
import com.vozreader.app.ui.components.FeedDivider
import com.vozreader.app.ui.components.LoadingBox
import com.vozreader.app.ui.components.ContentBlockView
import com.vozreader.app.ui.components.contentType
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(url: String, initialPage: Int?, resumeAt: ReadAnchor? = null) {
    val navigator = LocalNavigator.current
    val vm: ThreadViewModel = viewModel(key = "$url#$initialPage") { ThreadViewModel(url, initialPage, resumeAt) }
    val state by vm.state.collectAsStateWithLifecycle()
    val saved by vm.isSaved.collectAsStateWithLifecycle()
    val textScale by VozApp.instance.settings.textScale.collectAsStateWithLifecycle()
    val page = state.page
    val listState = rememberLazyListState()
    var showPicker by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    // Tải xong trang mới: cuộn tới post được nhắc (nếu có), không thì lên đầu.
    // Mỗi bài được tách thành nhiều item nhỏ (đầu bài, từng đoạn/ảnh, reaction) để LazyColumn
    // chỉ dựng phần đang hiện trên màn hình, thay vì dựng nguyên một bài dài trong một khung hình.
    val rows = remember(page) { page?.let(::buildRows).orEmpty() }

    // Nhớ lần tải đã xử lý: khi xem ảnh hay mở thread khác rồi back về, màn này vào lại composition
    // và LaunchedEffect chạy lại. Không có dòng này thì danh sách bị kéo về đầu trang.
    var scrolledLoadId by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(state.loadId) {
        val p = page ?: return@LaunchedEffect
        if (state.loadId == scrolledLoadId) return@LaunchedEffect
        scrolledLoadId = state.loadId
        // Item 0 là đầu thread, các dòng bài viết bắt đầu từ 1.
        val anchor = state.anchor
        val anchorIdx = anchor?.let { a ->
            when (a.key) {
                "header" -> 0
                "next" -> rows.size + 1
                else -> rows.indexOfFirst { it.key == a.key }.takeIf { it >= 0 }?.plus(1)
            }
        }
        val targetIdx = p.targetPostId?.let { id ->
            rows.indexOfFirst { it is PostRow.Header && it.post.id == id }.takeIf { it >= 0 }?.plus(1)
        }
        when {
            anchorIdx != null -> listState.scrollToItem(anchorIdx, anchor.offset)
            targetIdx != null -> listState.scrollToItem(targetIdx)
            else -> listState.scrollToItem(0)
        }
    }

    // Ghi chỗ đang đọc khi rời màn hình hoặc app xuống nền, không ghi trong lúc cuộn cho đỡ tốn.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, listState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) vm.saveReadPosition(listState.readAnchor())
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            vm.saveReadPosition(listState.readAnchor())
        }
    }

    val images = remember(page) { page?.posts?.flatMap { collectImages(it.blocks) }.orEmpty() }
    val onImageClick: (String) -> Unit = remember(images, navigator) {
        { clicked ->
            val start = images.indexOf(clicked).coerceAtLeast(0)
            navigator.openImages(images.ifEmpty { listOf(clicked) }, start)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                page?.title ?: "Đang tải…",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (page?.forumName != null) {
                                Text(
                                    page.forumName,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = navigator::back) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại")
                        }
                    },
                    actions = {
                        if (page?.threadId != null) {
                            IconButton(onClick = { vm.toggleBookmark(listState.readAnchor()) }) {
                                Icon(
                                    if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    if (saved) "Bỏ lưu" else "Lưu",
                                    tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, "Thêm") }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Tải lại") },
                                    leadingIcon = { Icon(Icons.Outlined.Refresh, null) },
                                    onClick = { menuOpen = false; vm.refresh(listState.readAnchor()) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Chia sẻ") },
                                    leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                    onClick = {
                                        menuOpen = false
                                        navigator.share(page?.title.orEmpty(), page?.url ?: url)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Mở trên trình duyệt") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null) },
                                    onClick = {
                                        menuOpen = false
                                        navigator.openExternal(
                                            page?.let { if (it.page > 1) "${it.url}page-${it.page}" else it.url } ?: url,
                                        )
                                    },
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                if (state.loading && page != null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        },
        bottomBar = {
            if (page != null && page.totalPages > 1) {
                PageBar(
                    page = page.page,
                    total = page.totalPages,
                    enabled = !state.loading,
                    onGo = vm::goToPage,
                    onPick = { showPicker = true },
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                page == null && state.loading -> LoadingBox()
                page == null && state.error != null -> ErrorView(state.error!!, onRetry = vm::retry)
                page != null -> PullToRefreshBox(
                    isRefreshing = false,
                    onRefresh = { vm.refresh(listState.readAnchor()) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        item(key = "header", contentType = "thread-header") {
                            ThreadHeader(page) {
                                page.forumUrl?.let { navigator.openForum(it, page.forumName.orEmpty()) }
                            }
                            FeedDivider()
                        }
                        if (state.error != null) {
                            item(key = "error") { ErrorView(state.error!!, onRetry = vm::retry, compact = true) }
                        }
                        items(rows, key = { it.key }, contentType = { it.contentType }) { row ->
                            val bg = if (row.post.id == page.targetPostId) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    .compositeOver(MaterialTheme.colorScheme.surface)
                            } else MaterialTheme.colorScheme.surface
                            when (row) {
                                is PostRow.Header -> PostHeader(row.post, bg)
                                is PostRow.Block -> Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(bg)
                                        .padding(start = 12.dp, end = 12.dp, top = if (row.first) 0.dp else 8.dp),
                                ) {
                                    ContentBlockView(row.block, onImageClick, textScale)
                                }
                                is PostRow.Footer -> PostFooter(row.post, bg)
                            }
                        }
                        if (page.page < page.totalPages) {
                            item(key = "next") {
                                TextButton(
                                    onClick = { vm.goToPage(page.page + 1) },
                                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                                ) { Text("Trang tiếp theo (${page.page + 1}/${page.totalPages})", fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPicker && page != null) {
        PagePickerDialog(
            current = page.page,
            total = page.totalPages,
            onDismiss = { showPicker = false },
            onGo = { showPicker = false; vm.goToPage(it) },
        )
    }
}

/** Item đầu tiên đang hiện và phần đã cuộn qua của nó; chỉ đọc khi cần, không theo dõi liên tục. */
private fun LazyListState.readAnchor(): ReadAnchor? {
    val first = layoutInfo.visibleItemsInfo.firstOrNull() ?: return null
    val key = first.key as? String ?: return null
    return ReadAnchor(key, (-first.offset).coerceAtLeast(0))
}

private fun collectImages(blocks: List<ContentBlock>): List<String> = blocks.flatMap { b ->
    when (b) {
        is ContentBlock.Image -> listOf(b.url)
        is ContentBlock.Spoiler -> collectImages(b.blocks)
        is ContentBlock.Quote -> collectImages(b.blocks)
        else -> emptyList()
    }
}

@Composable
private fun ThreadHeader(page: ThreadPage, onForumClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(page.title, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp)
            Spacer(Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (page.forumName != null) {
                    Text(
                        page.forumName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable(onClick = onForumClick)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    "Trang ${page.page}/${page.totalPages}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Các dòng (item) của một bài viết sau khi tách. */
private sealed interface PostRow {
    val post: Post
    val key: String
    val contentType: String

    class Header(override val post: Post) : PostRow {
        override val key = post.id
        override val contentType = "post-header"
    }

    class Block(override val post: Post, val index: Int, val block: ContentBlock) : PostRow {
        val first get() = index == 0
        override val key = "${post.id}#$index"
        override val contentType = block.contentType()
    }

    class Footer(override val post: Post) : PostRow {
        override val key = "${post.id}#end"
        override val contentType = if (post.reactionText != null) "post-footer-r" else "post-footer"
    }
}

private fun buildRows(page: ThreadPage): List<PostRow> = buildList {
    for (post in page.posts) {
        add(PostRow.Header(post))
        post.blocks.forEachIndexed { i, b -> add(PostRow.Block(post, i, b)) }
        add(PostRow.Footer(post))
    }
}

/** Đầu bài: avatar, tên, chức danh, thời gian, số thứ tự. */
@Composable
private fun PostHeader(post: Post, bg: Color) {
    Column(Modifier.fillMaxWidth().background(bg).padding(top = 12.dp, bottom = 10.dp)) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(post.authorAvatar, post.authorName, 40.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        post.authorName,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (post.isThreadStarter) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Thớt",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
                Text(
                    listOfNotNull(post.authorTitle, post.time).joinToString(" · "),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (post.number != null) {
                Text(post.number, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Cuối bài: dòng reaction (nếu có), khoảng trống và dải xám ngăn cách. */
@Composable
private fun PostFooter(post: Post, bg: Color) {
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().background(bg).padding(bottom = 12.dp)) {
            if (post.reactionText != null) {
                Spacer(Modifier.size(10.dp))
                ReactionsRow(post.reactionIcons, post.reactionText)
            }
        }
        FeedDivider()
    }
}

@Composable
private fun ReactionsRow(icons: List<String>, text: String) {
    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        // Icon cảm xúc chồng lên nhau như Facebook.
        Box {
            icons.take(3).forEachIndexed { i, url ->
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    modifier = Modifier
                        .offset(x = (i * 14).dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                )
            }
        }
        Spacer(Modifier.width(14.dp * (icons.take(3).size.coerceAtLeast(1) - 1) + 8.dp))
        Text(
            text,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PageBar(page: Int, total: Int, enabled: Boolean, onGo: (Int) -> Unit, onPick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
        Column(Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = { onGo(1) }, enabled = enabled && page > 1) {
                    Icon(Icons.Filled.FirstPage, "Trang đầu")
                }
                IconButton(onClick = { onGo(page - 1) }, enabled = enabled && page > 1) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Trang trước")
                }
                Text(
                    "Trang $page / $total",
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(enabled = enabled, onClick = onPick)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
                IconButton(onClick = { onGo(page + 1) }, enabled = enabled && page < total) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Trang sau")
                }
                IconButton(onClick = { onGo(total) }, enabled = enabled && page < total) {
                    Icon(Icons.Filled.LastPage, "Trang cuối")
                }
            }
        }
    }
}

@Composable
private fun PagePickerDialog(current: Int, total: Int, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    var slider by remember { mutableFloatStateOf(current.toFloat()) }
    var text by rememberSaveable { mutableStateOf(current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đến trang") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { v ->
                        text = v.filter { it.isDigit() }.take(6)
                        text.toIntOrNull()?.let { slider = it.coerceIn(1, total).toFloat() }
                    },
                    label = { Text("Số trang (1–$total)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (total > 2) {
                    Slider(
                        value = slider,
                        onValueChange = { slider = it; text = it.roundToInt().toString() },
                        valueRange = 1f..total.toFloat(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onGo((text.toIntOrNull() ?: current).coerceIn(1, total)) }) { Text("Đi") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}
