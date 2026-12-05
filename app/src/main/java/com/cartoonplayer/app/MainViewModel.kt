package com.cartoonplayer.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cartoonplayer.app.data.ContinueLogic
import com.cartoonplayer.app.data.EpisodeEntity
import com.cartoonplayer.app.data.ProgressEntity
import com.cartoonplayer.app.data.art
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data class ShowDetail(val showId: String) : Screen
    data class Player(val episodeId: String, val startOver: Boolean) : Screen
}

data class ShowUi(
    val id: String,
    val name: String,
    val art: Any?,
    val episodeCount: Int,
    val pick: ContinueLogic.Pick?,
)

data class ContinueItem(
    val show: ShowUi,
    val episode: EpisodeEntity,
    val fraction: Float,
    val lastPlayed: Long,
)

data class LibraryUi(
    val shows: List<ShowUi> = emptyList(),
    val continueItems: List<ContinueItem> = emptyList(),
    val episodesById: Map<String, EpisodeEntity> = emptyMap(),
    val episodesByShow: Map<String, List<EpisodeEntity>> = emptyMap(),
    val progress: Map<String, ProgressEntity> = emptyMap(),
    val loaded: Boolean = false,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val cartoonApp = app as CartoonApp
    private val repo = cartoonApp.repository
    private val prefs = cartoonApp.prefs

    val treeUri = MutableStateFlow(prefs.treeUri)
    val hasPin = MutableStateFlow(prefs.hasPin)
    val kidsLock = MutableStateFlow(prefs.kidsLock)

    val scanning = repo.scanning
    val status = repo.status

    private val _stack = MutableStateFlow<List<Screen>>(listOf(Screen.Home))
    val stack: StateFlow<List<Screen>> = _stack

    val library: StateFlow<LibraryUi> = combine(repo.shows, repo.episodes, repo.progress) { shows, eps, prog ->
        val progress = prog.associateBy { it.episodeId }
        val byShow = eps.groupBy { it.showId }
        val showUis = shows.map { s ->
            val list = byShow[s.id].orEmpty()
            ShowUi(
                id = s.id,
                name = s.name,
                art = s.posterUri ?: list.firstNotNullOfOrNull { it.art() },
                episodeCount = list.size,
                pick = ContinueLogic.pick(list, progress),
            )
        }
        val cont = showUis.mapNotNull { s ->
            val p = s.pick ?: return@mapNotNull null
            if (!p.hasHistory || p.allWatched) null
            else ContinueItem(s, p.episode, p.fraction, p.lastPlayed)
        }.sortedByDescending { it.lastPlayed }
        LibraryUi(showUis, cont, eps.associateBy { it.id }, byShow, progress, true)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, LibraryUi())

    init {
        repo.requestScan()
    }

    val setupComplete: Boolean get() = treeUri.value != null && hasPin.value

    // Navigation

    fun openShow(id: String) = push(Screen.ShowDetail(id))
    fun play(episodeId: String, startOver: Boolean = false) = push(Screen.Player(episodeId, startOver))

    fun playNext(episodeId: String) {
        _stack.value = _stack.value.dropLast(1) + Screen.Player(episodeId, false)
    }

    private fun push(s: Screen) {
        _stack.value = _stack.value + s
    }

    /** Returns true if it went back, false if already at Home. */
    fun back(): Boolean {
        val cur = _stack.value
        if (cur.size <= 1) return false
        _stack.value = cur.dropLast(1)
        return true
    }

    // Library

    fun rescan() = repo.requestScan()

    fun rescanIfStale() {
        if (_stack.value.last() is Screen.Player) return
        if (treeUri.value == null) return
        if (System.currentTimeMillis() - repo.lastScanAt > 60_000 && !repo.scanning.value) repo.requestScan()
    }

    fun onFolderChosen(uri: String) {
        viewModelScope.launch {
            val changed = prefs.treeUri != uri
            if (changed) repo.resetLibrary()
            prefs.treeUri = uri
            treeUri.value = uri
            repo.scan()
        }
    }

    fun saveProgress(episodeId: String, positionMs: Long, durationMs: Long, ended: Boolean) =
        repo.saveProgress(episodeId, positionMs, durationMs, ended)

    // Parent controls

    fun setPin(pin: String) {
        prefs.setPin(pin)
        hasPin.value = true
    }

    fun checkPin(pin: String) = prefs.checkPin(pin)

    fun setKidsLock(on: Boolean) {
        prefs.kidsLock = on
        kidsLock.value = on
    }
}
