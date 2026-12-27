package com.vozreader.app.data.filter

import com.vozreader.app.data.local.forumKey
import com.vozreader.app.data.model.ThreadSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadFilterTest {
    @Test
    fun chanNguyenTuKhongChanNham() {
        val f = ThreadFilter(blockedWords = listOf("Xe", "chứng khoán"))
        assertTrue(f.hides(thread("Mua XE cũ")))
        assertTrue(f.hides(thread("[Xe] hỏi đáp")))
        assertTrue(f.hides(thread("xem lại, xe này")))
        assertTrue(f.hides(thread("Hội CHỨNG  KHOÁN")))
        assertFalse(f.hides(thread("Xem phim gì")))
        assertFalse(f.hides(thread("xế hộp")))
        assertFalse(f.hides(thread("Chung khoan")))
    }

    @Test
    fun dauToHopVanKhop() {
        // Cùng chữ "chứng" nhưng gõ dạng tổ hợp (NFD).
        val nfd = java.text.Normalizer.normalize("chứng", java.text.Normalizer.Form.NFD)
        assertTrue(ThreadFilter(blockedWords = listOf(nfd)).hides(thread("Chứng nhận")))
    }

    @Test
    fun anThreadCuaNguoiBiAn() {
        val f = ThreadFilter(hiddenUsers = listOf("abc"))
        assertTrue(f.hides(thread("x", author = "abc")))
        assertFalse(f.hides(thread("abc", author = "abcd")))
    }

    @Test
    fun anThreadTrongBoxBiAn() {
        val f = ThreadFilter(hiddenForums = listOf("17"))
        assertTrue(f.hides(thread("x", forumUrl = "https://voz.vn/f/chuyen-tro.17/")))
        assertFalse(f.hides(thread("x", forumUrl = "https://voz.vn/f/diem-bao.33/")))
        // Danh sách trong box không ghi tên box.
        assertFalse(f.hides(thread("x")))
        assertEquals(1, f.apply(listOf(thread("a"), thread("b", forumUrl = "/f/17/"))).hiddenCount)
    }

    @Test
    fun ganNhanNguoiVaTuKhoaQuanTam() {
        val i = ThreadInterest(followedUsers = listOf("abc"), followedWords = listOf("RTX", "điện thoại"))
        assertEquals(InterestMatch(author = false, word = "rtx"), i.match(thread("Bán RTX-4090")))
        assertEquals(InterestMatch(author = true, word = null), i.match(thread("Xin chào", author = "abc")))
        assertEquals(InterestMatch(author = true, word = "điện thoại"), i.match(thread("Mua Điện  Thoại", author = "abc")))
        assertEquals(null, i.match(thread("Dien thoai artx", author = "abcd")))
        assertEquals(null, ThreadInterest().match(thread("RTX")))
    }

    @Test
    fun demSoBiAnVaPhanDuoi() {
        val list = listOf(thread("xe"), thread("a"), thread("xe"), thread("xe"))
        val r = ThreadFilter(blockedWords = listOf("xe")).apply(list)
        assertEquals(listOf("a"), r.threads.map { it.title })
        assertEquals(3, r.hiddenCount)
        assertEquals(2, r.hiddenTail)
        assertEquals(FilteredThreads(list, 0, 0), ThreadFilter().apply(list))
    }

    @Test
    fun timKhongDauKhopCoDau() {
        assertTrue(LocalQuery("dien thoai").matches("Điện thoại nào tốt", null))
        assertTrue(LocalQuery("tốt điện").matches("Điện thoại nào tốt"))
        assertTrue(LocalQuery("thoai f17").matches("Điện thoại", "F17"))
        assertTrue(LocalQuery("  ").matches("gì cũng được"))
        assertFalse(LocalQuery("diện").matches("Điện thoại"))
        assertFalse(LocalQuery("dien laptop").matches("Điện thoại"))
    }

    @Test
    fun cungBoxCungKhoa() {
        listOf(
            "https://voz.vn/f/chuyen-tro.17/", "/f/chuyen-tro.17", "/f/ten-moi.17/page-3", "/f/17/?order=x#y",
        ).forEach { assertEquals(it, "17", forumKey(it)) }
        assertEquals(forumKey("/s/abc/"), forumKey("https://voz.vn/s/abc"))
    }

    private fun thread(title: String, author: String = "ai", forumUrl: String? = null) = ThreadSummary(
        id = title, title = title, url = "", prefix = null, authorName = author, authorAvatar = null,
        startTime = null, startTimestamp = null, forumName = null, forumUrl = forumUrl, replies = null, views = null,
        lastPostTime = null, lastPostUser = null, lastPage = null, isSticky = false, isLocked = false,
        preview = null, upVotes = null, downVotes = null,
    )
}
