package com.kibelenny.scry.data

import android.content.Context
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
 * Schemas are exported to app/schemas/ (commit them). When the schema changes, bump [version]
 * and add a migration, or users lose their data on update.
 */
@Database(entities = [PlayedVideo::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playedVideos(): PlayedVideoDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "app.db").build()
    }
}
