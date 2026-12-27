package com.vozreader.app.data.parser

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.vozreader.app.data.model.ContentBlock
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Block riêng (ảnh, quote, video...) nằm trong thẻ định dạng: không được lỗi hay làm mất định dạng. */
class ContentParserTest {

    private val image = """<div class="bbImageWrapper"><img class="bbImage" src="https://a.vn/x.jpg"></div>"""

    private fun parse(html: String) =
        ContentParser.parse(Jsoup.parse("<div class=\"bbWrapper\">$html</div>").selectFirst(".bbWrapper"))

    @Test
    fun imageInsideNestedStyles() {
        val blocks = parse("<b><i>trước $image giữa</i> sau</b> thường")
        assertEquals(3, blocks.size)
        assertTrue(blocks[1] is ContentBlock.Image)

        val before = (blocks[0] as ContentBlock.Text).text
        assertEquals("trước", before.text)
        assertEquals(2, before.spanStyles.size)

        val after = (blocks[2] as ContentBlock.Text).text
        assertEquals("giữa sau thường", after.text)
        val bold = after.spanStyles.single { it.item.fontWeight == FontWeight.Bold }
        val italic = after.spanStyles.single { it.item.fontStyle == FontStyle.Italic }
        assertEquals("giữa sau", after.text.substring(bold.start, bold.end).trim())
        assertEquals("giữa", after.text.substring(italic.start, italic.end).trim())
    }

    @Test
    fun imageOnlyInsideStyle() {
        assertTrue(parse("<b>$image</b>").single() is ContentBlock.Image)
    }

    @Test
    fun blockInsideLink() {
        val quote = """<blockquote class="bbCodeBlock bbCodeBlock--quote"><div class="bbCodeBlock-content">q</div></blockquote>"""
        assertTrue(parse("""<a href="https://a.vn/">$quote</a>""").single() is ContentBlock.Quote)

        val after = parse("""<a href="https://a.vn/">$quote chữ</a>""")[1] as ContentBlock.Text
        val link = after.text.getLinkAnnotations(0, after.text.length).single()
        assertEquals("https://a.vn/", (link.item as LinkAnnotation.Url).url)
    }
}
