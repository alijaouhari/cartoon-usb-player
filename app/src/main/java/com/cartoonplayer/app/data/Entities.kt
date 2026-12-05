package com.cartoonplayer.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.io.File

@Entity(tableName = "shows")
data class ShowEntity(
    @PrimaryKey val id: String,
    val name: String,
    val posterUri: String?,
    val sortOrder: Int,
)

@Entity(tableName = "episodes", indices = [Index("showId")])
data class EpisodeEntity(
    /** Relative path inside the library, e.g. "Bluey/Season 01/ep1.mp4". Stable across rescans. */
    @PrimaryKey val id: String,
    val showId: String,
    /** Season folder name, or "" for videos sitting directly in the show folder. */
    val seasonName: String,
    val seasonOrder: Int,
    val episodeNumber: Int,
    val orderIndex: Int,
    val title: String,
    val uri: String,
    val size: Long,
    val modified: Long,
    /** Manually supplied image that matches the video file name. */
    val posterUri: String?,
    val thumbPath: String?,
    /** 0 = pending, 1 = done, 2 = failed. */
    val thumbState: Int,
)

/** Viewing history. Kept in its own table so rescans never touch it. */
@Entity(tableName = "progress")
data class ProgressEntity(
    @PrimaryKey val episodeId: String,
    val positionMs: Long,
    val durationMs: Long,
    val watched: Boolean,
    val lastPlayed: Long,
)

/** Image to show for this episode: manual image first, then generated thumbnail. */
fun EpisodeEntity.art(): Any? = posterUri ?: thumbPath?.let { File(it) }
