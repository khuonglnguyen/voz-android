package com.vozreader.app.data.net

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Kho cookie của OkHttp. Tách khỏi `CookieManager` của WebView, vì chỉ cần đụng tới nó là cả Chromium bị nạp
 * vào app (tốn khoảng 40 MB RAM và hơn 20 luồng) dù người dùng không mở trang web nào.
 *
 * Hai bên chỉ chép cookie cho nhau quanh lúc xác minh Cloudflare: [forBrowser] trước khi mở WebView,
 * [importFromBrowser] sau khi xong.
 *
 * Chỉ cookie của voz được lưu lại qua các lần mở app; cookie của host khác (ảnh...) chỉ giữ trong RAM.
 *
 * [load]: đọc các dòng đã lưu, null nếu chưa lưu lần nào. [save]: ghi lại, gọi theo đúng thứ tự thay đổi.
 * [legacy]: cookie voz đang nằm trong WebView, chỉ đọc khi chưa lưu lần nào (vừa lên từ bản cũ), để người đã
 * xác minh Cloudflare không phải làm lại.
 */
class CookieStore(
    private val load: () -> List<String>?,
    private val save: (List<String>) -> Unit,
    private val legacy: () -> String?,
    private val now: () -> Long = System::currentTimeMillis,
) : CookieJar {

    // Chỉ đọc file ở request đầu tiên (luồng mạng), không làm chậm lúc mở app.
    private val cookies: LinkedHashMap<String, Cookie> by lazy {
        val map = LinkedHashMap<String, Cookie>()
        val saved = load()
        if (saved != null) {
            saved.mapNotNull(::decode).forEach { map[it.id] = it }
        } else {
            map.putBrowserCookies(legacy())
            save(map.encodeVoz())
        }
        map
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val t = now()
        return cookies.values.filter { it.expiresAt > t && it.matches(url) }
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) = change {
        val t = now()
        cookies.forEach { c ->
            // Máy chủ xoá cookie bằng cách đặt hạn dùng trong quá khứ.
            if (c.expiresAt > t) this[c.id] = c else remove(c.id)
        }
    }

    /**
     * Cookie voz để nạp vào WebView trước khi xác minh. Bỏ `cf_clearance`: phải xác minh tức là nó đã bị từ chối,
     * nạp vào chỉ làm WebView có hai bản cũ và mới.
     */
    @Synchronized
    fun forBrowser(): List<String> {
        val t = now()
        return cookies.values.filter { it.isVoz && it.expiresAt > t && it.name != CF_CLEARANCE }.map { it.toString() }
    }

    /** Lấy cookie voz từ WebView về. [header]: dạng "a=1; b=2" như `CookieManager.getCookie` trả về. */
    @Synchronized
    fun importFromBrowser(header: String?) = change { putBrowserCookies(header) }

    @Synchronized
    fun clear() = change { clear() }

    /** Sửa kho cookie, và chỉ ghi ra file khi cookie voz thật sự đổi. */
    private fun change(block: LinkedHashMap<String, Cookie>.() -> Unit) {
        val before = cookies.encodeVoz()
        cookies.block()
        val after = cookies.encodeVoz()
        if (after != before) save(after)
    }

    private fun LinkedHashMap<String, Cookie>.putBrowserCookies(header: String?) {
        header.orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }.forEach { pair ->
            // WebView chỉ cho biết tên và giá trị. Cookie của Cloudflare dùng cho cả tên miền con.
            val name = pair.substringBefore('=')
            val wide = name.startsWith("cf_") || name.startsWith("__cf")
            Cookie.parse(VOZ_URL, "$pair; path=/; secure" + if (wide) "; domain=$VOZ_HOST" else "")
                ?.let { this[it.id] = it }
        }
    }

    private fun Map<String, Cookie>.encodeVoz(): List<String> =
        values.filter { it.isVoz }.map { "${it.domain}$SEPARATOR$it" }

    /** Phải kèm host: cookie không khai báo domain chỉ dùng cho đúng host đã đặt ra nó. */
    private fun decode(line: String): Cookie? {
        val url = "https://${line.substringBefore(SEPARATOR)}/".toHttpUrlOrNull() ?: return null
        return Cookie.parse(url, line.substringAfter(SEPARATOR))
    }

    private val Cookie.id get() = "$domain|$path|$name"
    private val Cookie.isVoz get() = domain == VOZ_HOST || domain.endsWith(".$VOZ_HOST")

    private companion object {
        const val VOZ_HOST = "voz.vn"
        const val CF_CLEARANCE = "cf_clearance"
        const val SEPARATOR = '\t'
        val VOZ_URL = VOZ_BASE.toHttpUrl()
    }
}
