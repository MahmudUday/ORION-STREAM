package com.orion.stream.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.orion.stream.data.Video
import com.orion.stream.ui.EmptyState
import com.orion.stream.ui.VideoCard
import com.orion.stream.ui.orionTextFieldColors
import com.orion.stream.ui.theme.LocalOrionPalette

@Composable
fun LibraryScreen(
    videos: List<Video>,
    onPlay: (Video) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Video) -> Unit,
    onDelete: (Video) -> Unit,
    onToggleFavorite: (Video) -> Unit
) {
    val palette = LocalOrionPalette.current
    val sorted = remember(videos) { videos.sortedByDescending { it.addedAt } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "library-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "My Library",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (sorted.isEmpty()) "No saved videos yet" else "${sorted.size} saved video${if (sorted.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Button(
                    onClick = onAdd,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onAccent),
                    contentPadding = PaddingValues(horizontal = 15.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Add", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (sorted.isEmpty()) {
            item(key = "library-empty") {
                EmptyState(
                    icon = Icons.Rounded.VideoLibrary,
                    title = "Build your library",
                    message = "Add an MP4, M3U8 / HLS, DASH, or YouTube link. Give it a title and an optional thumbnail.",
                    actionLabel = "Add first video",
                    onAction = onAdd,
                    modifier = Modifier.padding(top = 26.dp)
                )
            }
        } else {
            items(sorted, key = { it.id }) { video ->
                VideoCard(
                    video = video,
                    onClick = { onPlay(video) },
                    onToggleFavorite = { onToggleFavorite(video) },
                    onEdit = { onEdit(video) },
                    onDelete = { onDelete(video) }
                )
            }
        }
    }
}

@Composable
fun SearchScreen(
    videos: List<Video>,
    onPlay: (Video) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Video) -> Unit,
    onDelete: (Video) -> Unit,
    onToggleFavorite: (Video) -> Unit
) {
    val palette = LocalOrionPalette.current
    var query by rememberSaveable { mutableStateOf("") }
    val trimmed = query.trim()
    val results = remember(videos, trimmed) {
        if (trimmed.isEmpty()) emptyList()
        else videos.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.url.contains(trimmed, ignoreCase = true)
        }.sortedByDescending { it.addedAt }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "search-header") {
            Column(modifier = Modifier.padding(bottom = 2.dp)) {
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "Find any saved title or stream link.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
        item(key = "search-field") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search titles and links") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.primary)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = palette.textSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = orionTextFieldColors()
            )
        }
        if (trimmed.isNotEmpty()) {
            item(key = "search-count") {
                Text(
                    text = if (results.isEmpty()) "No results" else "${results.size} result${if (results.size == 1) "" else "s"} for \"$trimmed\"",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
        if (trimmed.isEmpty()) {
            item(key = "search-idle") {
                if (videos.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = "Nothing to search yet",
                        message = "Your library is empty. Add a stream link first, then search it here.",
                        actionLabel = "Add video",
                        onAction = onAdd,
                        modifier = Modifier.padding(top = 22.dp)
                    )
                } else {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = "Search your library",
                        message = "Type a title, a domain, or part of a link above. Results update as you type.",
                        modifier = Modifier.padding(top = 22.dp)
                    )
                }
            }
        } else if (results.isEmpty()) {
            item(key = "search-empty") {
                EmptyState(
                    icon = Icons.Rounded.Search,
                    title = "No matches found",
                    message = "No saved video matches \"$trimmed\". Try a shorter word or check the link.",
                    actionLabel = "Clear search",
                    onAction = { query = "" },
                    modifier = Modifier.padding(top = 18.dp)
                )
            }
        } else {
            items(results, key = { "search-${it.id}" }) { video ->
                VideoCard(
                    video = video,
                    onClick = { onPlay(video) },
                    onToggleFavorite = { onToggleFavorite(video) },
                    onEdit = { onEdit(video) },
                    onDelete = { onDelete(video) }
                )
            }
        }
    }
}

@Composable
fun FavoritesScreen(
    videos: List<Video>,
    onPlay: (Video) -> Unit,
    onBrowseLibrary: () -> Unit,
    onEdit: (Video) -> Unit,
    onDelete: (Video) -> Unit,
    onToggleFavorite: (Video) -> Unit
) {
    val palette = LocalOrionPalette.current
    val favorites = remember(videos) {
        videos.filter { it.favorite }.sortedByDescending { it.addedAt }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "favorites-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Favorites",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (favorites.isEmpty()) "Your hand-picked videos" else "${favorites.size} favorite${if (favorites.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        if (favorites.isEmpty()) {
            item(key = "favorites-empty") {
                EmptyState(
                    icon = Icons.Rounded.FavoriteBorder,
                    title = "No favorites yet",
                    message = "Tap the heart on any saved video. It will appear here for quick access.",
                    actionLabel = "Browse library",
                    onAction = onBrowseLibrary,
                    modifier = Modifier.padding(top = 26.dp)
                )
            }
        } else {
            items(favorites, key = { "fav-${it.id}" }) { video ->
                VideoCard(
                    video = video,
                    onClick = { onPlay(video) },
                    onToggleFavorite = { onToggleFavorite(video) },
                    onEdit = { onEdit(video) },
                    onDelete = { onDelete(video) }
                )
            }
        }
    }
}
