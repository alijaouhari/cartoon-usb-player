package com.cartoonplayer.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.cartoonplayer.app.data.EpisodeEntity
import com.cartoonplayer.app.data.art
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Call inside key(episode.id) so every episode gets a fresh player. */
@Composable
fun PlayerScreen(
    episode: EpisodeEntity,
    startMs: Long,
    next: EpisodeEntity?,
    onSave: (positionMs: Long, durationMs: Long, ended: Boolean) -> Unit,
    onNext: () -> Unit,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val save by rememberUpdatedState(onSave)
    val goNext by rememberUpdatedState(onNext)

    var ended by remember { mutableStateOf(false) }
    var cancelled by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var countdown by remember { mutableIntStateOf(5) }

    val player = remember {
        ExoPlayer.Builder(context)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    true,
                )
                setMediaItem(MediaItem.fromUri(episode.uri), startMs)
                prepare()
                playWhenReady = true
            }
    }

    fun duration(): Long = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && !ended) {
                    ended = true
                    val d = duration()
                    save(d, d, true)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        }
        player.addListener(listener)
        onDispose {
            if (!ended && !failed) save(player.currentPosition, duration(), false)
            player.removeListener(listener)
            player.release()
        }
    }

    // Save position every few seconds while playing.
    LaunchedEffect(player) {
        while (isActive) {
            delay(5_000)
            if (player.isPlaying && !ended) save(player.currentPosition, duration(), false)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        player.pause()
        if (!ended && !failed) save(player.currentPosition, duration(), false)
    }

    // Full screen while playing.
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    LaunchedEffect(ended, cancelled) {
        if (ended && !cancelled && next != null) {
            for (i in 5 downTo 1) {
                countdown = i
                delay(1_000)
            }
            goNext()
        }
    }

    BackHandler { onExit() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    keepScreenOn = true
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { v -> controlsVisible = v == View.VISIBLE },
                    )
                }
            },
            update = { it.useController = !ended && !failed },
            onRelease = { it.player = null },
        )

        AnimatedVisibility(visible = controlsVisible && !ended && !failed, modifier = Modifier.align(Alignment.TopStart)) {
            IconButton(
                onClick = onExit,
                modifier = Modifier.padding(16.dp).size(60.dp).clip(CircleShape).background(Color(0x99000000)),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(32.dp))
            }
        }

        if (failed) {
            Overlay {
                Text("This video can't be played", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (next != null) {
                        Button(onClick = { goNext() }, modifier = Modifier.height(60.dp)) { Text("Next episode", fontSize = 18.sp) }
                    }
                    OutlinedButton(onClick = onExit, modifier = Modifier.height(60.dp)) { Text("Back", fontSize = 18.sp) }
                }
            }
        } else if (ended) {
            Overlay {
                if (next != null && !cancelled) {
                    Text("Next episode in $countdown", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    ArtImage(next.art(), next.title, Modifier.width(280.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp)))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Button(onClick = { goNext() }, modifier = Modifier.height(60.dp)) { Text("Play now", fontSize = 18.sp) }
                        OutlinedButton(onClick = { cancelled = true }, modifier = Modifier.height(60.dp)) { Text("Cancel", fontSize = 18.sp) }
                    }
                } else {
                    Text(if (next == null) "The end" else "Paused", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (next != null) {
                            Button(onClick = { goNext() }, modifier = Modifier.height(60.dp)) { Text("Next episode", fontSize = 18.sp) }
                        }
                        OutlinedButton(
                            onClick = {
                                player.seekTo(0)
                                player.play()
                                ended = false
                                cancelled = false
                            },
                            modifier = Modifier.height(60.dp),
                        ) { Text("Watch again", fontSize = 18.sp) }
                        OutlinedButton(onClick = onExit, modifier = Modifier.height(60.dp)) { Text("Back", fontSize = 18.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Overlay(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            content()
        }
    }
}
