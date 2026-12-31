package com.vozreader.app.ui.thread

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vozreader.app.VozApp
import com.vozreader.app.data.ai.AiException
import com.vozreader.app.data.ai.summaryPages
import com.vozreader.app.data.ai.summaryPrompt
import com.vozreader.app.data.ai.threadDigest
import com.vozreader.app.data.local.BookmarkEntity
import com.vozreader.app.data.local.SummaryEntity
import com.vozreader.app.data.model.Post
import com.vozreader.app.data.model.ThreadPage
import com.vozreader.app.data.net.CloudflareChallengeException
import com.vozreader.app.data.net.VozException
import com.vozreader.app.ui.VerificationBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ThreadUiState(
    /** Các trang đang hiện, liên tiếp và tăng dần. Chế độ phân trang thì luôn chỉ có một trang. */
    val pages: List<ThreadPage> = emptyList(),
    /** Đang tải lần đầu, nhảy trang hoặc tải lại. */
    val loading: Boolean = true,
    val error: Throwable? = null,
    /** Cuộn liên tục: đang tải thêm trang sau / trang trước, và lỗi của lần tải đó. */
    val appending: Boolean = false,
    val appendError: Throwable? = null,
    val prepending: Boolean = false,
    val prependError: Throwable? = null,
    /** Tăng mỗi lần tải mới từ đầu (mở thread, nhảy trang), để UI biết lúc nào cần cuộn. */
    val loadId: Int = 0,
    /** Tải xong thì cuộn về đúng chỗ này (mở lại thread đã lưu, hoặc tải lại trang đang đọc). */
    val anchor: ReadAnchor? = null,
    /** Post được nhắc trong link mở thread (#post-123, /goto/post), để cuộn tới và tô nền. */
    val targetPostId: String? = null,
    /** Số trả lời đã biết từ lần đọc trước, để đặt vạch "Bài mới từ đây". */
    val seenReplies: Int? = null,
) {
    /** Trang đầu tiên đang hiện; tiêu đề, URL, chuyên mục... của thread lấy từ đây. */
    val first: ThreadPage? get() = pages.firstOrNull()
    val last: ThreadPage? get() = pages.lastOrNull()
    /** Tổng số trang mới nhất (thread có thể dài thêm trong lúc đọc). */
    val totalPages: Int get() = pages.maxOfOrNull { it.totalPages } ?: 1
}

/**
 * Mọi thứ màn thread cần để vẽ. [content] luôn được dựng từ đúng [state] đi kèm, nên UI không bao giờ thấy
 * trang mới đi với các dòng cũ. Không phải data class: so nội dung cả danh sách thì tốn.
 */
