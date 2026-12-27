package com.vozreader.app.data.filter

import androidx.compose.runtime.Immutable
import com.vozreader.app.data.local.forumKey
import com.vozreader.app.data.model.ThreadSummary

/** Danh sách thread sau khi lọc. */
@Immutable
data class FilteredThreads(
    val threads: List<ThreadSummary>,
    val hiddenCount: Int,
    /** Số thread bị ẩn liên tiếp ở cuối, để biết khi nào tải thêm mãi mà không ra gì. */
    val hiddenTail: Int,
)

/**
 * Bỏ khỏi danh sách các thread của người bị ẩn, có từ khoá bị chặn trong tiêu đề, hoặc nằm trong box bị ẩn
 * ([hiddenForums]: các [forumKey]).
 */
@Immutable
class ThreadFilter(
    hiddenUsers: Collection<String> = emptyList(),
    blockedWords: Collection<String> = emptyList(),
    hiddenForums: Collection<String> = emptyList(),
) {
    private val users = hiddenUsers.toSet()
    private val words = blockedWords.map(::normalizeText).filter { it.isNotEmpty() }
    private val forums = hiddenForums.toSet()

    fun hides(thread: ThreadSummary): Boolean {
        if (thread.authorName in users) return true
        if (forums.isNotEmpty() && thread.forumUrl != null && forumKey(thread.forumUrl) in forums) return true
        if (words.isEmpty()) return false
        val title = normalizeText(thread.title)
        return words.any { title.containsWord(it) }
    }

    fun apply(threads: List<ThreadSummary>): FilteredThreads {
        if (users.isEmpty() && words.isEmpty() && forums.isEmpty()) return FilteredThreads(threads, 0, 0)
        var tail = 0
        val shown = threads.filter { t -> !hides(t).also { hidden -> tail = if (hidden) tail + 1 else 0 } }
        return FilteredThreads(shown, threads.size - shown.size, tail)
    }
}

/** Khớp nguyên từ: chặn "xe" không được chặn nhầm "xem". */
internal fun String.containsWord(word: String): Boolean {
    var i = indexOf(word)
    while (i >= 0) {
        val before = getOrNull(i - 1)
        val after = getOrNull(i + word.length)
        if (before?.isLetterOrDigit() != true && after?.isLetterOrDigit() != true) return true
        i = indexOf(word, i + 1)
    }
    return false
}
