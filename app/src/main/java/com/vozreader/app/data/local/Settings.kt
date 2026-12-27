package com.vozreader.app.data.local

import android.content.Context
import android.content.SharedPreferences
import com.vozreader.app.data.repo.FeedKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("Theo hệ thống"),
    LIGHT("Sáng"),
    DARK("Tối"),
    SEPIA("Sepia (giấy ngả vàng)"),
}

enum class ReadingFont(val label: String) {
    SANS("Không chân"),
    SERIF("Có chân"),
}

/** Cách đọc một thread nhiều trang. */
enum class PagingMode(val label: String, val description: String) {
    SCROLL("Cuộn liên tục", "Cuộn tới cuối trang là tự tải và nối trang sau, không cần chuyển trang"),
    PAGES("Phân trang", "Đọc từng trang một, bấm hoặc vuốt ngang để chuyển trang"),
}

/** Cách hiện thread ở bảng tin và box. */
enum class FeedStyle(val label: String, val description: String) {
    CARDS("Thẻ lớn", "Có ảnh, đoạn xem trước và nút lưu, chia sẻ"),
    COMPACT("Gọn", "Chỉ tiêu đề và số liệu, thấy nhiều thread hơn; nhấn giữ để lưu hoặc chia sẻ"),
}

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Một tuỳ chọn lưu trong SharedPreferences, đọc qua [flow], ghi bằng [set]. */
    inner class Pref<T>(
        private val key: String,
        default: T,
        read: SharedPreferences.(String) -> T?,
        private val write: SharedPreferences.Editor.(String, T) -> Unit,
    ) {
        private val state = MutableStateFlow(runCatching { prefs.read(key) }.getOrNull() ?: default)
        val flow: StateFlow<T> = state.asStateFlow()
        val value: T get() = state.value

        fun set(v: T) {
            prefs.edit().apply { write(key, v) }.apply()
            state.value = v
        }
    }

    private fun bool(key: String, default: Boolean) = Pref(
        key, default,
        { if (contains(it)) getBoolean(it, default) else null },
        { k, v -> putBoolean(k, v) },
    )

    private fun float(key: String, default: Float) = Pref(
        key, default,
        { if (contains(it)) getFloat(it, default) else null },
        { k, v -> putFloat(k, v) },
    )

    private inline fun <reified E : Enum<E>> enum(key: String, default: E) = Pref(
        key, default,
        { getString(it, null)?.let { name -> enumValueOf<E>(name) } },
        { k, v -> putString(k, v.name) },
    )

    // ---------- Giao diện ----------

    private val themePref = enum(KEY_THEME, ThemeMode.SYSTEM)
    val theme: StateFlow<ThemeMode> = themePref.flow
    fun setTheme(mode: ThemeMode) = themePref.set(mode)

    /** Nền đen tuyệt đối khi ở chế độ tối (đỡ tốn pin trên màn AMOLED). */
    val amoled = bool("amoled", false)

    /** Màu lấy theo hình nền (Material You). Tắt thì dùng bảng màu xanh của app. */
    val dynamicColor = bool("dynamic_color", true)

    // ---------- Bảng tin ----------

    /** Mục của Bảng tin hiện ra khi mở app. */
    val startFeed = enum("start_feed", FeedKind.HOT)
    val feedStyle = enum("feed_style", FeedStyle.CARDS)

    // ---------- Đọc bài ----------

    private val textScalePref = float(KEY_TEXT_SCALE, 1f)
    /** Cỡ chữ trong bài viết. */
    val textScale: StateFlow<Float> = textScalePref.flow
    fun setTextScale(scale: Float) = textScalePref.set(scale)

    /** Khoảng cách dòng (bội số cỡ chữ). */
    val lineSpacing = float("line_spacing", 1.4f)
    val readingFont = enum("reading_font", ReadingFont.SANS)
    /** Lề trái/phải của bài viết (dp). */
    val margin = float("margin", 12f)

    // ---------- Hành vi ----------

    /** Cuộn liên tục qua các trang, hay đọc từng trang một. */
    val pagingMode = enum("paging_mode", PagingMode.SCROLL)
    /** Vuốt ngang trong thread để chuyển trang (chỉ ở chế độ phân trang). */
    val swipePages = bool("swipe_pages", true)
    /** Giữ màn hình sáng khi đang đọc thread. */
    val keepScreenOn = bool("keep_screen_on", false)
    /** Dùng dữ liệu di động: ảnh trong bài chỉ tải khi chạm, bảng tin không tải ảnh xem trước. */
    val dataSaver = bool("data_saver", false)

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_TEXT_SCALE = "text_scale"
    }
}
