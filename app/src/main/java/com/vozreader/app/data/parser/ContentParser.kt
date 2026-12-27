package com.vozreader.app.data.parser

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import com.vozreader.app.data.model.ContentBlock
import com.vozreader.app.data.net.VozClient
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * Chuyển `.bbWrapper` của XenForo thành danh sách [ContentBlock] để vẽ native bằng Compose.
 * Đoạn chữ thành AnnotatedString (đậm, nghiêng, link, màu, smilie inline);
 * ảnh, quote, spoiler, code, video, link preview thành các block riêng.
 */
object ContentParser {

    private val SPACES = Regex("""\s+""")
    private val COLOR_RGB = Regex("""rgb\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)""")
    private val COLOR_HEX = Regex("""#([0-9a-fA-F]{6}|[0-9a-fA-F]{3})\b""")
    private val YOUTUBE_ID = Regex("""(?:youtube(?:-nocookie)?\.com/(?:embed/|watch\?v=|shorts/)|youtu\.be/)([\w-]{6,})""")

    fun parse(root: Element?): List<ContentBlock> {
        if (root == null) return emptyList()
        val b = Builder()
        b.walkChildren(root)
        b.flush()
        return b.blocks
    }

    /** Cỡ mỗi phần khi cắt đoạn dài (số ký tự, mỗi lần xuống dòng tính thêm [LINE_WEIGHT]). */
    private const val PART_WEIGHT = 600
    private const val LINE_WEIGHT = 40

    /**
     * Cắt đoạn dài thành nhiều phần ở chỗ xuống dòng, bỏ đúng một ký tự xuống dòng ở mỗi chỗ cắt nên
     * xếp các phần sát nhau thì giống hệt đoạn gốc. Đoạn ngắn hoặc không có chỗ cắt thì trả về rỗng.
     */
    internal fun splitText(text: AnnotatedString, images: Map<String, String>): List<ContentBlock.Text> {
        val parts = mutableListOf<ContentBlock.Text>()
        var start = 0
        var weight = 0
        for (i in text.indices) {
            weight++
            if (text[i] != '\n') continue
            weight += LINE_WEIGHT
            if (weight >= PART_WEIGHT) {
                parts += ContentBlock.Text(text.subSequence(start, i), images)
                start = i + 1
                weight = 0
            }
        }
        if (parts.isEmpty()) return emptyList()
        parts += ContentBlock.Text(text.subSequence(start, text.length), images)
        return parts
    }

    private class Builder {
        val blocks = mutableListOf<ContentBlock>()
        private var sb = AnnotatedString.Builder()
        private var inline = mutableMapOf<String, String>()
        private var smilieCounter = 0
        private var linkContext: String? = null
        private var last: Char? = null

        /** Các style/link đang mở, để [flush] giữa chừng mở lại chúng trên builder mới. */
        private val open = mutableListOf<AnnotatedString.Builder.() -> Unit>()

        /**
         * Ghi [body] trong một style/link. Trong [body] có thể gặp ảnh, quote... làm [flush] thay builder,
         * nên luôn mở/đóng qua đây chứ đừng gọi thẳng push/pop.
         */
        private inline fun within(noinline push: AnnotatedString.Builder.() -> Unit, body: () -> Unit) {
            open += push
            sb.push()
            body()
            sb.pop()
            open.removeAt(open.lastIndex)
        }

        /** Mọi thao tác ghi chữ đều đi qua đây để theo dõi ký tự cuối mà không phải dựng lại chuỗi. */
        private fun put(text: String) {
            if (text.isEmpty()) return
            sb.append(text)
            last = text.last()
        }

        private fun putInline(id: String, alt: String) {
            sb.appendInlineContent(id, alt)
            last = alt.lastOrNull() ?: last
        }

        fun flush() {
            val text = sb.toAnnotatedString()
            val start = text.indexOfFirst { !it.isWhitespace() }
            if (start >= 0) {
                val end = text.indexOfLast { !it.isWhitespace() } + 1
                val trimmed = text.subSequence(start, end)
                val images = inline.toMap()
                blocks += ContentBlock.Text(trimmed, images, splitText(trimmed, images))
            }
            sb = AnnotatedString.Builder()
            open.forEach { push -> sb.push() }
            inline = mutableMapOf()
            last = null
        }

        private fun emit(block: ContentBlock) {
            flush()
            blocks += block
        }

        private fun appendText(raw: String) {
            if (raw.isEmpty()) return
            var t = raw.replace(SPACES, " ")
            if (last == null || last == ' ' || last == '\n') t = t.trimStart()
            put(t)
        }

        private fun newline() {
            put("\n")
        }

        private fun paragraphBreak() {
            if (last != null && last != '\n') put("\n")
        }

        fun walkChildren(el: Element) {
            el.childNodes().forEach { walk(it) }
        }

        private fun walk(node: Node) {
            when (node) {
                is TextNode -> appendText(node.wholeText)
                is Element -> element(node)
            }
        }

