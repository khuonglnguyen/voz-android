package com.vozreader.app.data.parser

import com.vozreader.app.data.local.exactCount
import com.vozreader.app.data.model.FeedPreview
import com.vozreader.app.data.model.Forum
import com.vozreader.app.data.model.ForumCategory
import com.vozreader.app.data.model.Post
import com.vozreader.app.data.model.SearchResultPage
import com.vozreader.app.data.model.ThreadListPage
import com.vozreader.app.data.model.ThreadPage
import com.vozreader.app.data.model.ThreadProgress
import com.vozreader.app.data.model.ThreadSummary
import com.vozreader.app.data.net.VozClient
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Bóc tách các trang HTML của voz.vn (XenForo 2.3). */
object VozParser {

    private val NODE_ID = Regex("""node--id(\d+)""")
    private val THREAD_ID_CLASS = Regex("""js-threadListItem-(\d+)""")
    private val THREAD_ID_URL = Regex("""/t/[^/]*\.(\d+)""")
    private val POST_ID = Regex("""post-(\d+)""")
    private val BLANK_LINES = Regex("\n{3,}")
    private val GOTO_ID = Regex("""[?&]id=(\d+)""")

    // ---------- Trang chủ: danh sách box ----------

    fun parseForums(doc: Document): List<ForumCategory> =
        doc.select(".block--category").mapNotNull { block ->
            val title = block.selectFirst(".block-header a")?.text()
                ?: block.selectFirst(".block-header")?.text() ?: return@mapNotNull null
            val forums = block.select(".node").mapNotNull { parseNode(it) }
            if (forums.isEmpty()) null else ForumCategory(title, forums)
        }

    private fun parseNode(node: Element): Forum? {
        val link = node.selectFirst(".node-title a") ?: return null
        val id = NODE_ID.find(node.className())?.groupValues?.get(1) ?: ""
        val stats = node.select(".node-stats dd").map { it.text() }
        val extra = node.selectFirst(".node-extra")
        return Forum(
            id = id,
            title = link.text(),
            url = VozClient.absolute(link.attr("href")),
            threadCount = stats.getOrNull(0),
            postCount = stats.getOrNull(1),
            lastThreadTitle = extra?.selectFirst(".node-extra-title")?.let { a ->
                a.attr("title").ifBlank { a.text() }
            },
            lastPostUser = extra?.selectFirst(".node-extra-user")?.text(),
            lastPostTime = extra?.selectFirst("time")?.text(),
            lastPostAvatar = extra?.selectFirst(".node-extra-icon img")?.attr("src")
                ?.ifBlank { null }?.let(VozClient::absolute),
            isUnread = node.hasClass("node--unread"),
        )
    }

    // ---------- Danh sách thread: box, /feeds/..., /whats-new/posts ----------

    fun parseThreadList(doc: Document): ThreadListPage {
        val (page, total) = parsePageNav(doc)
        return ThreadListPage(
            title = doc.selectFirst("h1.p-title-value")?.text(),
            threads = doc.select(".structItem--thread").mapNotNull { parseThreadItem(it) },
            page = page,
            totalPages = total,
            resolvedUrl = doc.location(),
        )
    }

