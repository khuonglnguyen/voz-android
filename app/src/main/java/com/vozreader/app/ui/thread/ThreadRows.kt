package com.vozreader.app.ui.thread

import androidx.compose.runtime.Immutable
import com.vozreader.app.data.local.exactCount
import com.vozreader.app.data.model.ContentBlock
import com.vozreader.app.data.model.Post
import com.vozreader.app.data.model.ThreadPage
import com.vozreader.app.ui.components.contentType
import java.util.IdentityHashMap

/** Một dòng (item) của danh sách bài viết. [page]: trang chứa dòng này. */
sealed interface ThreadRow {
    val key: String
    val contentType: String
    val page: Int
}

/** Vạch "Trang N / M" ngăn giữa hai trang khi cuộn liên tục. */
class PageDivider(override val page: Int) : ThreadRow {
    override val key = "page-$page"
    override val contentType = "page-divider"
}

/** Vạch "Bài mới từ đây", đứng trước bài đầu tiên chưa có ở lần đọc trước. */
class NewPostsDivider(override val page: Int) : ThreadRow {
    override val key = KEY
    override val contentType = "new-divider"

    companion object {
        const val KEY = "new"
    }
}

/** Các dòng của một bài viết sau khi tách. */
sealed interface PostRow : ThreadRow {
    val post: Post

    class Header(override val post: Post, override val page: Int) : PostRow {
        override val key = post.id
        override val contentType = "post-header"
    }

    /** [part]: phần thứ mấy của block chữ dài đã cắt. Phần 0 giữ key "id#index" để vị trí đọc đã lưu còn đúng. */
    class Block(
        override val post: Post,
        override val page: Int,
        val index: Int,
        val part: Int,
        val block: ContentBlock,
    ) : PostRow {
        /** Nằm sát dòng phía trên (block đầu bài, hoặc phần nối tiếp của đoạn chữ dài). */
        val joined get() = index == 0 || part > 0
        override val key = if (part == 0) "${post.id}#$index" else "${post.id}#$index~$part"
        override val contentType = block.contentType()
    }

    class Footer(override val post: Post, override val page: Int) : PostRow {
        override val key = "${post.id}#end"
        override val contentType = if (post.reactionText != null) "post-footer-r" else "post-footer"
    }

    /** Cả bài của người bị ẩn, thu lại thành một dòng. Cùng key với [Header] để chạm xem thì không bị nhảy chỗ. */
    class Hidden(override val post: Post, override val page: Int) : PostRow {
        override val key = post.id
        override val contentType = "post-hidden"
    }
}

/** Danh sách bài đã dựng sẵn để màn thread chỉ việc vẽ. */
@Immutable
class ThreadContent(
    val rows: List<ThreadRow> = emptyList(),
    /** Đoạn [rows] của từng trang. */
    val pageRanges: Map<Int, IntRange> = emptyMap(),
    /** Vị trí (trong [rows]) dòng đầu tiên của từng bài. */
    val postIndex: Map<String, Int> = emptyMap(),
    /** Các bài đang bị thu lại vì người viết bị ẩn. */
    val collapsed: Set<String> = emptySet(),
    /** Ảnh của các bài, để vuốt qua lại trong trình xem ảnh. */
    val images: List<String> = emptyList(),
    /** Id bài -> các bài trích dẫn nó, trong những trang đang hiện. */
    val replies: Map<String, List<Post>> = emptyMap(),
)

/** Những thứ quyết định bài nào hiện và hiện thế nào. */
data class RowOptions(
    val filter: PostFilter? = null,
    val hiddenUsers: Set<String> = emptySet(),
    /** Bài của người bị ẩn mà người dùng đã chạm để xem. */
    val revealed: Set<String> = emptySet(),
    /** Số trả lời đã biết từ lần đọc trước; null: chưa đọc bao giờ nên không có vạch bài mới. */
    val seenReplies: Int? = null,
)

/**
 * Dựng [ThreadContent] từ các trang đang hiện, chạy ở luồng nền. Phần của từng trang được nhớ lại, nên
 * khi cuộn liên tục nối thêm trang thì chỉ trang mới phải dựng, các trang cũ chỉ ghép lại.
 *
 * Không an toàn khi gọi từ nhiều luồng cùng lúc: mỗi ViewModel giữ một cái và gọi lần lượt.
 */
class ThreadContentBuilder {
    /** Phần dựng sẵn của một trang, chưa tính tới các trang khác. */
    private class PagePart(
        val rows: List<ThreadRow>,
        val images: List<String>,
        val collapsed: List<String>,
        /** (id bài được trích, bài trích nó). */
        val quotes: List<Pair<String, Post>>,
    )

