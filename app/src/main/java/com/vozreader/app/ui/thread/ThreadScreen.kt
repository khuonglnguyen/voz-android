package com.vozreader.app.ui.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
import com.vozreader.app.ui.components.LocalExpandTopBar
import com.vozreader.app.ui.components.ScrollFab
import com.vozreader.app.ui.components.ThreadSkeleton
import com.vozreader.app.ui.components.ContentBlockView
import com.vozreader.app.ui.components.contentType
import kotlin.math.roundToInt
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import com.vozreader.app.data.net.VOZ_BASE
import com.vozreader.app.ui.components.LocalQuoteHandler
import com.vozreader.app.ui.theme.LocalReadingStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(url: String, initialPage: Int?, resumeAt: ReadAnchor? = null) {
    val navigator = LocalNavigator.current
    val vm: ThreadViewModel = viewModel(key = "$url#$initialPage") { ThreadViewModel(url, initialPage, resumeAt) }
    val state by vm.state.collectAsStateWithLifecycle()
    val saved by vm.isSaved.collectAsStateWithLifecycle()
    val settings = VozApp.instance.settings
    val textScale by settings.textScale.collectAsStateWithLifecycle()
    val swipeEnabled by settings.swipePages.flow.collectAsStateWithLifecycle()
    val keepScreenOn by settings.keepScreenOn.flow.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val quote by vm.quote.collectAsStateWithLifecycle()
    val margin = LocalReadingStyle.current.margin
    val page = state.page
    val listState = rememberLazyListState()
    var showPicker by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    /** Bài đang mở menu nhấn giữ / bài đang mở hộp chọn văn bản. */
    var actionPost by remember { mutableStateOf<Post?>(null) }
    var selectPost by remember { mutableStateOf<Post?>(null) }
    val haptic = LocalHapticFeedback.current
    val onLongPress: (Post) -> Unit = remember(haptic) {
        { post ->
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            actionPost = post
        }
    }
    // Cuộn xuống thì thanh tiêu đề và thanh chuyển trang trượt đi, cuộn lên là hiện lại.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val expandBars: () -> Unit = remember(scrollBehavior) { { scrollBehavior.state.heightOffset = 0f } }
    /** Chiều cao thanh chuyển trang (px), để chừa chỗ cuối danh sách và trượt nó theo thanh trên. */
    var pageBarHeight by remember { mutableIntStateOf(0) }
    val showPageBar = page != null && page.totalPages > 1

    // Tải xong trang mới: cuộn tới post được nhắc (nếu có), không thì lên đầu.
    // Mỗi bài được tách thành nhiều item nhỏ (đầu bài, từng đoạn/ảnh, reaction) để LazyColumn
    // chỉ dựng phần đang hiện trên màn hình, thay vì dựng nguyên một bài dài trong một khung hình.
    val rows = remember(page, filter) { page?.let { buildRows(it, filter) }.orEmpty() }
    val scope = rememberCoroutineScope()

    // Giữ màn hình sáng trong lúc ở màn thread (nếu bật trong Cài đặt).
    val view = LocalView.current
    DisposableEffect(view, keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    val onQuoteClick: (String) -> Unit = remember(vm) { { id -> vm.openQuote(id) } }

    // Vuốt ngang để chuyển trang: kéo quá ngưỡng rồi thả tay thì sang trang trước/sau.
    var dragX by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val swipeThreshold = with(density) { 96.dp.toPx() }
    val currentPage by rememberUpdatedState(page)
    val currentLoading by rememberUpdatedState(state.loading)
    // Chỉ đổi khi đổi hướng kéo / qua ngưỡng, để lúc kéo không phải dựng lại cả màn hình mỗi khung hình.
    val swipeDir by remember { derivedStateOf { if (dragX < 0) 1 else if (dragX > 0) -1 else 0 } }
    val swipeReady by remember { derivedStateOf { abs(dragX) >= swipeThreshold } }
    val swipeModifier = if (!swipeEnabled) Modifier else Modifier.pointerInput(Unit) {
        var settleJob: Job? = null
        fun settle() {
            settleJob = scope.launch { animate(dragX, 0f) { v, _ -> dragX = v } }
        }
        detectHorizontalDragGestures(
            onDragStart = { settleJob?.cancel() },
            onDragEnd = {
                val p = currentPage
                if (p != null && !currentLoading) {
                    when {
                        dragX <= -swipeThreshold && p.page < p.totalPages -> vm.goToPage(p.page + 1)
                        dragX >= swipeThreshold && p.page > 1 -> vm.goToPage(p.page - 1)
                    }
                }
                settle()
            },
            onDragCancel = { settle() },
            onHorizontalDrag = { change, amount ->
                val p = currentPage ?: return@detectHorizontalDragGestures
                change.consume()
                val before = dragX
                var v = (dragX + amount).coerceIn(-swipeThreshold * 1.4f, swipeThreshold * 1.4f)
                // Không có trang để sang thì không cho kéo về phía đó.
                if (v < 0 && p.page >= p.totalPages) v = 0f
                if (v > 0 && p.page <= 1) v = 0f
                dragX = v
                if ((abs(before) < swipeThreshold) != (abs(v) < swipeThreshold)) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
            },
        )
    }

    // Nhớ lần tải đã xử lý: khi xem ảnh hay mở thread khác rồi back về, màn này vào lại composition
    // và LaunchedEffect chạy lại. Không có dòng này thì danh sách bị kéo về đầu trang.
    var scrolledLoadId by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(state.loadId) {
        val p = page ?: return@LaunchedEffect
        if (state.loadId == scrolledLoadId) return@LaunchedEffect
        scrolledLoadId = state.loadId
        // Item 0 là đầu thread, rồi tới dải lọc (nếu đang lọc), sau đó mới tới các dòng bài viết.
        val first = listOffset(null, filter)
        val anchor = state.anchor
        val anchorIdx = anchor?.let { a ->
            when (a.key) {
                "header" -> 0
                "next" -> rows.size + first
                else -> rows.indexOfFirst { it.key == a.key }.takeIf { it >= 0 }?.plus(first)
            }
        }
        val targetIdx = p.targetPostId?.let { id ->
            rows.indexOfFirst { it is PostRow.Header && it.post.id == id }.takeIf { it >= 0 }?.plus(first)
        }
        when {
            anchorIdx != null -> listState.scrollToItem(anchorIdx, anchor.offset)
            targetIdx != null -> listState.scrollToItem(targetIdx)
            else -> listState.scrollToItem(0)
        }
        // Sang trang mới thì hiện lại các thanh (cuộn bằng code không làm chúng tự hiện).
        expandBars()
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
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    scrollBehavior = scrollBehavior,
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
                                    text = {
                                        Text(if (filter == PostFilter.Starter) "Hiện tất cả bài" else "Chỉ xem bài của thớt")
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.FilterList, null) },
                                    onClick = {
                                        menuOpen = false
                                        vm.setFilter(if (filter == PostFilter.Starter) null else PostFilter.Starter)
                                    },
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
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
                if (state.loading && page != null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else if (page != null) {
                    ReadingProgress(listState, Modifier.fillMaxWidth().height(2.dp))
                }
            }
        },
    ) { padding ->
        // Thanh chuyển trang nằm đè lên danh sách (không dùng bottomBar của Scaffold) để trượt đi được
        // mà không để lại khoảng trống; danh sách chừa đủ chỗ ở cuối để bài cuối không bị che.
        val navBottom = padding.calculateBottomPadding()
        val listBottom = if (showPageBar) with(density) { pageBarHeight.toDp() } else navBottom
        Box(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize().then(swipeModifier)) {
            when {
                page == null && state.loading -> ThreadSkeleton(Modifier.fillMaxSize())
                page == null && state.error != null -> ErrorView(state.error!!, onRetry = vm::retry)
                page != null -> PullToRefreshBox(
                    isRefreshing = false,
                    onRefresh = { vm.refresh(listState.readAnchor()) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    CompositionLocalProvider(LocalQuoteHandler provides onQuoteClick) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = listBottom),
                        modifier = Modifier.fillMaxSize().graphicsLayer { translationX = dragX * 0.35f },
                    ) {
                        item(key = "header", contentType = "thread-header") {
                            ThreadHeader(page) {
                                page.forumUrl?.let { navigator.openForum(it, page.forumName.orEmpty()) }
                            }
                            FeedDivider()
                        }
                        if (state.error != null) {
                            item(key = "error") { ErrorView(state.error!!, onRetry = vm::retry, compact = true) }
                        }
                        filter?.let { f ->
                            item(key = "filter", contentType = "filter") {
                                FilterBanner(
                                    filter = f,
                                    count = rows.count { it is PostRow.Header },
                                    onClear = { vm.setFilter(null) },
                                )
                            }
                        }
                        items(rows, key = { it.key }, contentType = { it.contentType }) { row ->
                            val bg = if (row.post.id == page.targetPostId) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    .compositeOver(MaterialTheme.colorScheme.surface)
                            } else MaterialTheme.colorScheme.surface
                            // Nhấn giữ chỗ nào trong bài cũng mở menu của bài đó.
                            val press = Modifier.pointerInput(row.post) {
                                detectTapGestures(onLongPress = { onLongPress(row.post) })
                            }
                            when (row) {
                                is PostRow.Header -> PostHeader(row.post, bg, press) { actionPost = row.post }
                                is PostRow.Block -> Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(bg)
                                        .then(press)
                                        .padding(start = margin, end = margin, top = if (row.first) 0.dp else 8.dp),
                                ) {
                                    ContentBlockView(row.block, onImageClick, textScale)
                                }
                                is PostRow.Footer -> PostFooter(row.post, bg, press)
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

            if (page != null && swipeDir != 0) {
                SwipeHint(
                    progress = { (abs(dragX) / swipeThreshold).coerceAtMost(1f) },
                    ready = swipeReady,
                    next = swipeDir > 0,
                    target = page.page + swipeDir,
                    modifier = Modifier.align(if (swipeDir > 0) Alignment.CenterEnd else Alignment.CenterStart),
                )
            }

            // Nút nổi và thanh chuyển trang, cùng trượt xuống theo mức thanh trên đã ẩn.
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .offset {
                        val h = if (showPageBar) pageBarHeight else 0
                        IntOffset(0, (h * scrollBehavior.state.collapsedFraction).roundToInt())
                    },
                horizontalAlignment = Alignment.End,
            ) {
                if (page != null) {
                    CompositionLocalProvider(LocalExpandTopBar provides expandBars) {
                        ScrollFab(
                            listState,
                            Modifier.padding(end = 16.dp, bottom = if (showPageBar) 12.dp else navBottom + 16.dp),
                            allowDown = true,
                        )
                    }
                }
                if (page != null && showPageBar) {
                    PageBar(
                        page = page.page,
                        total = page.totalPages,
                        enabled = !state.loading,
                        onGo = vm::goToPage,
                        onPick = { showPicker = true },
                        modifier = Modifier.onSizeChanged { pageBarHeight = it.height },
                    )
                }
            }
        }
    }

    actionPost?.let { post ->
        PostActionsSheet(
            post = post,
            threadTitle = page?.title.orEmpty(),
            onSelectText = { selectPost = post },
            onFilterAuthor = { vm.setFilter(PostFilter.Author(post.authorName)) },
            onDismiss = { actionPost = null },
        )
    }
    quote?.let { q ->
        QuoteSheet(
            state = q,
            textScale = textScale,
            onOpenQuote = vm::openQuote,
            onGoToPost = { id ->
                vm.closeQuote()
                // Bài nằm ngay trong trang đang xem thì cuộn tới, không thì mở trang chứa nó.
                val idx = rows.indexOfFirst { it is PostRow.Header && it.post.id == id }
                if (idx >= 0) scope.launch { listState.animateScrollToItem(idx + listOffset(state.error, filter)) }
                else navigator.openThread("$VOZ_BASE/goto/post?id=$id")
            },
            onDismiss = vm::closeQuote,
        )
    }
    selectPost?.let { post -> SelectTextDialog(post, onDismiss = { selectPost = null }) }

    if (showPicker && page != null) {
        PagePickerDialog(
            current = page.page,
            total = page.totalPages,
            onDismiss = { showPicker = false },
            onGo = { showPicker = false; vm.goToPage(it) },
        )
    }
}

