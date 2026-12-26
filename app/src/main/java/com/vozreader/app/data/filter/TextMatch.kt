package com.vozreader.app.data.filter

import java.text.Normalizer

private val MARKS = Regex("""\p{Mn}+""")
private val SPACES = Regex("""\s+""")

/** Chữ thường, dấu ở dạng dựng sẵn (NFC), khoảng trắng gọn lại: để so hai chuỗi gõ từ nguồn khác nhau. */
fun normalizeText(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFC).lowercase().trim().replace(SPACES, " ")

/** [normalizeText] rồi bỏ dấu tiếng Việt. */
fun foldText(text: String): String =
    Normalizer.normalize(normalizeText(text), Normalizer.Form.NFD).replace(MARKS, "").replace('đ', 'd')

/**
 * Tìm trong dữ liệu có sẵn trên máy: mọi từ đều phải có mặt, không cần đúng thứ tự.
 * Từ gõ không dấu khớp cả chữ có dấu ("dien thoai" ra "điện thoại"), từ gõ có dấu thì phải đúng dấu.
 */
class LocalQuery(text: String) {
    private val words = normalizeText(text).split(' ').filter { it.isNotEmpty() }
        .map { it to (foldText(it) == it) }
    val isEmpty: Boolean get() = words.isEmpty()

    fun matches(vararg fields: String?): Boolean {
        if (isEmpty) return true
        val exact = normalizeText(fields.filterNotNull().joinToString(" "))
        val folded = foldText(exact)
        return words.all { (word, plain) -> word in (if (plain) folded else exact) }
    }
}
