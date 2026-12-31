package com.vozreader.app.ui.thread

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.vozreader.app.VozApp
import com.vozreader.app.data.local.PagingMode
import com.vozreader.app.data.model.Post
import com.vozreader.app.data.model.ThreadPage
import com.vozreader.app.data.net.VOZ_BASE
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.Avatar
import com.vozreader.app.ui.components.CardCorner
import com.vozreader.app.ui.components.CardGap
import com.vozreader.app.ui.components.CardShape
import com.vozreader.app.ui.components.ContentBlockView
import com.vozreader.app.ui.components.ErrorView
import com.vozreader.app.ui.components.ListCacheWindow
import com.vozreader.app.ui.components.LocalExpandTopBar
import com.vozreader.app.ui.components.LocalQuoteHandler
import com.vozreader.app.ui.components.PostInset
import com.vozreader.app.ui.components.RefreshBox
import com.vozreader.app.ui.components.ScrollFab
import com.vozreader.app.ui.components.InterestTag
import com.vozreader.app.ui.components.Tag
import com.vozreader.app.ui.components.ThreadSkeleton
import com.vozreader.app.ui.components.blurDialogProperties
import com.vozreader.app.ui.components.contentType
import com.vozreader.app.ui.menu.AiSettingsDialog
import com.vozreader.app.ui.theme.LocalDataSaver
import com.vozreader.app.ui.theme.LocalReadingStyle
import com.vozreader.app.ui.theme.card
import com.vozreader.app.ui.theme.page
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun ThreadScreen(url: String, initialPage: Int?, resumeAt: ReadAnchor? = null, resume: Boolean = false) {
    val navigator = LocalNavigator.current
    val vm: ThreadViewModel = viewModel(key = "$url#$initialPage") {
        ThreadViewModel(createSavedStateHandle(), url, initialPage, resumeAt, resume)
    }
    val view by vm.view.collectAsStateWithLifecycle()
    val state = view.state
    val filter = view.filter
    val hiddenUsers = view.hiddenUsers
    val content = view.content
    val followedUsers by vm.followedUsers.collectAsStateWithLifecycle()
    val saved by vm.isSaved.collectAsStateWithLifecycle()
    val settings = VozApp.instance.settings
    val textScale by settings.textScale.collectAsStateWithLifecycle()
    val swipeEnabled by settings.swipePages.flow.collectAsStateWithLifecycle()
    val keepScreenOn by settings.keepScreenOn.flow.collectAsStateWithLifecycle()
    val continuous = settings.pagingMode.flow.collectAsStateWithLifecycle().value == PagingMode.SCROLL
    val quote by vm.quote.collectAsStateWithLifecycle()
    val repliesOf by vm.repliesOf.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    var showSummary by rememberSaveable { mutableStateOf(false) }
    var showAiSettings by rememberSaveable { mutableStateOf(false) }
    val openSummary: () -> Unit = {
        vm.openSummary()
        showSummary = true
    }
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
    // ViewModel đã dựng sẵn các dòng ở luồng nền; đừng duyệt hết [rows] ở đây.
    val rows = content.rows
    /** Vị trí (trong [rows]) của từng trang, để biết đang đọc trang nào và tới đâu trong trang. */
    val pageRanges = content.pageRanges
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
    val androidView = LocalView.current
    DisposableEffect(androidView, keepScreenOn) {
        androidView.keepScreenOn = keepScreenOn
        onDispose { androidView.keepScreenOn = false }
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
                // Dòng đó không còn (người viết vừa bị ẩn, bài đã sửa ngắn lại) thì về đầu bài chứa nó.
                else -> (rows.indexOfFirst { it.key == a.key }.takeIf { it >= 0 }
                    ?: content.postIndex[a.key.substringBefore('#')])?.plus(rowsStart)
            }
        }
        val targetIdx = state.targetPostId?.let { id -> content.postIndex[id]?.plus(rowsStart) }
        when {
            anchorIdx != null -> listState.scrollToItem(anchorIdx, anchor.offset)
            targetIdx != null -> listState.scrollToItem(targetIdx)
            else -> listState.scrollToItem(0)
        }
        // Sang trang mới thì hiện lại các thanh (cuộn bằng code không làm chúng tự hiện).
        expandBars()
    }

    // Ẩn một người mà dòng đang ở mép trên lại thuộc bài của người đó: dòng ấy biến mất và LazyColumn sẽ giữ
    // theo số thứ tự, tức nhảy xuống rất xa. Kéo về đúng bài vừa thu lại, trước khi danh sách được đo lại.
    DisposableEffect(content.collapsed) {
        val key = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String ?: ""
        val postId = key.substringBefore('#')
        if (postId != key && postId in content.collapsed) {
            content.postIndex[postId]?.let { listState.requestScrollToItem(it + rowsStart) }
        }
        onDispose { }
    }

    /** Cuộn tới bài nếu đang hiện, không thì mở trang chứa nó. */
    val goToPost: (String) -> Unit = { id ->
        val idx = content.postIndex[id]
        if (idx != null) scope.launch { listState.animateScrollToItem(idx + rowsStart) }
        else navigator.openThread("$VOZ_BASE/goto/post?id=$id")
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
            if (vm.view.value.state.first?.page == 1) {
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

    // Phân trang: đọc gần hết trang thì tải sẵn trang sau. Đang tiết kiệm dữ liệu thì chờ người dùng bấm.
    val dataSaver = LocalDataSaver.current
    LaunchedEffect(continuous, dataSaver, state.loadId, state.loading) {
        if (continuous || dataSaver || state.loading) return@LaunchedEffect
        // Chờ danh sách được đo lại với trang mới, không thì đọc nhầm vị trí của trang cũ.
        withFrameNanos { }
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow false
            info.totalItemsCount - lastVisible <= PREFETCH_ITEMS
        }.first { it }
        vm.prefetchNext()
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

    val images = content.images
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
        containerColor = MaterialTheme.colorScheme.page,
        topBar = {
            Column {
                TopAppBar(
                    scrollBehavior = scrollBehavior,
                    title = {
                        Text(
                            page?.title ?: "Đang tải…",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    subtitle = {
                        page?.forumName?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    },
                    navigationIcon = {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = navigator::back) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại")
                        }
                    },
                    actions = {
                        if (page?.threadId != null) {
                            IconToggleButton(
                                checked = saved,
                                onCheckedChange = { vm.toggleBookmark(currentPage, listState.readAnchor()) },
                                shapes = IconButtonDefaults.toggleableShapes(),
                            ) {
                                Icon(
                                    if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    if (saved) "Bỏ lưu" else "Lưu",
                                )
                            }
                        }
                        Box {
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, "Thêm") }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                shape = MaterialTheme.shapes.large,
                            ) {
                                if (continuous && totalPages > 1) {
                                    DropdownMenuItem(
                                        text = { Text("Đến trang…") },
                                        leadingIcon = { Icon(Icons.Outlined.Pages, null) },
                                        onClick = { menuOpen = false; showPicker = true },
                                    )
                                }
                                if (page != null) {
                                    DropdownMenuItem(
                                        text = { Text("Tóm tắt bằng AI") },
                                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null) },
                                        onClick = { menuOpen = false; openSummary() },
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
                        containerColor = MaterialTheme.colorScheme.page,
                        scrolledContainerColor = MaterialTheme.colorScheme.page,
                    ),
                )
                if (state.loading && page != null) {
                    LinearWavyProgressIndicator(Modifier.fillMaxWidth())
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
                page != null -> RefreshBox(isRefreshing = false, onRefresh = { vm.refresh(currentPage) }) {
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
                                    count = content.postIndex.size,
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
                            if (row is NewPostsDivider) {
                                NewPostsDividerRow()
                                return@items
                            }
                            row as PostRow
                            val bg = if (row.post.id == targetPostId) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    .compositeOver(MaterialTheme.colorScheme.card)
                            } else MaterialTheme.colorScheme.card
                            // Nhấn giữ chỗ nào trong bài cũng mở menu của bài đó.
                            val press = Modifier.pointerInput(row.post) {
                                detectTapGestures(onLongPress = { onLongPress(row.post) })
                            }
                            when (row) {
                                is PostRow.Header -> PostHeader(
                                    post = row.post,
                                    followed = row.post.authorName in followedUsers,
                                    bg = bg,
                                    modifier = press,
                                ) { actionPost = row.post }
                                is PostRow.Block -> Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = PostInset)
                                        .background(bg)
                                        .then(press)
                                        .padding(start = margin, end = margin, top = if (row.joined) 0.dp else 8.dp),
                                ) {
                                    ContentBlockView(row.block, onImageClick, textScale)
                                }
                                is PostRow.Footer -> PostFooter(
                                    post = row.post,
                                    replies = content.replies[row.post.id]?.size ?: 0,
                                    bg = bg,
                                    modifier = press,
                                    onReplies = vm::openReplies,
                                )
                                is PostRow.Hidden -> HiddenPostRow(
                                    post = row.post,
                                    onShow = { vm.reveal(row.post.id) },
                                    onLongPress = { onLongPress(row.post) },
                                )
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
                                        shapes = ButtonDefaults.shapes(),
                                        onClick = { vm.goToPage(lastPage + 1) },
                                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                                    ) { Text("Trang tiếp theo (${lastPage + 1}/$totalPages)") }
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
                            Modifier
                                .padding(end = 16.dp, bottom = if (showPageBar) 12.dp else navBottom + 16.dp)
                                .offset {
                                    // Thanh chuyển trang trượt xuống hết thì nút vẫn phải nằm trên thanh điều hướng của máy.
                                    val nav = if (showPageBar) navBottom.toPx() else 0f
                                    IntOffset(0, -(nav * scrollBehavior.state.collapsedFraction).roundToInt())
                                },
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
            authorFollowed = post.authorName in followedUsers,
            onToggleFollowed = { vm.setFollowed(post.authorName, post.authorName !in followedUsers) },
            authorHidden = post.authorName in hiddenUsers,
            onToggleHidden = {
                val name = post.authorName
                if (name in hiddenUsers) vm.unhideUser(name)
                else {
                    vm.hideUser(name)
                    scope.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        val r = snackbar.showSnackbar(
                            "Đã ẩn bài của $name",
                            actionLabel = "Hoàn tác",
                            duration = SnackbarDuration.Short,
                        )
                        if (r == SnackbarResult.ActionPerformed) vm.unhideUser(name)
                    }
                }
            },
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
                goToPost(id)
            },
            onDismiss = vm::closeQuote,
        )
    }
    repliesOf?.let { post ->
        RepliesSheet(
            post = post,
            replies = content.replies[post.id].orEmpty(),
            pages = pages.size,
            textScale = textScale,
            // Đóng sheet này trước để không chồng hai sheet lên nhau.
            onOpenQuote = { id ->
                vm.closeReplies()
                vm.openQuote(id)
            },
            onGoToPost = { id ->
                vm.closeReplies()
                goToPost(id)
            },
            onDismiss = vm::closeReplies,
        )
    }
    if (showSummary) {
        // Null khi app bị kill rồi mở lại (đóng sheet, không tự gọi AI lần nữa) hoặc vừa xoá bản cuối cùng.
        val current = summary
        val savedSummaries by vm.summaries.collectAsStateWithLifecycle()
        if (current == null) LaunchedEffect(Unit) { showSummary = false }
        else SummarySheet(
            state = current,
            history = savedSummaries,
            free = VozApp.instance.aiSettings.value.provider.keyUrl == null,
            textScale = textScale,
            onRetry = vm::summarize,
            onSelect = vm::showSummary,
            onDelete = vm::deleteSummary,
            onSettings = { showSummary = false; showAiSettings = true },
            onDismiss = { showSummary = false },
        )
    }
    if (showAiSettings) {
        AiSettingsDialog(
            onDismiss = { showAiSettings = false },
            // Vừa đổi cài đặt ngay trong thread thì tóm tắt lại luôn.
            onSaved = {
                vm.summarize()
                showSummary = true
            },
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

/** Còn ngần này item nữa là hết danh sách thì tải trước trang sau (một bài ≈ 3–6 item). */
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
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Vạch báo từ đây trở xuống là bài chưa có ở lần đọc trước. */
@Composable
private fun NewPostsDividerRow() {
    val color = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(Modifier.weight(1f), color = color)
        Text(
            "Bài mới từ đây",
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        HorizontalDivider(Modifier.weight(1f), color = color)
    }
}

/** Bài của người bị ẩn, thu lại còn một dòng. Chạm để xem riêng bài này, nhấn giữ để mở menu (có nút bỏ ẩn). */
@Composable
private fun HiddenPostRow(post: Post, onShow: () -> Unit, onLongPress: () -> Unit) {
    Column(Modifier.padding(horizontal = PostInset)) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Row(
            Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(MaterialTheme.colorScheme.card)
                // onLongPress đã tự rung, tắt rung của combinedClickable để không rung hai lần.
                .combinedClickable(
                    onClickLabel = "Xem bài",
                    onLongClick = onLongPress,
                    hapticFeedbackEnabled = false,
                    onClick = onShow,
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.VisibilityOff, null, Modifier.size(18.dp), tint = color)
            Spacer(Modifier.width(8.dp))
            Text(
                "Đã ẩn bài của ${post.authorName}",
                style = MaterialTheme.typography.bodyMedium,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (post.number != null) {
                Text(post.number, style = MaterialTheme.typography.labelMedium, color = color)
            }
        }
        CardGap()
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
        shapes = ButtonDefaults.shapes(),
        onClick = onLoad,
        enabled = !loading,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        if (loading) {
            LoadingIndicator(Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text("Xem trang trước ($page/$total)")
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
        LoadingIndicator(Modifier.size(28.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            "Đang tải trang $page/$total…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EndOfThread() {
    Text(
        "Đã hết thread",
        style = MaterialTheme.typography.bodyMedium,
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
                .background(if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (next) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                null,
                tint = if (ready) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Trang $target",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(horizontal = 8.dp, vertical = 2.dp),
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
    Column(Modifier.padding(horizontal = PostInset)) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.secondaryContainer, CardShape)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val color = MaterialTheme.colorScheme.onSecondaryContainer
            Icon(Icons.Outlined.FilterList, null, Modifier.size(18.dp), tint = color)
            Spacer(Modifier.width(8.dp))
            Text(
                if (count > 0) "Chỉ hiện bài của $who · $count bài ở $where"
                else "Chưa có bài nào của $who ở $where",
                style = MaterialTheme.typography.bodySmall,
                color = color,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onClear) { Text("Bỏ lọc") }
        }
        CardGap()
    }
}

/**
 * Item đầu tiên đang hiện và phần đã cuộn qua của nó; chỉ đọc khi cần, không theo dõi liên tục.
 * Bỏ qua vạch bài mới: lần mở sau nó nằm chỗ khác hoặc không còn, dùng làm mốc thì mất chỗ đang đọc.
 */
private fun LazyListState.readAnchor(): ReadAnchor? {
    val first = layoutInfo.visibleItemsInfo.firstOrNull { it.key != NewPostsDivider.KEY } ?: return null
    val key = first.key as? String ?: return null
    return ReadAnchor(key, (-first.offset).coerceAtLeast(0))
}

@Composable
private fun ThreadHeader(page: ThreadPage, totalPages: Int, onForumClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp)) {
        Text(page.title, style = MaterialTheme.typography.headlineSmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (page.forumName != null) {
                AssistChip(onClick = onForumClick, label = { Text(page.forumName) }, shape = CircleShape)
                Spacer(Modifier.width(12.dp))
            }
            Text(
                "$totalPages trang",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Đầu bài: avatar, tên, chức danh, thời gian, số thứ tự. */
@Composable
private fun PostHeader(post: Post, followed: Boolean, bg: Color, modifier: Modifier, onMore: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PostInset)
            .background(bg, RoundedCornerShape(topStart = CardCorner, topEnd = CardCorner))
            .then(modifier)
            .padding(top = 12.dp, bottom = 10.dp),
    ) {
        Row(Modifier.padding(start = LocalReadingStyle.current.margin), verticalAlignment = Alignment.CenterVertically) {
            Avatar(post.authorAvatar, post.authorName, 40.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        post.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (post.isThreadStarter) {
                        Spacer(Modifier.width(6.dp))
                        Tag("Thớt", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    if (followed) {
                        Spacer(Modifier.width(6.dp))
                        InterestTag("Theo dõi")
                    }
                }
                Text(
                    listOfNotNull(post.authorTitle, post.time).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (post.number != null) {
                Text(
                    post.number,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = onMore, modifier = Modifier.size(40.dp)) {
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

/** Cuối bài: dòng reaction và nút xem trả lời (nếu có), góc bo dưới của card và khoảng hở tới bài sau. */
@Composable
private fun PostFooter(post: Post, replies: Int, bg: Color, modifier: Modifier, onReplies: (Post) -> Unit) {
    // Trang sau vừa nối vào có thể cho biết bài đang hiện có người trả lời. Nếu vì thế mà phải thêm cả một
    // dòng thì để tới lần hiện sau, không đẩy chữ đang đọc bên dưới đi.
    val initial = remember(post.id) { replies }
    val shown = if (post.reactionText != null || initial > 0) replies else 0
    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PostInset)
                .background(bg, RoundedCornerShape(bottomStart = CardCorner, bottomEnd = CardCorner))
                .then(modifier)
                .padding(bottom = 14.dp),
        ) {
            if (post.reactionText != null || shown > 0) {
                Spacer(Modifier.size(10.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 24.dp).padding(horizontal = LocalReadingStyle.current.margin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (post.reactionText != null) {
                        ReactionsRow(post.reactionIcons, post.reactionText, Modifier.weight(1f))
                    }
                    if (shown > 0) RepliesButton(shown) { onReplies(post) }
                }
            }
        }
        CardGap()
    }
}

/** "N trả lời": mở danh sách các bài trích dẫn bài này. Cao bằng dòng reaction để không làm giãn bài. */
@Composable
private fun RepliesButton(count: Int, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = "Xem trả lời", onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Outlined.Reply, null, Modifier.size(18.dp), tint = color)
        Spacer(Modifier.width(4.dp))
        Text("$count trả lời", style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
    }
}

@Composable
private fun ReactionsRow(icons: List<String>, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        // Icon cảm xúc chồng lên nhau.
        Box {
            icons.take(3).forEachIndexed { i, url ->
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    modifier = Modifier
                        .offset(x = (i * 14).dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, MaterialTheme.colorScheme.card, CircleShape)
                        .background(MaterialTheme.colorScheme.card),
                )
            }
        }
        Spacer(Modifier.width(14.dp * (icons.take(3).size.coerceAtLeast(1) - 1) + 8.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Thanh chuyển trang nổi ở đáy màn hình, trượt đi cùng thanh tiêu đề khi cuộn. */
@Composable
private fun PageBar(
    page: Int,
    total: Int,
    enabled: Boolean,
    onGo: (Int) -> Unit,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        ) {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onGo(1) }, enabled = enabled && page > 1) {
                Icon(Icons.Filled.FirstPage, "Trang đầu")
            }
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onGo(page - 1) }, enabled = enabled && page > 1) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Trang trước")
            }
            TextButton(
                shapes = ButtonDefaults.shapes(),
                onClick = onPick,
                enabled = enabled,
                colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
            ) { Text("$page / $total") }
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onGo(page + 1) }, enabled = enabled && page < total) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Trang sau")
            }
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onGo(total) }, enabled = enabled && page < total) {
                Icon(Icons.Filled.LastPage, "Trang cuối")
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
        properties = blurDialogProperties(),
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
            TextButton(shapes = ButtonDefaults.shapes(), onClick = { onGo((text.toIntOrNull() ?: current).coerceIn(1, total)) }) { Text("Đi") }
        },
        dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Huỷ") } },
    )
}