/** Số item đứng trước dòng bài viết đầu tiên: đầu thread, lỗi (nếu có), dải lọc (nếu có). */
private fun listOffset(error: Throwable?, filter: PostFilter?): Int =
    1 + (if (error != null) 1 else 0) + (if (filter != null) 1 else 0)

/** Đã đọc tới đâu trong trang (0..1), tính theo item đầu tiên đang hiện và phần đã cuộn qua của nó. */
private fun LazyListState.readProgress(): Float {
    val info = layoutInfo
    val first = info.visibleItemsInfo.firstOrNull() ?: return 0f
    if (!canScrollForward) return 1f
    val within = (-first.offset).toFloat() / first.size.coerceAtLeast(1)
    // Trừ số item đang hiện để kéo tới cuối trang thì thanh vừa đầy.
    val span = (info.totalItemsCount - info.visibleItemsInfo.size + 1).coerceAtLeast(1)
    return ((first.index + within) / span).coerceIn(0f, 1f)
}

/** Vạch mỏng dưới thanh tiêu đề cho biết đã đọc tới đâu trong trang. Chỉ vẽ lại, không dựng lại khi cuộn. */
@Composable
private fun ReadingProgress(listState: LazyListState, modifier: Modifier) {
    val progress = remember(listState) { derivedStateOf { listState.readProgress() } }
    val color = MaterialTheme.colorScheme.primary
    Box(modifier.drawBehind { drawRect(color, size = Size(size.width * progress.value, size.height)) })
}

