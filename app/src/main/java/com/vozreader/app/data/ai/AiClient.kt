package com.vozreader.app.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Lỗi khi gọi AI, đã viết thành câu cho người dùng đọc. */
open class AiException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Chưa tới được nhà cung cấp hoặc chờ quá lâu, nên đổi model cùng chỗ thường cũng không khá hơn. */
class AiNetworkException(message: String, cause: Throwable) : AiException(message, cause) {
    val timeout: Boolean get() = cause is InterruptedIOException
}

/** [provider] và [model]: bên đã viết câu trả lời; ở bản miễn phí thì mỗi lần có thể khác nhau. */
class AiReply(val text: String, val provider: String, val model: String)

/** Gọi API kiểu OpenAI (`/chat/completions`) của các [AiProvider]. */
class AiClient {
    // Client riêng, không dựng từ VozClient.http: cookie và User-Agent của voz không được gửi sang bên thứ ba.
    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            // Không stream nên phải chờ AI viết xong mới có byte đầu tiên.
            .readTimeout(120, TimeUnit.SECONDS)
            .callTimeout(150, TimeUnit.SECONDS)
            .build()
    }

    /** Bản miễn phí còn nhiều bên khác để thử, nên không chờ một bên lâu như khi dùng key. */
    private val freeHttp by lazy {
        http.newBuilder().readTimeout(60, TimeUnit.SECONDS).callTimeout(75, TimeUnit.SECONDS).build()
    }
    private val rotation = FreeRotation()

    /** [onTry]: tên bên sắp được gọi, để hiện cho người dùng. */
    suspend fun chat(config: AiConfig, system: String, user: String, onTry: (String) -> Unit = {}): AiReply {
        val provider = config.provider
        suspend fun ask(route: AiRoute): AiReply {
            onTry(route.label)
            val body = chatBody(provider, route.model, system, user, route.maxTokens)
            val json = send(config, route, "/chat/completions") {
                post(body.toRequestBody("application/json".toMediaType()))
            }
            return AiReply(parseReply(route.label, json), route.label, route.model)
        }
        return if (provider.keyUrl == null) rotation.run(FREE_ROUTES, ::ask) else ask(config.route())
    }

    /** Các model viết được chữ mà key này dùng được, lấy từ nhà cung cấp. */
    suspend fun models(config: AiConfig): List<String> = parseModels(send(config, config.route(), "/models"))

    private fun AiConfig.route() = AiRoute(provider.label, provider.baseUrl, model)

    private suspend fun send(
        config: AiConfig,
        route: AiRoute,
        path: String,
        build: Request.Builder.() -> Unit = {},
    ): JSONObject {
        val free = config.provider.keyUrl == null
        // Bản miễn phí đi qua nhiều bên, không bao giờ kèm key.
        val key = if (free) null else config.key?.trim()?.ifEmpty { null }
        if (key == null && !free) throw AiException("Chưa nhập API key của ${route.label}")
        // Ký tự lạ (chép nhầm) sẽ làm OkHttp từ chối header.
        if (key?.any { it !in '!'..'~' } == true) throw AiException("API key của ${route.label} có ký tự không hợp lệ")
        val request = Request.Builder()
            .url(route.baseUrl + path)
            .apply { if (key != null) header("Authorization", "Bearer $key") }
            .apply(build)
            .build()
        return withContext(Dispatchers.IO) {
            try {
                (if (free) freeHttp else http).newCall(request).await()
                    .use { parseBody(route.label, route.model, it.code, it.body.string()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiException) {
                throw e
            } catch (e: IOException) {
                throw AiNetworkException("Không kết nối được tới ${route.label}. Kiểm tra mạng rồi thử lại.", e)
            }
        }
    }

    /** Coroutine bị huỷ thì huỷ luôn cuộc gọi, khỏi tốn hạn mức của người dùng. */
    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = cont.resumeWithException(e)
            override fun onResponse(call: Call, response: Response) = cont.resume(response) { _, r, _ -> r.close() }
        })
    }
}

