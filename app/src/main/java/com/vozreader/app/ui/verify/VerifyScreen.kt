package com.vozreader.app.ui.verify

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vozreader.app.data.net.VozClient
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.VerificationBus

/**
 * Mở trang bị Cloudflare chặn trong WebView để trình duyệt tự giải thử thách.
 * Trước khi mở thì chép cookie của OkHttp sang WebView, xong thì chép cookie (cf_clearance) ngược về.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VerifyScreen(url: String) {
    val navigator = LocalNavigator.current
    var loading by remember { mutableStateOf(true) }
    var done by remember { mutableStateOf(false) }

    fun finish() {
        if (done) return
        done = true
        // Phải có cookie mới trước khi các màn đang lỗi tự tải lại.
        VozClient.copyCookiesFromWebView()
        VerificationBus.notifyPassed()
        navigator.back()
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Xác minh trình duyệt") },
                    navigationIcon = {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = navigator::back) { Icon(Icons.Filled.Close, "Đóng") }
                    },
                    actions = { TextButton(shapes = ButtonDefaults.shapes(), onClick = { finish() }) { Text("Xong") } },
                )
                if (loading) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            var webView by remember { mutableStateOf<WebView?>(null) }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.userAgentString = VozClient.userAgent
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                loading = true
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                                val title = view.title.orEmpty()
                                val stillChallenge = title.contains("Just a moment", true) ||
                                    title.contains("Attention Required", true) ||
                                    title.isBlank()
                                // Trang thật của voz đã hiện ra: thử thách đã qua.
                                if (!stillChallenge && VozClient.isVozUrl(url.orEmpty())) {
                                    view.postDelayed({ finish() }, 600)
                                }
                            }
                        }
                        VozClient.copyCookiesToWebView()
                        loadUrl(url)
                        webView = this
                    }
                },
            )
            DisposableEffect(Unit) {
                onDispose {
                    // Đóng sớm bằng tay thì có thể đã qua thử thách rồi, cookie vẫn dùng được.
                    if (!done) VozClient.copyCookiesFromWebView()
                    webView?.destroy()
                }
            }
            if (loading) {
                Text(
                    "Đang chờ Cloudflare kiểm tra… Nếu có ô xác nhận, hãy bấm vào đó.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}
