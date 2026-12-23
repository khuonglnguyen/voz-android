package com.vozreader.app.data.repo

import com.vozreader.app.data.local.BookmarkDao
import com.vozreader.app.data.local.BookmarkEntity
import com.vozreader.app.data.model.ForumCategory
import com.vozreader.app.data.model.SearchResultPage
import com.vozreader.app.data.model.ThreadListPage
import com.vozreader.app.data.model.ThreadPage
import com.vozreader.app.data.net.VozClient
import com.vozreader.app.data.parser.VozParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLEncoder

/** Các loại bảng tin có sẵn trên voz.vn. */
enum class FeedKind(val label: String, val path: String) {
    HOT("Nổi bật", "/feeds/hot"),
    TRENDING("Thịnh hành", "/feeds/trending"),
    NEW("Mới", "/feeds/new"),
    LATEST("Bài mới", "/whats-new/posts/"),
}

class VozRepository(private val bookmarkDao: BookmarkDao) {

    suspend fun forums(): List<ForumCategory> = parse(VozClient.fetch("/")) { VozParser.parseForums(it) }

    suspend fun feed(kind: FeedKind, page: Int): ThreadListPage {
        val url = when {
            page <= 1 -> kind.path
            kind == FeedKind.LATEST -> "${kind.path}page-$page"
            else -> "${kind.path}?page=$page"
        }
        return parse(VozClient.fetch(url)) { VozParser.parseThreadList(it) }
    }

    suspend fun forum(forumUrl: String, page: Int): ThreadListPage {
        val base = stripPage(forumUrl)
        val url = if (page <= 1) base else "${base}page-$page"
        return parse(VozClient.fetch(url)) { VozParser.parseThreadList(it) }
    }

    /** [page] = null: mở đúng URL (vd /goto/post?id=..., /t/x.1/post-2, /latest). */
    suspend fun thread(threadUrl: String, page: Int?): ThreadPage {
        val url = if (page == null) threadUrl else {
            val base = threadBase(threadUrl)
            if (page <= 1) base else "${base}page-$page"
        }
        return parse(VozClient.fetch(url)) { VozParser.parseThread(it, url) }
    }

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
    suspend fun updateProgress(threadId: String, page: Int, total: Int) =
        bookmarkDao.updateProgress(threadId, page, total)

    /**
     * Ghi chỗ đang đọc (chỉ có tác dụng nếu thread đã lưu). Chạy trên scope riêng chứ không phải
     * viewModelScope, vì lúc back thì ViewModel bị huỷ ngay sau đó và lệnh ghi sẽ bị huỷ theo.
     */
    fun saveReadPosition(threadId: String, page: Int, key: String?, offset: Int) {
        writeScope.launch { bookmarkDao.updateReadPosition(threadId, page, key, offset) }
    }

    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private suspend fun <T> parse(doc: org.jsoup.nodes.Document, block: (org.jsoup.nodes.Document) -> T): T =
        withContext(Dispatchers.Default) { block(doc) }

    companion object {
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