internal fun chatBody(provider: AiProvider, model: String, system: String, user: String, maxTokens: Int? = null): String {
    fun message(role: String, content: String) = JSONObject().put("role", role).put("content", content)
    val body = JSONObject()
        .put("model", model)
        .put("messages", JSONArray().put(message("system", system)).put(message("user", user)))
        .put("stream", false)
    if (maxTokens != null) body.put("max_tokens", maxTokens)
    // Tóm tắt không cần suy luận dài; để mặc định thì chậm và tốn token hơn nhiều.
    when (provider) {
        AiProvider.GEMINI -> body.put("reasoning_effort", "low")
        AiProvider.DEEPSEEK -> body.put("thinking", JSONObject().put("type", "disabled"))
        else -> Unit
    }
    return body.toString()
}

private val THINK = Regex("""^\s*<think>.*?</think>""", RegexOption.DOT_MATCHES_ALL)

/** Đọc phản hồi thành JSON; là lỗi thì ném [AiException] đã viết cho người dùng đọc. */
internal fun parseBody(provider: String, model: String, code: Int, body: String): JSONObject {
    // Gemini có lúc bọc lỗi trong một mảng.
    val json = runCatching {
        if (body.trimStart().startsWith("[")) JSONArray(body).getJSONObject(0) else JSONObject(body)
    }.getOrNull()
    val error = json?.optJSONObject("error")
    if (code !in 200..299 || error != null) {
        // OpenRouter có thể trả 200 mà mã lỗi thật nằm trong nội dung.
        val status = if (code in 200..299) error?.optInt("code") ?: code else code
        throw AiException(errorMessage(provider, model, status, error?.optString("message").orEmpty()))
    }
    return json ?: throw AiException("$provider trả về dữ liệu không đọc được. Thử lại sau.")
}

internal fun parseReply(provider: String, json: JSONObject): String {
    val message = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
    val content = message?.takeUnless { it.isNull("content") }?.optString("content").orEmpty()
    // Vài model để cả phần suy luận trong câu trả lời.
    return content.replace(THINK, "").trim()
        .ifEmpty { throw AiException("$provider không trả về nội dung nào. Thử lại hoặc đổi model.") }
}

/** Chữ trong tên của các model không dùng để viết: tạo ảnh, giọng nói, embedding, kiểm duyệt... */
private val NOT_CHAT = Regex(
    "embedding|image|imagen|banana|veo|lyria|tts|audio|live|whisper|transcribe|orpheus|guard|robotics|aqa|decision|genie|omni-",
)

internal fun parseModels(json: JSONObject): List<String> {
    val data = json.optJSONArray("data") ?: return emptyList()
    return (0 until data.length()).mapNotNull { i ->
        val m = data.optJSONObject(i) ?: return@mapNotNull null
        // Gemini ghi "models/gemini-...", nhưng lúc gọi thì dùng tên trần.
        val id = m.optString("id").removePrefix("models/").ifEmpty { return@mapNotNull null }
        // Bên nào khai báo loại đầu ra thì theo đó, không thì đoán theo tên.
        val output = m.optJSONObject("architecture")?.optJSONArray("output_modalities") ?: m.optJSONArray("output_modalities")
        val chat = if (output != null) output.length() == 1 && output.optString(0) == "text" else !NOT_CHAT.containsMatchIn(id)
        id.takeIf { chat && m.optBoolean("active", true) }
    }.distinct().sortedWith(compareBy({ !it.isFreeModel }, { it }))
}

/** Model miễn phí của OpenRouter. */
internal val String.isFreeModel: Boolean get() = endsWith(":free") || this == "openrouter/free"

private fun errorMessage(name: String, model: String, code: Int, detail: String): String {
    val badKey = code == 401 || (code == 400 && detail.contains("api key", ignoreCase = true))
    val text = when {
        // Khỏi kèm chi tiết: có bên chép lại một phần key trong đó.
        badKey -> return "API key của $name không đúng hoặc đã bị thu hồi."
        code == 402 -> "Tài khoản $name không đủ tiền."
        code == 403 -> "$name từ chối yêu cầu này."
        code == 404 -> "$name không có model \"$model\"."
        code == 413 -> "Nội dung thread quá dài so với giới hạn của $name."
        code == 429 -> "Đã hết hạn mức của $name. Chờ một lúc rồi thử lại."
        code >= 500 -> "$name đang quá tải hoặc gặp lỗi. Thử lại sau."
        else -> "$name báo lỗi $code."
    }
    return if (detail.isBlank()) text else "$text\n\n${detail.trim().take(200)}"
}