        private fun element(el: Element) {
            val tag = el.tagName().lowercase()
            when {
                tag in SKIP_TAGS -> Unit
                el.hasClass("bbCodeBlock-expandLink") -> Unit
                el.hasClass("js-extraPhrases") -> Unit

                tag == "br" -> newline()

                tag == "img" && el.hasClass("smilie") -> smilie(el)

                el.hasClass("bbImageWrapper") -> {
                    val img = el.selectFirst("img.bbImage") ?: el.selectFirst("img")
                    image(img ?: el, el)
                }

                tag == "img" -> image(el, el)

                el.hasClass("bbCodeBlock--quote") -> quote(el)

                el.hasClass("bbCodeSpoiler") -> spoiler(el)

                el.hasClass("bbCodeInlineSpoiler") -> {
                    styled(el, SpanStyle(background = Color(0x55888888)))
                }

                el.hasClass("bbCodeBlock--unfurl") -> unfurl(el)

                el.hasClass("bbCodeBlock--code") || (tag == "pre") -> code(el)

                el.hasClass("bbMediaWrapper") || el.hasAttr("data-s9e-mediaembed") ||
                    tag == "iframe" || tag == "video" -> media(el)

                el.hasClass("bbCodeBlock") -> {
                    // Các loại block khác (HTML, PHP...): coi như code nếu có <pre>, còn lại duyệt bình thường.
                    if (el.selectFirst("pre, code") != null) code(el) else {
                        paragraphBreak(); walkChildren(el); paragraphBreak()
                    }
                }

                tag == "a" -> link(el)

                tag == "b" || tag == "strong" -> styled(el, SpanStyle(fontWeight = FontWeight.Bold))
                tag == "i" || tag == "em" -> styled(el, SpanStyle(fontStyle = FontStyle.Italic))
                tag == "u" || tag == "ins" -> styled(el, SpanStyle(textDecoration = TextDecoration.Underline))
                tag == "s" || tag == "strike" || tag == "del" ->
                    styled(el, SpanStyle(textDecoration = TextDecoration.LineThrough))
                tag == "code" -> styled(
                    el,
                    SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x22888888)),
                )

                tag == "span" -> {
                    val style = spanStyleFromCss(el.attr("style"))
                    if (style != null) styled(el, style) else walkChildren(el)
                }

                tag in HEADINGS -> {
                    paragraphBreak()
                    styled(el, SpanStyle(fontWeight = FontWeight.Bold, fontSize = 1.15.em))
                    paragraphBreak()
                }

                tag == "ul" || tag == "ol" -> list(el, ordered = tag == "ol")

                tag == "table" -> table(el)

                tag == "hr" -> {
                    paragraphBreak(); put("──────────\n")
                }

                tag in BLOCK_TAGS -> {
                    paragraphBreak()
                    walkChildren(el)
                    paragraphBreak()
                }

