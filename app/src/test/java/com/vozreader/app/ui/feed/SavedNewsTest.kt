package com.vozreader.app.ui.feed

import com.vozreader.app.data.local.BookmarkEntity
import com.vozreader.app.data.local.HistoryEntity
import com.vozreader.app.data.model.ThreadProgress
import com.vozreader.app.data.parser.VozParser
import com.vozreader.app.ui.components.ReadState
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedNewsTest {
    @Test
    fun soVoiLichSuTruocRoiMoiToiLucLuu() {
        assertEquals(ReadState.HasNew(5), newsOf(saved(known = 40), read(known = 35), progress(2, 40)))
        assertEquals(ReadState.HasNew(3), newsOf(saved(known = 37), null, progress(2, 40)))
        assertNull(newsOf(saved(known = 10), read(known = 40), progress(2, 40)))
        // Có bài bị xoá nên ít hơn lần trước.
        assertNull(newsOf(saved(known = null), read(known = 41), progress(2, 40)))
    }

    @Test
    fun chuaCoMocThiSoSoTrang() {
        assertNull(newsOf(saved(known = null), null, progress(2, 40)))
        assertEquals(ReadState.HasNew(null), newsOf(saved(known = null), null, progress(3, 60)))
        assertNull(newsOf(saved(known = null), read(known = null, pages = 3), progress(3, 60)))
    }

    @Test
    fun docSoTraLoiTuTrangCuoi() {
        val last = VozParser.parseThreadProgress(Jsoup.parse(html(current = 62, other = 61, "#1.221", "#1.222")))
        assertEquals(ThreadProgress(62, 62, 1221, 100), last)
        val middle = VozParser.parseThreadProgress(Jsoup.parse(html(current = 61, other = 62, "#1.220")))
        assertEquals(ThreadProgress(61, 62, null, 100), middle)
    }

    private fun html(current: Int, other: Int, vararg numbers: String) =
        """<div class="pageNav"><span class="pageNav-page pageNav-page--current"><a>$current</a></span>
        <span class="pageNav-page"><a>$other</a></span></div>""" + numbers.joinToString("") {
            """<article class="message message--post"><div class="message-attribution-main"><time data-timestamp="100"></time>
            </div><ul class="message-attribution-opposite"><li><a>Chia sẻ 9999</a></li><li><a>$it</a></li></ul></article>"""
        }

    private fun progress(pages: Int, replies: Int?) = ThreadProgress(pages, pages, replies, null)

    private fun saved(known: Int?) = BookmarkEntity(
        threadId = "1", title = "t", url = "https://voz.vn/t/t.1/", forumName = null, authorName = null,
        authorAvatar = null, lastPage = 1, totalPages = 2, savedAt = 0, knownReplies = known,
    )

    private fun read(known: Int?, pages: Int = 2) = HistoryEntity(
        threadId = "1", title = "t", url = "https://voz.vn/t/t.1/", forumName = null, authorName = null,
        authorAvatar = null, lastPage = 1, totalPages = pages, lastReadKey = null, lastReadOffset = 0,
        knownReplies = known, readAt = 0,
    )
}
