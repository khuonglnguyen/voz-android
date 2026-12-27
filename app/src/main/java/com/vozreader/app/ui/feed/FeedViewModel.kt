package com.vozreader.app.ui.feed

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vozreader.app.VozApp
import com.vozreader.app.data.filter.ThreadFilter
import com.vozreader.app.data.filter.ThreadInterest
import com.vozreader.app.data.local.BookmarkEntity
import com.vozreader.app.data.local.HistoryEntity
import com.vozreader.app.data.local.exactCount
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.data.net.CloudflareChallengeException
import com.vozreader.app.data.repo.FeedKind
import com.vozreader.app.ui.PageResult
import com.vozreader.app.ui.PagedList
import com.vozreader.app.ui.VerificationBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

fun ThreadSummary.toBookmark() = BookmarkEntity(
    threadId = id,
    title = title,
    url = url,
    forumName = forumName,
    authorName = authorName,
    authorAvatar = authorAvatar,
    lastPage = 1,
    totalPages = lastPage ?: 1,
    savedAt = System.currentTimeMillis(),
    knownReplies = exactCount(replies),
)

/** Dùng chung cho các màn có danh sách thread: biết thread nào đã lưu và bật/tắt lưu. */
open class BookmarkAwareViewModel : ViewModel() {
    protected val repo = VozApp.instance.repository

    val savedIds: StateFlow<Set<String>> = repo.bookmarks()
        .map { list -> list.mapTo(HashSet()) { it.threadId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Lịch sử đọc theo threadId, để đánh dấu đã đọc / có bài mới trên danh sách. */
    val history: StateFlow<Map<String, HistoryEntity>> = repo.history()
        .map { list -> list.associateBy { it.threadId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Bộ lọc người bị ẩn và từ khoá bị chặn, áp dụng lúc vẽ nên bỏ chặn là thread hiện lại ngay. */
    val threadFilter: StateFlow<ThreadFilter> = repo.threadFilter()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThreadFilter())

    /** Người và từ khoá đang theo dõi, để gắn nhãn cho thread. */
    val interest: StateFlow<ThreadInterest> = repo.threadInterest()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThreadInterest())

    fun followUser(name: String) = repo.followUser(name)
    fun unfollowUser(name: String) = repo.unfollowUser(name)
    fun followWord(word: String) = repo.followWord(word)
    fun blockWord(word: String) = repo.blockWord(word)
    fun hideUser(name: String) = repo.hideUser(name)
    fun hideForum(url: String, title: String) = repo.hideForum(url, title)
    fun unpinForum(url: String) = repo.unpinForum(url)

    fun markOpened(thread: ThreadSummary) = repo.markOpened(thread)

    fun toggleSave(thread: ThreadSummary) {
        viewModelScope.launch {
            if (thread.id in savedIds.value) repo.removeBookmark(thread.id)
            else repo.saveBookmark(thread.toBookmark())
        }
    }

    /** Sau khi vượt Cloudflare, tự tải lại các danh sách đang lỗi. */
    protected fun retryAfterVerification(vararg lists: PagedList<*>) {
        viewModelScope.launch {
            VerificationBus.passed.drop(1).collect {
                lists.filter { it.state.value.error is CloudflareChallengeException }.forEach { it.retry() }
            }
        }
    }
}

/** [savedState] nhớ mục đang chọn qua lúc hệ thống kill app dưới nền; mở mới thì theo cài đặt. */
class FeedViewModel(private val savedState: SavedStateHandle) : BookmarkAwareViewModel() {

    private val pinnedFeed = repo.pinnedFeed()

    private val lists: Map<FeedKind, PagedList<ThreadSummary>> = FeedKind.entries.associateWith { kind ->
        PagedList(viewModelScope, key = { it.id }) { page ->
            if (kind == FeedKind.PINNED) {
                val r = pinnedFeed.load(page)
                PageResult(r.threads, r.step, r.totalSteps)
            } else {
                val r = repo.feed(kind, page)
                PageResult(r.threads, r.page, r.totalPages)
            }
        }
    }

    /** Bộ lọc của các bảng tin chung, có thêm các box bị ẩn. Mục "Của bạn" dùng [threadFilter]. */
    val feedFilter: StateFlow<ThreadFilter> = repo.feedFilter()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThreadFilter())

    /** Id các box đã ghim; null khi chưa đọc xong. */
    val pinnedIds: StateFlow<Set<String>?> = repo.pinnedForums().map { list -> list.mapTo(HashSet()) { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Mục "Của bạn": bỏ ghim box đã đưa thread vào, không phải box gốc của thread. */
    fun unpinAction(thread: ThreadSummary): ForumAction? =
        pinnedFeed.sourceOf(thread.id)?.let { ForumAction.Unpin(it.url, it.title) }

    /** Đang xem mục "Của bạn" mà danh sách ghim đã khác lúc tải thì tải lại. */
    fun syncPinned(ids: Set<String>) {
        val loaded = pinnedFeed.loadedIds ?: return
        if (loaded != ids) list(FeedKind.PINNED).refresh()
    }

    private val savedChecker = SavedNewsChecker(repo, viewModelScope)

    /** Thread đã lưu có bài mới, hiện ở đầu bảng tin. */
    val savedNews: StateFlow<List<SavedNews>> = savedChecker.news
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Chờ bảng tin tải xong mới kiểm tra để không tranh mạng với nó; bảng tin đang lỗi thì thôi.
     * Đang tiết kiệm dữ liệu thì chỉ kiểm tra khi người dùng tự kéo làm mới ([force]).
     */
    fun checkSaved(force: Boolean = false) {
        val app = VozApp.instance
        if (!force && app.settings.dataSaver.value && app.network.metered.value) return
        val feed = list(_kind.value).state
        viewModelScope.launch {
            val s = feed.first { !it.isRefreshing && (it.page > 0 || it.error != null) }
            if (s.error == null) savedChecker.check(force)
        }
    }

    private val _kind = MutableStateFlow(
        FeedKind.entries.firstOrNull { it.name == savedState.get<String>(KIND) } ?: VozApp.instance.settings.startFeed.value,
    )
    val kind: StateFlow<FeedKind> = _kind.asStateFlow()

    fun list(kind: FeedKind): PagedList<ThreadSummary> = lists.getValue(kind)

    fun select(kind: FeedKind) {
        _kind.value = kind
        savedState[KIND] = kind.name
        lists.getValue(kind).ensureLoaded()
    }

    init {
        lists.getValue(_kind.value).ensureLoaded()
        retryAfterVerification(*lists.values.toTypedArray())
        viewModelScope.launch { VerificationBus.passed.drop(1).collect { checkSaved() } }
    }

    private companion object {
        const val KIND = "feed_kind"
    }
}