/** Nút tròn hiện ở mép màn hình khi vuốt ngang, đầy dần tới ngưỡng chuyển trang. */
@Composable
private fun SwipeHint(progress: () -> Float, ready: Boolean, next: Boolean, target: Int, modifier: Modifier) {
    Column(
        modifier.padding(horizontal = 12.dp).graphicsLayer { alpha = progress().coerceAtLeast(0.2f) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (next) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                null,
                tint = if (ready) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Trang $target",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** Dải báo đang lọc bài, kèm nút bỏ lọc. */
@Composable
private fun FilterBanner(filter: PostFilter, count: Int, onClear: () -> Unit) {
    val who = when (filter) {
        PostFilter.Starter -> "chủ thớt"
        is PostFilter.Author -> filter.name
    }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.FilterList, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.width(8.dp))
            Text(
                if (count > 0) "Chỉ hiện bài của $who · $count bài ở trang này"
                else "Trang này không có bài nào của $who",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClear) { Text("Bỏ lọc") }
        }
        FeedDivider()
    }
}

/** Item đầu tiên đang hiện và phần đã cuộn qua của nó; chỉ đọc khi cần, không theo dõi liên tục. */
private fun LazyListState.readAnchor(): ReadAnchor? {
    val first = layoutInfo.visibleItemsInfo.firstOrNull() ?: return null
    val key = first.key as? String ?: return null
    return ReadAnchor(key, (-first.offset).coerceAtLeast(0))
}

