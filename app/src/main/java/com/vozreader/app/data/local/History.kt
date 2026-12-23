package com.vozreader.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Một thread đã mở, kể cả thread chưa lưu. Dùng cho tab Lịch sử và đánh dấu đã đọc / có bài mới. */
@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val threadId: String,
    val title: String,
    val url: String,
    val forumName: String?,
    val authorName: String?,
    val authorAvatar: String?,
    /** Trang đang đọc dở. */
    val lastPage: Int,
    /** Số trang của thread lần cuối thấy. */
    val totalPages: Int,
    /** Dòng đang đọc dở trong [lastPage] (key item của LazyColumn) và độ lệch, như bookmark. */
    val lastReadKey: String?,
    val lastReadOffset: Int,
    /** Số trả lời đã biết lần cuối (null: chưa biết chính xác), để tính "+N bài mới". */
    val knownReplies: Int?,
    val readAt: Long,
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY readAt DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE threadId = :id")
    suspend fun get(id: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: HistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<HistoryEntity>)

    @Query(
        "UPDATE history SET lastPage = :page, lastReadKey = :key, lastReadOffset = :offset, readAt = :now " +
            "WHERE threadId = :id",
    )
    suspend fun updateReadPosition(id: String, page: Int, key: String?, offset: Int, now: Long)

    @Query("DELETE FROM history WHERE threadId = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM history")
    suspend fun clear()

    /** Chỉ giữ [keep] thread đọc gần nhất. */
    @Query("DELETE FROM history WHERE threadId NOT IN (SELECT threadId FROM history ORDER BY readAt DESC LIMIT :keep)")
    suspend fun trim(keep: Int)
}

/**
 * Số đếm chính xác từ chữ voz hiển thị ("1.234", "#56"); trả null với số rút gọn như "1,2K"
 * vì không biết giá trị thật.
 */
fun exactCount(text: String?): Int? {
    val t = text?.trim().orEmpty()
    if (t.isEmpty() || t.any { it.isLetter() }) return null
    return t.filter { it.isDigit() }.toIntOrNull()
}
