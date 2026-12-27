package com.vozreader.app.ui.feed

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vozreader.app.data.local.BookmarkEntity
import com.vozreader.app.data.local.HistoryEntity
import com.vozreader.app.data.model.ThreadProgress
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.data.net.VozException
import com.vozreader.app.data.repo.VozRepository
import com.vozreader.app.ui.components.Avatar
import com.vozreader.app.ui.components.GroupGap
import com.vozreader.app.ui.components.GroupItem
import com.vozreader.app.ui.components.ReadState
import com.vozreader.app.ui.components.ScreenMargin
import com.vozreader.app.ui.components.Tag
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Một thread đã lưu đang có bài mới. */
@Immutable
data class SavedNews(val thread: ThreadSummary, val state: ReadState.HasNew)

/** So thread vừa kiểm tra với lần đọc trước (lịch sử), chưa đọc thì với lúc lưu. Null: không có gì mới. */
fun newsOf(b: BookmarkEntity, h: HistoryEntity?, p: ThreadProgress): ReadState.HasNew? {
    val known = h?.knownReplies ?: b.knownReplies
    if (known != null && p.replies != null) {
        return if (p.replies > known) ReadState.HasNew(p.replies - known) else null
    }
    return if (p.totalPages > knownPages(b, h)) ReadState.HasNew(null) else null
}

private fun knownPages(b: BookmarkEntity, h: HistoryEntity?) = maxOf(b.totalPages, h?.totalPages ?: 1)

private fun BookmarkEntity.toSummary(p: ThreadProgress) = ThreadSummary(
    id = threadId,
    title = title,
    url = VozRepository.threadBase(url),
    prefix = null,
    authorName = authorName.orEmpty(),
    authorAvatar = authorAvatar,
    startTime = null,
    startTimestamp = null,
    forumName = forumName,
    forumUrl = null,
    replies = p.replies?.toString(),
    views = null,
    lastPostTime = null,
    lastPostUser = null,
    lastPage = p.totalPages,
    isSticky = false,
    isLocked = false,
    preview = null,
    upVotes = null,
    downVotes = null,
)

/** Kiểm tra các thread đã lưu khi vào app. Kết quả chỉ giữ trong RAM. */
class SavedNewsChecker(private val repo: VozRepository, private val scope: CoroutineScope) {
    private val progress = MutableStateFlow<Map<String, ThreadProgress>>(emptyMap())
    private var job: Job? = null
    private var checkedAt: Long? = null

    /** Tính lại khi lịch sử hay danh sách lưu đổi, nên mở đọc hoặc bỏ lưu là thread tự rời khỏi nhóm. */
    val news: Flow<List<SavedNews>> = combine(repo.bookmarks(), repo.history(), progress) { saved, history, progress ->
        val read = history.associateBy { it.threadId }
        saved.mapNotNull { b -> progress[b.threadId]?.let { p -> newsOf(b, read[b.threadId], p)?.let { Triple(b, p, it) } } }
            .sortedByDescending { (_, p) -> p.lastPostAt ?: 0 }
            .map { (b, p, state) -> SavedNews(b.toSummary(p), state) }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    /** [force]: người dùng kéo làm mới, chỉ cần nghỉ ngắn giữa hai lần kiểm tra. */
    fun check(force: Boolean = false) {
        if (job?.isActive == true) return
        val last = checkedAt
        val interval = if (force) FORCED_INTERVAL else CHECK_INTERVAL
        if (last != null && SystemClock.elapsedRealtime() - last < interval) return
        job = scope.launch {
            // Lỗi thì không ghi checkedAt, để lần vào app sau kiểm tra lại ngay.
            if (runCheck()) checkedAt = SystemClock.elapsedRealtime()
        }
    }

    /** Trả false nếu phải bỏ dở vì mất mạng hoặc Cloudflare (bảng tin tự báo các lỗi đó rồi). */
    private suspend fun runCheck(): Boolean {
        val history = repo.history().first().associateBy { it.threadId }
        val saved = repo.bookmarks().first()
            .sortedByDescending { maxOf(it.savedAt, history[it.threadId]?.readAt ?: 0) }
            .take(MAX_THREADS)
        val found = ConcurrentHashMap<String, ThreadProgress>()
        val limit = Semaphore(PARALLEL)
        val done = try {
            coroutineScope {
                saved.forEach { b ->
                    launch { limit.withPermit { checkOne(b, history[b.threadId])?.let { found[b.threadId] = it } } }
                }
            }
            true
        } catch (_: IOException) {
            false
        }
        // Đưa ra một lượt, để danh sách không bị đẩy xuống nhiều lần.
        progress.update { it + found }
        return done
    }

    private suspend fun checkOne(b: BookmarkEntity, h: HistoryEntity?): ThreadProgress? {
        val p = try {
            repo.threadProgress(b.url, knownPages(b, h))
        } catch (_: VozException) {
            return null // Thread bị xoá, bị khoá xem...: bỏ qua, kiểm tra tiếp thread khác.
        }
        if (h?.knownReplies == null && b.knownReplies == null && p.replies != null && newsOf(b, h, p) == null) {
            repo.initKnownReplies(b.threadId, p.replies)
        }
        return p
    }

    private companion object {
        const val CHECK_INTERVAL = 10 * 60_000L
        /** Mỗi lần kiểm tra tốn tới vài chục lượt tải, nên kéo làm mới liên tục cũng không kiểm tra lại ngay. */
        const val FORCED_INTERVAL = 2 * 60_000L
        /** Chỉ kiểm tra các thread lưu/đọc gần nhất, để không dội quá nhiều lượt tải lên voz. */
        const val MAX_THREADS = 20
        const val PARALLEL = 3
    }
}

/** Số thread hiện sẵn, còn lại phải bấm mở rộng để không đẩy bảng tin đi quá xa. */
private const val COLLAPSED_COUNT = 5

/** Nhóm "Đã lưu có bài mới" ở đầu bảng tin. */
@Composable
fun SavedNewsSection(news: List<SavedNews>, onOpen: (SavedNews) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = if (expanded) news else news.take(COLLAPSED_COUNT)
    Column(
        Modifier.padding(horizontal = ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(GroupGap),
    ) {
        Text(
            "Đã lưu có bài mới",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        shown.forEachIndexed { i, item ->
            key(item.thread.id) { NewsRow(i, shown.size, item) { onOpen(item) } }
        }
        if (news.size > COLLAPSED_COUNT) {
            TextButton(
                shapes = ButtonDefaults.shapes(),
                onClick = { expanded = !expanded },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text(if (expanded) "Thu gọn" else "Xem thêm ${news.size - COLLAPSED_COUNT} thread") }
        }
    }
}

@Composable
private fun NewsRow(index: Int, count: Int, item: SavedNews, onClick: () -> Unit) {
    val t = item.thread
    GroupItem(
        index = index,
        count = count,
        onClick = onClick,
        leading = { Avatar(t.authorAvatar, t.authorName.ifEmpty { t.title }, 40.dp) },
        trailing = {
            Tag(
                item.state.count?.let { "+$it bài mới" } ?: "Có bài mới",
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.onPrimary,
            )
        },
        supporting = t.forumName?.let { name -> { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
    ) { Text(t.title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}