    private fun parseThreadItem(item: Element): ThreadSummary? {
        val titleBox = item.selectFirst(".structItem-title") ?: return null
        val link = titleBox.selectFirst("a[data-tp-primary]")
            ?: titleBox.select("a[href*=/t/]").lastOrNull() ?: return null
        val url = VozClient.absolute(link.attr("href"))
        val id = THREAD_ID_CLASS.find(item.className())?.groupValues?.get(1)
            ?: THREAD_ID_URL.find(url)?.groupValues?.get(1) ?: url
        val meta = item.select(".structItem-cell--meta dd").map { it.text() }
        val latest = item.selectFirst(".structItem-cell--latest")
        val startTime = item.selectFirst(".structItem-startDate time")
        val forumLink = item.selectFirst(".structItem-parts a[href^=/f/]")
        val previewEl = item.selectFirst(".vozFeedPreview")

        val preview = previewEl?.let { p ->
            FeedPreview(
                text = p.selectFirst(".vozFeedPreview-text")?.wholeText()
                    ?.lines()?.joinToString("\n") { it.trim() }
                    ?.replace(BLANK_LINES, "\n\n")?.trim()?.ifBlank { null },
                imageUrl = p.selectFirst(".vozFeedPreview-thumb")?.let { img ->
                    img.attr("src").ifBlank { img.attr("data-src") }
                }?.ifBlank { null }?.let(VozClient::absolute),
                siteName = p.selectFirst(".vozFeedPreview-siteName")?.text()?.ifBlank { null },
                faviconUrl = p.selectFirst(".vozFeedPreview-favicon img")?.attr("src")
                    ?.ifBlank { null }?.let(VozClient::absolute),
                isLink = p.hasClass("vozFeedPreview--link"),
            )
        }

        return ThreadSummary(
            id = id,
            title = link.text(),
            url = url,
            prefix = titleBox.selectFirst(".label")?.text()?.ifBlank { null },
            authorName = item.attr("data-author").ifBlank {
                item.selectFirst(".structItem-parts .username")?.text() ?: "?"
            },
            authorAvatar = item.selectFirst(".structItem-cell--icon:not(.structItem-cell--iconEnd) img")
                ?.attr("src")?.ifBlank { null }?.let(VozClient::absolute),
            startTime = startTime?.text(),
            startTimestamp = startTime?.attr("data-timestamp")?.toLongOrNull(),
            forumName = forumLink?.text(),
            forumUrl = forumLink?.attr("href")?.let(VozClient::absolute),
            replies = meta.getOrNull(0),
            views = meta.getOrNull(1),
            lastPostTime = latest?.selectFirst("time")?.text(),
            lastPostUser = latest?.selectFirst(".username")?.text(),
            lastPage = item.select(".structItem-pageJump a").mapNotNull { it.text().toIntOrNull() }.maxOrNull(),
            isSticky = item.selectFirst(".structItem-status--sticky") != null,
            isLocked = item.selectFirst(".structItem-status--locked") != null,
            preview = preview,
            upVotes = item.selectFirst(".vozFeedVote--up")?.attr("data-count")?.toIntOrNull(),
            downVotes = item.selectFirst(".vozFeedVote--down")?.attr("data-count")?.toIntOrNull(),
            lastPostTimestamp = latest?.selectFirst("time")?.attr("data-timestamp")?.toLongOrNull(),
        )
    }

    // ---------- Trang thread ----------

    fun parseThread(doc: Document, requestedUrl: String): ThreadPage {
        val (page, total) = parsePageNav(doc)
        val starter = doc.selectFirst(".p-description .username")?.text()
        val crumbs = doc.select(".p-breadcrumbs li a")
        val forumCrumb = crumbs.lastOrNull { it.attr("href").contains("/f/") }
        val location = doc.location()
        val target = POST_ID.find(location.substringAfter('#', ""))?.groupValues?.get(1)
            ?: POST_ID.find(requestedUrl)?.groupValues?.get(1)
            ?: if (requestedUrl.contains("/goto/post")) GOTO_ID.find(requestedUrl)?.groupValues?.get(1) else null

        val posts = doc.select("article.message--post").mapNotNull { parsePost(it, starter) }
        val canonical = doc.selectFirst("link[rel=canonical]")?.attr("href")?.ifBlank { null } ?: location

        return ThreadPage(
            threadId = THREAD_ID_URL.find(canonical)?.groupValues?.get(1),
            title = doc.selectFirst("h1.p-title-value")?.text() ?: doc.title(),
            url = canonical.substringBefore('#'),
            forumName = forumCrumb?.text(),
            forumUrl = forumCrumb?.attr("href")?.let(VozClient::absolute),
            posts = posts,
            page = page,
            totalPages = total,
            targetPostId = target,
        )
    }

    /** Chỉ đọc số trang và số thứ tự bài cuối, bỏ qua nội dung bài cho nhẹ. */
    fun parseThreadProgress(doc: Document): ThreadProgress {
        val (page, total) = parsePageNav(doc)
        val posts = doc.select("article.message--post")
        val last = posts.flatMap { it.select(".message-attribution-opposite a") }
            .map { it.text().trim() }
            .filter { it.startsWith("#") }
            .mapNotNull(::exactCount)
            .maxOrNull()
        return ThreadProgress(
            page = page,
            totalPages = total,
            replies = if (page >= total) last?.minus(1)?.coerceAtLeast(0) else null,
            lastPostAt = posts.mapNotNull {
                it.selectFirst(".message-attribution-main time")?.attr("data-timestamp")?.toLongOrNull()
            }.maxOrNull(),
        )
    }

