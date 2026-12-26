package com.vozreader.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Box được ghim lên đầu tab Box. */
@Entity(tableName = "pinned_forums")
data class PinnedForumEntity(
    /** Lấy từ URL bằng [forumKey], để ghim ở danh sách box hay trong màn box đều ra cùng một box. */
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val pinnedAt: Long,
)

@Dao
interface PinnedForumDao {
    /** Ghim trước đứng trước, để thứ tự không xáo trộn mỗi lần ghim thêm. */
    @Query("SELECT * FROM pinned_forums ORDER BY pinnedAt")
    fun observeAll(): Flow<List<PinnedForumEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(forum: PinnedForumEntity)

    @Query("DELETE FROM pinned_forums WHERE id = :id")
    suspend fun delete(id: String)
}

private val FORUM_ID = Regex("""[./](\d+)/?$""")
private val FORUM_PAGE = Regex("""page-\d+/?$""")

/** Số id trong URL box ("/f/chuyen-tro-linh-tinh.17/" -> "17"); box không có số thì dùng chính đường dẫn. */
fun forumKey(url: String): String {
    val path = url.substringBefore('#').substringBefore('?').replace(FORUM_PAGE, "").trimEnd('/')
    return FORUM_ID.find(path)?.groupValues?.get(1) ?: path.substringAfter("voz.vn")
}
