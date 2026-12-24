package com.vozreader.app.data.parser

import com.vozreader.app.data.model.ContentBlock
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cắt đoạn chữ dài thành nhiều phần: ghép lại phải đúng như đoạn gốc. */
class SplitTextTest {

    private fun parse(html: String) =
        ContentParser.parse(Jsoup.parse("<div class=bbWrapper>$html</div>").selectFirst(".bbWrapper"))

    @Test
    fun longTextIsSplitWithoutLosingContent() {
        val html = (1..60).joinToString("<br><br>") { "Đoạn $it có <b>chữ đậm</b> và <a href='https://voz.vn/$it'>link</a>." }
        val text = parse(html).single() as ContentBlock.Text
        assertTrue(text.parts.size > 1)
        assertEquals(text.text.text, text.parts.joinToString("\n") { it.text.text })
        // Định dạng và link không bị mất ở phần nào.
        assertEquals(text.text.spanStyles.size, text.parts.sumOf { it.text.spanStyles.size })
        assertEquals(60, text.parts.sumOf { it.text.getLinkAnnotations(0, it.text.length).size })
    }

    @Test
    fun shortOrUnbreakableTextIsNotSplit() {
        assertTrue((parse("Ngắn<br>thôi").single() as ContentBlock.Text).parts.isEmpty())
        assertTrue((parse("chữ ".repeat(500)).single() as ContentBlock.Text).parts.isEmpty())
    }
}
