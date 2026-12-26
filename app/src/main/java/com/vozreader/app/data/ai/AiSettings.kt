package com.vozreader.app.data.ai

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.Immutable
import androidx.core.util.writeText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

/**
 * Nhà cung cấp AI. Tất cả đều nhận kiểu gọi `/chat/completions` của OpenAI nên dùng chung một [AiClient].
 * Tên hằng được ghi vào file cấu hình, đừng đổi.
 */
enum class AiProvider(
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    /** Trang tạo API key; null là không cần key. */
    val keyUrl: String?,
    /** Điều người dùng cần biết trước khi chọn: chi phí, giới hạn, dữ liệu. */
    val note: String,
    /** Số ký tự nội dung thread gửi đi tối đa. */
    val maxChars: Int = 300_000,
    /** Model gọi thay một lần khi model đang chọn báo lỗi. */
    val fallbackModel: String? = null,
) {
    /** Mặc định cho người chưa có key. Kilo cho gọi model miễn phí không cần key và tính giới hạn theo IP của từng máy. */
    KILO(
        "Kilo (miễn phí)",
        "https://api.kilo.ai/api/gateway",
        "upstage/solar-mini-4-5-free",
        null,
        "Dùng được ngay, không cần API key. Có giới hạn lượt dùng, có lúc chậm hoặc quá tải. " +
            "Nội dung gửi lên có thể bị lưu lại để cải thiện AI.",
        // Model dự phòng thay đổi theo lúc, chừa chỗ cho model có ngữ cảnh ngắn.
        maxChars = 150_000,
        // Kilo tự chọn model miễn phí đang chạy được: chậm hơn, có lúc chen chữ lạ, nhưng không hỏng khi một model bị gỡ.
        fallbackModel = "kilo-auto/free",
    ),
    GEMINI(
        "Gemini",
        "https://generativelanguage.googleapis.com/v1beta/openai",
        "gemini-3.5-flash-lite",
        "https://aistudio.google.com/apikey",
        "Có hạn mức miễn phí. Ở gói miễn phí, Google được dùng nội dung gửi lên để cải thiện sản phẩm.",
    ),
    DEEPSEEK(
        "DeepSeek",
        "https://api.deepseek.com",
        "deepseek-flash",
        "https://platform.deepseek.com/api_keys",
        "DeepSeek tính tiền theo lượng dùng, cần nạp tiền vào tài khoản DeepSeek trước.",
    ),
    OPENROUTER(
        "OpenRouter",
        "https://openrouter.ai/api/v1",
        "openrouter/free",
        "https://openrouter.ai/settings/keys",
        "Model mặc định tự chọn trong các model miễn phí, nên chất lượng mỗi lần có thể khác nhau.",
    ),
    GROQ(
        "Groq",
        "https://api.groq.com/openai/v1",
        "openai/gpt-oss-120b",
        "https://console.groq.com/keys",
        "Có hạn mức miễn phí nhưng mỗi phút nhận được ít chữ, nên thread dài chỉ tóm tắt được các bài mới nhất.",
        // 8.000 token mỗi phút, tính cả phần trả lời.
        maxChars = 12_000,
    ),
}

/** Mức độ tóm tắt: đọc bao nhiêu trang và viết kỹ tới đâu. Tên hằng được ghi vào file cấu hình, đừng đổi. */
enum class SummaryLevel(
    val label: String,
    /** Số trang đọc tối đa: trang 1 và những trang cuối. */
    val maxPages: Int,
    val description: String,
    /** Số ý của phần "Các ý kiến". */
    val opinions: String,
) {
    QUICK("Nhanh", 3, "Đọc trang đầu và 2 trang cuối, viết ngắn", "2-3"),
    NORMAL("Vừa", 5, "Đọc trang đầu và 4 trang cuối", "3-6"),
    DETAILED("Kỹ", 10, "Đọc trang đầu và 9 trang cuối, viết chi tiết hơn", "6-10"),
    FULL("Cả thread", 30, "Đọc hết thread, dài quá thì trang đầu và 29 trang cuối. Chờ lâu và tốn hạn mức nhất", "8-12"),
}

@Immutable
data class AiConfig(
    val provider: AiProvider = AiProvider.KILO,
    val level: SummaryLevel = SummaryLevel.NORMAL,
    val keys: Map<AiProvider, String> = emptyMap(),
    /** Chỉ có mục nào người dùng tự đổi model. */
    val models: Map<AiProvider, String> = emptyMap(),
) {
    val key: String? get() = keys[provider]
    val model: String get() = modelOf(provider)
    fun modelOf(p: AiProvider): String = models[p] ?: p.defaultModel

    /** Không in key ra log. */
    override fun toString() = "AiConfig(provider=$provider, model=$model, level=$level, hasKey=${key != null})"
}

/**
 * Nhà cung cấp đang chọn, mức độ tóm tắt, key và model của từng bên. Lưu trong thư mục không sao lưu (không nằm trong
 * [com.vozreader.app.data.local.Settings]) để key không bị đẩy lên Google Drive theo bản sao lưu của máy.
 */
class AiSettings(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "ai"))
    // Một luồng ghi duy nhất, để lần ghi sau không bị lần ghi trước đè lên.
    private val writer = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    // Đọc lúc cần lần đầu chứ không đọc lúc mở app.
    private val state by lazy { MutableStateFlow(read()) }
    val flow: StateFlow<AiConfig> get() = state.asStateFlow()
    val value: AiConfig get() = state.value

    fun save(config: AiConfig) {
        val clean = config.normalized()
        state.value = clean
        writer.launch { runCatching { file.writeText(clean.toJson()) } }
    }

    private fun read(): AiConfig = runCatching { aiConfigFromJson(file.readFully().decodeToString()) }.getOrNull() ?: AiConfig()
}

/**
 * Bỏ khoảng trắng thừa, key trống và model trùng với mặc định (để bản sau đổi mặc định thì được đổi theo).
 * Bên đang chọn cần key mà chưa có thì quay về bản miễn phí.
 */
internal fun AiConfig.normalized(): AiConfig {
    val keys = keys.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() }
    return copy(
        provider = provider.takeIf { it.keyUrl == null || it in keys } ?: AiProvider.KILO,
        keys = keys,
        models = models.mapValues { it.value.trim() }.filter { (p, m) -> m.isNotEmpty() && m != p.defaultModel },
    )
}

internal fun AiConfig.toJson(): String {
    fun Map<AiProvider, String>.json() = JSONObject().also { o -> forEach { (p, v) -> o.put(p.name, v) } }
    return JSONObject()
        .put("provider", provider.name)
        .put("level", level.name)
        .put("keys", keys.json())
        .put("models", models.json())
        .toString()
}

internal fun aiConfigFromJson(text: String): AiConfig {
    val json = JSONObject(text)
    fun map(name: String): Map<AiProvider, String> {
        val o = json.optJSONObject(name) ?: return emptyMap()
        return AiProvider.entries.filter { o.has(it.name) }.associateWith { o.getString(it.name) }
    }
    return AiConfig(
        provider = AiProvider.entries.firstOrNull { it.name == json.optString("provider") } ?: AiProvider.KILO,
        level = SummaryLevel.entries.firstOrNull { it.name == json.optString("level") } ?: SummaryLevel.NORMAL,
        keys = map("keys"),
        models = map("models"),
    ).normalized()
}
