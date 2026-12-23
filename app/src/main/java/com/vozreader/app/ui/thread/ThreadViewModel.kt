package com.vozreader.app.ui.thread

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vozreader.app.VozApp
import com.vozreader.app.data.local.BookmarkEntity
import com.vozreader.app.data.model.Post
import com.vozreader.app.data.model.ThreadPage
import com.vozreader.app.data.net.CloudflareChallengeException
import com.vozreader.app.data.net.VozException
import com.vozreader.app.ui.VerificationBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ThreadUiState(
    val page: ThreadPage? = null,
    val loading: Boolean = true,
    val error: Throwable? = null,
    /** Tăng mỗi lần tải xong một trang, để UI biết lúc nào cần cuộn. */
    val loadId: Int = 0,
    /** Tải xong thì cuộn về đúng chỗ này (mở lại thread đã lưu, hoặc tải lại trang đang đọc). */
    val anchor: ReadAnchor? = null,
)

/** Chỉ hiện bài của chủ thớt, hoặc của một người. Lọc trên các bài của trang đang xem. */
sealed interface PostFilter {
    fun matches(post: Post): Boolean

    data object Starter : PostFilter {
        override fun matches(post: Post) = post.isThreadStarter
    }

    data class Author(val name: String) : PostFilter {
        override fun matches(post: Post) = post.authorName == name
    }
}

/** Bài gốc của một quote, hiện trong bottom sheet. */
sealed interface QuoteState {
    val postId: String

    data class Loading(override val postId: String) : QuoteState
    data class Loaded(override val postId: String, val post: Post) : QuoteState
    data class Failed(override val postId: String, val error: Throwable) : QuoteState
}

/** Chỗ đang đọc trong một trang: key của item đầu tiên đang hiện trong LazyColumn và độ lệch (px). */
data class ReadAnchor(val key: String, val offset: Int)

private val THREAD_ID = Regex("""/t/[^/]*\.(\d+)""")

@OptIn(ExperimentalCoroutinesApi::class)
class ThreadViewModel(
    private val initialUrl: String,
    private val initialPage: Int?,
    resumeAt: ReadAnchor? = null,
) : ViewModel() {
    private val repo = VozApp.instance.repository

    private val _state = MutableStateFlow(ThreadUiState())
    val state: StateFlow<ThreadUiState> = _state.asStateFlow()

    private val threadId = MutableStateFlow(THREAD_ID.find(initialUrl)?.groupValues?.get(1))

    val isSaved: StateFlow<Boolean> = threadId
        .flatMapLatest { id -> if (id == null) flowOf(false) else repo.isBookmarked(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _filter = MutableStateFlow<PostFilter?>(null)
    val filter: StateFlow<PostFilter?> = _filter.asStateFlow()

    private val _quote = MutableStateFlow<QuoteState?>(null)
    val quote: StateFlow<QuoteState?> = _quote.asStateFlow()
    private val quoteCache = HashMap<String, Post>()
    private var quoteJob: Job? = null

    private var job: Job? = null
    /** Trang đang/đã yêu cầu gần nhất, để "Thử lại" tải đúng trang. */
    private var lastRequest: Int? = initialPage
    private var lastAnchor: ReadAnchor? = null
    /** Vị trí đã ghi gần nhất, để khỏi ghi lại DB khi không có gì thay đổi. */
    private var lastSaved: Pair<Int, ReadAnchor?>? = null

    init {
        load(initialPage, resumeAt)
        viewModelScope.launch {
            VerificationBus.passed.drop(1).collect {
                if (_state.value.error is CloudflareChallengeException) retry()
            }
        }
    }

    fun retry() = load(lastRequest, lastAnchor)

    /** Tải lại trang hiện tại; có [anchor] thì giữ nguyên chỗ đang đọc. */
    fun refresh(anchor: ReadAnchor? = null) = load(_state.value.page?.page ?: lastRequest, anchor)

    fun goToPage(page: Int) {
        val total = _state.value.page?.totalPages ?: return
        load(page.coerceIn(1, total))
    }

    private fun load(page: Int?, anchor: ReadAnchor? = null) {
        lastRequest = page
        lastAnchor = anchor
        job?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        job = viewModelScope.launch {
            // Lần đầu mở URL gốc (có thể là /goto/post, /post-123, /latest); sau đó đi theo số trang.
            val url = _state.value.page?.url ?: initialUrl
            runCatching { repo.thread(url, page) }
                .onSuccess { p ->
                    _state.update { ThreadUiState(page = p, loading = false, loadId = it.loadId + 1, anchor = anchor) }
                    lastRequest = p.page
                    p.threadId?.let { threadId.value = it }
                    // Ghi lịch sử đọc (và trang đang đọc nếu thread đã lưu).
                    repo.recordVisit(p)
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e) } }
        }
    }

    fun setFilter(f: PostFilter?) {
        _filter.value = f
    }

    /** Mở bài gốc của quote: có sẵn trong trang đang xem thì hiện luôn, không thì tải trang chứa nó. */
    fun openQuote(postId: String) {
        quoteJob?.cancel()
        val local = _state.value.page?.posts?.firstOrNull { it.id == postId } ?: quoteCache[postId]
        if (local != null) {
            _quote.value = QuoteState.Loaded(postId, local)
            return
        }
        _quote.value = QuoteState.Loading(postId)
        quoteJob = viewModelScope.launch {
            val result = try {
                repo.post(postId)?.let { quoteCache[postId] = it; QuoteState.Loaded(postId, it) }
                    ?: QuoteState.Failed(postId, VozException("Không tìm thấy bài viết (có thể đã bị xoá)"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                QuoteState.Failed(postId, e)
            }
            _quote.value = result
        }
    }

    fun closeQuote() {
        quoteJob?.cancel()
        _quote.value = null
    }

    /** Ghi chỗ đang đọc (lịch sử, và bookmark nếu đã lưu). Gọi khi rời màn hình, không gọi trong lúc cuộn. */
    fun saveReadPosition(anchor: ReadAnchor?) {
        val p = _state.value.page ?: return
        val id = p.threadId ?: return
        val pos = p.page to anchor
        if (pos == lastSaved) return
        lastSaved = pos
        repo.saveReadPosition(id, p.page, anchor?.key, anchor?.offset ?: 0)
    }

    fun toggleBookmark(anchor: ReadAnchor? = null) {
        val p = _state.value.page ?: return
        val id = p.threadId ?: return
        viewModelScope.launch {
            if (isSaved.value) repo.removeBookmark(id)
            else {
                val first = p.posts.firstOrNull()
                repo.saveBookmark(
                    BookmarkEntity(
                        threadId = id,
                        title = p.title,
                        url = p.url,
                        forumName = p.forumName,
                        authorName = if (p.page == 1) first?.authorName else null,
                        authorAvatar = if (p.page == 1) first?.authorAvatar else null,
                        lastPage = p.page,
                        totalPages = p.totalPages,
                        savedAt = System.currentTimeMillis(),
                        lastReadKey = anchor?.key,
                        lastReadOffset = anchor?.offset ?: 0,
                    ),
                )
            }
        }
    }
}
