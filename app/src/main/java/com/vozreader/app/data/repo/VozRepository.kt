package com.vozreader.app.data.repo

import android.os.SystemClock
import com.vozreader.app.data.filter.ThreadFilter
import com.vozreader.app.data.filter.ThreadInterest
import com.vozreader.app.data.filter.normalizeText
import com.vozreader.app.data.local.BlockedWordDao
import com.vozreader.app.data.local.BlockedWordEntity
import com.vozreader.app.data.local.BookmarkDao
import com.vozreader.app.data.local.BookmarkEntity
import com.vozreader.app.data.local.FollowedUserEntity
import com.vozreader.app.data.local.FollowedWordEntity
import com.vozreader.app.data.local.FollowingDao
import com.vozreader.app.data.local.HiddenForumDao
import com.vozreader.app.data.local.HiddenForumEntity
import com.vozreader.app.data.local.HiddenUserDao
import com.vozreader.app.data.local.HiddenUserEntity
import com.vozreader.app.data.local.HistoryDao
import com.vozreader.app.data.local.HistoryEntity
import com.vozreader.app.data.local.PinnedForumDao
import com.vozreader.app.data.local.PinnedForumEntity
import com.vozreader.app.data.local.SearchHistoryDao
import com.vozreader.app.data.local.SearchHistoryEntity
import com.vozreader.app.data.local.SummaryDao
import com.vozreader.app.data.local.SummaryEntity
import com.vozreader.app.data.local.exactCount
import com.vozreader.app.data.local.forumKey
import com.vozreader.app.data.model.ForumCategory
import com.vozreader.app.data.model.Post
import com.vozreader.app.data.model.SearchResultPage
import com.vozreader.app.data.model.ThreadListPage
import com.vozreader.app.data.model.ThreadPage
import com.vozreader.app.data.model.ThreadProgress
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.data.net.VozClient
import com.vozreader.app.data.parser.VozParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.URLEncoder

/**
 * Các mục của Bảng tin. [path] null: không có sẵn trên voz.vn mà app tự gộp (xem [PinnedFeed]).
 * Tên hằng được lưu trong Settings, đừng đổi.
 */
enum class FeedKind(val label: String, val path: String?) {
    PINNED("Của bạn", null),
    HOT("Nổi bật", "/feeds/hot"),
    TRENDING("Thịnh hành", "/feeds/trending"),
    NEW("Mới", "/feeds/new"),
    LATEST("Bài mới", "/whats-new/posts/"),
}

/** Chỗ đang đọc dở trong một thread: trang, key của dòng đầu tiên đang hiện và độ lệch (px). */
data class ReadPosition(val page: Int, val key: String?, val offset: Int) {
    /** Đã đọc qua phần đầu thread ("header" là item tiêu đề ở đầu danh sách). */
    val isStarted: Boolean get() = page > 1 || (key != null && key != "header")
}

