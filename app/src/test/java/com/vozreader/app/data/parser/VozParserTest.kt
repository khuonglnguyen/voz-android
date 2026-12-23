package com.vozreader.app.data.parser

import com.vozreader.app.data.model.ContentBlock
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Chạy parser trên HTML thật của voz. Đặt biến môi trường VOZ_FIXTURES trỏ tới thư mục chứa
 * home.html, forum.html, feed.html, thread.html (lưu bằng curl) để bật các test này.
 */
class VozParserTest {

    private fun fixture(name: String, url: String) = run {
        val dir = System.getenv("VOZ_FIXTURES")
        assumeTrue("VOZ_FIXTURES chưa đặt", dir != null)
        val f = File(dir, name)
        assumeTrue("Thiếu $name", f.exists())
        Jsoup.parse(f.readText(), url)
    }

    @Test
    fun forums() {
        val cats = VozParser.parseForums(fixture("home.html", "https://voz.vn/"))
        println("categories=${cats.size} forums=${cats.sumOf { it.forums.size }}")
        assertTrue(cats.size >= 5)
        val f = cats.first().forums.first()
        println(f)
        assertTrue(f.url.startsWith("https://voz.vn/"))
    }

    @Test
    fun forumThreadList() {
        val page = VozParser.parseThreadList(fixture("forum.html", "https://voz.vn/f/chuyen-tro-linh-tinhtm.17/"))
        println("page=${page.page}/${page.totalPages} threads=${page.threads.size}")
        page.threads.take(3).forEach(::println)
        assertTrue(page.threads.size >= 15)
        assertTrue(page.totalPages > 1)
        assertTrue(page.threads.any { it.isSticky })
    }

    @Test
    fun feed() {
        val page = VozParser.parseThreadList(fixture("feed.html", "https://voz.vn/feeds/trending"))
        println("feed threads=${page.threads.size} pages=${page.totalPages}")
        page.threads.take(3).forEach(::println)
        assertEquals(20, page.threads.size)
        assertTrue(page.threads.count { it.preview != null } > 10)
        assertTrue(page.threads.any { it.preview?.imageUrl != null })
    }

    @Test
    fun thread() {
        val doc = fixture("thread.html", "https://voz.vn/t/x.1312817/page-2")
        val page = VozParser.parseThread(doc, "https://voz.vn/t/x.1312817/page-2")
        println("${page.title} | ${page.forumName} | ${page.page}/${page.totalPages} | posts=${page.posts.size}")
        assertEquals(20, page.posts.size)
        assertEquals("1312817", page.threadId)
        page.posts.take(4).forEach { p ->
            println("--- ${p.number} ${p.authorName} (${p.authorTitle}) ${p.time} starter=${p.isThreadStarter}")
            p.blocks.forEach { println("   " + describe(it)) }
            println("   reactions=${p.reactionText}")
        }
        val all = page.posts.flatMap { it.blocks }
        assertTrue(all.any { it is ContentBlock.Quote })
        assertTrue(all.filterIsInstance<ContentBlock.Text>().any { it.inlineImages.isNotEmpty() })
    }

    private fun describe(b: ContentBlock): String = when (b) {
        is ContentBlock.Text -> "TEXT(${b.inlineImages.size} smilies): " + b.text.text.replace("\n", "⏎").take(120)
        is ContentBlock.Quote -> "QUOTE[${b.author}#${b.sourcePostId}] { " + b.blocks.joinToString(" | ") { describe(it) } + " }"
        is ContentBlock.Image -> "IMG ${b.width}x${b.height} ${b.url.take(80)}"
        else -> b.toString().take(120)
    }
}
