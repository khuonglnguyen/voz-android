package com.vozreader.app.data.local

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    /** Dòng đang đọc dở trong trang (key item của LazyColumn) và độ lệch, để mở lại đúng chỗ. */
    val lastReadKey: String? = null,
    @ColumnInfo(defaultValue = "0") val lastReadOffset: Int = 0,
    /** Số trả lời đã biết, làm mốc tính bài mới khi thread chưa có trong lịch sử đọc (null: chưa biết). */
    val knownReplies: Int? = null,
)

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE threadId = :id)")
    fun observeIsSaved(id: String): Flow<Boolean>

    @Query("SELECT * FROM bookmarks WHERE threadId = :id")
    suspend fun get(id: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BookmarkEntity)

    /** Sang trang khác thì bỏ mốc đọc cũ (mốc chỉ đúng với trang đã ghi nó). */
    @Query(
        "UPDATE bookmarks SET lastReadKey = CASE WHEN lastPage = :page THEN lastReadKey ELSE NULL END, " +
            "lastPage = :page, totalPages = :total WHERE threadId = :id",
    )
    suspend fun updateProgress(id: String, page: Int, total: Int)

    @Query("UPDATE bookmarks SET totalPages = :total WHERE threadId = :id")
    suspend fun updateTotalPages(id: String, total: Int)

    @Query(
        "UPDATE bookmarks SET lastPage = :page, lastReadKey = :key, lastReadOffset = :offset " +
            "WHERE threadId = :id",
    )
    suspend fun updateReadPosition(id: String, page: Int, key: String?, offset: Int)

    @Query("UPDATE bookmarks SET knownReplies = :replies WHERE threadId = :id")
    suspend fun updateKnownReplies(id: String, replies: Int)

    /** Đặt mốc lần đầu, không đè mốc đã có. */
    @Query("UPDATE bookmarks SET knownReplies = :replies WHERE threadId = :id AND knownReplies IS NULL")
    suspend fun initKnownReplies(id: String, replies: Int)

    @Query("DELETE FROM bookmarks WHERE threadId = :id")
    suspend fun delete(id: String)
}

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bookmarks ADD COLUMN lastReadKey TEXT")
        db.execSQL("ALTER TABLE bookmarks ADD COLUMN lastReadOffset INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `history` (`threadId` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                "`url` TEXT NOT NULL, `forumName` TEXT, `authorName` TEXT, `authorAvatar` TEXT, " +
                "`lastPage` INTEGER NOT NULL, `totalPages` INTEGER NOT NULL, `lastReadKey` TEXT, " +
                "`lastReadOffset` INTEGER NOT NULL, `knownReplies` INTEGER, `readAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`threadId`))",
        )
    }
}

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `hidden_users` (`name` TEXT NOT NULL, `hiddenAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`name`))",
        )
    }
}

private val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pinned_forums` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                "`url` TEXT NOT NULL, `pinnedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `blocked_words` (`word` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`word`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `search_history` (`keyword` TEXT NOT NULL, `searchedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`keyword`))",
        )
    }
}

private val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bookmarks ADD COLUMN knownReplies INTEGER")
    }
}

private val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `followed_users` (`name` TEXT NOT NULL, `followedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`name`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `followed_words` (`word` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`word`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `hidden_forums` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                "`hiddenAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
    }
}

private val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `summaries` (`threadId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`text` TEXT NOT NULL, `postCount` INTEGER NOT NULL, `pages` TEXT NOT NULL, " +
                "`totalPages` INTEGER NOT NULL, `provider` TEXT NOT NULL, `model` TEXT NOT NULL, " +
                "PRIMARY KEY(`threadId`, `createdAt`))",
        )
    }
}

@Database(
    entities = [
        BookmarkEntity::class, HistoryEntity::class, HiddenUserEntity::class,
        PinnedForumEntity::class, BlockedWordEntity::class, SearchHistoryEntity::class,
        FollowedUserEntity::class, FollowedWordEntity::class, HiddenForumEntity::class,
        SummaryEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookmarks(): BookmarkDao
    abstract fun history(): HistoryDao
    abstract fun hiddenUsers(): HiddenUserDao
    abstract fun pinnedForums(): PinnedForumDao
    abstract fun blockedWords(): BlockedWordDao
    abstract fun searchHistory(): SearchHistoryDao
    abstract fun following(): FollowingDao
    abstract fun hiddenForums(): HiddenForumDao
    abstract fun summaries(): SummaryDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "vozreader.db")
                .addMigrations(
                    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7,
                    MIGRATION_7_8,
                )
                .build()
    }
}
