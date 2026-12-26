package com.vozreader.app.data.net

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieStoreTest {

    private val voz = "https://voz.vn/t/a.1/".toHttpUrl()
    private val data = "https://data.voz.vn/avatars/1.jpg".toHttpUrl()
    private val other = "https://i.imgur.com/1.jpg".toHttpUrl()

    private var time = 1_800_000_000_000L
    private var file: List<String>? = null
    private var saves = 0
    private var legacy: String? = null
    private var legacyReads = 0

    /** Mỗi lần gọi là một lần mở app, dùng chung [file]. */
    private fun open() = CookieStore(
        load = { file },
        save = { file = it; saves++ },
        legacy = { legacyReads++; legacy },
        now = { time },
    )

    private fun CookieStore.receive(url: okhttp3.HttpUrl, vararg headers: String) =
        saveFromResponse(url, headers.map { Cookie.parse(url, it)!! })

    private fun CookieStore.sent(url: okhttp3.HttpUrl) = loadForRequest(url).associate { it.name to it.value }

    @Test
    fun `cookie voz con nguyen sau khi mo lai app`() {
        open().receive(voz, "xf_csrf=abc; path=/; secure", "xf_user=1; domain=voz.vn; path=/; max-age=999999999")
        val again = open()
        assertEquals(mapOf("xf_csrf" to "abc", "xf_user" to "1"), again.sent(voz))
        // Cookie không khai báo domain chỉ gửi cho đúng host đã đặt.
        assertEquals(mapOf("xf_user" to "1"), again.sent(data))
        assertTrue(again.sent(other).isEmpty())
    }

    @Test
    fun `cookie host khac chi giu trong RAM`() {
        val s = open()
        s.sent(other)
        val before = saves
        s.receive(other, "id=1; path=/")
        assertEquals(mapOf("id" to "1"), s.sent(other))
        assertEquals(before, saves)
        assertTrue(open().sent(other).isEmpty())
    }

    @Test
    fun `khong ghi lai khi cookie khong doi`() {
        val s = open()
        s.receive(voz, "xf_csrf=abc; path=/")
        val before = saves
        s.receive(voz, "xf_csrf=abc; path=/")
        assertEquals(before, saves)
        s.receive(voz, "xf_csrf=def; path=/")
        assertEquals(before + 1, saves)
    }

    @Test
    fun `het han hoac bi may chu xoa thi khong gui nua`() {
        val s = open()
        val expires = Cookie.Builder().name("a").value("1").domain("voz.vn").expiresAt(time + 1000).build()
        s.saveFromResponse(voz, listOf(expires))
        s.receive(voz, "b=2; path=/")
        assertEquals(setOf("a", "b"), s.sent(voz).keys)
        time += 2000
        assertEquals(setOf("b"), s.sent(voz).keys)
        s.receive(voz, "b=; path=/; max-age=0")
        assertTrue(s.sent(voz).isEmpty())
    }

    @Test
    fun `lay cookie tu WebView thay ban cu, khong gui trung`() {
        val s = open()
        s.receive(voz, "xf_csrf=cu; path=/; secure", "cf_clearance=cu; domain=voz.vn; path=/; secure; max-age=999999999")
        s.importFromBrowser("xf_csrf=moi; cf_clearance=a=b.c")
        assertEquals(2, s.loadForRequest(voz).size)
        assertEquals(mapOf("xf_csrf" to "moi", "cf_clearance" to "a=b.c"), s.sent(voz))
        // cf_clearance dùng cho cả tên miền con, và còn sau khi mở lại app.
        assertEquals(mapOf("cf_clearance" to "a=b.c"), open().sent(data))
    }

    @Test
    fun `WebView khong co cookie thi giu nguyen`() {
        val s = open()
        s.receive(voz, "xf_csrf=abc; path=/")
        s.importFromBrowser(null)
        s.importFromBrowser("")
        assertEquals(mapOf("xf_csrf" to "abc"), s.sent(voz))
    }

    @Test
    fun `dua sang WebView thi bo cf_clearance va cookie host khac`() {
        val s = open()
        s.receive(voz, "xf_csrf=abc; path=/; secure", "cf_clearance=cu; path=/; domain=voz.vn")
        s.receive(other, "id=1; path=/")
        assertEquals(listOf("xf_csrf=abc"), s.forBrowser().map { it.substringBefore(';') })
    }

    @Test
    fun `len tu ban cu thi lay cookie WebView dung mot lan`() {
        legacy = "cf_clearance=x; xf_csrf=y"
        assertEquals(mapOf("cf_clearance" to "x", "xf_csrf" to "y"), open().sent(voz))
        val again = open()
        assertEquals(mapOf("cf_clearance" to "x", "xf_csrf" to "y"), again.sent(voz))
        // Xoá cookie rồi thì lần mở sau không được lấy lại từ WebView.
        again.clear()
        assertTrue(open().sent(voz).isEmpty())
        assertEquals(1, legacyReads)
    }
}
