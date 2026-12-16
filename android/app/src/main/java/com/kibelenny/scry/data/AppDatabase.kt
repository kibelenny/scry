package com.kibelenny.scry.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** A video sent to the TV, newest first in "Recently played". */
@Entity(tableName = "played_videos")
data class PlayedVideo(
    @PrimaryKey val videoId: String,
    val title: String,
    val playedAt: Long = System.currentTimeMillis(),
)

@Dao
interface PlayedVideoDao {
    @Query("SELECT * FROM played_videos ORDER BY playedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<PlayedVideo>>

    @Query("SELECT * FROM played_videos WHERE videoId = :videoId")
    suspend fun find(videoId: String): PlayedVideo?

    @Upsert
    suspend fun upsert(video: PlayedVideo)

    @Query("DELETE FROM played_videos")
    suspend fun clear()
}

/**
 * A YouTube search and its results (as JSON), so asking again uses no quota. [query] is normalised
 * (trimmed, lowercase); [display] is what was typed, for "Recent searches".
 */
@Entity(tableName = "searches")
data class CachedSearch(
    @PrimaryKey val query: String,
    val display: String,
    val resultsJson: String,
    val fetchedAt: Long,
    val usedAt: Long,
)

@Dao
interface SearchDao {
    @Query("SELECT * FROM searches WHERE query = :query")
    suspend fun find(query: String): CachedSearch?

    @Upsert
    suspend fun upsert(search: CachedSearch)

    @Query("UPDATE searches SET usedAt = :at, display = :display WHERE query = :query")
    suspend fun touch(query: String, display: String, at: Long)

    @Query("SELECT display FROM searches ORDER BY usedAt DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<String>

    @Query("DELETE FROM searches")
    suspend fun clear()
}

/**
 * Schemas are exported to app/schemas/ (commit them). When the schema changes, bump [version]
 * and add a migration, or users lose their data on update.
 */
@Database(
    entities = [PlayedVideo::class, CachedSearch::class],
    version = 2,
    exportSchema = true,
    // 2: the search cache table.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playedVideos(): PlayedVideoDao
    abstract fun searches(): SearchDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "app.db").build()
    }
}
