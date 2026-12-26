package com.vozreader.app.ui.thread

import androidx.compose.ui.text.AnnotatedString
import com.vozreader.app.data.model.ContentBlock
import com.vozreader.app.data.model.Post
import com.vozreader.app.data.model.ThreadPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadContentBuilderTest {
    private val builder = ThreadContentBuilder()

    private fun keys(pages: List<ThreadPage>, o: RowOptions = RowOptions()) = builder.build(pages, o).rows.map { it.key }

    /** Key là mốc đọc đã lưu trong máy người dùng: đổi là mất chỗ đang đọc. */
    @Test
    fun giuNguyenKeyCacDong() {
        val long = ContentBlock.Text(AnnotatedString("ab"), emptyMap(), parts = listOf(text("a"), text("b")))
        val p1 = page(1, post(1, blocks = listOf(text("x"), long)))
        val p2 = page(2, post(2))
        assertEquals(
            listOf("1", "1#0", "1#1", "1#1~1", "1#end", "page-2", "2", "2#0", "2#end"),
            keys(listOf(p1, p2)),
        )
        val c = builder.build(listOf(p1, p2), RowOptions())
        assertEquals(mapOf(1 to 0..4, 2 to 5..8), c.pageRanges)
        assertEquals(mapOf("1" to 0, "2" to 6), c.postIndex)
    }

    @Test
    fun noiTrangChiDungTrangMoi() {
        val p1 = page(1, post(1))
        val one = listOf(p1)
        val a = builder.build(one, RowOptions())
        // Đổi trạng thái đang tải (cùng danh sách trang) thì trả lại đúng bản cũ.
        assertSame(a, builder.build(one, RowOptions()))
        val b = builder.build(one + page(2, post(2)), RowOptions())
        a.rows.forEachIndexed { i, row -> assertSame(row, b.rows[i]) }
        // Trang tải lại, hoặc đổi cách hiện, thì phải dựng mới.
        assertNotSame(a.rows[0], builder.build(listOf(page(1, post(1))), RowOptions()).rows[0])
        assertEquals(listOf("1"), builder.build(one, RowOptions(hiddenUsers = setOf("user1"))).rows.map { it.key })
    }

    @Test
    fun boBaiLapGiuaHaiTrang() {
        val k = keys(listOf(page(1, post(1), post(2)), page(2, post(2), post(3))))
        assertEquals(k.distinct(), k)
        assertTrue("3" in k)
    }

    @Test
    fun vachBaiMoi() {
        val p1 = page(1, post(1), post(2), post(3))
        val p2 = page(2, post(4), post(5))
        fun before(seen: Int?, pages: List<ThreadPage> = listOf(p1, p2)): String? {
            val k = keys(pages, RowOptions(seenReplies = seen))
            return k.indexOf(NewPostsDivider.KEY).takeIf { it >= 0 }?.let { k[it + 1] }
        }
        assertEquals(null, before(null))
        // Bài mở đầu là #1, đã biết 1 trả lời (#2) thì bài mới đầu tiên là #3.
        assertEquals("3", before(1))
        assertEquals("4", before(2))
        assertEquals(null, before(4))
        // Bài mới đầu tiên nằm ở trang chưa tải: không đặt vạch sai chỗ.
        assertEquals(null, before(1, listOf(p2)))
        // Bài đó bị lọc mất thì vạch đứng trước bài mới kế tiếp còn hiện.
        val k = keys(listOf(p1), RowOptions(filter = PostFilter.Author("user3"), seenReplies = 0))
        assertEquals(listOf("new", "3"), k.take(2))
    }

    @Test
    fun anNguoiDung() {
        val img = ContentBlock.Image("https://a/1.jpg", null, null)
        val p = page(1, post(1), post(2, author = "X", blocks = listOf(img, quote(1))), post(3))
        val hidden = RowOptions(hiddenUsers = setOf("X"))
        val c = builder.build(listOf(p), hidden)
        assertEquals(listOf("1", "1#0", "1#end", "2", "3", "3#0", "3#end"), c.rows.map { it.key })
        assertEquals(setOf("2"), c.collapsed)
        assertTrue(c.images.isEmpty())
        assertTrue(c.replies.isEmpty())
        // Chạm để xem, hoặc chủ động lọc bài của chính người đó, thì hiện đủ.
        assertTrue("2#0" in keys(listOf(p), hidden.copy(revealed = setOf("2"))))
        assertTrue("2#0" in keys(listOf(p), hidden.copy(filter = PostFilter.Author("X"))))
    }

    @Test
    fun gomTraLoiQuaCacTrang() {
        val p1 = page(1, post(1), post(2, blocks = listOf(quote(1), quote(1), text("a"))))
        val p2 = page(2, post(2, blocks = listOf(quote(1))), post(3, blocks = listOf(quote(1), quote(2))))
        val r = builder.build(listOf(p1, p2), RowOptions()).replies
        assertEquals(listOf("2", "3"), r.getValue("1").map { it.id })
        assertEquals(listOf("3"), r.getValue("2").map { it.id })
    }

    private fun text(s: String) = ContentBlock.Text(AnnotatedString(s), emptyMap())
    private fun quote(id: Int) = ContentBlock.Quote("user$id", "$id", listOf(text("q")))

    private fun post(n: Int, author: String = "user$n", blocks: List<ContentBlock> = listOf(text("t"))) = Post(
        id = "$n", number = "#$n", authorName = author, authorTitle = null, authorAvatar = null,
        time = null, timestamp = null, blocks = blocks, reactionIcons = emptyList(), reactionText = null,
        isThreadStarter = n == 1,
    )

    private fun page(n: Int, vararg posts: Post) = ThreadPage(
        threadId = "9", title = "t", url = "https://voz.vn/t/t.9/", forumName = null, forumUrl = null,
        posts = posts.toList(), page = n, totalPages = 9, targetPostId = null,
    )
}
