package com.vozreader.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Người dùng voz bị ẩn bài. Khách không dùng được chức năng chặn của voz nên app tự giữ danh sách. */
@Entity(tableName = "hidden_users")
data class HiddenUserEntity(
    @PrimaryKey val name: String,
    val hiddenAt: Long,
)

@Dao
interface HiddenUserDao {
    @Query("SELECT name FROM hidden_users ORDER BY hiddenAt DESC")
    fun observeNames(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(user: HiddenUserEntity)

    @Query("DELETE FROM hidden_users WHERE name = :name")
    suspend fun delete(name: String)
}
