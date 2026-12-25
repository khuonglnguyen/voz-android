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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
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
import com.vozreader.app.ui.components.ListCacheWindow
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
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import com.vozreader.app.data.local.PagingMode
import com.vozreader.app.data.net.VOZ_BASE
import com.vozreader.app.ui.components.LocalQuoteHandler
import com.vozreader.app.ui.theme.LocalReadingStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(url: String, initialPage: Int?, resumeAt: ReadAnchor? = null, resume: Boolean = false) {
    val navigator = LocalNavigator.current
    val vm: ThreadViewModel = viewModel(key = "$url#$initialPage") {
        ThreadViewModel(createSavedStateHandle(), url, initialPage, resumeAt, resume)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val saved by vm.isSaved.collectAsStateWithLifecycle()
    val settings = VozApp.instance.settings
    val textScale by settings.textScale.collectAsStateWithLifecycle()
    val swipeEnabled by settings.swipePages.flow.collectAsStateWithLifecycle()
    val keepScreenOn by settings.keepScreenOn.flow.collectAsStateWithLifecycle()
    val continuous = settings.pagingMode.flow.collectAsStateWithLifecycle().value == PagingMode.SCROLL
    val filter by vm.filter.collectAsStateWithLifecycle()
    val quote by vm.quote.collectAsStateWithLifecycle()
    val margin = LocalReadingStyle.current.margin
    val pages = state.pages
    /** Trang đầu đang hiện: tiêu đề, URL, chuyên mục của thread lấy từ đây. */
    val page = state.first
    val totalPages = state.totalPages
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
    // Cuộn liên tục thì không cần thanh chuyển trang (nhảy trang qua menu "Đến trang…").
    val showPageBar = !continuous && page != null && totalPages > 1

    // Mỗi bài được tách thành nhiều item nhỏ (đầu bài, từng đoạn/ảnh, reaction) để LazyColumn
    // chỉ dựng phần đang hiện trên màn hình, thay vì dựng nguyên một bài dài trong một khung hình.
    val rows = remember(pages, filter) { buildRows(pages, filter) }
    /** Vị trí (trong [rows]) của từng trang, để biết đang đọc trang nào và tới đâu trong trang. */
    val pageRanges = remember(rows) { pageRanges(rows) }
    // Cuộn liên tục mà trang đầu đang hiện chưa phải trang 1 thì có nút xem trang trước ở đầu danh sách.
    val showPrev = continuous && page != null && page.page > 1
    val rowsStart = rowsStart(state.error, filter, showPrev)
    val scope = rememberCoroutineScope()

    /**
     * Trang đang đọc: trang của item đầu tiên đang hiện. Chỉ đổi khi sang trang khác.
     * Đã cuộn chạm đáy thì là trang cuối đang hiện: trang cuối ngắn không cuộn lên tới đầu màn hình được.
     */
    val currentPage by remember(rows, rowsStart, page) {
        derivedStateOf {
            val i = listState.firstVisibleItemIndex - rowsStart
            when {
                rows.isNotEmpty() && !listState.canScrollForward -> rows.last().page
                rows.isEmpty() || i < 0 -> page?.page ?: 1
                else -> rows[i.coerceAtMost(rows.lastIndex)].page
            }
        }
    }
    val pageNow by rememberUpdatedState(currentPage)

    // Giữ màn hình sáng trong lúc ở màn thread (nếu bật trong Cài đặt).
    val view = LocalView.current
    DisposableEffect(view, keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    val onQuoteClick: (String) -> Unit = remember(vm) { { id -> vm.openQuote(id) } }

    /** Sang một trang: cuộn liên tục và trang đó đang hiện thì cuộn tới, không thì tải riêng trang đó. */
    val jumpTo: (Int) -> Unit = { n ->
        val target = n.coerceIn(1, totalPages)
        val idx = when {
            !continuous || page == null -> -1
            target == page.page -> 0
            else -> pageRanges[target]?.let { it.first + rowsStart } ?: -1
        }
        if (idx >= 0) {
            scope.launch { listState.scrollToItem(idx) }
            expandBars()
        } else vm.goToPage(target)
    }
    val jumpNow by rememberUpdatedState(jumpTo)

    // Vuốt ngang để chuyển trang: kéo quá ngưỡng rồi thả tay thì sang trang trước/sau.
    var dragX by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val swipeThreshold = with(density) { 96.dp.toPx() }
    val totalNow by rememberUpdatedState(totalPages)
    val ready by rememberUpdatedState(page != null && !state.loading)
    // Chỉ đổi khi đổi hướng kéo / qua ngưỡng, để lúc kéo không phải dựng lại cả màn hình mỗi khung hình.
    val swipeDir by remember { derivedStateOf { if (dragX < 0) 1 else if (dragX > 0) -1 else 0 } }
    val swipeReady by remember { derivedStateOf { abs(dragX) >= swipeThreshold } }
    // Chỉ ở chế độ phân trang. Tắt vuốt thì vẫn nuốt cú kéo ngang: không thì kéo ngang chậm
    // bị tính là nhấn giữ và mở menu của bài viết.
    val swipeModifier = if (continuous || !swipeEnabled) {
        Modifier.pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } }
    } else Modifier.pointerInput(Unit) {
        var settleJob: Job? = null
        fun settle() {
            settleJob = scope.launch { animate(dragX, 0f) { v, _ -> dragX = v } }
        }
        detectHorizontalDragGestures(
            onDragStart = { settleJob?.cancel() },
            onDragEnd = {
                if (ready) {
                    when {
                        dragX <= -swipeThreshold && pageNow < totalNow -> jumpNow(pageNow + 1)
                        dragX >= swipeThreshold && pageNow > 1 -> jumpNow(pageNow - 1)
                    }
                }
                settle()
            },
            onDragCancel = { settle() },
            onHorizontalDrag = { change, amount ->
                if (!ready) return@detectHorizontalDragGestures
                change.consume()
                val before = dragX
                var v = (dragX + amount).coerceIn(-swipeThreshold * 1.4f, swipeThreshold * 1.4f)
                // Không có trang để sang thì không cho kéo về phía đó.
                if (v < 0 && pageNow >= totalNow) v = 0f
                if (v > 0 && pageNow <= 1) v = 0f
                dragX = v
                if ((abs(before) < swipeThreshold) != (abs(v) < swipeThreshold)) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
            },
        )
    }

    // Tải xong trang mới: cuộn tới chỗ đang đọc dở / post được nhắc (nếu có), không thì lên đầu.
    // Nhớ lần tải đã xử lý: khi xem ảnh hay mở thread khác rồi back về, màn này vào lại composition
    // và LaunchedEffect chạy lại. Không có dòng này thì danh sách bị kéo về đầu trang.
    LaunchedEffect(state.loadId) {
        if (page == null) return@LaunchedEffect
        if (state.loadId == vm.scrolledLoadId) return@LaunchedEffect
        vm.scrolledLoadId = state.loadId
        val anchor = state.anchor
        val anchorIdx = anchor?.let { a ->
            when (a.key) {
                "header" -> 0
                "next" -> rows.size + rowsStart
                else -> rows.indexOfFirst { it.key == a.key }.takeIf { it >= 0 }?.plus(rowsStart)
            }
        }
        val targetIdx = state.targetPostId?.let { id ->
            rows.indexOfFirst { it is PostRow.Header && it.post.id == id }.takeIf { it >= 0 }?.plus(rowsStart)
        }
        when {
            anchorIdx != null -> listState.scrollToItem(anchorIdx, anchor.offset)
            targetIdx != null -> listState.scrollToItem(targetIdx)
            else -> listState.scrollToItem(0)
        }
        // Sang trang mới thì hiện lại các thanh (cuộn bằng code không làm chúng tự hiện).
        expandBars()
    }

    // Mở từ danh sách mà tự nhảy tới chỗ đọc dở thì báo một lần, kèm nút về đầu thread.
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(page != null) {
        if (page == null || !vm.takeResumeNotice()) return@LaunchedEffect
        val r = snackbar.showSnackbar(
            if (page.page > 1) "Đọc tiếp từ trang ${page.page}" else "Đọc tiếp từ chỗ đang đọc dở",
            actionLabel = "Về đầu",
            duration = SnackbarDuration.Short,
        )
        if (r == SnackbarResult.ActionPerformed) {
            // Đang hiện sẵn trang 1 thì chỉ cần cuộn, không thì tải trang 1.
            if (vm.state.value.first?.page == 1) {
                listState.scrollToItem(0)
                expandBars()
            } else vm.goToPage(1)
        }
    }

    // Cuộn liên tục: còn khoảng vài bài nữa là hết danh sách thì tải trước trang sau.
    // Chạy lại mỗi khi số trang đổi, để trang vừa nối vẫn ngắn (vd. đang lọc bài) thì tải tiếp.
    LaunchedEffect(continuous, pages.size, state.appendError, state.loading) {
        if (!continuous || state.appendError != null || state.loading) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow false
            info.totalItemsCount - lastVisible <= PREFETCH_ITEMS
        }.collect { near -> if (near) vm.loadNext() }
    }

    // Ghi chỗ đang đọc khi rời màn hình hoặc app xuống nền, không ghi trong lúc cuộn cho đỡ tốn.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, listState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) vm.saveReadPosition(pageNow, listState.readAnchor())
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            vm.saveReadPosition(pageNow, listState.readAnchor())
        }
    }

    val images = remember(pages) { pages.flatMap { p -> p.posts.flatMap { collectImages(it.blocks) } } }
    val onImageClick: (String) -> Unit = remember(images, navigator) {
        { clicked ->
            val start = images.indexOf(clicked).coerceAtLeast(0)
            navigator.openImages(images.ifEmpty { listOf(clicked) }, start)
        }
    }

    // Tách riêng từng giá trị danh sách cần, để đổi trạng thái khác (vd. bắt đầu tải trước trang sau
    // trong lúc đang cuộn) không làm dựng lại các item đang hiện.
    val error = state.error
    val loading = state.loading
    val targetPostId = state.targetPostId
    val prepending = state.prepending
    val prependError = state.prependError
    val appendError = state.appendError
    val lastPage = state.last?.page ?: 1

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
                            IconButton(onClick = { vm.toggleBookmark(currentPage, listState.readAnchor()) }) {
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
                                if (continuous && totalPages > 1) {
                                    DropdownMenuItem(
                                        text = { Text("Đến trang…") },
                                        leadingIcon = { Icon(Icons.Outlined.Pages, null) },
                                        onClick = { menuOpen = false; showPicker = true },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Tải lại") },
                                    leadingIcon = { Icon(Icons.Outlined.Refresh, null) },
                                    onClick = { menuOpen = false; vm.refresh(currentPage) },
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
                                            page?.let { if (currentPage > 1) "${it.url}page-$currentPage" else it.url } ?: url,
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
                } else if (page != null && !continuous) {
                    ReadingProgress(listState, rows, pageRanges, rowsStart, Modifier.fillMaxWidth().height(2.dp))
                }
            }
        },
    ) { padding ->
        // Thanh chuyển trang nằm đè lên danh sách (không dùng bottomBar của Scaffold) để trượt đi được
        // mà không để lại khoảng trống; danh sách chừa đủ chỗ ở cuối để bài cuối không bị che.
        // [padding] đổi từng khung hình trong lúc thanh trên trượt. Không đọc nó trực tiếp ở đây, vì sẽ
        // dựng lại cả màn hình mỗi khung hình khi cuộn: lề trên đọc lúc đo, lề dưới qua derivedStateOf.
        val topPadding = remember(padding) { TopPadding(padding) }
        val navBottom by remember(padding) { derivedStateOf { padding.calculateBottomPadding() } }
        val listBottom = if (showPageBar) with(density) { pageBarHeight.toDp() } else navBottom
        Box(Modifier.padding(topPadding).fillMaxSize().then(swipeModifier)) {
            when {
                page == null && state.loading -> ThreadSkeleton(Modifier.fillMaxSize())
                page == null && state.error != null -> ErrorView(state.error!!, onRetry = vm::retry)
                page != null -> PullToRefreshBox(
                    isRefreshing = false,
                    onRefresh = { vm.refresh(currentPage) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    CompositionLocalProvider(LocalQuoteHandler provides onQuoteClick) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = listBottom),
                        modifier = Modifier.fillMaxSize().graphicsLayer { translationX = dragX * 0.35f },
                        cacheWindow = ListCacheWindow,
                    ) {
                        // Thứ tự các item đứng trước dòng bài viết phải khớp với rowsStart().
                        item(key = "header", contentType = "thread-header") {
                            ThreadHeader(page, totalPages) {
                                page.forumUrl?.let { navigator.openForum(it, page.forumName.orEmpty()) }
                            }
                            FeedDivider()
                        }
                        if (error != null) {
                            item(key = "error") {
                                ErrorView(error, onRetry = { vm.refresh(currentPage) }, compact = true)
                            }
                        }
                        filter?.let { f ->
                            item(key = "filter", contentType = "filter") {
                                FilterBanner(
                                    filter = f,
                                    count = rows.count { it is PostRow.Header },
                                    pages = pages.size,
                                    onClear = { vm.setFilter(null) },
                                )
                            }
                        }
                        if (showPrev) {
                            item(key = "prev", contentType = "prev") {
                                PrevPageItem(
                                    page = page.page - 1,
                                    total = totalPages,
                                    loading = prepending,
                                    error = prependError,
                                    onLoad = vm::loadPrevious,
                                )
                            }
                        }
                        items(rows, key = { it.key }, contentType = { it.contentType }) { row ->
                            if (row is PageDivider) {
                                PageDividerRow(row.page, totalPages)
                                return@items
                            }
                            row as PostRow
                            val bg = if (row.post.id == targetPostId) {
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
                                        .padding(start = margin, end = margin, top = if (row.joined) 0.dp else 8.dp),
                                ) {
                                    ContentBlockView(row.block, onImageClick, textScale)
                                }
                                is PostRow.Footer -> PostFooter(row.post, bg, press)
                            }
                        }
                        if (lastPage < totalPages) {
                            item(key = "next", contentType = "next") {
                                if (continuous) {
                                    NextPageLoader(
                                        page = lastPage + 1,
                                        total = totalPages,
                                        error = appendError,
                                        onRetry = vm::loadNext,
                                    )
                                } else {
                                    TextButton(
                                        onClick = { vm.goToPage(lastPage + 1) },
                                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                                    ) { Text("Trang tiếp theo (${lastPage + 1}/$totalPages)", fontWeight = FontWeight.SemiBold) }
                                }
                            }
                        } else if (continuous && !loading) {
                            item(key = "end", contentType = "end") { EndOfThread() }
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
                    target = currentPage + swipeDir,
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
                // Lề đặt ở Snackbar chứ không ở SnackbarHost, để lúc không có thông báo thì không chiếm chỗ.
                SnackbarHost(snackbar) { data ->
                    Snackbar(data, Modifier.padding(bottom = if (showPageBar) 0.dp else navBottom))
                }
                if (page != null && showPageBar) {
                    PageBar(
                        page = currentPage,
                        total = totalPages,
                        enabled = !state.loading,
                        onGo = jumpTo,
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
                // Bài nằm trong các trang đang hiện thì cuộn tới, không thì mở trang chứa nó.
                val idx = rows.indexOfFirst { it is PostRow.Header && it.post.id == id }
                if (idx >= 0) scope.launch { listState.animateScrollToItem(idx + rowsStart) }
                else navigator.openThread("$VOZ_BASE/goto/post?id=$id")
            },
            onDismiss = vm::closeQuote,
        )
    }
    selectPost?.let { post -> SelectTextDialog(post, onDismiss = { selectPost = null }) }

    if (showPicker && page != null) {
        PagePickerDialog(
            current = currentPage,
            total = totalPages,
            onDismiss = { showPicker = false },
            onGo = { showPicker = false; jumpTo(it) },
        )
    }
}

/** Cuộn liên tục: còn ngần này item nữa là hết danh sách thì tải trước trang sau (một bài ≈ 3–6 item). */
private const val PREFETCH_ITEMS = 30

/** Chỉ lấy lề trên của [source], đọc lúc đo (layout) nên lề đổi cũng không phải dựng lại. */
private class TopPadding(private val source: PaddingValues) : PaddingValues {
    override fun calculateTopPadding() = source.calculateTopPadding()
    override fun calculateBottomPadding() = 0.dp
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = 0.dp
    override fun calculateRightPadding(layoutDirection: LayoutDirection) = 0.dp
}

/** Số item đứng trước dòng bài viết đầu tiên: đầu thread, lỗi, dải lọc, nút trang trước (nếu có). */
private fun rowsStart(error: Throwable?, filter: PostFilter?, showPrev: Boolean): Int =
    1 + (if (error != null) 1 else 0) + (if (filter != null) 1 else 0) + (if (showPrev) 1 else 0)

/** Đoạn [rows] của từng trang. */
private fun pageRanges(rows: List<ThreadRow>): Map<Int, IntRange> {
    val out = HashMap<Int, IntRange>()
    var start = 0
    for (i in rows.indices) {
        if (i == rows.lastIndex || rows[i + 1].page != rows[i].page) {
            out[rows[i].page] = start..i
            start = i + 1
        }
    }
    return out
}

/** Đã đọc tới đâu trong trang đang đọc (0..1), tính theo item đầu tiên đang hiện và phần đã cuộn qua của nó. */
private fun LazyListState.readProgress(rows: List<ThreadRow>, ranges: Map<Int, IntRange>, rowsStart: Int): Float {
    if (!canScrollForward) return 1f
    val first = layoutInfo.visibleItemsInfo.firstOrNull() ?: return 0f
    val i = first.index - rowsStart
    if (rows.isEmpty() || i < 0) return 0f
    if (i > rows.lastIndex) return 1f
    val range = ranges[rows[i].page] ?: return 0f
    val within = (-first.offset).toFloat() / first.size.coerceAtLeast(1)
    return ((i - range.first + within) / (range.last - range.first + 1)).coerceIn(0f, 1f)
}

/** Vạch mỏng dưới thanh tiêu đề cho biết đã đọc tới đâu trong trang. Chỉ vẽ lại, không dựng lại khi cuộn. */
@Composable
private fun ReadingProgress(
    listState: LazyListState,
    rows: List<ThreadRow>,
    ranges: Map<Int, IntRange>,
    rowsStart: Int,
    modifier: Modifier,
) {
    val progress = remember(listState, rows, ranges, rowsStart) {
        derivedStateOf { listState.readProgress(rows, ranges, rowsStart) }
    }
    val color = MaterialTheme.colorScheme.primary
    Box(modifier.drawBehind { drawRect(color, size = Size(size.width * progress.value, size.height)) })
}

/** Vạch ngăn giữa hai trang khi cuộn liên tục. */
@Composable
private fun PageDividerRow(page: Int, total: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            "Trang $page / $total",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Nút xem trang trước ở đầu danh sách. Không tự tải khi cuộn lên, để chữ đang đọc không bị đẩy đi. */
@Composable
private fun PrevPageItem(page: Int, total: Int, loading: Boolean, error: Throwable?, onLoad: () -> Unit) {
    if (error != null) {
        ErrorView(error, onRetry = onLoad, compact = true)
        return
    }
    TextButton(
        onClick = onLoad,
        enabled = !loading,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text("Xem trang trước ($page/$total)", fontWeight = FontWeight.SemiBold)
    }
}

/** Cuối danh sách khi cuộn liên tục: đang tải trang sau, hoặc báo lỗi kèm nút thử lại. */
@Composable
private fun NextPageLoader(page: Int, total: Int, error: Throwable?, onRetry: () -> Unit) {
    if (error != null) {
        ErrorView(error, onRetry = onRetry, compact = true)
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            "Đang tải trang $page/$total…",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EndOfThread() {
    Text(
        "Đã hết thread",
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
    )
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
private fun FilterBanner(filter: PostFilter, count: Int, pages: Int, onClear: () -> Unit) {
    val who = when (filter) {
        PostFilter.Starter -> "chủ thớt"
        is PostFilter.Author -> filter.name
    }
    val where = if (pages > 1) "$pages trang đang hiện" else "trang này"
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
                if (count > 0) "Chỉ hiện bài của $who · $count bài ở $where"
                else "Chưa có bài nào của $who ở $where",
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
private fun ThreadHeader(page: ThreadPage, totalPages: Int, onForumClick: () -> Unit) {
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
                    "$totalPages trang",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Một dòng (item) của danh sách bài viết. [page]: trang chứa dòng này. */
private sealed interface ThreadRow {
    val key: String
    val contentType: String
    val page: Int
}

/** Vạch "Trang N / M" ngăn giữa hai trang khi cuộn liên tục. */
private class PageDivider(override val page: Int) : ThreadRow {
    override val key = "page-$page"
    override val contentType = "page-divider"
}

/** Các dòng của một bài viết sau khi tách. */
private sealed interface PostRow : ThreadRow {
    val post: Post

    class Header(override val post: Post, override val page: Int) : PostRow {
        override val key = post.id
        override val contentType = "post-header"
    }

    /** [part]: phần thứ mấy của block chữ dài đã cắt. Phần 0 giữ key "id#index" để vị trí đọc đã lưu còn đúng. */
    class Block(
        override val post: Post,
        override val page: Int,
        val index: Int,
        val part: Int,
        val block: ContentBlock,
    ) : PostRow {
        /** Nằm sát dòng phía trên (block đầu bài, hoặc phần nối tiếp của đoạn chữ dài). */
        val joined get() = index == 0 || part > 0
        override val key = if (part == 0) "${post.id}#$index" else "${post.id}#$index~$part"
        override val contentType = block.contentType()
    }

    class Footer(override val post: Post, override val page: Int) : PostRow {
        override val key = "${post.id}#end"
        override val contentType = if (post.reactionText != null) "post-footer-r" else "post-footer"
    }
}

private fun buildRows(pages: List<ThreadPage>, filter: PostFilter?): List<ThreadRow> = buildList {
    // Có người xoá bài trong lúc đọc thì một bài có thể nằm ở cả hai trang tải lúc khác nhau:
    // bỏ bản lặp, vì key trùng làm LazyColumn crash.
    val seen = HashSet<String>()
    pages.forEachIndexed { i, page ->
        if (i > 0) add(PageDivider(page.page))
        for (post in page.posts) {
            if (filter != null && !filter.matches(post)) continue
            if (!seen.add(post.id)) continue
            add(PostRow.Header(post, page.page))
            post.blocks.forEachIndexed { j, b ->
                val parts = (b as? ContentBlock.Text)?.parts.orEmpty()
                if (parts.isEmpty()) add(PostRow.Block(post, page.page, j, 0, b))
                else parts.forEachIndexed { k, p -> add(PostRow.Block(post, page.page, j, k, p)) }
            }
            add(PostRow.Footer(post, page.page))
        }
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
