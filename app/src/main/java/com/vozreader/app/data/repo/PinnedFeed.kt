package com.vozreader.app.data.repo

import com.vozreader.app.data.local.PinnedForumEntity
import com.vozreader.app.data.model.ThreadListPage
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.data.net.VozException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Bảng tin "Của bạn": gộp thread của các box đã ghim.
 *
 * Mỗi lượt tải lấy một trang của tối đa [FORUMS_PER_LOAD] box rồi xếp theo lần trả lời gần nhất. Ghim nhiều hơn
 * thì lượt sau tới các box tiếp theo, hết vòng mới sang trang 2. Thứ tự chỉ đúng trong từng lượt: nếu xếp đúng
 * trên toàn bộ thì một box đông sẽ chiếm hết chỗ của các box vắng.
 *
 * Không an toàn khi gọi từ nhiều luồng cùng lúc: PagedList gọi lần lượt từng trang.
 */
class PinnedFeed(
    private val pinned: suspend () -> List<PinnedForumEntity>,
    private val loadForum: suspend (url: String, page: Int) -> ThreadListPage,
) {
    class Step(val threads: List<ThreadSummary>, val step: Int, val totalSteps: Int)

    private var groups: List<List<PinnedForumEntity>> = emptyList()
    /** Số trang của từng box đã tải; box chưa có ở đây là chưa tải lần nào. */
    private val totals = HashMap<String, Int>()

    /** Lỗi riêng của một box trong lần [load] đang chạy. */
    private var failure: Throwable? = null

    /** Các box của lần tải lại gần nhất, để biết danh sách ghim đã đổi hay chưa. Null: chưa tải. */
    var loadedIds: Set<String>? = null
        private set

    private val sources = HashMap<String, PinnedForumEntity>()

    /** Box đã ghim đưa thread này vào. Box tổng hợp (vd "Review sản phẩm") chứa thread của các box khác. */
    fun sourceOf(threadId: String): PinnedForumEntity? = sources[threadId]

    /** Lượt 1 đọc lại danh sách ghim, các lượt sau dùng tiếp danh sách đó. */
    suspend fun load(step: Int): Step {
        if (step <= 1) {
            val forums = pinned()
            groups = forums.chunked(FORUMS_PER_LOAD)
            totals.clear()
            sources.clear()
            loadedIds = forums.mapTo(HashSet()) { it.id }
        }
        if (groups.isEmpty()) return Step(emptyList(), 1, 1)
        var s = step.coerceAtLeast(1)
        failure = null
        while (true) {
            val page = (s - 1) / groups.size + 1
            val due = groups[(s - 1) % groups.size].filter { page <= (totals[it.id] ?: 1) }
            val threads = if (due.isEmpty()) emptyList() else loadPage(due, page)
            val total = totalSteps()
            // Lượt không ra thread nào thì đi tiếp luôn, vì danh sách không dài thêm thì không tự gọi lượt sau.
            if (threads.isNotEmpty()) return Step(threads, s, maxOf(total, s))
            if (s >= total) {
                // Một box bị xoá hay cần đăng nhập thì bỏ qua; không box nào đọc được mới báo lỗi.
                if (step <= 1) failure?.let { throw it }
                return Step(threads, s, s)
            }
            s++
        }
    }

    private fun totalSteps(): Int = groups.size * maxOf(1, totals.values.maxOrNull() ?: 1)

    private suspend fun loadPage(forums: List<PinnedForumEntity>, page: Int): List<ThreadSummary> {
        val limit = Semaphore(PARALLEL)
        val results = coroutineScope {
            forums.map { f -> async { f to limit.withPermit { loadOne(f, page) } } }.awaitAll()
        }
        return results.flatMap { (forum, result) ->
            val r = result.getOrElse { failure = it; null }
            totals[forum.id] = r?.totalPages ?: 0
            // Thread ghim của box là thông báo, nội quy nằm mãi ở đó chứ không phải thread mới.
            r?.threads.orEmpty().filterNot { it.isSticky }.map {
                sources.putIfAbsent(it.id, forum)
                it.copy(forumName = it.forumName ?: forum.title, forumUrl = it.forumUrl ?: forum.url)
            }
        }.distinctBy { it.id }.sortedByDescending { it.lastPostTimestamp ?: it.startTimestamp ?: 0 }
    }

    /** Chỉ giữ lại lỗi của riêng box đó. Mất mạng, Cloudflare thì ném ra để cả bảng tin báo lỗi. */
    private suspend fun loadOne(forum: PinnedForumEntity, page: Int): Result<ThreadListPage> = try {
        Result.success(loadForum(forum.url, page))
    } catch (e: VozException) {
        Result.failure(e)
    }

    private companion object {
        /** Không dội quá nhiều lượt tải lên voz trong một lần cuộn. */
        const val FORUMS_PER_LOAD = 5
        const val PARALLEL = 3
    }
}
