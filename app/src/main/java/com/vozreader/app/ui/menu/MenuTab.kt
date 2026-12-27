package com.vozreader.app.ui.menu

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import com.vozreader.app.BuildConfig
import com.vozreader.app.VozApp
import com.vozreader.app.data.local.FeedStyle
import com.vozreader.app.data.local.PagingMode
import com.vozreader.app.data.local.ReadingFont
import com.vozreader.app.data.local.ThemeMode
import com.vozreader.app.data.net.VOZ_BASE
import com.vozreader.app.data.net.VozClient
import com.vozreader.app.data.repo.FeedKind
import com.vozreader.app.data.update.UpdateState
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.ConnectedButtons
import com.vozreader.app.ui.components.GroupGap
import com.vozreader.app.ui.components.GroupItem
import com.vozreader.app.ui.components.GroupLabel
import com.vozreader.app.ui.components.ScreenMargin
import com.vozreader.app.ui.components.groupColors
import com.vozreader.app.ui.components.groupShape
import com.vozreader.app.ui.theme.card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Danh sách đang mở để sửa. */
private enum class MenuDialog { FOLLOWED_WORDS, FOLLOWED_USERS, BLOCKED_WORDS, HIDDEN_USERS, HIDDEN_FORUMS }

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
    val repo = VozApp.instance.repository
    val hiddenUsers by remember(repo) { repo.hiddenUsers() }.collectAsStateWithLifecycle(emptyList())
    val blockedWords by remember(repo) { repo.blockedWords() }.collectAsStateWithLifecycle(emptyList())
    val hiddenForums by remember(repo) { repo.hiddenForums() }.collectAsStateWithLifecycle(emptyList())
    val followedUsers by remember(repo) { repo.followedUsers() }.collectAsStateWithLifecycle(emptyList())
    val followedWords by remember(repo) { repo.followedWords() }.collectAsStateWithLifecycle(emptyList())
    var dialog by rememberSaveable { mutableStateOf<MenuDialog?>(null) }
    val startFeed by settings.startFeed.flow.collectAsStateWithLifecycle()
    val feedStyle by settings.feedStyle.flow.collectAsStateWithLifecycle()
    val aiConfig by VozApp.instance.aiSettings.flow.collectAsStateWithLifecycle()
    var showAi by rememberSaveable { mutableStateOf(false) }
    val updater = VozApp.instance.updater
    val updateState by updater.state.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = ScreenMargin, end = ScreenMargin, bottom = 16.dp),
    ) {
        GroupLabel("Giao diện")
        Group {
            ThemeMode.entries.forEachIndexed { i, mode ->
                SegmentedListItem(
                    selected = theme == mode,
                    onClick = { settings.setTheme(mode) },
                    shapes = ListItemDefaults.segmentedShapes(i, ThemeMode.entries.size),
                    colors = groupColors(),
                    leadingContent = { RadioButton(selected = theme == mode, onClick = null) },
                ) { Text(mode.label) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Group {
            SwitchRow(
                0, 2,
                "Màu theo hình nền",
                if (theme == ThemeMode.SEPIA) "Không áp dụng cho Sepia" else "Tắt thì dùng màu xanh của app",
                dynamicColor,
            ) { settings.dynamicColor.set(it) }
            SwitchRow(
                1, 2,
                "Nền đen tuyệt đối (AMOLED)",
                "Áp dụng khi đang ở chế độ tối, đỡ tốn pin",
                amoled,
            ) { settings.amoled.set(it) }
        }

        GroupLabel("Bảng tin")
        Group {
            Panel(0, 2) {
                Text("Mở app vào mục", style = MaterialTheme.typography.bodyLarge)
                ConnectedButtons(
                    options = FeedKind.entries,
                    selected = startFeed,
                    label = { it.label },
                    onSelect = { settings.startFeed.set(it) },
                    modifier = Modifier.padding(vertical = 8.dp).horizontalScroll(rememberScrollState()),
                    container = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                Text(
                    if (startFeed == FeedKind.PINNED) "Gom thread của các box đã ghim. Áp dụng từ lần mở app sau"
                    else "Áp dụng từ lần mở app sau",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Panel(1, 2) {
                Text("Kiểu hiện thread", style = MaterialTheme.typography.bodyLarge)
                ConnectedButtons(
                    options = FeedStyle.entries,
                    selected = feedStyle,
                    label = { it.label },
                    onSelect = { settings.feedStyle.set(it) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    fill = true,
                    container = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                Text(
                    feedStyle.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        GroupLabel("Đọc bài")
        Group {
            Panel(0, 5) {
                SliderRow("Cỡ chữ", "${(textScale * 100).roundToInt()}%", textScale, 0.8f..1.5f, 13) {
                    settings.setTextScale((it * 20).roundToInt() / 20f)
                }
            }
            Panel(1, 5) {
                SliderRow("Giãn dòng", "%.1f".format(lineSpacing), lineSpacing, 1.2f..2.0f, 7) {
                    settings.lineSpacing.set((it * 10).roundToInt() / 10f)
                }
            }
            Panel(2, 5) {
                SliderRow("Lề hai bên", "${margin.roundToInt()} dp", margin, 4f..32f, 13) {
                    settings.margin.set(((it / 2).roundToInt() * 2).toFloat())
                }
            }
            Panel(3, 5) {
                Text("Font", style = MaterialTheme.typography.bodyLarge)
                ConnectedButtons(
                    options = ReadingFont.entries,
                    selected = font,
                    label = { it.label },
                    onSelect = { settings.readingFont.set(it) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    fill = true,
                    container = MaterialTheme.colorScheme.surfaceContainerHighest,
                    fontFamily = { if (it == ReadingFont.SERIF) FontFamily.Serif else null },
                )
            }
            // Đoạn văn mẫu vẽ đúng như trong bài viết: lề tính từ mép card.
            val sampleSize = 15.sp * textScale
            Surface(color = MaterialTheme.colorScheme.card, shape = groupShape(4, 5)) {
                Text(
                    "Chữ mẫu trong bài viết. Đoạn này dài hơn một dòng để thấy rõ khoảng cách giữa các dòng " +
                        "và lề hai bên khi đọc.",
                    fontSize = sampleSize,
                    lineHeight = sampleSize * lineSpacing,
                    fontFamily = if (font == ReadingFont.SERIF) FontFamily.Serif else FontFamily.Default,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = margin.dp, vertical = 16.dp),
                )
            }
        }

        GroupLabel("Khi đọc")
        // Vuốt chuyển trang chỉ có ở chế độ phân trang; cuộn liên tục thì vuốt ngang không làm gì.
        val paged = pagingMode == PagingMode.PAGES
        val count = if (paged) 4 else 3
        Group {
            Panel(0, count) {
                Text("Kiểu đọc thread", style = MaterialTheme.typography.bodyLarge)
                ConnectedButtons(
                    options = PagingMode.entries,
                    selected = pagingMode,
                    label = { it.label },
                    onSelect = { settings.pagingMode.set(it) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    fill = true,
                    container = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                Text(
                    pagingMode.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (paged) {
                SwitchRow(
                    1, count,
                    "Vuốt ngang để chuyển trang",
                    "Vuốt trái sang trang sau, vuốt phải về trang trước",
                    swipePages,
                ) { settings.swipePages.set(it) }
            }
            SwitchRow(count - 2, count, "Giữ màn hình sáng khi đọc", null, keepScreenOn) {
                settings.keepScreenOn.set(it)
            }
            SwitchRow(
                count - 1, count,
                "Tiết kiệm dữ liệu",
                "Khi dùng 4G/5G: ảnh trong bài chỉ tải khi chạm, bảng tin không tải ảnh xem trước",
                dataSaver,
            ) { settings.dataSaver.set(it) }
        }

        GroupLabel("Đang theo dõi")
        Group {
            GroupItem(
                0, 2,
                onClick = { dialog = MenuDialog.FOLLOWED_WORDS },
                leading = { Icon(Icons.Outlined.StarBorder, null) },
                supporting = { Text(if (followedWords.isEmpty()) "Chưa có từ nào" else "${followedWords.size} từ khoá") },
            ) { Text("Từ khoá quan tâm") }
            GroupItem(
                1, 2,
                onClick = { dialog = MenuDialog.FOLLOWED_USERS },
                leading = { Icon(Icons.Outlined.PersonAdd, null) },
                supporting = { Text(if (followedUsers.isEmpty()) "Chưa theo dõi ai" else "${followedUsers.size} người") },
            ) { Text("Người đang theo dõi") }
        }

        GroupLabel("Bộ lọc")
        Group {
            GroupItem(
                0, 3,
                onClick = { dialog = MenuDialog.BLOCKED_WORDS },
                leading = { Icon(Icons.Outlined.FilterList, null) },
                supporting = { Text(if (blockedWords.isEmpty()) "Chưa chặn từ nào" else "${blockedWords.size} từ khoá") },
            ) { Text("Từ khoá đã chặn") }
            GroupItem(
                1, 3,
                onClick = { dialog = MenuDialog.HIDDEN_USERS },
                leading = { Icon(Icons.Outlined.VisibilityOff, null) },
                supporting = { Text(if (hiddenUsers.isEmpty()) "Chưa ẩn ai" else "${hiddenUsers.size} người") },
            ) { Text("Người dùng đã ẩn") }
            GroupItem(
                2, 3,
                onClick = { dialog = MenuDialog.HIDDEN_FORUMS },
                leading = { Icon(Icons.Outlined.Groups, null) },
                supporting = { Text(if (hiddenForums.isEmpty()) "Chưa ẩn box nào" else "${hiddenForums.size} box") },
            ) { Text("Box đã ẩn khỏi Bảng tin") }
        }

        GroupLabel("Tóm tắt thread bằng AI")
        Group {
            GroupItem(
                0, 1,
                onClick = { showAi = true },
                leading = { Icon(Icons.Outlined.AutoAwesome, null) },
                supporting = {
                    Text(
                        if (aiConfig.key == null) "${aiConfig.provider.label} · ${aiConfig.level.label}"
                        else "${aiConfig.provider.label} · ${aiConfig.model} · ${aiConfig.level.label}",
                    )
                },
            ) { Text("Nhà cung cấp, API key, mức độ tóm tắt") }
        }

        GroupLabel("Khác")
        Group {
            GroupItem(
                0, 3,
                onClick = { updater.check(manual = true) },
                leading = { Icon(Icons.Outlined.SystemUpdate, null) },
                supporting = { Text("Đang dùng bản ${BuildConfig.VERSION_NAME}") },
            ) {
                Text(if (updateState == UpdateState.Checking) "Đang kiểm tra cập nhật…" else "Kiểm tra cập nhật")
            }
            GroupItem(
                1, 3,
                onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            SingletonImageLoader.get(context).let { loader ->
                                loader.memoryCache?.clear()
                                loader.diskCache?.clear()
                            }
                            VozClient.http.cache?.evictAll()
                            VozApp.instance.repository.clearThreadPages()
                        }
                        VozClient.clearCookies()
                        Toast.makeText(context, "Đã xoá bộ nhớ đệm và cookie", Toast.LENGTH_SHORT).show()
                    }
                },
                leading = { Icon(Icons.Outlined.CleaningServices, null) },
            ) { Text("Xoá bộ nhớ đệm") }
            GroupItem(
                2, 3,
                onClick = { navigator.openExternal(VOZ_BASE) },
                leading = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null) },
            ) { Text("Mở voz.vn trên trình duyệt") }
        }

        Text(
            "Ứng dụng đọc không chính thức ở chế độ khách, lấy nội dung công khai từ voz.vn. " +
                "Mọi nội dung thuộc về voz.vn và người viết.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }

    if (showAi) AiSettingsDialog(onDismiss = { showAi = false })
    val close = { dialog = null }
    when (dialog) {
        MenuDialog.FOLLOWED_WORDS -> WordsDialog(
            title = "Từ khoá quan tâm",
            description = "Thread có từ này trong tiêu đề được gắn nhãn ở bảng tin và box. Khớp nguyên từ, phân biệt dấu.",
            removeLabel = "Bỏ",
            words = followedWords,
            onAdd = repo::followWord,
            onRemove = repo::unfollowWord,
            onDismiss = close,
        )
        MenuDialog.BLOCKED_WORDS -> WordsDialog(
            title = "Từ khoá đã chặn",
            description = "Thread có từ này trong tiêu đề sẽ không hiện ở bảng tin và box. Khớp nguyên từ, phân biệt dấu.",
            removeLabel = "Bỏ chặn",
            words = blockedWords,
            onAdd = repo::blockWord,
            onRemove = repo::unblockWord,
            onDismiss = close,
        )
        MenuDialog.FOLLOWED_USERS -> NamesDialog(
            title = "Người đang theo dõi",
            names = followedUsers.map { it to it },
            emptyText = "Chưa theo dõi ai. Nhấn giữ một thread hoặc bài viết rồi chọn \"Theo dõi…\". " +
                "Thread họ lập và bài họ viết sẽ được gắn nhãn.",
            removeLabel = "Bỏ",
            onRemove = repo::unfollowUser,
            onDismiss = close,
        )
        MenuDialog.HIDDEN_USERS -> NamesDialog(
            title = "Người dùng đã ẩn",
            names = hiddenUsers.map { it to it },
            emptyText = "Chưa ẩn ai. Nhấn giữ một thread hoặc bài viết rồi chọn \"Ẩn bài của…\" để ẩn. " +
                "Thread họ lập cũng không hiện ở bảng tin và box.",
            removeLabel = "Bỏ ẩn",
            onRemove = repo::unhideUser,
            onDismiss = close,
        )
        MenuDialog.HIDDEN_FORUMS -> NamesDialog(
            title = "Box đã ẩn khỏi Bảng tin",
            names = hiddenForums.map { it.id to it.title },
            emptyText = "Chưa ẩn box nào. Nhấn giữ một thread ở Bảng tin rồi chọn \"Ẩn box…\" để ẩn. " +
                "Box đã ẩn vẫn mở được trong tab Box.",
            removeLabel = "Bỏ ẩn",
            onRemove = repo::unhideForum,
            onDismiss = close,
        )
        null -> Unit
    }
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) { content() }
}

/** Ô không bấm được trong nhóm, chứa thanh trượt hoặc nhóm nút. */
@Composable
private fun Panel(index: Int, count: Int, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.card, shape = groupShape(index, count)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), content = content)
    }
}

@Composable
private fun SwitchRow(
    index: Int,
    count: Int,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    // Dùng bản bấm thường (không phải checked) để dòng đang bật không bị đổi màu nền.
    GroupItem(
        index = index,
        count = count,
        onClick = { onChange(!checked) },
        modifier = Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                thumbContent = {
                    Icon(
                        if (checked) Icons.Filled.Check else Icons.Filled.Close,
                        null,
                        Modifier.size(SwitchDefaults.IconSize),
                    )
                },
            )
        },
        supporting = subtitle?.let { { Text(it) } },
    ) { Text(title) }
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
    Row {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Slider(value = current, onValueChange = onChange, valueRange = range, steps = steps)
}
