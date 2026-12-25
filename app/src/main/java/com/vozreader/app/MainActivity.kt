package com.vozreader.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vozreader.app.data.local.ReadingFont
import com.vozreader.app.ui.VozNavHost
import com.vozreader.app.ui.theme.LocalDataSaver
import com.vozreader.app.ui.theme.LocalReadingStyle
import com.vozreader.app.ui.theme.ReadingStyle
import com.vozreader.app.ui.theme.VozTheme
import com.vozreader.app.ui.theme.isDark
import com.vozreader.app.ui.theme.page
import com.vozreader.app.ui.update.UpdateDialog

class MainActivity : ComponentActivity() {

    /** Link voz.vn mở từ app khác (nếu người dùng chọn mở bằng app này). */
    private val pendingLink = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) pendingLink.value = intent?.dataString
        val app = VozApp.instance
        val settings = app.settings
        // Bản debug ký khoá khác nên không cài đè được bản release: chỉ tự kiểm tra ở bản release.
        if (savedInstanceState == null && !BuildConfig.DEBUG) app.updater.check(manual = false)
        setContent {
            val theme by settings.theme.collectAsStateWithLifecycle()
            val amoled by settings.amoled.flow.collectAsStateWithLifecycle()
            val dynamicColor by settings.dynamicColor.flow.collectAsStateWithLifecycle()
            val lineSpacing by settings.lineSpacing.flow.collectAsStateWithLifecycle()
            val font by settings.readingFont.flow.collectAsStateWithLifecycle()
            val margin by settings.margin.flow.collectAsStateWithLifecycle()
            val dataSaver by settings.dataSaver.flow.collectAsStateWithLifecycle()
            val metered by app.network.metered.collectAsStateWithLifecycle()

            // Icon thanh trạng thái theo theme của app (có thể khác theme hệ thống, vd Sepia khi máy đang tối).
            val dark = theme.isDark()
            LaunchedEffect(dark) {
                // Scrim của thanh điều hướng giống mặc định của enableEdgeToEdge (chỉ thấy ở chế độ 3 nút).
                val lightScrim = Color.argb(0xe6, 0xff, 0xff, 0xff)
                val darkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                    else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(darkScrim)
                    else SystemBarStyle.light(lightScrim, darkScrim),
                )
            }

            val reading = remember(lineSpacing, font, margin) {
                ReadingStyle(lineSpacing, font == ReadingFont.SERIF, margin.dp)
            }
            VozTheme(theme, amoled, dynamicColor) {
                CompositionLocalProvider(
                    LocalReadingStyle provides reading,
                    LocalDataSaver provides (dataSaver && metered),
                ) {
                    // Nền chung phía sau các màn, thấy được lúc màn hình mờ dần khi chuyển.
                    Surface(color = MaterialTheme.colorScheme.page, modifier = Modifier.fillMaxSize()) {
                        VozNavHost(
                            pendingLink = pendingLink.value,
                            onLinkConsumed = { pendingLink.value = null },
                        )
                    }
                    UpdateDialog()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let { pendingLink.value = it }
    }
}
