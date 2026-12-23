package com.vozreader.app.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val threadId: String,
    val title: String,
    val url: String,
    val forumName: String?,
    val authorName: String?,
    val authorAvatar: String?,
    /** Trang đang đọc dở, để mở lại đúng chỗ. */
    val lastPage: Int,
    val totalPages: Int,
    val savedAt: Long,
)

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE threadId = :id)")
    fun observeIsSaved(id: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BookmarkEntity)

    @Query("UPDATE bookmarks SET lastPage = :page, totalPages = :total WHERE threadId = :id")
    suspend fun updateProgress(id: String, page: Int, total: Int)

    @Query("DELETE FROM bookmarks WHERE threadId = :id")
    suspend fun delete(id: String)
}

@Database(entities = [BookmarkEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookmarks(): BookmarkDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "vozreader.db").build()
    }
}
