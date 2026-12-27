package com.vozreader.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Người đang theo dõi: thread họ lập và bài họ viết được gắn nhãn. Chỉ lưu trên máy, voz không biết. */
@Entity(tableName = "followed_users")
data class FollowedUserEntity(
    @PrimaryKey val name: String,
    val followedAt: Long,
)

/** Từ khoá quan tâm: thread có từ này trong tiêu đề được gắn nhãn. */
@Entity(tableName = "followed_words")
data class FollowedWordEntity(
    @PrimaryKey val word: String,
    val addedAt: Long,
)

@Dao
interface FollowingDao {
    @Query("SELECT name FROM followed_users ORDER BY followedAt DESC")
    fun observeUsers(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: FollowedUserEntity)

    @Query("DELETE FROM followed_users WHERE name = :name")
    suspend fun deleteUser(name: String)

    @Query("SELECT word FROM followed_words ORDER BY addedAt DESC")
    fun observeWords(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWord(word: FollowedWordEntity)

    @Query("DELETE FROM followed_words WHERE word = :word")
    suspend fun deleteWord(word: String)
}
