package com.vozreader.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vozreader.app.ui.VozNavHost
import com.vozreader.app.ui.theme.VozTheme
import com.vozreader.app.ui.update.UpdateDialog

class MainActivity : ComponentActivity() {

    /** Link voz.vn mở từ app khác (nếu người dùng chọn mở bằng app này). */
    private val pendingLink = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) pendingLink.value = intent?.dataString
        val settings = VozApp.instance.settings
        // Bản debug ký khoá khác nên không cài đè được bản release: chỉ tự kiểm tra ở bản release.
        if (savedInstanceState == null && !BuildConfig.DEBUG) VozApp.instance.updater.check(manual = false)
        setContent {
            val theme by settings.theme.collectAsStateWithLifecycle()
            VozTheme(theme) {
                VozNavHost(
                    pendingLink = pendingLink.value,
                    onLinkConsumed = { pendingLink.value = null },
                )
                UpdateDialog()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let { pendingLink.value = it }
    }
}
