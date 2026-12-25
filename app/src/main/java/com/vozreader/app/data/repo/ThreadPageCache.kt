package com.vozreader.app.data.repo

import com.vozreader.app.data.local.exactCount
import com.vozreader.app.data.model.ThreadPage

/**
 * Các trang thread vừa đọc, giữ trong RAM để mở lại hay lùi trang không phải tải lại
 * (voz trả `max-age=0` nên cache HTTP lần nào cũng phải hỏi máy chủ).
 *
 * Trang cuối còn có thể thêm bài mới nên chỉ giữ rất ngắn; các trang khác đã đủ bài thì giữ lâu hơn.
 * [now]: đồng hồ tính bằng ms, không bị lùi khi đổi giờ máy.
 */
class ThreadPageCache(private val now: () -> Long) {

    private data class Key(val threadId: String, val page: Int)
    private class Entry(val page: ThreadPage, val savedAt: Long)

    // accessOrder = true: trang lâu không đọc nhất đứng đầu và bị bỏ trước.
    private val entries = object : LinkedHashMap<Key, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Entry>) = size > MAX_PAGES
    }

    /** [page] = null: chỉ dùng cache khi [url] là link gốc của thread (tức trang 1), không phải /post-123, /latest... */
    @Synchronized
    fun get(url: String, page: Int?): ThreadPage? {
        val id = threadIdOf(url) ?: return null
        val key = Key(id, page?.coerceAtLeast(1) ?: if (isThreadRoot(url)) 1 else return null)
        val e = entries[key] ?: return null
        val ttl = if (e.page.isLast) LAST_PAGE_TTL else PAGE_TTL
        if (now() - e.savedAt < ttl) return e.page
        entries.remove(key)
        return null
    }

    @Synchronized
    fun put(p: ThreadPage) {
        val id = p.threadId ?: return
        // Bài cần cuộn tới là của link vừa mở, lần sau mở lại trang này thì không còn đúng.
        entries[Key(id, p.page)] = Entry(p.copy(targetPostId = null), now())
    }

    /** Danh sách cho thấy thread đã có thêm bài hoặc thêm trang so với bản đang giữ: bỏ bản cũ. */
    @Synchronized
    fun dropIfOutdated(threadId: String, replies: Int?, lastPage: Int?) {
        val pages = entries.filterKeys { it.threadId == threadId }.values.map { it.page }
        val outdated = pages.any { p ->
            val known = if (p.isLast) p.posts.mapNotNull { exactCount(it.number) }.maxOrNull()?.minus(1) else null
            (lastPage != null && lastPage > p.totalPages) || (replies != null && known != null && replies > known)
        }
        if (outdated) entries.keys.removeAll { it.threadId == threadId }
    }

    @Synchronized
    fun clear() = entries.clear()

    private val ThreadPage.isLast get() = page >= totalPages

    companion object {
        const val MAX_PAGES = 20
        const val PAGE_TTL = 5 * 60_000L
        const val LAST_PAGE_TTL = 60_000L
        private val THREAD_ID = Regex("""/t/[^/]*\.(\d+)""")
        private val THREAD_ROOT = Regex("""/t/[^/]*\.\d+/?$""")

        private fun threadIdOf(url: String) = THREAD_ID.find(url)?.groupValues?.get(1)
        private fun isThreadRoot(url: String) = THREAD_ROOT.containsMatchIn(url)
    }
}
