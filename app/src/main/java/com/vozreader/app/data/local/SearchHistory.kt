package com.vozreader.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Từ khoá đã tìm trên voz, để tìm lại mà không phải gõ. */
@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val keyword: String,
    val searchedAt: Long,
)

@Dao
interface SearchHistoryDao {
    @Query("SELECT keyword FROM search_history ORDER BY searchedAt DESC")
    fun observeKeywords(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE keyword = :keyword")
    suspend fun delete(keyword: String)

    @Query("DELETE FROM search_history")
    suspend fun clear()

    /** Chỉ giữ [keep] từ khoá tìm gần nhất. */
    @Query(
        "DELETE FROM search_history WHERE keyword NOT IN " +
            "(SELECT keyword FROM search_history ORDER BY searchedAt DESC LIMIT :keep)",
    )
    suspend fun trim(keep: Int)
}
