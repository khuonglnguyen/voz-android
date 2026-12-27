package com.vozreader.app.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString

/** Một nhóm box trên trang chủ (vd: "Máy tính", "Khu vui chơi giải trí"). */
@Immutable
data class ForumCategory(
    val title: String,
    val forums: List<Forum>,
)

@Immutable
data class Forum(
    val id: String,
    val title: String,
    val url: String,
    val threadCount: String?,
    val postCount: String?,
    val lastThreadTitle: String?,
    val lastPostUser: String?,
    val lastPostTime: String?,
    val lastPostAvatar: String?,
    val isUnread: Boolean,
)

/** Thread trong danh sách (box, bảng tin, tìm kiếm). */
@Immutable
data class ThreadSummary(
    val id: String,
    val title: String,
    val url: String,
    val prefix: String?,
    val authorName: String,
    val authorAvatar: String?,
    val startTime: String?,
    val startTimestamp: Long?,
    val forumName: String?,
    val forumUrl: String?,
    val replies: String?,
    val views: String?,
    val lastPostTime: String?,
    val lastPostUser: String?,
    val lastPage: Int?,
    val isSticky: Boolean,
    val isLocked: Boolean,
    val preview: FeedPreview?,
    val upVotes: Int?,
    val downVotes: Int?,
    /** Đoạn trích (chỉ có ở kết quả tìm kiếm). */
    val snippet: String? = null,
    /** Lần trả lời gần nhất (giây), để xếp thứ tự khi gộp nhiều box. */
    val lastPostTimestamp: Long? = null,
)

/** Phần xem trước của bài đầu tiên trên các trang /feeds/... */
@Immutable
data class FeedPreview(
    val text: String?,
    val imageUrl: String?,
    val siteName: String?,
    val faviconUrl: String?,
    val isLink: Boolean,
)

@Immutable
data class ThreadListPage(
    val title: String?,
    val threads: List<ThreadSummary>,
    val page: Int,
    val totalPages: Int,
    /** URL trang hiện tại sau khi redirect (dùng cho kết quả tìm kiếm). */
    val resolvedUrl: String,
)

@Immutable
data class ThreadPage(
    val threadId: String?,
    val title: String,
    val url: String,
    val forumName: String?,
    val forumUrl: String?,
    val posts: List<Post>,
    val page: Int,
    val totalPages: Int,
    /** Post cần cuộn tới (từ #post-123 hoặc /goto/post?id=123). */
    val targetPostId: String?,
)

/** Thread đang dài tới đâu, không kèm nội dung bài. */
data class ThreadProgress(
    val page: Int,
    val totalPages: Int,
    /** Số trả lời; null nếu đây chưa phải trang cuối nên chưa biết. */
    val replies: Int?,
    val lastPostAt: Long?,
)

@Immutable
data class Post(
    val id: String,
    val number: String?,
    val authorName: String,
    val authorTitle: String?,
    val authorAvatar: String?,
    val time: String?,
    val timestamp: Long?,
    val blocks: List<ContentBlock>,
    val reactionIcons: List<String>,
    val reactionText: String?,
    val isThreadStarter: Boolean,
    /** Trang cá nhân người viết (/u/...). */
    val authorUrl: String? = null,
    /** Link tới đúng bài này. */
    val permalink: String? = null,
)

/** Nội dung bài viết sau khi bóc tách HTML, để vẽ bằng Compose thay vì WebView. */
@Immutable
sealed interface ContentBlock {
    /**
     * Đoạn văn. [inlineImages]: id inline content -> URL smilie.
     * [parts]: đoạn dài được cắt sẵn ở chỗ xuống dòng để màn thread vẽ thành nhiều item; rỗng nếu không cắt.
     */
    data class Text(
        val text: AnnotatedString,
        val inlineImages: Map<String, String>,
        val parts: List<Text> = emptyList(),
    ) : ContentBlock

    data class Image(
        val url: String,
        val width: Int?,
        val height: Int?,
        val linkUrl: String? = null,
    ) : ContentBlock

    data class Quote(
        val author: String?,
        val sourcePostId: String?,
        val blocks: List<ContentBlock>,
    ) : ContentBlock

    data class Spoiler(
        val title: String,
        val blocks: List<ContentBlock>,
    ) : ContentBlock

    data class Code(
        val title: String?,
        val code: String,
    ) : ContentBlock

    data class Video(
        val url: String,
        val thumbnailUrl: String?,
        val provider: String?,
    ) : ContentBlock

    data class LinkCard(
        val url: String,
        val title: String?,
        val snippet: String?,
        val imageUrl: String?,
        val siteName: String?,
    ) : ContentBlock
}

@Immutable
data class SearchResultPage(
    val results: List<ThreadSummary>,
    val page: Int,
    val totalPages: Int,
    val resolvedUrl: String,
)
