package com.vozreader.app.data.net

import android.content.Context
import android.os.Build
import android.util.AtomicFile
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.core.content.edit
import androidx.core.util.writeText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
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
 * Gọi ngay trên luồng hiện tại; coroutine bị huỷ (back, nhảy trang) thì ngắt luôn kết nối thay vì tải cho hết.
 * Không dùng `enqueue`: hàng đợi của OkHttp chung với Coil, trang sẽ phải chờ sau các ảnh đang tải.
 */
internal suspend fun <T> Call.executeCancellable(read: (Response) -> T): T =
    suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        cont.resumeWith(runCatching { execute().use(read) })
    }

object VozClient {
    lateinit var userAgent: String
        private set

    /** Dựng ở lần dùng đầu tiên (luồng mạng) chứ không phải lúc mở app, vì phải nạp cả bộ TLS. */
    val http: OkHttpClient by lazy { buildHttp() }

    private lateinit var cookies: CookieStore
    private lateinit var cacheDir: File

    fun init(context: Context) {
        userAgent = loadUserAgent(context)
        cookies = openCookies(context)
        cacheDir = context.cacheDir
    }

    private fun buildHttp() = OkHttpClient.Builder()
        .cookieJar(cookies)
        .cache(Cache(File(cacheDir, "http"), 100L * 1024 * 1024))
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

    /**
     * User-Agent của WebView: cookie Cloudflare gắn với User-Agent, nên OkHttp và WebView phải dùng cùng một UA.
     * Hỏi WebView thì phải nạp cả Chromium, nên nhớ lại và chỉ hỏi lần nữa khi WebView hoặc Android đổi bản.
     */
    private fun loadUserAgent(context: Context): String {
        val prefs = context.getSharedPreferences("user_agent", Context.MODE_PRIVATE)
        val source = runCatching { WebView.getCurrentWebViewPackage() }.getOrNull()
            ?.let { "${it.packageName}/${it.longVersionCode}/${Build.FINGERPRINT}" }
        if (source != null && prefs.getString("source", null) == source) {
            prefs.getString("value", null)?.let { return it }
        }
        val ua = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull()?.replace("; wv", "")
            ?: return "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
        if (source != null) prefs.edit { putString("source", source).putString("value", ua) }
        return ua
    }

    /** File nằm trong thư mục không sao lưu: cookie Cloudflare mang sang máy khác cũng không dùng được. */
    private fun openCookies(context: Context): CookieStore {
        val file = AtomicFile(File(context.noBackupFilesDir, "cookies"))
        // Một luồng ghi duy nhất, để lần ghi sau không bị lần ghi trước đè lên.
        val writer = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
        return CookieStore(
            load = { runCatching { file.readFully().decodeToString().lines() }.getOrNull() },
            save = { lines ->
                writer.launch { runCatching { file.writeText(lines.joinToString("\n")) } }
            },
            legacy = { runCatching { CookieManager.getInstance().getCookie(VOZ_BASE) }.getOrNull() },
        )
    }

    /** Gọi trước khi mở WebView xác minh: đưa cookie đang có sang WebView. */
    fun copyCookiesToWebView() {
        val manager = CookieManager.getInstance()
        cookies.forBrowser().forEach { manager.setCookie(VOZ_BASE, it) }
    }

    /** Gọi khi xác minh xong: lấy cookie (cf_clearance) từ WebView về cho OkHttp. */
    fun copyCookiesFromWebView() {
        val manager = CookieManager.getInstance()
        manager.flush()
        cookies.importFromBrowser(manager.getCookie(VOZ_BASE))
    }

    /** Xoá cookie ở cả OkHttp lẫn WebView. */
    fun clearCookies() {
        cookies.clear()
        CookieManager.getInstance().removeAllCookies(null)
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
        // Response đã đóng ở đây, chỉ còn đọc mã trả về, header và URL cuối.
        val (resp, body) = http.newCall(request).executeCancellable { it to it.body.string() }
        if (isChallenge(resp.code, body, resp.header("cf-mitigated"))) {
            throw CloudflareChallengeException(target)
        }
        val doc = Jsoup.parse(body, resp.request.url.toString())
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
