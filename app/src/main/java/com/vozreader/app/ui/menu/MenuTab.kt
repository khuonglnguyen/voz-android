package com.vozreader.app.ui.menu

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import com.vozreader.app.data.local.PagingMode
import com.vozreader.app.data.local.ReadingFont
import kotlin.math.roundToInt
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
    val amoled by settings.amoled.flow.collectAsStateWithLifecycle()
    val dynamicColor by settings.dynamicColor.flow.collectAsStateWithLifecycle()
    val lineSpacing by settings.lineSpacing.flow.collectAsStateWithLifecycle()
    val font by settings.readingFont.flow.collectAsStateWithLifecycle()
    val margin by settings.margin.flow.collectAsStateWithLifecycle()
    val pagingMode by settings.pagingMode.flow.collectAsStateWithLifecycle()
    val swipePages by settings.swipePages.flow.collectAsStateWithLifecycle()
    val keepScreenOn by settings.keepScreenOn.flow.collectAsStateWithLifecycle()
    val dataSaver by settings.dataSaver.flow.collectAsStateWithLifecycle()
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
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                "Nền đen tuyệt đối (AMOLED)",
                "Áp dụng khi đang ở chế độ tối, đỡ tốn pin",
                amoled,
            ) { settings.amoled.set(it) }
            if (Build.VERSION.SDK_INT >= 31) {
                SwitchRow(
                    "Màu theo hình nền (Material You)",
                    if (theme == ThemeMode.SEPIA) "Không áp dụng cho Sepia" else null,
                    dynamicColor,
                ) { settings.dynamicColor.set(it) }
            }
        }

        SectionTitle(Icons.Outlined.TextFields, "Đọc bài")
        MenuCard {
            SliderRow("Cỡ chữ", "${(textScale * 100).roundToInt()}%", textScale, 0.8f..1.5f, 13) {
                settings.setTextScale((it * 20).roundToInt() / 20f)
            }
            SliderRow("Giãn dòng", "%.1f".format(lineSpacing), lineSpacing, 1.2f..2.0f, 7) {
                settings.lineSpacing.set((it * 10).roundToInt() / 10f)
            }
            SliderRow("Lề hai bên", "${margin.roundToInt()} dp", margin, 4f..32f, 13) {
                settings.margin.set(((it / 2).roundToInt() * 2).toFloat())
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Font", modifier = Modifier.weight(1f))
                SingleChoiceSegmentedButtonRow {
                    ReadingFont.entries.forEachIndexed { i, f ->
                        SegmentedButton(
                            selected = font == f,
                            onClick = { settings.readingFont.set(f) },
                            shape = SegmentedButtonDefaults.itemShape(i, ReadingFont.entries.size),
                        ) {
                            Text(f.label, fontFamily = if (f == ReadingFont.SERIF) FontFamily.Serif else FontFamily.Default)
                        }
                    }
                }
            }
            // Đoạn văn mẫu vẽ đúng như trong bài viết.
            val sampleSize = 15.sp * textScale
            Text(
                "Chữ mẫu trong bài viết. Đoạn này dài hơn một dòng để thấy rõ khoảng cách giữa các dòng " +
                    "và lề hai bên khi đọc.",
                fontSize = sampleSize,
                lineHeight = sampleSize * lineSpacing,
                fontFamily = if (font == ReadingFont.SERIF) FontFamily.Serif else FontFamily.Default,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(vertical = 8.dp)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = margin.dp, vertical = 12.dp),
            )
        }

        SectionTitle(Icons.Outlined.TouchApp, "Khi đọc")
        MenuCard {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Kiểu đọc thread")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    PagingMode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = pagingMode == m,
                            onClick = { settings.pagingMode.set(m) },
                            shape = SegmentedButtonDefaults.itemShape(i, PagingMode.entries.size),
                        ) { Text(m.label) }
                    }
                }
                Text(
                    pagingMode.description,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            // Vuốt chuyển trang chỉ có ở chế độ phân trang; cuộn liên tục thì vuốt ngang không làm gì.
            if (pagingMode == PagingMode.PAGES) {
                SwitchRow(
                    "Vuốt ngang để chuyển trang",
                    "Vuốt trái sang trang sau, vuốt phải về trang trước",
                    swipePages,
                ) { settings.swipePages.set(it) }
            }
            SwitchRow("Giữ màn hình sáng khi đọc", null, keepScreenOn) { settings.keepScreenOn.set(it) }
            SwitchRow(
                "Tiết kiệm dữ liệu",
                "Khi dùng 4G/5G: ảnh trong bài chỉ tải khi chạm, bảng tin không tải ảnh xem trước",
                dataSaver,
            ) { settings.dataSaver.set(it) }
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
                        VozApp.instance.repository.clearThreadPages()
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
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: String,
    current: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
        Row {
            Text(title, modifier = Modifier.weight(1f))
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = current, onValueChange = onChange, valueRange = range, steps = steps)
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