                else -> walkChildren(el)
            }
        }

        private fun styled(el: Element, style: SpanStyle) {
            within({ pushStyle(style) }) { walkChildren(el) }
        }

        private fun smilie(el: Element) {
            val alt = el.attr("alt")
            // Emoji Unicode hiển thị trực tiếp bằng chữ cho nét.
            if (el.hasClass("smilie--emoji") && alt.isNotBlank()) {
                appendText(alt); return
            }
            val src = el.attr("src").ifBlank { el.attr("data-src") }
            if (src.isBlank()) {
                appendText(alt); return
            }
            val id = "smilie${smilieCounter++}"
            inline[id] = VozClient.absolute(src)
            putInline(id, alt.ifBlank { "□" })
        }

        private fun image(img: Element, wrapper: Element) {
            val src = listOf(
                img.attr("data-src"),
                wrapper.attr("data-src"),
                img.attr("src"),
                img.attr("data-url"),
            ).firstOrNull { it.isNotBlank() && !it.startsWith("data:") } ?: return
            val w = img.attr("width").toIntOrNull()
            val h = img.attr("height").toIntOrNull()
            // Ảnh bé xíu kiểu icon thì để inline như smilie.
            if (w != null && h != null && w <= 32 && h <= 32) {
                val id = "smilie${smilieCounter++}"
                inline[id] = VozClient.absolute(src)
                putInline(id, img.attr("alt").ifBlank { "□" })
                return
            }
            emit(ContentBlock.Image(VozClient.absolute(src), w, h, linkContext))
        }

        private fun quote(el: Element) {
            val author = el.attr("data-quote").ifBlank { null }
                ?: el.selectFirst(".bbCodeBlock-title")?.text()?.removeSuffix("đã nói:")?.trim()
                    ?.ifBlank { null }
            val source = el.attr("data-source").substringAfter("post:", "").trim().ifBlank { null }
            val content = el.selectFirst(".bbCodeBlock-expandContent")
                ?: el.selectFirst(".bbCodeBlock-content") ?: el
            emit(ContentBlock.Quote(author, source, parse(content)))
        }

        private fun spoiler(el: Element) {
            val title = el.selectFirst(".bbCodeSpoiler-button-title")?.text()
                ?: el.selectFirst("button")?.text()
                ?: "Spoiler"
            val content = el.selectFirst(".bbCodeSpoiler-content .bbCodeBlock-content")
                ?: el.selectFirst(".bbCodeSpoiler-content") ?: el
            emit(ContentBlock.Spoiler(title.ifBlank { "Spoiler" }, parse(content)))
        }

        private fun unfurl(el: Element) {
            val url = el.attr("data-url").ifBlank { el.selectFirst("a[href]")?.absUrl("href") ?: "" }
            if (url.isBlank()) { walkChildren(el); return }
            emit(
                ContentBlock.LinkCard(
                    url = url,
                    title = el.selectFirst(".contentRow-header")?.text()?.ifBlank { null },
                    snippet = el.selectFirst(".contentRow-snippet")?.text()?.ifBlank { null },
                    imageUrl = el.selectFirst(".contentRow-figure img")?.let { imgSrc(it) },
                    siteName = el.selectFirst(".contentRow-minor")?.text()?.ifBlank { null },
                ),
            )
        }

        private fun code(el: Element) {
            val title = el.selectFirst(".bbCodeBlock-title")?.text()?.ifBlank { null }
            val codeEl = el.selectFirst("code") ?: el.selectFirst("pre") ?: el
            emit(ContentBlock.Code(title, codeEl.wholeText().trim('\n')))
        }

        private fun media(el: Element) {
            val candidates = buildList {
                (listOf(el) + el.select("iframe, video, source, [data-s9e-mediaembed-src], [data-s9e-mediaembed-c2l-src]"))
                    .forEach { e ->
                        listOf("src", "data-src", "data-s9e-mediaembed-src", "data-s9e-mediaembed-c2l-src")
                            .forEach { a -> e.attr(a).takeIf { it.isNotBlank() }?.let { add(it) } }
                    }
            }
            val src = candidates.firstOrNull() ?: run { walkChildren(el); return }
            val provider = el.attr("data-s9e-mediaembed").ifBlank { null }
            val ytId = candidates.firstNotNullOfOrNull { YOUTUBE_ID.find(it)?.groupValues?.get(1) }
            if (ytId != null) {
                emit(
                    ContentBlock.Video(
                        url = "https://www.youtube.com/watch?v=$ytId",
                        thumbnailUrl = "https://img.youtube.com/vi/$ytId/hqdefault.jpg",
                        provider = "YouTube",
                    ),
                )
            } else {
                emit(ContentBlock.Video(VozClient.absolute(src), null, provider))
            }
        }

        private fun link(el: Element) {
            val href = el.absUrl("href").ifBlank { el.attr("href") }
            if (href.isBlank() || href.startsWith("javascript:")) {
                walkChildren(el); return
            }
            val hasBlock = el.selectFirst(".bbImageWrapper, img.bbImage, img:not(.smilie), iframe") != null
            if (hasBlock) {
                val prev = linkContext
                linkContext = href
                walkChildren(el)
                linkContext = prev
                return
            }
            // Không gắn màu ở đây: màu link theo theme, giao diện tô lúc vẽ (xem RichText).
            within({ pushLink(LinkAnnotation.Url(href)) }) {
                val builder = sb
                val before = sb.length
                walkChildren(el)
                // Builder đã đổi nghĩa là trong link có block riêng, không phải link rỗng.
                if (sb === builder && sb.length == before) appendText(href)
            }
        }

        private fun list(el: Element, ordered: Boolean) {
            paragraphBreak()
            var index = 1
            el.children().filter { it.tagName() == "li" }.forEach { li ->
                put(if (ordered) "${index++}. " else "• ")
                walkChildren(li)
                paragraphBreak()
            }
        }

        private fun table(el: Element) {
            paragraphBreak()
            el.select("tr").forEach { tr ->
                val cells = tr.select("th, td")
                cells.forEachIndexed { i, cell ->
                    if (i > 0) put("  |  ")
                    if (cell.tagName() == "th") styled(cell, SpanStyle(fontWeight = FontWeight.Bold))
                    else walkChildren(cell)
                }
                paragraphBreak()
            }
        }
    }

    private fun imgSrc(img: Element): String? =
        listOf(img.attr("data-src"), img.attr("src"))
            .firstOrNull { it.isNotBlank() && !it.startsWith("data:") }
            ?.let { VozClient.absolute(it) }

    private fun spanStyleFromCss(css: String): SpanStyle? {
        if (css.isBlank()) return null
        val colorDecl = css.split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("color", ignoreCase = true) }
            ?.substringAfter(':')?.trim() ?: return null
        COLOR_RGB.find(colorDecl)?.let { m ->
            val (r, g, b) = m.destructured
            return SpanStyle(color = Color(r.toInt(), g.toInt(), b.toInt()))
        }
        COLOR_HEX.find(colorDecl)?.let { m ->
            var hex = m.groupValues[1]
            if (hex.length == 3) hex = hex.map { "$it$it" }.joinToString("")
            return SpanStyle(color = Color(0xFF000000 or hex.toLong(16)))
        }
        return null
    }

    private val SKIP_TAGS = setOf("script", "noscript", "style", "button", "template")
    private val HEADINGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")
    private val BLOCK_TAGS = setOf("div", "p", "section", "article", "blockquote", "center", "figure")
}
