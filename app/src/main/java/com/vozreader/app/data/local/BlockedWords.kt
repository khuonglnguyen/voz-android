package com.vozreader.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Từ khoá bị chặn: thread có từ này trong tiêu đề không hiện ở bảng tin và box. */
@Entity(tableName = "blocked_words")
data class BlockedWordEntity(
    @PrimaryKey val word: String,
    val addedAt: Long,
)

@Dao
interface BlockedWordDao {
    @Query("SELECT word FROM blocked_words ORDER BY addedAt DESC")
    fun observeWords(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(word: BlockedWordEntity)

    @Query("DELETE FROM blocked_words WHERE word = :word")
    suspend fun delete(word: String)
}
