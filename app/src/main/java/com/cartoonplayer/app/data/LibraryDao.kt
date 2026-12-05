package com.cartoonplayer.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Query("SELECT * FROM shows ORDER BY sortOrder")
    fun observeShows(): Flow<List<ShowEntity>>

    @Query("SELECT * FROM episodes ORDER BY showId, orderIndex")
    fun observeEpisodes(): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM progress")
    fun observeProgress(): Flow<List<ProgressEntity>>

    @Query("SELECT * FROM episodes")
    suspend fun allEpisodes(): List<EpisodeEntity>

    @Query("SELECT id FROM shows")
    suspend fun allShowIds(): List<String>

    @Query("SELECT COUNT(*) FROM episodes")
    suspend fun episodeCount(): Int

    @Query("SELECT * FROM episodes WHERE thumbState = 0 AND posterUri IS NULL ORDER BY orderIndex, showId")
    suspend fun pendingThumbs(): List<EpisodeEntity>

    @Query("UPDATE episodes SET thumbPath = :path, thumbState = :state WHERE id = :id")
    suspend fun setThumb(id: String, path: String?, state: Int)

    @Query("SELECT thumbPath FROM episodes WHERE thumbPath IS NOT NULL")
    suspend fun allThumbPaths(): List<String>

    @Upsert
    suspend fun upsertShows(list: List<ShowEntity>)

    @Upsert
    suspend fun upsertEpisodes(list: List<EpisodeEntity>)

    @Upsert
    suspend fun upsertProgress(p: ProgressEntity)

    @Query("SELECT * FROM progress WHERE episodeId = :id")
    suspend fun progressFor(id: String): ProgressEntity?

    @Query("DELETE FROM episodes WHERE id IN (:ids)")
    suspend fun deleteEpisodes(ids: List<String>)

    @Query("DELETE FROM shows WHERE id IN (:ids)")
    suspend fun deleteShows(ids: List<String>)

    @Query("DELETE FROM episodes")
    suspend fun clearEpisodes()

    @Query("DELETE FROM shows")
    suspend fun clearShows()
}

@Database(
    entities = [ShowEntity::class, EpisodeEntity::class, ProgressEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): LibraryDao
}
