package com.vozreader.app.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import java.io.File

/** Một lần tóm tắt thread bằng AI. Mỗi thread giữ được nhiều bản, phân biệt bằng [createdAt]. */
@Immutable
@Entity(tableName = "summaries", primaryKeys = ["threadId", "createdAt"])
data class SummaryEntity(
    val threadId: String,
    val createdAt: Long,
    /** Markdown nguyên văn của AI. */
    val text: String,
    val postCount: Int,
    /** Các trang đã đọc, cách nhau bằng dấu phẩy; xem [pageList]. */
    val pages: String,
    /** Số trang của thread lúc tóm tắt. */
    val totalPages: Int,
    val provider: String,
    val model: String,
) {
    val pageList: List<Int> get() = pages.split(',').mapNotNull { it.toIntOrNull() }
}

@Dao
interface SummaryDao {
    @Query("SELECT * FROM summaries WHERE threadId = :threadId ORDER BY createdAt DESC")
    fun observe(threadId: String): Flow<List<SummaryEntity>>

    @Query("SELECT * FROM summaries WHERE threadId = :threadId ORDER BY createdAt DESC LIMIT 1")
    suspend fun latest(threadId: String): SummaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SummaryEntity)

    @Query("DELETE FROM summaries WHERE threadId = :threadId AND createdAt = :createdAt")
    suspend fun delete(threadId: String, createdAt: Long)

    /** Mỗi thread chỉ giữ [keep] bản mới nhất. */
    @Query(
        "DELETE FROM summaries WHERE threadId = :threadId AND createdAt NOT IN " +
            "(SELECT createdAt FROM summaries WHERE threadId = :threadId ORDER BY createdAt DESC LIMIT :keep)",
    )
    suspend fun trimThread(threadId: String, keep: Int)

    /** Cả máy chỉ giữ [keep] bản mới nhất. */
    @Query(
        "DELETE FROM summaries WHERE createdAt < (SELECT MIN(createdAt) FROM " +
            "(SELECT createdAt FROM summaries ORDER BY createdAt DESC LIMIT :keep))",
    )
    suspend fun trim(keep: Int)
}

/**
 * Tách khỏi [AppDatabase] và để trong thư mục không sao lưu: bản tóm tắt chỉ nằm trên máy này,
 * không theo bản sao lưu của Android lên Google Drive.
 */
@Database(entities = [SummaryEntity::class], version = 1, exportSchema = false)
abstract class SummaryDatabase : RoomDatabase() {
    abstract fun summaries(): SummaryDao

    companion object {
        fun create(context: Context): SummaryDatabase =
            Room.databaseBuilder(
                context, SummaryDatabase::class.java, File(context.noBackupFilesDir, "summaries.db").absolutePath,
            ).build()
    }
}
