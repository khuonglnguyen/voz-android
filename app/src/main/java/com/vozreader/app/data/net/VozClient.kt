package com.vozreader.app.data.net

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

const val VOZ_BASE = "https://voz.vn"

/** Cloudflare yêu cầu chạy JavaScript: phải mở WebView để người dùng vượt qua. */
class CloudflareChallengeException(val url: String) :
    IOException("Voz yêu cầu xác minh trình duyệt (Cloudflare)")

/** Lỗi do XenForo trả về (vd: "Bạn phải đăng nhập..."). */
class VozException(message: String) : IOException(message)

/**
 * Cookie dùng chung với WebView, để cookie `cf_clearance` lấy được trong WebView
 * cũng có hiệu lực cho các request OkHttp (và ngược lại).
 */
private class WebViewCookieJar : CookieJar {
    private val manager: CookieManager by lazy { CookieManager.getInstance() }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val target = url.toString()
        cookies.forEach { manager.setCookie(target, it.toString()) }
        manager.flush()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val raw = manager.getCookie(url.toString()) ?: return emptyList()
        return raw.split(';').mapNotNull { Cookie.parse(url, it.trim()) }
    }
}

object VozClient {
    lateinit var userAgent: String
        private set
    lateinit var http: OkHttpClient
        private set

    fun init(context: Context) {
        // Cookie Cloudflare gắn với User-Agent, nên OkHttp và WebView phải dùng cùng một UA.
        userAgent = runCatching { WebSettings.getDefaultUserAgent(context) }
            .getOrDefault(
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36",
            )
            .replace("; wv", "")

        http = OkHttpClient.Builder()
            .cookieJar(WebViewCookieJar())
            .cache(Cache(File(context.cacheDir, "http"), 100L * 1024 * 1024))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", userAgent)
                    .header("Accept-Language", "vi-VN,vi;q=0.9,en;q=0.8")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    fun absolute(url: String): String = when {
        url.startsWith("http://") || url.startsWith("https://") -> url
        url.startsWith("//") -> "https:$url"
        url.startsWith("/") -> VOZ_BASE + url
        else -> "$VOZ_BASE/$url"
    }

    /** Tải một trang voz và trả về Document; ném lỗi rõ ràng khi bị Cloudflare chặn. */
    suspend fun fetch(url: String): Document = withContext(Dispatchers.IO) {
        val target = absolute(url)
        val request = Request.Builder()
            .url(target)
            .header("Accept", "text/html,application/xhtml+xml")
            .build()
        http.newCall(request).execute().use { resp ->
            val body = resp.body.string()
            val finalUrl = resp.request.url.toString()
            if (isChallenge(resp.code, body, resp.header("cf-mitigated"))) {
                throw CloudflareChallengeException(target)
            }
            val doc = Jsoup.parse(body, finalUrl)
            if (!resp.isSuccessful) {
                throw VozException(errorMessage(doc) ?: "Lỗi máy chủ (${resp.code})")
            }
            // Trang lỗi của XenForo vẫn có thể trả về 200 với template "error".
            if (doc.selectFirst("html[data-template=error]") != null ||
                doc.selectFirst("html[data-template=login]") != null
            ) {
                throw VozException(errorMessage(doc) ?: "Không thể xem nội dung này khi chưa đăng nhập")
            }
            doc
        }
    }

    private fun isChallenge(code: Int, body: String, mitigated: String?): Boolean =
        mitigated == "challenge" ||
            ((code == 403 || code == 503) &&
                (body.contains("Just a moment", true) || body.contains("challenge-platform")))

    private fun errorMessage(doc: Document): String? =
        doc.selectFirst(".blockMessage")?.text()?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst(".p-body-pageContent .block-body")?.text()?.takeIf { it.isNotBlank() }

    fun isVozUrl(url: String): Boolean {
        val host = url.toHttpUrlOrNull()?.host ?: return url.startsWith("/")
        return host == "voz.vn" || host == "www.voz.vn"
    }
}
