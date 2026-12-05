package com.cartoonplayer.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.cartoonplayer.app.data.ProgressRules
import com.cartoonplayer.app.ui.Background
import com.cartoonplayer.app.ui.CartoonTheme
import com.cartoonplayer.app.ui.HomeScreen
import com.cartoonplayer.app.ui.ParentMenu
import com.cartoonplayer.app.ui.PinDialog
import com.cartoonplayer.app.ui.PlayerScreen
import com.cartoonplayer.app.ui.SetupScreen
import com.cartoonplayer.app.ui.ShowScreen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                // Keep only the permission we need.
                contentResolver.persistedUriPermissions
                    .filter { it.uri != uri }
                    .forEach {
                        try {
                            contentResolver.releasePersistableUriPermission(it.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        } catch (_: Exception) {
                        }
                    }
            } catch (_: Exception) {
            }
            vm.onFolderChosen(uri.toString())
        }
        applyLock()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CartoonTheme {
                Surface(Modifier.fillMaxSize(), color = Background) { App() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyLock()
        vm.rescanIfStale()
    }

    private fun applyLock() {
        if (vm.kidsLock.value && vm.setupComplete) {
            try {
                startLockTask()
            } catch (_: Exception) {
            }
        }
    }

    private fun releaseLock() {
        try {
            stopLockTask()
        } catch (_: Exception) {
        }
    }

    private fun pickFolder() {
        releaseLock() // the system picker can't open while the app is pinned
        folderPicker.launch(null)
    }

    @androidx.compose.runtime.Composable
    private fun App() {
        val treeUri by vm.treeUri.collectAsState()
        val hasPin by vm.hasPin.collectAsState()
        val kidsLock by vm.kidsLock.collectAsState()
        val stack by vm.stack.collectAsState()
        val lib by vm.library.collectAsState()
        val status by vm.status.collectAsState()
        val scanning by vm.scanning.collectAsState()

        var pinDialog by remember { mutableStateOf(false) }
        var menu by remember { mutableStateOf(false) }

        val setupDone = treeUri != null && hasPin
        LaunchedEffect(setupDone, kidsLock) {
            if (setupDone && kidsLock) applyLock() else if (!kidsLock) releaseLock()
        }

        if (!setupDone) {
            SetupScreen(
                folderChosen = treeUri != null,
                onPickFolder = { pickFolder() },
                onSetPin = { vm.setPin(it) },
            )
            return
        }

        BackHandler {
            if (!vm.back() && !kidsLock) finish()
        }

        when (val screen = stack.last()) {
            Screen.Home -> HomeScreen(
                lib = lib,
                status = status,
                scanning = scanning,
                onShow = vm::openShow,
                onContinue = { vm.play(it.episode.id) },
                onRetry = vm::rescan,
                onSecret = { pinDialog = true },
            )

            is Screen.ShowDetail -> {
                val show = lib.shows.firstOrNull { it.id == screen.showId }
                if (show == null) {
                    LaunchedEffect(lib.loaded) { if (lib.loaded) vm.back() }
                } else {
                    ShowScreen(
                        show = show,
                        lib = lib,
                        onBack = { vm.back() },
                        onPlay = { id, startOver -> vm.play(id, startOver) },
                    )
                }
            }

            is Screen.Player -> {
                val ep = lib.episodesById[screen.episodeId]
                if (ep == null) {
                    LaunchedEffect(lib.loaded) { if (lib.loaded) vm.back() }
                } else {
                    val siblings = lib.episodesByShow[ep.showId].orEmpty()
                    val next = siblings.getOrNull(siblings.indexOfFirst { it.id == ep.id } + 1)
                    key(ep.id) {
                        val startMs = remember {
                            if (screen.startOver) 0L else ProgressRules.resumePosition(lib.progress[ep.id])
                        }
                        PlayerScreen(
                            episode = ep,
                            startMs = startMs,
                            next = next,
                            onSave = { pos, dur, ended -> vm.saveProgress(ep.id, pos, dur, ended) },
                            onNext = { if (next != null) vm.playNext(next.id) },
                            onExit = { vm.back() },
                        )
                    }
                }
            }
        }

        if (pinDialog) {
            PinDialog(
                onDismiss = { pinDialog = false },
                onCheck = vm::checkPin,
                onSuccess = {
                    pinDialog = false
                    menu = true
                },
            )
        }
        if (menu) {
            ParentMenu(
                kidsLock = kidsLock,
                onRescan = vm::rescan,
                onChangeFolder = { pickFolder() },
                onToggleLock = { vm.setKidsLock(!kidsLock) },
                onExitApp = {
                    menu = false
                    releaseLock()
                    finishAffinity()
                },
                onDismiss = { menu = false },
            )
        }
    }
}