internal fun collectImages(blocks: List<ContentBlock>): List<String> = blocks.flatMap { b ->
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

private fun buildRows(page: ThreadPage, filter: PostFilter?): List<PostRow> = buildList {
    for (post in page.posts) {
        if (filter != null && !filter.matches(post)) continue
        add(PostRow.Header(post))
        post.blocks.forEachIndexed { i, b -> add(PostRow.Block(post, i, b)) }
        add(PostRow.Footer(post))
    }
}

/** Đầu bài: avatar, tên, chức danh, thời gian, số thứ tự. */
@Composable
private fun PostHeader(post: Post, bg: Color, modifier: Modifier, onMore: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(bg).then(modifier).padding(top = 12.dp, bottom = 10.dp)) {
        Row(Modifier.padding(start = LocalReadingStyle.current.margin), verticalAlignment = Alignment.CenterVertically) {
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
            IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.MoreVert,
                    "Thao tác với bài viết",
                    Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Cuối bài: dòng reaction (nếu có), khoảng trống và dải xám ngăn cách. */
@Composable
private fun PostFooter(post: Post, bg: Color, modifier: Modifier) {
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().background(bg).then(modifier).padding(bottom = 12.dp)) {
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
    Row(Modifier.padding(horizontal = LocalReadingStyle.current.margin), verticalAlignment = Alignment.CenterVertically) {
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
private fun PageBar(
    page: Int,
    total: Int,
    enabled: Boolean,
    onGo: (Int) -> Unit,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp, modifier = modifier) {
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
