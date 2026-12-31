package com.vozreader.app.data.ai

import java.util.concurrent.ConcurrentHashMap

/** Một model ở một địa chỉ cụ thể. [maxTokens]: chỉ gửi khi mức mặc định của bên đó quá ngắn cho bản tóm tắt. */
data class AiRoute(val label: String, val baseUrl: String, val model: String, val maxTokens: Int? = null)

private const val KILO_URL = "https://api.kilo.ai/api/gateway"

/**
 * Các model của bản miễn phí, thử lần lượt từ trên xuống. Tất cả gọi được mà không cần key và nhận được thread dài
 * cỡ [AiProvider.maxChars] của [AiProvider.KILO]. Giới hạn lượt tính theo IP của từng bên, nên xen kẽ các bên với
 * nhau: hết lượt ở Kilo thì sang ngay bên khác.
 */
val FREE_ROUTES = listOf(
    AiRoute("Solar Mini", KILO_URL, "upstage/solar-mini-4-5-free"),
    AiRoute("Vireonix", "https://vireonix.ai/v1", "auto"),
    AiRoute("Nemotron 3.5 Super", KILO_URL, "nvidia/nemotron-3.5-super-vl:free"),
    // Mặc định bên này chỉ cho trả lời 2.048 token, bản tóm tắt dài sẽ bị cụt.
    AiRoute("flm", "https://flm.stonech.at/v1", "auto", maxTokens = 8_192),
    AiRoute("Reflection Beam", KILO_URL, "reflection/beam-contributor"),
    AiRoute("Glyph Cluster", KILO_URL, "stealth/glyph-cluster"),
    AiRoute("Intellect-4", KILO_URL, "prime-intellect/intellect-4:free"),
    AiRoute("Particle-1", KILO_URL, "particle-ai/particle-1:free"),
    // Kilo tự chọn model miễn phí đang chạy được: có lúc chen chữ lạ, nhưng không hỏng khi các model trên bị gỡ.
    AiRoute("Kilo Auto", KILO_URL, "kilo-auto/free"),
)

/** Gọi lần lượt các [AiRoute] cho tới khi có câu trả lời. Model vừa lỗi được cho nghỉ một lúc, lần sau khỏi thử lại từ nó. */
internal class FreeRotation(private val now: () -> Long = System::currentTimeMillis) {
    private val restUntil = ConcurrentHashMap<AiRoute, Long>()

    suspend fun run(routes: List<AiRoute>, call: suspend (AiRoute) -> AiReply): AiReply {
        val start = now()
        // Đang nghỉ thì xếp xuống cuối chứ không bỏ hẳn, phòng khi tất cả đều đang nghỉ.
        val (ready, resting) = routes.partition { (restUntil[it] ?: 0) <= start }
        val deadHosts = mutableSetOf<String>()
        var allNetwork = true
        var last: AiException? = null
        for (route in ready + resting) {
            if (route.baseUrl in deadHosts) continue
            try {
                return call(route).also { restUntil.remove(route) }
            } catch (e: AiException) {
                last = e
                if (e is AiNetworkException) {
                    // Không tới được hoặc chờ quá lâu: các model khác cùng chỗ thường cũng vậy, đừng bắt người dùng chờ thêm.
                    deadHosts += route.baseUrl
                } else {
                    allNetwork = false
                }
                // Mất mạng không phải lỗi của model nên không cho nghỉ.
                if (e !is AiNetworkException || e.timeout) restUntil[route] = now() + REST_MS
            }
        }
        if (last is AiNetworkException && allNetwork) {
            throw AiNetworkException("Không kết nối được tới các AI miễn phí. Kiểm tra mạng rồi thử lại.", last)
        }
        throw AiException(
            "Các AI miễn phí đều đang hết lượt hoặc quá tải. Chờ một lúc rồi thử lại, " +
                "hoặc dùng API key của bạn trong Cài đặt AI.",
            last,
        )
    }

    private companion object {
        const val REST_MS = 10 * 60_000L
    }
}