class VozRepository(
    private val bookmarkDao: BookmarkDao,
    private val historyDao: HistoryDao,
    private val hiddenUserDao: HiddenUserDao,
    private val pinnedForumDao: PinnedForumDao,
    private val blockedWordDao: BlockedWordDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val followingDao: FollowingDao,
    private val hiddenForumDao: HiddenForumDao,
    private val summaryDao: SummaryDao,
) {
    private val threadPages = ThreadPageCache(SystemClock::elapsedRealtime)

    suspend fun forums(): List<ForumCategory> = parse(VozClient.fetch("/")) { VozParser.parseForums(it) }

    suspend fun feed(kind: FeedKind, page: Int): ThreadListPage {
        val path = requireNotNull(kind.path) { "$kind không có trang trên voz" }
        val url = when {
            page <= 1 -> path
            kind == FeedKind.LATEST -> "${path}page-$page"
            else -> "$path?page=$page"
        }
        return parse(VozClient.fetch(url)) { VozParser.parseThreadList(it) }
    }

    suspend fun forum(forumUrl: String, page: Int): ThreadListPage {
        val base = stripPage(forumUrl)
        val url = if (page <= 1) base else "${base}page-$page"
        return parse(VozClient.fetch(url)) { VozParser.parseThreadList(it) }
    }

    /** Bảng tin gộp các box đã ghim. Mỗi danh sách giữ một cái riêng vì nó nhớ đang tải tới đâu. */
    fun pinnedFeed() = PinnedFeed({ pinnedForums().first() }, ::forum)

    /**
     * [page] = null: mở đúng URL (vd /goto/post?id=..., /t/x.1/post-2, /latest).
     * [fresh]: người dùng chủ động tải lại, bỏ qua bản đang giữ trong RAM.
     */
    suspend fun thread(threadUrl: String, page: Int?, fresh: Boolean = false): ThreadPage {
        if (!fresh) threadPages.get(threadUrl, page)?.let { return it }
        val url = if (page == null) threadUrl else {
            val base = threadBase(threadUrl)
            if (page <= 1) base else "${base}page-$page"
        }
        return parse(VozClient.fetch(url)) { VozParser.parseThread(it, url) }.also(threadPages::put)
    }

    /**
     * Xem thread đã dài tới đâu. Bắt đầu từ trang cuối đã biết [knownPages]: thường vẫn là trang cuối nên chỉ tốn
     * một lần tải; có thêm trang thì tải tiếp trang cuối mới. Không đụng tới cache trang và lịch sử đọc.
     */
    suspend fun threadProgress(threadUrl: String, knownPages: Int): ThreadProgress {
        val base = threadBase(threadUrl)
        suspend fun load(page: Int) =
            parse(VozClient.fetch(if (page <= 1) base else "${base}page-$page"), VozParser::parseThreadProgress)
        val p = load(knownPages)
        return if (p.page < p.totalPages) load(p.totalPages) else p
    }

    fun clearThreadPages() = threadPages.clear()

    /** Một bài viết bất kỳ theo id (mở trang chứa nó qua /goto/post rồi lấy đúng bài). */
    suspend fun post(postId: String): Post? =
        thread("/goto/post?id=$postId", null).posts.firstOrNull { it.id == postId }

    fun searchUrl(query: String): String =
        "/search/search?keywords=${URLEncoder.encode(query, "UTF-8")}&o=date"

    /** [resolvedUrl]: URL kết quả của lần tìm đầu (dạng /search/123/?q=...). */
    suspend fun search(query: String, page: Int, resolvedUrl: String?): SearchResultPage {
        val url = if (page <= 1 || resolvedUrl == null) searchUrl(query) else {
            val path = resolvedUrl.substringBefore('?').let { stripPage(it) }
            val qs = resolvedUrl.substringAfter('?', "")
            "${path}page-$page" + if (qs.isNotEmpty()) "?$qs" else ""
        }
        return parse(VozClient.fetch(url)) { VozParser.parseSearch(it) }
    }

    // ---------- Bookmark ----------

    fun bookmarks() = bookmarkDao.observeAll()
    fun isBookmarked(threadId: String) = bookmarkDao.observeIsSaved(threadId)
    suspend fun saveBookmark(item: BookmarkEntity) = bookmarkDao.upsert(item)
    suspend fun removeBookmark(threadId: String) = bookmarkDao.delete(threadId)

    /** Thread đã lưu mà chưa có mốc số trả lời: lấy số vừa thấy làm mốc để lần sau biết có bài mới. */
    fun initKnownReplies(threadId: String, replies: Int) = write { bookmarkDao.initKnownReplies(threadId, replies) }

    // ---------- Người dùng bị ẩn ----------

    fun hiddenUsers() = hiddenUserDao.observeNames()
    fun hideUser(name: String) = write { hiddenUserDao.upsert(HiddenUserEntity(name, System.currentTimeMillis())) }
    fun unhideUser(name: String) = write { hiddenUserDao.delete(name) }

    // ---------- Từ khoá bị chặn ----------

    fun blockedWords() = blockedWordDao.observeWords()
    fun blockWord(text: String) {
        val word = normalizeText(text)
        if (word.isNotEmpty()) write { blockedWordDao.upsert(BlockedWordEntity(word, System.currentTimeMillis())) }
    }
    fun unblockWord(word: String) = write { blockedWordDao.delete(word) }

    // ---------- Box bị ẩn khỏi Bảng tin ----------

    fun hiddenForums() = hiddenForumDao.observeAll()
    fun hideForum(url: String, title: String) = write {
        hiddenForumDao.upsert(HiddenForumEntity(forumKey(url), title, System.currentTimeMillis()))
    }
    fun unhideForum(id: String) = write { hiddenForumDao.delete(id) }

    /** Bộ lọc cho box và mục "Của bạn": người bị ẩn và từ khoá bị chặn. */
    fun threadFilter(): Flow<ThreadFilter> =
        combine(hiddenUsers().distinctUntilChanged(), blockedWords().distinctUntilChanged()) { users, words ->
            ThreadFilter(users, words)
        }

    /** Bộ lọc cho các bảng tin chung của voz: thêm các box bị ẩn. */
    fun feedFilter(): Flow<ThreadFilter> = combine(
        hiddenUsers().distinctUntilChanged(),
        blockedWords().distinctUntilChanged(),
        hiddenForums().distinctUntilChanged(),
    ) { users, words, forums -> ThreadFilter(users, words, forums.map { it.id }) }

    // ---------- Người và từ khoá đang theo dõi ----------

    fun followedUsers() = followingDao.observeUsers()
    /** Theo dõi người đang bị ẩn thì bỏ ẩn luôn, không thì bài của họ vẫn không hiện. */
    fun followUser(name: String) = write {
        hiddenUserDao.delete(name)
        followingDao.upsertUser(FollowedUserEntity(name, System.currentTimeMillis()))
    }
    fun unfollowUser(name: String) = write { followingDao.deleteUser(name) }

    fun followedWords() = followingDao.observeWords()
    /** Như [followUser]: từ đang bị chặn thì bỏ chặn. */
    fun followWord(text: String) {
        val word = normalizeText(text)
        if (word.isNotEmpty()) write {
            blockedWordDao.delete(word)
            followingDao.upsertWord(FollowedWordEntity(word, System.currentTimeMillis()))
        }
    }
    fun unfollowWord(word: String) = write { followingDao.deleteWord(word) }

    fun threadInterest(): Flow<ThreadInterest> =
        combine(followedUsers().distinctUntilChanged(), followedWords().distinctUntilChanged(), ::ThreadInterest)

    // ---------- Box đã ghim ----------

    fun pinnedForums() = pinnedForumDao.observeAll()
    fun pinForum(url: String, title: String) = write {
        pinnedForumDao.upsert(
            PinnedForumEntity(forumKey(url), title, VozClient.absolute(url), System.currentTimeMillis()),
        )
    }
    fun unpinForum(url: String) = write { pinnedForumDao.delete(forumKey(url)) }

    // ---------- Từ khoá đã tìm ----------

    fun searchHistory() = searchHistoryDao.observeKeywords()
    fun recordSearch(keyword: String) = write {
        searchHistoryDao.upsert(SearchHistoryEntity(keyword, System.currentTimeMillis()))
        searchHistoryDao.trim(SEARCH_LIMIT)
    }
    fun removeSearch(keyword: String) = write { searchHistoryDao.delete(keyword) }
    fun clearSearchHistory() = write { searchHistoryDao.clear() }

    // ---------- Bản tóm tắt bằng AI ----------

    /** Các bản tóm tắt đã lưu của một thread, mới nhất trước. */
    fun summaries(threadId: String) = summaryDao.observe(threadId)
    suspend fun latestSummary(threadId: String): SummaryEntity? = writeLock.withLock { summaryDao.latest(threadId) }
    fun saveSummary(item: SummaryEntity) = write {
        summaryDao.upsert(item)
        summaryDao.trimThread(item.threadId, SUMMARIES_PER_THREAD)
        summaryDao.trim(SUMMARY_LIMIT)
    }
    fun removeSummary(item: SummaryEntity) = write { summaryDao.delete(item.threadId, item.createdAt) }

    // ---------- Lịch sử đọc ----------

    fun history() = historyDao.observeAll()
    fun removeHistory(threadId: String) = write {
        seenBeforeOpen.remove(threadId)
        historyDao.delete(threadId)
    }
    fun restoreHistory(items: List<HistoryEntity>) = write { historyDao.upsertAll(items) }
    fun clearHistory() = write {
        seenBeforeOpen.clear()
        historyDao.clear()
    }

    /**
     * Số trả lời đã biết trước lần mở này của từng thread (null: chưa đọc bao giờ), vì [markOpened] ghi đè
     * số cũ ngay lúc bấm. Chỉ đọc/ghi trong [writeLock]; màn thread lấy ra bằng [takeSeenReplies].
     */
    private val seenBeforeOpen = HashMap<String, Int?>()

    /**
     * Số trả lời đã biết từ lần đọc trước, để đặt vạch "Bài mới từ đây". Phải gọi trước [recordVisit].
     * Null nếu chưa đọc thread này hoặc không biết chính xác.
     */
    suspend fun takeSeenReplies(threadId: String): Int? = writeLock.withLock {
        if (threadId in seenBeforeOpen) seenBeforeOpen.remove(threadId)
        else historyDao.get(threadId)?.knownReplies
    }

    /**
     * Bấm mở thread từ danh sách: ghi nhận số trả lời đang thấy, để khi quay lại danh sách
     * thread này hiện là đã đọc và lần sau có bài mới thì biết là bao nhiêu.
     */
    fun markOpened(t: ThreadSummary) {
        val replies = exactCount(t.replies)
        // Làm ngay chứ không xếp hàng cùng các lệnh ghi: màn thread mở liền sau đó sẽ đọc cache.
        threadPages.dropIfOutdated(t.id, replies, t.lastPage)
        write { upsertOpened(t, replies) }
    }

    private suspend fun upsertOpened(t: ThreadSummary, replies: Int?) {
        val now = System.currentTimeMillis()
        val pages = t.lastPage ?: 1
        val old = historyDao.get(t.id)
        if (replies != null) bookmarkDao.updateKnownReplies(t.id, replies)
        // Lần mở trước tải lỗi thì số cũ còn nằm đây và mới là số đúng, đừng ghi đè.
        if (t.id !in seenBeforeOpen) seenBeforeOpen[t.id] = old?.knownReplies
        historyDao.upsert(
            old?.copy(
                title = t.title,
                totalPages = maxOf(old.totalPages, pages),
                knownReplies = replies ?: old.knownReplies,
                readAt = now,
            ) ?: HistoryEntity(
                threadId = t.id,
                title = t.title,
                url = threadBase(t.url),
                forumName = t.forumName,
                authorName = t.authorName,
                authorAvatar = t.authorAvatar,
                lastPage = 1,
                totalPages = pages,
                lastReadKey = null,
                lastReadOffset = 0,
                knownReplies = replies,
                readAt = now,
            ),
        )
        historyDao.trim(HISTORY_LIMIT)
    }

    /**
     * Tải xong một trang thread: cập nhật lịch sử, và trang đang đọc nếu thread đã lưu.
     * [reading] = false: trang chỉ được nối thêm khi cuộn liên tục, người dùng chưa chắc đã đọc tới, nên giữ
     * nguyên chỗ đang đọc. Không thì app xuống nền giữa lúc tải sẽ bị ghi đè chỗ đọc vừa lưu.
     */
    fun recordVisit(p: ThreadPage, reading: Boolean = true) {
        val id = p.threadId ?: return
        write {
            if (reading) bookmarkDao.updateProgress(id, p.page, p.totalPages)
            else bookmarkDao.updateTotalPages(id, p.totalPages)
            val now = System.currentTimeMillis()
            // Chỉ ở trang cuối mới biết chính xác tổng số bài (số thứ tự bài cuối cùng).
            val known = if (p.page >= p.totalPages) {
                p.posts.mapNotNull { exactCount(it.number) }.maxOrNull()?.minus(1)?.coerceAtLeast(0)
            } else null
            if (known != null) bookmarkDao.updateKnownReplies(id, known)
            val first = p.posts.firstOrNull()?.takeIf { p.page == 1 }
            val old = historyDao.get(id)
            val lastPage = if (reading) p.page else old?.lastPage ?: p.page
            val samePage = old?.lastPage == lastPage
            historyDao.upsert(
                HistoryEntity(
                    threadId = id,
                    title = p.title,
                    url = p.url,
                    forumName = p.forumName ?: old?.forumName,
                    authorName = first?.authorName ?: old?.authorName,
                    authorAvatar = first?.authorAvatar ?: old?.authorAvatar,
                    lastPage = lastPage,
                    totalPages = p.totalPages,
                    // Mốc đọc chỉ đúng với trang đã ghi nó.
                    lastReadKey = if (samePage) old.lastReadKey else null,
                    lastReadOffset = if (samePage) old.lastReadOffset else 0,
                    knownReplies = known ?: old?.knownReplies,
                    readAt = now,
                ),
            )
            historyDao.trim(HISTORY_LIMIT)
        }
    }

    /**
     * Ghi chỗ đang đọc vào lịch sử, và vào bookmark nếu thread đã lưu. Chạy trên scope riêng chứ
     * không phải viewModelScope, vì lúc back thì ViewModel bị huỷ ngay sau đó và lệnh ghi sẽ bị huỷ theo.
     */
    fun saveReadPosition(threadId: String, page: Int, key: String?, offset: Int) = write {
        bookmarkDao.updateReadPosition(threadId, page, key, offset)
        historyDao.updateReadPosition(threadId, page, key, offset, System.currentTimeMillis())
    }

    /**
     * Chỗ đọc dở của một thread: lấy từ lịch sử, không có thì từ bookmark (lịch sử có thể đã bị xoá).
     * Null nếu chưa đọc hoặc mới ở đầu trang 1. Chờ các lệnh ghi trước đó xong rồi mới đọc.
     */
    suspend fun readPosition(threadId: String): ReadPosition? = writeLock.withLock {
        historyDao.get(threadId)?.let { ReadPosition(it.lastPage, it.lastReadKey, it.lastReadOffset) }
            ?.takeIf { it.isStarted }
            ?: bookmarkDao.get(threadId)?.let { ReadPosition(it.lastPage, it.lastReadKey, it.lastReadOffset) }
                ?.takeIf { it.isStarted }
    }

    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** Các lệnh ghi chạy lần lượt đúng thứ tự gọi (Mutex xếp hàng theo thứ tự), không đè lên nhau. */
    private val writeLock = Mutex()

    private fun write(block: suspend () -> Unit) {
        writeScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { writeLock.withLock { block() } }
    }

    private suspend fun <T> parse(doc: org.jsoup.nodes.Document, block: (org.jsoup.nodes.Document) -> T): T =
        withContext(Dispatchers.Default) { block(doc) }

    companion object {
        private const val HISTORY_LIMIT = 500
        private const val SEARCH_LIMIT = 20
        private const val SUMMARIES_PER_THREAD = 10
        private const val SUMMARY_LIMIT = 300
        private val PAGE_SUFFIX = Regex("""page-\d+/?$""")
        private val THREAD_TAIL = Regex("""(page-\d+|post-\d+|latest|unread)/?$""")

        fun stripPage(url: String): String {
            val u = url.substringBefore('#').substringBefore('?').replace(PAGE_SUFFIX, "")
            return if (u.endsWith("/")) u else "$u/"
        }

        fun threadBase(url: String): String {
            val u = url.substringBefore('#').substringBefore('?').replace(THREAD_TAIL, "")
            return if (u.endsWith("/")) u else "$u/"
        }
    }
}
