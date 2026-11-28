package com.luminous.browser.data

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
data class Bookmark(
    @PrimaryKey val url: String,
    val title: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history")
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val visitedAt: Long = System.currentTimeMillis(),
    val isPrivate: Boolean = false
)

@Dao
interface BrowserDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC") fun bookmarks(): Flow<List<Bookmark>>
    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)") suspend fun isBookmarked(url: String): Boolean
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveBookmark(bookmark: Bookmark)
    @Query("DELETE FROM bookmarks WHERE url = :url") suspend fun deleteBookmark(url: String)
    @Query("SELECT * FROM history WHERE isPrivate = 0 ORDER BY visitedAt DESC LIMIT 80") fun history(): Flow<List<HistoryEntry>>
    @Insert suspend fun addHistory(entry: HistoryEntry)
    @Query("DELETE FROM history WHERE isPrivate = 0") suspend fun clearHistory()
}

@Database(entities = [Bookmark::class, HistoryEntry::class], version = 1, exportSchema = false)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun dao(): BrowserDao
    companion object {
        @Volatile private var instance: BrowserDatabase? = null
        fun get(context: Context): BrowserDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, BrowserDatabase::class.java, "luminous.db")
                .build().also { instance = it }
        }
    }
}
