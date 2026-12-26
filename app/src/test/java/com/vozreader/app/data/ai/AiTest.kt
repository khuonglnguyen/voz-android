package com.vozreader.app.data.ai

import androidx.compose.ui.text.AnnotatedString
import com.vozreader.app.data.model.ContentBlock
import com.vozreader.app.data.model.Post
import com.vozreader.app.data.model.ThreadPage
import com.vozreader.app.ui.thread.formatSummary
import com.vozreader.app.ui.thread.pageRanges
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AiTest {
    private fun text(s: String) = ContentBlock.Text(AnnotatedString(s), emptyMap())

    private fun post(n: Int, vararg blocks: ContentBlock) = Post(
        id = "$n", number = "#$n", authorName = "user$n", authorTitle = null, authorAvatar = null, time = null,
        timestamp = null, blocks = blocks.toList(), reactionIcons = emptyList(), reactionText = null,
        isThreadStarter = n == 1,
    )

    private fun page(n: Int, vararg posts: Post) = ThreadPage(
        threadId = "9", title = "T", url = "u", forumName = null, forumUrl = null, posts = posts.toList(),
        page = n, totalPages = 9, targetPostId = null,
    )

    @Test
    fun chonTrang() {
        assertEquals(listOf(1), summaryPages(1, 5))
        assertEquals(listOf(1, 2, 3, 4, 5), summaryPages(5, 5))
        assertEquals(listOf(1, 3, 4, 5, 6), summaryPages(6, 5))
        assertEquals("1, 97–100", pageRanges(summaryPages(100, 5)))
        // Mô tả của từng mức phải khớp với số trang đọc thật.
        assertEquals("1, 99–100", pageRanges(summaryPages(100, SummaryLevel.QUICK.maxPages)))
        assertEquals("1, 92–100", pageRanges(summaryPages(100, SummaryLevel.DETAILED.maxPages)))
        assertEquals("1–14", pageRanges(summaryPages(14, SummaryLevel.FULL.maxPages)))
        assertEquals("1, 72–100", pageRanges(summaryPages(100, SummaryLevel.FULL.maxPages)))
    }

    @Test
    fun khongGuiTenNguoiViet() {
        val quote = ContentBlock.Quote("user1", "1", listOf(text("mở bài")))
        val unknown = ContentBlock.Quote("user77", "77", listOf(text("bài ở trang khác")))
        val d = threadDigest(
            "T", listOf(page(1, post(1, text("mở bài")), post(2, quote, text("đồng ý")), post(3, unknown, text("ờ")))),
            hiddenUsers = emptySet(), maxChars = 10_000,
        )
        assertFalse(d.text, "user" in d.text)
        assertTrue(d.text, "[Bài #1, chủ thớt]\nmở bài" in d.text)
        assertTrue(d.text, "[Bài #2]\n(trả lời bài #1)\nđồng ý" in d.text)
        assertTrue(d.text, "(trích: bài ở trang khác)" in d.text)
    }

    @Test
    fun boNguoiBiAnVaGiuTrongGioiHan() {
        val posts = (2..50).map { post(it, text("x".repeat(100))) }
        val pages = listOf(page(1, post(1, text("mở bài")), *posts.toTypedArray()))
        val d = threadDigest("T", pages, setOf("user50"), maxChars = 1_000)
        assertTrue(d.text.length <= 1_000)
        assertTrue(d.full)
        assertFalse(threadDigest("T", pages, emptySet(), maxChars = 100_000).full)
        assertTrue("[Bài #1, chủ thớt]" in d.text && "[Bài #49]" in d.text)
        assertFalse("[Bài #50]" in d.text || "[Bài #2]" in d.text)
        assertEquals(0, threadDigest("T", listOf(page(1, post(1))), emptySet(), 1_000).postCount)
    }

    @Test
    fun luuVaDocCauHinh() {
        val c = AiConfig(
            AiProvider.DEEPSEEK,
            SummaryLevel.FULL,
            keys = mapOf(AiProvider.DEEPSEEK to " k1 ", AiProvider.GROQ to "  "),
            models = mapOf(AiProvider.DEEPSEEK to "deepseek-flash", AiProvider.GEMINI to "m"),
        ).normalized()
        assertEquals(mapOf(AiProvider.DEEPSEEK to "k1"), c.keys)
        assertEquals(mapOf(AiProvider.GEMINI to "m"), c.models)
        assertEquals(c, aiConfigFromJson(c.toJson()))
        assertFalse("k1" in c.toString())
        // File lưu từ trước khi có mức độ tóm tắt vẫn đọc được.
        assertEquals(SummaryLevel.NORMAL, aiConfigFromJson("""{"provider":"GROQ"}""").level)
    }

    @Test
    fun chuaCoKeyThiDungBanMienPhi() {
        assertEquals(AiProvider.KILO, AiConfig().provider)
        // Chọn bên cần key mà để trống, hoặc file cũ lưu như vậy.
        assertEquals(AiProvider.KILO, AiConfig(AiProvider.GEMINI, keys = mapOf(AiProvider.GEMINI to " ")).normalized().provider)
        assertEquals(AiProvider.KILO, aiConfigFromJson("""{"provider":"GEMINI","keys":{}}""").provider)
        // Đã có key thì giữ nguyên lựa chọn, và chọn bản miễn phí không làm mất key.
        assertEquals(AiProvider.GROQ, aiConfigFromJson("""{"provider":"GROQ","keys":{"GROQ":"k"}}""").provider)
        val free = AiConfig(AiProvider.KILO, keys = mapOf(AiProvider.GROQ to "k")).normalized()
        assertEquals(AiProvider.KILO, free.provider)
        assertEquals(mapOf(AiProvider.GROQ to "k"), free.keys)
        assertEquals(null, free.key)
    }

    @Test
    fun thanYeuCau() {
        val b = JSONObject(chatBody(AiProvider.DEEPSEEK, "deepseek-flash", "s", "u \"x\""))
        assertEquals("disabled", b.getJSONObject("thinking").getString("type"))
        assertEquals("u \"x\"", b.getJSONArray("messages").getJSONObject(1).getString("content"))
        assertFalse(JSONObject(chatBody(AiProvider.GEMINI, "m", "s", "u")).has("thinking"))
    }

    private fun reply(code: Int, body: String) = parseReply(AiProvider.GROQ, parseBody(AiProvider.GROQ, "m", code, body))

    @Test
    fun docDanhSachModel() {
        fun models(vararg items: String) = parseModels(JSONObject("""{"data":[${items.joinToString(",")}]}"""))
        assertEquals(
            listOf("gemini-3.5-flash-lite"),
            models("""{"id":"models/gemini-3.5-flash-lite"}""", """{"id":"models/gemini-embedding-2"}""", """{"id":"models/gemini-3.8-flash-tts"}"""),
        )
        // OpenRouter: miễn phí lên đầu, bỏ model tạo ảnh theo khai báo chứ không theo tên.
        fun router(id: String, out: String) = """{"id":"$id","architecture":{"output_modalities":[$out]}}"""
        assertEquals(
            listOf("z/b:free", "a/live"),
            models(router("a/live", "\"text\""), router("z/b:free", "\"text\""), router("a/c", "\"text\",\"image\"")),
        )
        assertEquals(listOf("x"), models("""{"id":"x","active":true}""", """{"id":"y","active":false}"""))
    }

    @Test
    fun docCauTraLoi() {
        fun answer(content: String) = """{"choices":[{"message":{"content":$content}}]}"""
        assertEquals("ok", reply(200, answer("\"<think>a\\nb</think>\\n ok \"")))
        assertThrows(AiException::class.java) { reply(200, answer("null")) }
        assertThrows(AiException::class.java) { reply(200, "<html>") }
    }

    /** Nội dung lỗi lấy từ phản hồi thật của từng bên khi gửi key sai. */
    @Test
    fun baoLoi() {
        fun error(p: AiProvider, code: Int, body: String) =
            assertThrows(AiException::class.java) { parseBody(p, "m", code, body) }.message!!
        assertEquals(
            "API key của Gemini không đúng hoặc đã bị thu hồi.",
            error(AiProvider.GEMINI, 400, """[{"error":{"code":400,"message":"Please pass a valid API key"}}]"""),
        )
        assertEquals(
            "API key của DeepSeek không đúng hoặc đã bị thu hồi.",
            error(AiProvider.DEEPSEEK, 401, """{"error":{"message":"Your api key: ****alid is invalid"}}"""),
        )
        assertTrue("hết hạn mức" in error(AiProvider.OPENROUTER, 200, """{"error":{"message":"x","code":429}}"""))
        assertTrue("không đủ tiền" in error(AiProvider.DEEPSEEK, 402, ""))
        assertTrue("quá tải" in error(AiProvider.GROQ, 503, "<html>"))
        // Bản miễn phí: không nói về key hay tài khoản mà người dùng không có, luôn chỉ cách dùng key của mình.
        val limited = error(AiProvider.KILO, 429, """{"error":{"code":"PROMOTION_MODEL_LIMIT_REACHED","message":"x"}}""")
        assertTrue(limited, "hết lượt" in limited && "API key của bạn" in limited)
        val busy = error(AiProvider.KILO, 503, """{"error":"No free models are currently available","message":"x"}""")
        assertTrue(busy, "quá tải" in busy)
        assertFalse("không đúng" in error(AiProvider.KILO, 401, ""))
    }

    @Test
    fun veMarkdown() {
        assertEquals("Ý chính\n• một hai\n  • ba", formatSummary("## Ý **chính**\n- một **hai**\n  * ba\n").text)
    }
}
