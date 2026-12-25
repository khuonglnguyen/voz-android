package com.vozreader.app.data.repo

import com.vozreader.app.data.model.Post
import com.vozreader.app.data.model.ThreadPage
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ThreadPageCacheTest {
    private var time = 0L
    private val cache = ThreadPageCache { time }
    private val url = "https://voz.vn/t/ten-thread.123/"

    @Test
    fun trangGiuaGiuLauHonTrangCuoi() {
        cache.put(page(1, total = 2))
        cache.put(page(2, total = 2))
        time = ThreadPageCache.LAST_PAGE_TTL
        assertNotNull(cache.get(url, 1))
        assertNull(cache.get(url, 2))
        time = ThreadPageCache.PAGE_TTL
        assertNull(cache.get(url, 1))
    }

    @Test
    fun chiLinkGocMoiLaTrang1() {
        cache.put(page(1, total = 2, target = "9"))
        assertNotNull(cache.get(url, null))
        assertNotNull(cache.get("/t/ten-cu.123", null))
        assertNotNull(cache.get("${url}page-2", 1))
        // Bài cần cuộn tới của lần mở trước không được dính lại.
        assertNull(cache.get(url, null)!!.targetPostId)
        listOf("${url}post-9", "${url}latest", "${url}page-2", "$url#post-9", "/goto/post?id=9", "/t/khac.124/")
            .forEach { assertNull(it, cache.get(it, null)) }
    }

    @Test
    fun coBaiMoiThiBoBanCu() {
        cache.put(page(1, total = 2))
        cache.put(page(2, total = 2, lastNumber = 30))
        cache.dropIfOutdated("123", replies = 29, lastPage = 2)
        cache.dropIfOutdated("123", replies = null, lastPage = null)
        cache.dropIfOutdated("999", replies = 500, lastPage = 25)
        assertNotNull(cache.get(url, 2))
        cache.dropIfOutdated("123", replies = 30, lastPage = 2)
        assertNull(cache.get(url, 2))
        assertNull(cache.get(url, 1))

        cache.put(page(1, total = 2))
        cache.dropIfOutdated("123", replies = null, lastPage = 3)
        assertNull(cache.get(url, 1))
    }

    @Test
    fun dayThiBoTrangLauKhongDoc() {
        for (n in 1..ThreadPageCache.MAX_PAGES) cache.put(page(n, total = 99))
        cache.get(url, 1)
        cache.put(page(50, total = 99))
        assertNotNull(cache.get(url, 1))
        assertNull(cache.get(url, 2))
        cache.clear()
        assertNull(cache.get(url, 1))
    }

    private fun page(n: Int, total: Int, lastNumber: Int = n * 20, target: String? = null) = ThreadPage(
        threadId = "123", title = "", url = url, forumName = null, forumUrl = null,
        posts = listOf(post(lastNumber)), page = n, totalPages = total, targetPostId = target,
    )

    private fun post(number: Int) = Post(
        id = "$number", number = "#$number", authorName = "", authorTitle = null, authorAvatar = null,
        time = null, timestamp = null, blocks = emptyList(), reactionIcons = emptyList(),
        reactionText = null, isThreadStarter = false,
    )
}
