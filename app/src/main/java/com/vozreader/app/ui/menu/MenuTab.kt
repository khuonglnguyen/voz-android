package com.vozreader.app.ui.menu

import android.webkit.CookieManager
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import com.vozreader.app.BuildConfig
import com.vozreader.app.VozApp
import com.vozreader.app.data.local.ThemeMode
import com.vozreader.app.data.net.VOZ_BASE
import com.vozreader.app.data.net.VozClient
import com.vozreader.app.data.update.UpdateState
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.Avatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MenuTab() {
    val settings = VozApp.instance.settings
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme by settings.theme.collectAsStateWithLifecycle()
    val textScale by settings.textScale.collectAsStateWithLifecycle()
    val updater = VozApp.instance.updater
    val updateState by updater.state.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
    ) {
        Text("Menu", fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.padding(4.dp, 4.dp, 4.dp, 12.dp))

        MenuCard {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(null, "Khách", 44.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Khách", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Text(
                        "Chế độ chỉ xem, không cần đăng nhập",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SectionTitle(Icons.Outlined.DarkMode, "Giao diện")
        MenuCard {
            ThemeMode.entries.forEach { mode ->
                Row(
                    Modifier.fillMaxWidth().clickable { settings.setTheme(mode) }.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = theme == mode, onClick = { settings.setTheme(mode) })
                    Text(mode.label)
                }
            }
        }

        SectionTitle(Icons.Outlined.TextFields, "Cỡ chữ bài viết: ${(textScale * 100).toInt()}%")
        MenuCard {
            Slider(
                value = textScale,
                onValueChange = { settings.setTextScale((it * 20).toInt() / 20f) },
                valueRange = 0.8f..1.5f,
                steps = 13,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            Text(
                "Chữ mẫu trong bài viết",
                fontSize = 15.sp * textScale,
                modifier = Modifier.padding(start = 16.dp, bottom = 12.dp),
            )
        }

        SectionTitle(Icons.Outlined.Info, "Khác")
        MenuCard {
            MenuItem(
                Icons.Outlined.SystemUpdate,
                if (updateState == UpdateState.Checking) "Đang kiểm tra cập nhật…"
                else "Kiểm tra cập nhật (đang dùng ${BuildConfig.VERSION_NAME})",
            ) {
                updater.check(manual = true)
            }
            MenuItem(Icons.Outlined.CleaningServices, "Xoá bộ nhớ đệm") {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        SingletonImageLoader.get(context).let { loader ->
                            loader.memoryCache?.clear()
                            loader.diskCache?.clear()
                        }
                        VozClient.http.cache?.evictAll()
                    }
                    CookieManager.getInstance().removeAllCookies(null)
                    Toast.makeText(context, "Đã xoá bộ nhớ đệm và cookie", Toast.LENGTH_SHORT).show()
                }
            }
            MenuItem(Icons.AutoMirrored.Outlined.OpenInNew, "Mở voz.vn trên trình duyệt") {
                navigator.openExternal(VOZ_BASE)
            }
        }

        Text(
            "Voz Reader ${BuildConfig.VERSION_NAME}\n" +
                "Ứng dụng đọc không chính thức, lấy nội dung công khai từ voz.vn. " +
                "Mọi nội dung thuộc về voz.vn và người viết.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun MenuCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) { content() }
}

@Composable
private fun SectionTitle(icon: ImageVector, text: String) {
    Row(Modifier.padding(start = 4.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null)
        Spacer(Modifier.width(16.dp))
        Text(label, fontWeight = FontWeight.Medium)
    }
}
