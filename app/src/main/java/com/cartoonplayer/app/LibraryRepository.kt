package com.cartoonplayer.app

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.cartoonplayer.app.art.ThumbnailGenerator
import com.cartoonplayer.app.data.AppDatabase
import com.cartoonplayer.app.data.EpisodeEntity
import com.cartoonplayer.app.data.Prefs
import com.cartoonplayer.app.data.ProgressRules
import com.cartoonplayer.app.data.ShowEntity
import com.cartoonplayer.app.scan.LibraryBuilder
import com.cartoonplayer.app.scan.SafDirSource
import com.cartoonplayer.app.scan.ScannedShow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

enum class StorageStatus { Checking, Ok, Empty, Disconnected, NoFolder }

class LibraryRepository(
    private val context: Context,
    db: AppDatabase,
    private val prefs: Prefs,
    private val scope: CoroutineScope,
) {
    private val dao = db.dao()
    private val database = db

    val shows = dao.observeShows()
    val episodes = dao.observeEpisodes()
    val progress = dao.observeProgress()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    private val _status = MutableStateFlow(StorageStatus.Checking)
    val status: StateFlow<StorageStatus> = _status

    @Volatile
    var lastScanAt = 0L
        private set

    private val scanMutex = Mutex()
    private var thumbJob: Job? = null

    private data class ProgressUpdate(val id: String, val pos: Long, val dur: Long, val ended: Boolean, val at: Long)

    private val progressQueue = Channel<ProgressUpdate>(Channel.UNLIMITED)

    init {
        // One consumer keeps progress writes strictly in order.
        scope.launch(Dispatchers.IO) {
            for (u in progressQueue) {
                try {
                    val old = dao.progressFor(u.id)
                    val dur = if (u.dur > 0) u.dur else (old?.durationMs ?: 0L)
                    dao.upsertProgress(ProgressRules.build(u.id, u.pos, dur, u.ended, u.at))
                } catch (e: Exception) {
                    Log.w(TAG, "Could not save progress", e)
                }
            }
        }
    }

    fun saveProgress(episodeId: String, positionMs: Long, durationMs: Long, ended: Boolean) {
        progressQueue.trySend(ProgressUpdate(episodeId, positionMs, durationMs, ended, System.currentTimeMillis()))
    }

    fun requestScan() {
        scope.launch { scan() }
    }

    suspend fun scan() = scanMutex.withLock {
        val tree = prefs.treeUri
        if (tree == null) {
            _status.value = StorageStatus.NoFolder
            return@withLock
        }
        _scanning.value = true
        try {
            val scanned = withContext(Dispatchers.IO) {
                val source = SafDirSource(context, Uri.parse(tree))
                LibraryBuilder.build(source, source.rootId)
            }
            val hadData = dao.episodeCount() > 0
            if (scanned.isEmpty() && hadData) {
                // Looks like the drive went away rather than a deliberately empty library.
                _status.value = StorageStatus.Disconnected
            } else {
                applyScan(scanned)
                _status.value = if (scanned.isEmpty()) StorageStatus.Empty else StorageStatus.Ok
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Scan failed", e)
            _status.value = StorageStatus.Disconnected
        } finally {
            lastScanAt = System.currentTimeMillis()
            _scanning.value = false
        }
        startThumbnails()
    }

    private suspend fun applyScan(scanned: List<ScannedShow>) {
        val staleThumbs = ArrayList<String>()
        database.withTransaction {
            val existing = dao.allEpisodes().associateBy { it.id }
            val eps = ArrayList<EpisodeEntity>()
            for (show in scanned) {
                for (e in show.episodes) {
                    val old = existing[e.id]
                    val unchanged = old != null && old.size == e.size && old.modified == e.modified
                    var thumbPath: String? = null
                    var thumbState = 0
                    if (old != null) {
                        if (unchanged) {
                            thumbPath = old.thumbPath
                            thumbState = old.thumbState
                            if (thumbPath != null && !File(thumbPath).exists()) {
                                thumbPath = null
                                thumbState = 0
                            }
                        } else {
                            old.thumbPath?.let { staleThumbs += it }
                        }
                    }
                    eps += EpisodeEntity(
                        id = e.id,
                        showId = show.id,
                        seasonName = e.seasonName,
                        seasonOrder = e.seasonOrder,
                        episodeNumber = e.episodeNumber,
                        orderIndex = e.orderIndex,
                        title = e.title,
                        uri = e.uri,
                        size = e.size,
                        modified = e.modified,
                        posterUri = e.posterUri,
                        thumbPath = thumbPath,
                        thumbState = thumbState,
                    )
                }
            }
            val newIds = eps.mapTo(HashSet()) { it.id }
            val removed = existing.values.filter { it.id !in newIds }
            removed.forEach { r -> r.thumbPath?.let { staleThumbs += it } }
            removed.map { it.id }.chunked(500).forEach { dao.deleteEpisodes(it) }

            val showIds = scanned.mapTo(HashSet()) { it.id }
            dao.allShowIds().filter { it !in showIds }.chunked(500).forEach { dao.deleteShows(it) }

            dao.upsertShows(scanned.mapIndexed { i, s -> ShowEntity(s.id, s.name, s.posterUri, i) })
            dao.upsertEpisodes(eps)
        }
        staleThumbs.forEach { File(it).delete() }
    }

    /** Forget the current library (history is kept) when the parent switches folders. */
    suspend fun resetLibrary() {
        scanMutex.withLock {
            val paths = dao.allThumbPaths()
            database.withTransaction {
                dao.clearEpisodes()
                dao.clearShows()
            }
            paths.forEach { File(it).delete() }
            _status.value = StorageStatus.Checking
        }
    }

    @Synchronized
    fun startThumbnails() {
        if (thumbJob?.isActive == true) return
        thumbJob = scope.launch(Dispatchers.IO) {
            while (true) {
                val pending = dao.pendingThumbs()
                if (pending.isEmpty()) break
                for (ep in pending) {
                    val out = thumbFile(ep)
                    val ok = try {
                        ThumbnailGenerator.generate(context, Uri.parse(ep.uri), out)
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Thumbnail failed for ${ep.id}", e)
                        false
                    }
                    if (ok) {
                        dao.setThumb(ep.id, out.absolutePath, 1)
                    } else if (isStorageReachable()) {
                        dao.setThumb(ep.id, null, 2)
                    } else {
                        // Drive is gone: stop and retry on the next scan instead of marking failures.
                        return@launch
                    }
                }
            }
        }
    }

    private fun isStorageReachable(): Boolean {
        val tree = prefs.treeUri ?: return false
        return try {
            val s = SafDirSource(context, Uri.parse(tree))
            s.list(s.rootId)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun thumbFile(ep: EpisodeEntity): File {
        val sha = MessageDigest.getInstance("SHA-1").digest(ep.id.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(16)
        return File(context.filesDir, "thumbs/${sha}_${ep.modified}.jpg")
    }

    private companion object {
        const val TAG = "LibraryRepository"
    }
}
