package com.cartoonplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cartoonplayer.app.LibraryUi
import com.cartoonplayer.app.ShowUi
import com.cartoonplayer.app.data.EpisodeEntity
import com.cartoonplayer.app.data.ProgressRules
import com.cartoonplayer.app.data.art

@Composable
fun ShowScreen(
    show: ShowUi,
    lib: LibraryUi,
    onBack: () -> Unit,
    onPlay: (episodeId: String, startOver: Boolean) -> Unit,
) {
    val episodes = lib.episodesByShow[show.id].orEmpty()
    val seasons = episodes.groupBy { it.seasonOrder }.toSortedMap()
    val pick = show.pick

    var selectedSeason by rememberSaveable(show.id) {
        mutableStateOf(pick?.episode?.seasonOrder ?: seasons.keys.firstOrNull() ?: 0)
    }
    if (selectedSeason !in seasons.keys) selectedSeason = seasons.keys.firstOrNull() ?: 0
    val visible = seasons[selectedSeason].orEmpty()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(170.dp),
        modifier = Modifier.fillMaxSize().background(Background),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(60.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(32.dp))
                }
                Text(
                    show.name,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 16.dp).weight(1f),
                )
            }
        }

        if (pick != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { onPlay(pick.episode.id, pick.allWatched) },
                        modifier = Modifier.height(64.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(30.dp))
                        Text(
                            when {
                                pick.allWatched -> "  Watch again"
                                pick.hasHistory -> "  Continue"
                                else -> "  Play"
                            },
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (pick.hasHistory && !pick.allWatched) {
                        OutlinedButton(
                            onClick = { onPlay(episodes.first().id, true) },
                            modifier = Modifier.height(64.dp),
                        ) { Text("Start over", fontSize = 18.sp) }
                    }
                }
            }
        }

        if (seasons.size > 1) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(seasons.keys.toList()) { order ->
                        val name = seasons[order]?.firstOrNull()?.seasonName.orEmpty().ifBlank { "Episodes" }
                        FilterChip(
                            selected = order == selectedSeason,
                            onClick = { selectedSeason = order },
                            label = { Text(name, fontSize = 18.sp, modifier = Modifier.padding(vertical = 10.dp)) },
                        )
                    }
                }
            }
        }

        items(visible, key = { it.id }) { ep ->
            EpisodeCard(ep, lib.progress[ep.id]) { onPlay(ep.id, false) }
        }
    }
}

@Composable
private fun EpisodeCard(
    ep: EpisodeEntity,
    progress: com.cartoonplayer.app.data.ProgressEntity?,
    onClick: () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        ArtImage(ep.art(), ep.title, Modifier.fillMaxSize())
        Box(
            Modifier.align(Alignment.TopStart).padding(8.dp).size(38.dp)
                .clip(CircleShape).background(Color(0xCC000000)),
            contentAlignment = Alignment.Center,
        ) {
            Text(ep.episodeNumber.toString(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
        }
        if (progress?.watched == true) {
            CheckBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        val fraction = ProgressRules.fraction(progress)
        if (fraction > 0f) {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color(0x66000000),
            )
        }
    }
}