class ThreadView(
    val state: ThreadUiState = ThreadUiState(),
    val filter: PostFilter? = null,
    val hiddenUsers: Set<String> = emptySet(),
    val content: ThreadContent = ThreadContent(),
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

/** Bản tóm tắt thread bằng AI. */
sealed interface SummaryState {
    /** [step]: đang làm gì, để hiện cho người dùng. */
    data class Loading(val step: String) : SummaryState
    data class Loaded(val item: SummaryEntity) : SummaryState
    data class Failed(val error: Throwable) : SummaryState
}

/** Chỗ đang đọc trong một trang: key của item đầu tiên đang hiện trong LazyColumn và độ lệch (px). */
data class ReadAnchor(val key: String, val offset: Int)

// Khoá trong SavedStateHandle. Có tiền tố vì handle chứa sẵn các tham số route (url, page, anchor...).
private const val READ_URL = "read_url"
private const val READ_PAGE = "read_page"
private const val READ_KEY = "read_key"
private const val READ_OFFSET = "read_offset"
private const val SEEN_REPLIES = "seen_replies"

private val THREAD_ID = Regex("""/t/[^/]*\.(\d+)""")

@OptIn(ExperimentalCoroutinesApi::class)
class ThreadViewModel(
    /** Giữ chỗ đang đọc qua lúc hệ thống kill app dưới nền. */
    private val savedState: SavedStateHandle,
    private val initialUrl: String,
    private val initialPage: Int?,
    resumeAt: ReadAnchor? = null,
    /** Mở từ danh sách: tìm chỗ đọc dở đã ghi rồi mở đúng chỗ đó. */
    resume: Boolean = false,
) : ViewModel() {
    private val repo = VozApp.instance.repository

    private val _state = MutableStateFlow(ThreadUiState())

    /** URL thread đã lưu lại trước khi app bị kill; null nếu là mở mới. */
    private val restoredUrl: String? = savedState[READ_URL]

    private val threadId = MutableStateFlow(THREAD_ID.find(restoredUrl ?: initialUrl)?.groupValues?.get(1))

    val isSaved: StateFlow<Boolean> = threadId
        .flatMapLatest { id -> if (id == null) flowOf(false) else repo.isBookmarked(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _filter = MutableStateFlow<PostFilter?>(null)
    /** Bài của người bị ẩn mà người dùng đã chạm để xem. */
    private val revealed = MutableStateFlow<Set<String>>(emptySet())

    private val contentBuilder = ThreadContentBuilder()

    /** Các dòng được dựng ở luồng nền, để nối thêm trang vào thread dài không làm khựng lúc đang cuộn. */
    val view: StateFlow<ThreadView> = combine(
        _state, _filter, repo.hiddenUsers().map { it.toSet() }.distinctUntilChanged(), revealed,
    ) { state, filter, hidden, revealed ->
        val options = RowOptions(filter, hidden, revealed, state.seenReplies)
        ThreadView(state, filter, hidden, contentBuilder.build(state.pages, options))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, ThreadView())

    private val _quote = MutableStateFlow<QuoteState?>(null)
    val quote: StateFlow<QuoteState?> = _quote.asStateFlow()
    private val quoteCache = HashMap<String, Post>()
    private var quoteJob: Job? = null

    /** Bài đang mở danh sách trả lời. */
    private val _repliesOf = MutableStateFlow<Post?>(null)
    val repliesOf: StateFlow<Post?> = _repliesOf.asStateFlow()

    private val _summary = MutableStateFlow<SummaryState?>(null)
    /** Null khi chưa mở bản tóm tắt nào từ lúc vào thread. */
    val summary: StateFlow<SummaryState?> = _summary.asStateFlow()
    /** Các bản tóm tắt đã lưu của thread này, mới nhất trước. */
    val summaries: StateFlow<List<SummaryEntity>> = threadId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.summaries(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private var summaryJob: Job? = null

    private var job: Job? = null
    private var appendJob: Job? = null
    private var prependJob: Job? = null
    /** Phân trang: đang tải trước trang [prefetchPage] vào cache của repository. */
    private var prefetchJob: Job? = null
    private var prefetchPage = 0
    /** Trang đang/đã yêu cầu gần nhất, để "Thử lại" tải đúng trang. */
    private var lastRequest: Int? = initialPage
    private var lastAnchor: ReadAnchor? = null
    /** Trang của lần tải lại gần nhất, để thử lại sau khi qua Cloudflare. */
    private var lastRefresh: Int? = null
    /** Vừa tự mở ở chỗ đọc dở, chưa báo cho người dùng. */
    private var resumeNotice = false
    /** [ThreadUiState.loadId] mà UI đã cuộn xong. Để ở đây để app bị kill thì reset cùng loadId. */
    var scrolledLoadId = 0

    init {
        val restoredPage: Int? = savedState[READ_PAGE]
        if (restoredUrl != null && restoredPage != null) {
            // App vừa bị kill rồi mở lại: về đúng chỗ đang đọc, không phải chỗ lúc mở thread.
            val key: String? = savedState[READ_KEY]
            load(restoredPage, key?.let { ReadAnchor(it, savedState[READ_OFFSET] ?: 0) })
        } else if (resume) {
            // Phải tra trước khi tải: tải xong là recordVisit ghi đè trang đang đọc.
            viewModelScope.launch {
                val pos = threadId.value?.let { repo.readPosition(it) }
                resumeNotice = pos != null
                load(pos?.page ?: initialPage, pos?.key?.let { ReadAnchor(it, pos.offset) })
            }
        } else load(initialPage, resumeAt)
        viewModelScope.launch {
            VerificationBus.passed.drop(1).collect {
                val s = _state.value
                when {
                    s.error is CloudflareChallengeException -> if (s.pages.isEmpty()) retry() else refresh(lastRefresh)
                    s.appendError is CloudflareChallengeException -> loadNext()
                    s.prependError is CloudflareChallengeException -> loadPrevious()
                }
                if ((_summary.value as? SummaryState.Failed)?.error is CloudflareChallengeException) summarize()
            }
        }
    }

    /** True đúng một lần, nếu thread vừa được tự mở ở chỗ đọc dở. */
    fun takeResumeNotice(): Boolean = resumeNotice.also { resumeNotice = false }

    fun retry() = load(lastRequest, lastAnchor)

    /** Tải lại một trang đang hiện (mặc định trang cuối) và thay đúng chỗ, giữ nguyên chỗ đang đọc. */
    fun refresh(page: Int? = null) {
        val s = _state.value
        val base = s.first ?: return retry()
        val target = page ?: s.last!!.page
        lastRefresh = target
        job?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        job = viewModelScope.launch {
            fetch(base.url, target, fresh = true)
                .onSuccess { p ->
                    _state.update { st ->
                        if (st.pages.any { it.page == p.page }) {
                            st.copy(loading = false, pages = st.pages.map { if (it.page == p.page) p else it })
                        } else {
                            // voz trả về trang khác (trang đã bị xoá bớt...): hiện lại từ trang đó.
                            ThreadUiState(
                                pages = listOf(p),
                                loading = false,
                                loadId = st.loadId + 1,
                                seenReplies = st.seenReplies,
                            )
                        }
                    }
                    repo.recordVisit(p)
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e) } }
        }
    }

    /** Mở thẳng một trang, bỏ các trang đang hiện. */
    fun goToPage(page: Int) {
        if (_state.value.pages.isEmpty()) return
        load(page.coerceIn(1, _state.value.totalPages))
    }

    /** Cuộn liên tục: nối trang sau vào cuối danh sách. */
    fun loadNext() {
        val s = _state.value
        val last = s.last ?: return
        if (s.loading || s.appending || last.page >= s.totalPages) return
        _state.update { it.copy(appending = true, appendError = null) }
        appendJob = viewModelScope.launch {
            fetch(last.url, last.page + 1)
                .onSuccess { p ->
                    _state.update { st ->
                        val ok = st.last?.page == last.page && p.page > last.page
                        st.copy(appending = false, pages = if (ok) st.pages + p else st.pages)
                    }
                    repo.recordVisit(p, reading = false)
                }
                .onFailure { e -> _state.update { it.copy(appending = false, appendError = e) } }
        }
    }

    /** Cuộn liên tục: chèn trang trước lên đầu danh sách. */
    fun loadPrevious() {
        val s = _state.value
        val first = s.first ?: return
        if (s.loading || s.prepending || first.page <= 1) return
        _state.update { it.copy(prepending = true, prependError = null) }
        prependJob = viewModelScope.launch {
            fetch(first.url, first.page - 1)
                .onSuccess { p ->
                    _state.update { st ->
                        val ok = st.first?.page == first.page && p.page < first.page
                        st.copy(prepending = false, pages = if (ok) listOf(p) + st.pages else st.pages)
                    }
                    repo.recordVisit(p, reading = false)
                }
                .onFailure { e -> _state.update { it.copy(prepending = false, prependError = e) } }
        }
    }

    /** Phân trang: tải sẵn trang sau vào cache để bấm sang là hiện ngay. Lỗi thì thôi, lúc sang trang sẽ tải lại. */
    fun prefetchNext() {
        val s = _state.value
        val last = s.last ?: return
        if (s.loading || last.page >= s.totalPages || prefetchJob?.isActive == true) return
        prefetchPage = last.page + 1
        prefetchJob = viewModelScope.launch { fetch(last.url, last.page + 1) }
    }

    private fun load(page: Int?, anchor: ReadAnchor? = null) {
        lastRequest = page
        lastAnchor = anchor
        job?.cancel()
        appendJob?.cancel()
        prependJob?.cancel()
        // Đang tải trước đúng trang này thì chờ nó xong rồi lấy từ cache, khỏi tải hai lần.
        val prefetching = prefetchJob?.takeIf { it.isActive && page == prefetchPage }
        if (prefetching == null) prefetchJob?.cancel()
        _state.update { it.copy(loading = true, error = null, appending = false, prepending = false) }
        job = viewModelScope.launch {
            prefetching?.join()
            // Lần đầu mở URL gốc (có thể là /goto/post, /post-123, /latest); sau đó đi theo số trang.
            val url = _state.value.first?.url ?: restoredUrl ?: initialUrl
            fetch(url, page)
                .onSuccess { p ->
                    val seen = seenReplies(p)
                    _state.update {
                        ThreadUiState(
                            pages = listOf(p),
                            loading = false,
                            loadId = it.loadId + 1,
                            anchor = anchor,
                            targetPostId = p.targetPostId,
                            seenReplies = seen,
                        )
                    }
                    lastRequest = p.page
                    p.threadId?.let { threadId.value = it }
                    // Ghi lịch sử đọc (và trang đang đọc nếu thread đã lưu).
                    repo.recordVisit(p)
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e) } }
        }
    }

    /**
     * Số trả lời đã biết từ lần đọc trước. Chỉ tra một lần cho mỗi lần mở thread, ngay trước khi recordVisit
     * ghi số mới; giữ trong [savedState] để app bị kill rồi mở lại thì vạch bài mới vẫn ở chỗ cũ.
     */
    private suspend fun seenReplies(p: ThreadPage): Int? {
        val id = p.threadId ?: return null
        if (SEEN_REPLIES !in savedState) savedState[SEEN_REPLIES] = repo.takeSeenReplies(id)
        return savedState[SEEN_REPLIES]
    }

    /** Tải một trang; bị huỷ (do nhảy trang khác) thì huỷ luôn, không báo thành lỗi. */
    private suspend fun fetch(url: String, page: Int?, fresh: Boolean = false): Result<ThreadPage> = try {
        Result.success(repo.thread(url, page, fresh))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun setFilter(f: PostFilter?) {
        _filter.value = f
    }

    fun hideUser(name: String) = repo.hideUser(name)

    fun unhideUser(name: String) = repo.unhideUser(name)

    val followedUsers: StateFlow<Set<String>> = repo.followedUsers().map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun setFollowed(name: String, followed: Boolean) =
        if (followed) repo.followUser(name) else repo.unfollowUser(name)

    /** Xem một bài đang bị thu lại, không bỏ ẩn người viết. */
    fun reveal(postId: String) = revealed.update { it + postId }

    fun openReplies(post: Post) {
        _repliesOf.value = post
    }

    fun closeReplies() {
        _repliesOf.value = null
    }

    /** Mở bài gốc của quote: có sẵn trong trang đang xem thì hiện luôn, không thì tải trang chứa nó. */
    fun openQuote(postId: String) {
        quoteJob?.cancel()
        val local = _state.value.pages.firstNotNullOfOrNull { p -> p.posts.firstOrNull { it.id == postId } }
            ?: quoteCache[postId]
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

    /** Mở bản tóm tắt: đang có sẵn thì giữ nguyên, không thì lấy bản mới nhất đã lưu, chưa có bản nào mới gọi AI. */
    fun openSummary() {
        if (_summary.value != null) return
        _summary.value = SummaryState.Loading("Đang mở bản tóm tắt…")
        summaryJob = viewModelScope.launch {
            val saved = threadId.value?.let { repo.latestSummary(it) }
            if (saved != null) _summary.value = SummaryState.Loaded(saved) else summarize()
        }
    }

    /** Xem một bản đã lưu trước đó. */
    fun showSummary(item: SummaryEntity) {
        summaryJob?.cancel()
        _summary.value = SummaryState.Loaded(item)
    }

    /** Xoá một bản rồi chuyển sang bản mới nhất còn lại; hết thì đóng (null). */
    fun deleteSummary(item: SummaryEntity) {
        repo.removeSummary(item)
        _summary.value = summaries.value.firstOrNull { it.createdAt != item.createdAt }?.let(SummaryState::Loaded)
    }

    /**
     * Tóm tắt thread bằng AI đang chọn trong Menu, xong thì tự lưu lại.
     * Trang nào đang hiện sẵn thì dùng luôn, còn lại mới tải.
     */
    fun summarize() {
        val s = _state.value
        val base = s.first ?: return
        val app = VozApp.instance
        val config = app.aiSettings.value
        val hidden = view.value.hiddenUsers
        summaryJob?.cancel()
        _summary.value = SummaryState.Loading("Đang gom bài viết…")
        summaryJob = viewModelScope.launch {
            _summary.value = try {
                val wanted = summaryPages(s.totalPages, config.level.maxPages)
                suspend fun digestOf(pages: List<ThreadPage>) = withContext(Dispatchers.Default) {
                    threadDigest(base.title, pages, hidden, config.provider.maxChars)
                }
                // Tải lần lượt chứ không song song, cho nhẹ voz: trang 1, rồi từ trang cuối ngược lên.
                // Đủ giới hạn của nhà cung cấp thì thôi, trang cũ hơn có tải cũng không gửi được.
                val pages = mutableListOf<ThreadPage>()
                var digest = digestOf(pages)
                for ((i, n) in (wanted.take(1) + wanted.drop(1).asReversed()).withIndex()) {
                    pages += s.pages.firstOrNull { it.page == n } ?: run {
                        _summary.value = SummaryState.Loading("Đang tải trang $n (${i + 1}/${wanted.size})…")
                        repo.thread(base.url, n)
                    }
                    digest = digestOf(pages.sortedBy { it.page })
                    if (digest.full) break
                }
                if (digest.postCount == 0) throw AiException("Thread này không có nội dung chữ để tóm tắt.")
                val reply = app.aiClient.chat(config, summaryPrompt(config.level), digest.text) { name ->
                    _summary.value = SummaryState.Loading("$name đang tóm tắt ${digest.postCount} bài…")
                }
                val id = base.threadId ?: threadId.value
                val item = SummaryEntity(
                    threadId = id.orEmpty(),
                    createdAt = System.currentTimeMillis(),
                    text = reply.text,
                    postCount = digest.postCount,
                    pages = digest.pages.joinToString(","),
                    totalPages = s.totalPages,
                    provider = reply.provider,
                    model = reply.model,
                )
                if (id != null) repo.saveSummary(item)
                SummaryState.Loaded(item)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SummaryState.Failed(e)
            }
        }
    }

    /**
     * Ghi chỗ đang đọc (lịch sử, và bookmark nếu đã lưu). Gọi khi rời màn hình, không gọi trong lúc cuộn.
     * Luôn ghi dù vị trí không đổi: từ lần ghi trước, lần tải lại (recordVisit) hoặc màn khác của
     * cùng thread có thể đã ghi đè.
     */
    fun saveReadPosition(page: Int, anchor: ReadAnchor?) {
        val first = _state.value.first ?: return
        savedState[READ_URL] = first.url
        savedState[READ_PAGE] = page
        savedState[READ_KEY] = anchor?.key
        savedState[READ_OFFSET] = anchor?.offset ?: 0
        val id = first.threadId ?: return
        repo.saveReadPosition(id, page, anchor?.key, anchor?.offset ?: 0)
    }

    /** [page]: trang đang đọc (cuộn liên tục thì có thể khác trang đầu đang hiện). */
    fun toggleBookmark(page: Int, anchor: ReadAnchor? = null) {
        val s = _state.value
        val p = s.first ?: return
        val id = p.threadId ?: return
        viewModelScope.launch {
            if (isSaved.value) repo.removeBookmark(id)
            else {
                val first = s.pages.firstOrNull { it.page == 1 }?.posts?.firstOrNull()
                repo.saveBookmark(
                    BookmarkEntity(
                        threadId = id,
                        title = p.title,
                        url = p.url,
                        forumName = p.forumName,
                        authorName = first?.authorName,
                        authorAvatar = first?.authorAvatar,
                        lastPage = page,
                        totalPages = s.totalPages,
                        savedAt = System.currentTimeMillis(),
                        lastReadKey = anchor?.key,
                        lastReadOffset = anchor?.offset ?: 0,
                    ),
                )
            }
        }
    }
}
