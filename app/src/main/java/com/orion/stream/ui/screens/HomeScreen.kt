package com.orion.stream.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orion.stream.data.Video
import com.orion.stream.ui.BrandMark
import com.orion.stream.ui.HistoryCard
import com.orion.stream.ui.OrionTag
import com.orion.stream.ui.SectionTitle
import com.orion.stream.ui.VideoCard
import com.orion.stream.ui.theme.LocalOrionPalette

@Composable
fun HomeScreen(
    videos: List<Video>,
    onPlay: (Video) -> Unit,
    onAdd: () -> Unit,
    onSearch: () -> Unit,
    onSeeAll: () -> Unit,
    onToggleFavorite: (Video) -> Unit
) {
    val palette = LocalOrionPalette.current
    val added = remember(videos) { videos.sortedByDescending { it.addedAt } }
    val recent = remember(videos) {
        videos.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }
    }
    val continueWatching = remember(recent) { recent.filter { it.inProgress } }
    val favoritesCount = remember(videos) { videos.count { it.favorite } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(size = 44.dp)
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ORION STREAM",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        text = "Your private streaming library",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                IconButton(onClick = onSearch) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search library", tint = palette.textPrimary)
                }
            }
        }

        if (videos.isEmpty()) {
            item(key = "onboarding") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    palette.primary.copy(alpha = 0.36f),
                                    palette.secondary.copy(alpha = 0.22f),
                                    palette.surfaceHigh
                                )
                            )
                        )
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), RoundedCornerShape(28.dp))
                        .padding(22.dp)
                ) {
                    Column {
                        OrionTag(
                            text = "NO LOGIN  •  NO CLOUD",
                            background = Color.Black.copy(alpha = 0.28f),
                            contentColor = Color.White
                        )
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "Your cinema.\nYour links.",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Add a video link once. ORION STREAM keeps your library, favorites, and resume points on this device only.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onAdd,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF0A1020)
                                )
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Add first link", fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = onSearch,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text("Search", color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            OrionTag(text = "MP4", background = Color.Black.copy(alpha = 0.28f), contentColor = Color.White.copy(alpha = 0.9f))
                            OrionTag(text = "HLS / M3U8", background = Color.Black.copy(alpha = 0.28f), contentColor = Color.White.copy(alpha = 0.9f))
                            OrionTag(text = "DASH", background = Color.Black.copy(alpha = 0.28f), contentColor = Color.White.copy(alpha = 0.9f))
                        }
                    }
                }
            }
        } else {
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    palette.primary.copy(alpha = 0.34f),
                                    palette.secondary.copy(alpha = 0.20f),
                                    palette.surfaceHigh
                                )
                            )
                        )
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = if (palette.isDark) 0.09f else 0.25f)), RoundedCornerShape(26.dp))
                        .padding(20.dp)
                ) {
                    Column {
                        OrionTag(
                            text = "WELCOME BACK",
                            background = Color.Black.copy(alpha = 0.28f),
                            contentColor = Color.White
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (continueWatching.isNotEmpty()) "Pick up where you left off." else "Your next stream is waiting.",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Everything here is saved locally for MAHMUD UDAY's personal use.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            item(key = "stats") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Saved", videos.size.toString(), Modifier.weight(1f))
                    StatCard("Favorites", favoritesCount.toString(), Modifier.weight(1f))
                    StatCard("In progress", continueWatching.size.toString(), Modifier.weight(1f))
                }
            }

            if (continueWatching.isNotEmpty()) {
                item(key = "continue-title") {
                    SectionTitle(
                        title = "Continue watching",
                        subtitle = "Resume from your last position.",
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                item(key = "continue-row") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(continueWatching, key = { "continue-${it.id}" }) { video ->
                            HistoryCard(video = video, onClick = { onPlay(video) })
                        }
                    }
                }
            }

            if (recent.isNotEmpty()) {
                item(key = "recent-title") {
                    SectionTitle(
                        title = "Recently played",
                        subtitle = "Your latest viewing activity.",
                        actionLabel = "See all",
                        onAction = onSeeAll,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(recent.take(4), key = { "recent-${it.id}" }) { video ->
                    VideoCard(
                        video = video,
                        onClick = { onPlay(video) },
                        onToggleFavorite = { onToggleFavorite(video) }
                    )
                }
            } else {
                item(key = "nothing-played") {
                    Text(
                        text = "Nothing played yet. Tap a saved video to start watching.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            item(key = "added-title") {
                SectionTitle(
                    title = "Recently added",
                    subtitle = if (continueWatching.isNotEmpty()) "Newest links in your library." else "Start with one of these.",
                    actionLabel = "Library",
                    onAction = onSeeAll,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(added.take(6), key = { "added-${it.id}" }) { video ->
                VideoCard(
                    video = video,
                    onClick = { onPlay(video) },
                    onToggleFavorite = { onToggleFavorite(video) }
                )
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalOrionPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface)
            .border(BorderStroke(1.dp, palette.outline.copy(alpha = 0.55f)), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 13.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = palette.primary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1
        )
    }
}