    // So theo đúng đối tượng: trang tải lại là đối tượng mới, còn so nội dung cả trang thì tốn.
    private var parts = IdentityHashMap<ThreadPage, PagePart>()
    private var lastPages: List<ThreadPage>? = null
    private var lastOptions = RowOptions()
    private var last = ThreadContent()

    fun build(pages: List<ThreadPage>, options: RowOptions): ThreadContent {
        val sameOptions = options == lastOptions
        // Chỉ đổi trạng thái đang tải / lỗi: trả lại đúng bản cũ để danh sách không phải dựng lại.
        if (pages === lastPages && sameOptions) return last

        val old = if (sameOptions) parts else IdentityHashMap()
        val now = IdentityHashMap<ThreadPage, PagePart>()
        pages.forEach { now[it] = old[it] ?: buildPart(it, options) }
        parts = now
        lastPages = pages
        lastOptions = options
        last = merge(pages.map { now.getValue(it) }, pages)
        return last
    }

    private fun buildPart(page: ThreadPage, o: RowOptions): PagePart {
        val rows = ArrayList<ThreadRow>()
        val images = ArrayList<String>()
        val collapsed = ArrayList<String>()
        val quotes = ArrayList<Pair<String, Post>>()
        val n = page.page
        // Bài mở đầu là #1, nên đã biết K trả lời thì bài mới đầu tiên là #K+2. Bài đó phải nằm ngay trong
        // trang này: vạch đặt ở đầu một trang phía sau thì sai chỗ.
        val firstNew = o.seenReplies?.plus(2)
        var markNew = firstNew != null && page.posts.any { exactCount(it.number) == firstNew }

        for (post in page.posts) {
            val hiddenUser = post.authorName in o.hiddenUsers
            // Đang lọc bài của một người là người dùng chủ động muốn xem người đó.
            val collapse = hiddenUser && o.filter == null && post.id !in o.revealed
            if (!collapse) images += collectImages(post.blocks)
            if (!hiddenUser) {
                post.blocks.mapNotNullTo(LinkedHashSet()) { (it as? ContentBlock.Quote)?.sourcePostId }
                    .forEach { quotes += it to post }
            }
            if (o.filter != null && !o.filter.matches(post)) continue
            if (markNew && (exactCount(post.number) ?: 0) >= firstNew!!) {
                rows += NewPostsDivider(n)
                markNew = false
            }
            if (collapse) {
                collapsed += post.id
                rows += PostRow.Hidden(post, n)
                continue
            }
            rows += PostRow.Header(post, n)
            post.blocks.forEachIndexed { j, b ->
                val textParts = (b as? ContentBlock.Text)?.parts.orEmpty()
                if (textParts.isEmpty()) rows += PostRow.Block(post, n, j, 0, b)
                else textParts.forEachIndexed { k, p -> rows += PostRow.Block(post, n, j, k, p) }
            }
            rows += PostRow.Footer(post, n)
        }
        return PagePart(rows, images, collapsed, quotes)
    }

    private fun merge(parts: List<PagePart>, pages: List<ThreadPage>): ThreadContent {
        val rows = ArrayList<ThreadRow>(parts.sumOf { it.rows.size + 1 })
        val ranges = HashMap<Int, IntRange>()
        val postIndex = HashMap<String, Int>()
        val replies = HashMap<String, MutableList<Post>>()
        var hasNewMark = false
        parts.forEachIndexed { i, part ->
            val start = rows.size
            if (i > 0) rows += PageDivider(pages[i].page)
            var current: Post? = null
            var skip = false
            for (row in part.rows) {
                if (row is PostRow) {
                    if (row.post !== current) {
                        current = row.post
                        // Có người xoá bài trong lúc đọc thì một bài có thể nằm ở cả hai trang tải lúc khác
                        // nhau: bỏ bản lặp, vì key trùng làm LazyColumn crash.
                        skip = postIndex.putIfAbsent(row.post.id, rows.size) != null
                    }
                    if (skip) continue
                } else if (row is NewPostsDivider) {
                    if (hasNewMark) continue
                    hasNewMark = true
                }
                rows += row
            }
            if (rows.size > start) ranges[pages[i].page] = start until rows.size
            for ((id, post) in part.quotes) {
                val list = replies.getOrPut(id) { ArrayList() }
                if (list.none { it.id == post.id }) list += post
            }
        }
        return ThreadContent(
            rows = rows,
            pageRanges = ranges,
            postIndex = postIndex,
            collapsed = parts.flatMapTo(HashSet()) { it.collapsed },
            images = parts.flatMap { it.images },
            replies = replies,
        )
    }
}

internal fun collectImages(blocks: List<ContentBlock>): List<String> = blocks.flatMap { b ->
    when (b) {
        is ContentBlock.Image -> listOf(b.url)
        is ContentBlock.Spoiler -> collectImages(b.blocks)
        is ContentBlock.Quote -> collectImages(b.blocks)
        else -> emptyList()
    }
}
