package com.vozreader.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Box bị ẩn khỏi Bảng tin. Mở thẳng box thì vẫn xem được bình thường. */
@Entity(tableName = "hidden_forums")
data class HiddenForumEntity(
    /** Lấy từ URL bằng [forumKey], như box đã ghim. */
    @PrimaryKey val id: String,
    val title: String,
    val hiddenAt: Long,
)

@Dao
interface HiddenForumDao {
    @Query("SELECT * FROM hidden_forums ORDER BY hiddenAt DESC")
    fun observeAll(): Flow<List<HiddenForumEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(forum: HiddenForumEntity)

    @Query("DELETE FROM hidden_forums WHERE id = :id")
    suspend fun delete(id: String)
}