    private fun parsePost(el: Element, starter: String?): Post? {
        val id = el.attr("data-content").removePrefix("post-").ifBlank {
            el.id().removePrefix("js-post-")
        }
        if (id.isBlank()) return null
        val author = el.attr("data-author").ifBlank {
            el.selectFirst(".message-name")?.text() ?: "Khách"
        }
        val time = el.selectFirst(".message-attribution-main time")
        val numberLink = el.select(".message-attribution-opposite a")
            .firstOrNull { it.text().trim().startsWith("#") }
        val number = numberLink?.text()?.trim()

        val body = el.selectFirst(".message-body .bbWrapper")
        val blocks = ContentParser.parse(body).toMutableList()
        // Ảnh đính kèm nằm ngoài bbWrapper.
        el.select(".message-attachments .attachment").forEach { att ->
            val href = att.selectFirst("a[href]")?.attr("href")
            val thumb = att.selectFirst("img")?.attr("src")
            val url = href?.takeIf { it.contains("/attachments/") } ?: thumb
            if (!url.isNullOrBlank()) {
                blocks += com.vozreader.app.data.model.ContentBlock.Image(VozClient.absolute(url), null, null)
            }
        }

        val reactionsBar = el.selectFirst(".reactionsBar")
        return Post(
            id = id,
            number = number,
            authorName = author,
            authorTitle = el.selectFirst(".message-userTitle")?.text()?.ifBlank { null },
            authorAvatar = el.selectFirst(".message-avatar img")?.attr("src")
                ?.ifBlank { null }?.let(VozClient::absolute),
            time = time?.text(),
            timestamp = time?.attr("data-timestamp")?.toLongOrNull(),
            blocks = blocks,
            reactionIcons = reactionsBar?.select(".reactionSummary img")
                ?.mapNotNull { it.attr("src").ifBlank { null }?.let(VozClient::absolute) }
                .orEmpty(),
            reactionText = reactionsBar?.selectFirst(".reactionsBar-link")?.text()?.ifBlank { null },
            isThreadStarter = starter != null && starter == author,
            authorUrl = el.selectFirst(".message-name a[href]")?.attr("href")
                ?.ifBlank { null }?.let(VozClient::absolute),
            permalink = numberLink?.attr("href")?.ifBlank { null }?.let(VozClient::absolute),
        )
    }

    // ---------- Tìm kiếm ----------

    fun parseSearch(doc: Document): SearchResultPage {
        val (page, total) = parsePageNav(doc)
        val rows = doc.select("li.block-row .contentRow, .block-body > .block-row > .contentRow")
            .distinct()
            .mapNotNull { row ->
                val a = row.selectFirst(".contentRow-title a") ?: return@mapNotNull null
                val url = VozClient.absolute(a.attr("href"))
                val minor = row.selectFirst(".contentRow-minor")
                val forum = minor?.select("a[href*=/f/]")?.lastOrNull()
                val time = minor?.selectFirst("time")
                ThreadSummary(
                    id = POST_ID.find(url)?.groupValues?.get(1)
                        ?: THREAD_ID_URL.find(url)?.groupValues?.get(1) ?: url,
                    title = a.text(),
                    url = url,
                    prefix = row.selectFirst(".contentRow-title .label")?.text(),
                    authorName = minor?.selectFirst(".username")?.text() ?: "",
                    authorAvatar = row.selectFirst(".contentRow-figure img")?.attr("src")
                        ?.ifBlank { null }?.let(VozClient::absolute),
                    startTime = time?.text(),
                    startTimestamp = time?.attr("data-timestamp")?.toLongOrNull(),
                    forumName = forum?.text(),
                    forumUrl = forum?.attr("href")?.let(VozClient::absolute),
                    replies = minor?.select("li")?.firstOrNull { it.text().startsWith("Trả lời") }
                        ?.text()?.substringAfter(":")?.trim(),
                    views = null,
                    lastPostTime = null,
                    lastPostUser = null,
                    lastPage = null,
                    isSticky = false,
                    isLocked = false,
                    preview = null,
                    upVotes = null,
                    downVotes = null,
                    snippet = row.selectFirst(".contentRow-snippet")?.text()?.ifBlank { null },
                )
            }
        return SearchResultPage(rows, page, total, doc.location())
    }

    // ---------- Phân trang ----------

    private fun parsePageNav(doc: Document): Pair<Int, Int> {
        val nav = doc.selectFirst(".pageNav") ?: return 1 to 1
        val current = nav.selectFirst(".pageNav-page--current")?.text()?.trim()?.toIntOrNull() ?: 1
        val max = nav.select(".pageNav-page a").mapNotNull { it.text().trim().toIntOrNull() }.maxOrNull() ?: 1
        return current to maxOf(current, max)
    }
}
