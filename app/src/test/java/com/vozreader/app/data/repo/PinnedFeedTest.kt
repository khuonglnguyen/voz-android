package com.vozreader.app.data.repo

import com.vozreader.app.data.local.PinnedForumEntity
import com.vozreader.app.data.model.ThreadListPage
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.data.net.VozException
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PinnedFeedTest {
    private var pins = listOf("a", "b")
    private val calls = ArrayList<String>()
    /** url -> các trang của box; box không có ở đây thì ném [VozException]. */
    private val forums = HashMap<String, List<List<ThreadSummary>>>()
    private val feed = PinnedFeed({ pins.map { PinnedForumEntity(it, "Box $it", it, 0) } }) { url, page ->
        calls += "$url$page"
        val pages = forums[url] ?: throw VozException("Box $url không tồn tại")
        ThreadListPage(null, pages[page - 1], page, pages.size, url)
    }

    @Test
    fun gopVaXepTheoLanTraLoiGanNhat() = runBlocking {
        forums["a"] = listOf(listOf(thread("a1", 50), thread("a2", 10), thread("noi-quy", 99, sticky = true)))
        forums["b"] = listOf(listOf(thread("b1", 30), thread("b2", null)))
        val r = feed.load(1)
        assertEquals(listOf("a1", "b1", "a2", "b2"), r.threads.map { it.id })
        assertEquals(listOf("Box a", "Box b"), r.threads.take(2).map { it.forumName })
        assertEquals("b", r.threads[1].forumUrl)
        assertEquals(1, r.totalSteps)
        assertEquals(setOf("a", "b"), feed.loadedIds)
    }

    @Test
    fun nhoBoxGhimCuaThread() = runBlocking {
        // Box tổng hợp ghi sẵn box gốc của thread: giữ tên đó, nhưng bỏ ghim thì phải nhắm vào box đã ghim.
        pins = listOf("a")
        forums["a"] = listOf(listOf(thread("a1", 1).copy(forumName = "Gốc", forumUrl = "goc")))
        assertEquals("Gốc", feed.load(1).threads.single().forumName)
        assertEquals("a", feed.sourceOf("a1")?.id)
        assertEquals(null, feed.sourceOf("khac"))
    }

    @Test
    fun boxHetTrangThiThoiTai() = runBlocking {
        forums["a"] = listOf(listOf(thread("a1", 5)), listOf(thread("a2", 4)), listOf(thread("a3", 3)))
        forums["b"] = listOf(listOf(thread("b1", 9)))
        assertEquals(3, feed.load(1).totalSteps)
        assertEquals(listOf("a2"), feed.load(2).threads.map { it.id })
        assertEquals(listOf("a3"), feed.load(3).threads.map { it.id })
        assertEquals(listOf("a1", "a2", "a3", "b1"), calls.sorted())
    }

    @Test
    fun ghimNhieuThiChiaLuot() = runBlocking {
        pins = (1..7).map { "f$it-" }
        pins.forEach { f -> forums[f] = listOf(listOf(thread("$f-t1", 1)), listOf(thread("$f-t2", 1))) }
        val first = feed.load(1)
        assertEquals(5, first.threads.size)
        assertEquals(5, calls.size)
        assertEquals(listOf("f6-1", "f7-1"), feed.load(2).let { calls.drop(5).sorted() })
        assertEquals(listOf("f1--t2", "f2--t2", "f3--t2", "f4--t2", "f5--t2"), feed.load(3).threads.map { it.id }.sorted())
        val last = feed.load(4)
        assertEquals(4, last.step)
        assertEquals(4, last.totalSteps)
    }

    @Test
    fun boQuaBoxLoiVaLuotRong() = runBlocking {
        // Năm box đầu đều chết: nhảy luôn sang lượt có thread thay vì báo lỗi.
        pins = listOf("x1", "x2", "x3", "x4", "x5", "a")
        forums["a"] = listOf(listOf(thread("a1", 1)))
        val r = feed.load(1)
        assertEquals(listOf("a1"), r.threads.map { it.id })
        assertEquals(2, r.step)
        assertEquals(2, r.totalSteps)
    }

    @Test
    fun khongBoxNaoDocDuocThiBaoLoi() {
        assertThrows(VozException::class.java) { runBlocking { feed.load(1) } }
        val offline = PinnedFeed({ listOf(PinnedForumEntity("a", "a", "a", 0)) }) { _, _ -> throw IOException("mất mạng") }
        assertThrows(IOException::class.java) { runBlocking { offline.load(1) } }
    }

    @Test
    fun chuaGhimThiRong() = runBlocking {
        pins = emptyList()
        val r = feed.load(1)
        assertEquals(emptyList<ThreadSummary>(), r.threads)
        assertEquals(1, r.totalSteps)
        assertEquals(emptyList<String>(), calls)
    }

    private fun thread(id: String, last: Long?, sticky: Boolean = false) = ThreadSummary(
        id = id, title = id, url = "", prefix = null, authorName = "ai", authorAvatar = null,
        startTime = null, startTimestamp = null, forumName = null, forumUrl = null, replies = null, views = null,
        lastPostTime = null, lastPostUser = null, lastPage = null, isSticky = sticky, isLocked = false,
        preview = null, upVotes = null, downVotes = null, lastPostTimestamp = last,
    )
}
