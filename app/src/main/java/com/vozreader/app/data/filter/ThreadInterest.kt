package com.vozreader.app.data.filter

import androidx.compose.runtime.Immutable
import com.vozreader.app.data.model.ThreadSummary

/** Vì sao một thread được gắn nhãn quan tâm. */
@Immutable
data class InterestMatch(
    /** Người lập thread đang được theo dõi. */
    val author: Boolean,
    /** Từ khoá quan tâm đầu tiên có trong tiêu đề. */
    val word: String?,
)

/** Nhận ra thread của người đang theo dõi, hoặc có từ khoá quan tâm trong tiêu đề. */
@Immutable
class ThreadInterest(followedUsers: Collection<String> = emptyList(), followedWords: Collection<String> = emptyList()) {
    private val users = followedUsers.toSet()
    private val words = followedWords.map(::normalizeText).filter { it.isNotEmpty() }

    fun follows(userName: String): Boolean = userName in users

    /** Null: thread này không có gì để gắn nhãn. */
    fun match(thread: ThreadSummary): InterestMatch? {
        val author = follows(thread.authorName)
        val word = if (words.isEmpty()) null else {
            val title = normalizeText(thread.title)
            words.firstOrNull { title.containsWord(it) }
        }
        return if (author || word != null) InterestMatch(author, word) else null
    }
}
