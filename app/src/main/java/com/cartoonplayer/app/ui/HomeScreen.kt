package com.cartoonplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cartoonplayer.app.ContinueItem
import com.cartoonplayer.app.LibraryUi
import com.cartoonplayer.app.StorageStatus
import com.cartoonplayer.app.data.art

@Composable
fun HomeScreen(
    lib: LibraryUi,
    status: StorageStatus,
    scanning: Boolean,
    onShow: (String) -> Unit,
    onContinue: (ContinueItem) -> Unit,
    onRetry: () -> Unit,
    onSecret: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(200.dp),
        modifier = Modifier.fillMaxSize().background(Background),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Long-press the title to open the parent menu.
                Text(
                    "Cartoons",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.pointerInput(Unit) {
                        detectTapGestures(onLongPress = { onSecret() })
                    }.padding(vertical = 4.dp, horizontal = 4.dp),
                )
                if (scanning) CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 3.dp)
            }
        }

        if (status == StorageStatus.Disconnected) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.errorContainer).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Can't reach the cartoons. Check the SD card or drive.",
                        modifier = Modifier.weight(1f),
                        fontSize = 16.sp,
                    )
                    Button(onClick = onRetry) { Text("Try again") }
                }
            }
        }

        if (lib.continueItems.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    SectionTitle("Keep watching")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(lib.continueItems, key = { it.episode.id }) { item ->
                            ContinueCard(item) { onContinue(item) }
                        }
                    }
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("All cartoons") }

        if (lib.shows.isEmpty() && lib.loaded && !scanning) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "No cartoons found yet.\nCopy show folders into the folder you chose, then ask a parent to rescan.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }

        items(lib.shows, key = { it.id }) { show ->
            ShowCard(show) { onShow(show.id) }
        }
    }
}

@Composable
private fun ContinueCard(item: ContinueItem, onClick: () -> Unit) {
    Box(
        Modifier.width(280.dp).aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        ArtImage(item.episode.art() ?: item.show.art, item.show.name, Modifier.fillMaxSize())
        BottomShade(Modifier.align(Alignment.BottomCenter).fillMaxWidth().aspectRatio(4f))
        PlayBadge(Modifier.align(Alignment.Center))
        Text(
            item.show.name,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 12.dp, end = 12.dp),
        )
        if (item.fraction > 0f) {
            LinearProgressIndicator(
                progress = { item.fraction },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color(0x66000000),
            )
        }
    }
}
