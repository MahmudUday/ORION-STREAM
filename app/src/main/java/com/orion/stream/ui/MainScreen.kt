package com.orion.stream.ui

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.orion.stream.data.OrionRepository
import com.orion.stream.data.Video
import com.orion.stream.player.PlayerActivity
import com.orion.stream.ui.screens.FavoritesScreen
import com.orion.stream.ui.screens.HomeScreen
import com.orion.stream.ui.screens.LibraryScreen
import com.orion.stream.ui.screens.SearchScreen
import com.orion.stream.ui.screens.SettingsScreen
import com.orion.stream.ui.screens.VideoEditorDialog
import com.orion.stream.ui.theme.LocalOrionPalette
import kotlinx.coroutines.launch

private enum class OrionTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    LIBRARY("Library", Icons.Rounded.VideoLibrary),
    SEARCH("Search", Icons.Rounded.Search),
    FAVORITES("Favorites", Icons.Rounded.Favorite),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

@Composable
fun MainScreen(repository: OrionRepository) {
    val palette = LocalOrionPalette.current
    val context = LocalContext.current
    val videos by repository.videos.collectAsState()
    val settings by repository.settings.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTabName by rememberSaveable { mutableStateOf(OrionTab.HOME.name) }
    val selectedTab = runCatching { OrionTab.valueOf(selectedTabName) }.getOrDefault(OrionTab.HOME)
    var editorOpen by remember { mutableStateOf(false) }
    var editingVideo by remember { mutableStateOf<Video?>(null) }
    var pendingDelete by remember { mutableStateOf<Video?>(null) }

    val notify: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
        }
    }
    val selectTab: (OrionTab) -> Unit = { selectedTabName = it.name }
    val playVideo: (Video) -> Unit = { video ->
        context.startActivity(
            Intent(context, PlayerActivity::class.java)
                .putExtra(PlayerActivity.EXTRA_VIDEO_ID, video.id)
        )
    }
    val openAddDialog: () -> Unit = {
        editingVideo = null
        editorOpen = true
    }
    val openEditDialog: (Video) -> Unit = { video ->
        editingVideo = video
        editorOpen = true
    }
    val toggleFavorite: (Video) -> Unit = { video ->
        repository.toggleFavorite(video.id)
        notify(if (video.favorite) "Removed from favorites." else "Added to favorites.")
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = palette.surfaceHighest,
                    contentColor = palette.textPrimary,
                    actionColor = palette.primary,
                    dismissActionContentColor = palette.textSecondary,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        },
        bottomBar = {
            OrionBottomBar(selected = selectedTab, onSelect = selectTab)
        }
    ) { innerPadding ->
        OrionBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { width -> width / 16 }) togetherWith
                        fadeOut(tween(140))
                },
                label = "orion-tabs"
            ) { tab ->
                when (tab) {
                    OrionTab.HOME -> HomeScreen(
                        videos = videos,
                        onPlay = playVideo,
                        onAdd = openAddDialog,
                        onSearch = { selectTab(OrionTab.SEARCH) },
                        onSeeAll = { selectTab(OrionTab.LIBRARY) },
                        onToggleFavorite = toggleFavorite
                    )

                    OrionTab.LIBRARY -> LibraryScreen(
                        videos = videos,
                        onPlay = playVideo,
                        onAdd = openAddDialog,
                        onEdit = openEditDialog,
                        onDelete = { pendingDelete = it },
                        onToggleFavorite = toggleFavorite
                    )

                    OrionTab.SEARCH -> SearchScreen(
                        videos = videos,
                        onPlay = playVideo,
                        onAdd = openAddDialog,
                        onEdit = openEditDialog,
                        onDelete = { pendingDelete = it },
                        onToggleFavorite = toggleFavorite
                    )

                    OrionTab.FAVORITES -> FavoritesScreen(
                        videos = videos,
                        onPlay = playVideo,
                        onBrowseLibrary = { selectTab(OrionTab.LIBRARY) },
                        onEdit = openEditDialog,
                        onDelete = { pendingDelete = it },
                        onToggleFavorite = toggleFavorite
                    )

                    OrionTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        repository = repository,
                        onMessage = notify
                    )
                }
            }
        }
    }

    if (editorOpen) {
        VideoEditorDialog(
            initial = editingVideo,
            onDismiss = { editorOpen = false },
            onSave = { title, url, thumbnail, favorite ->
                val current = editingVideo
                if (current == null) {
                    val added = repository.addVideo(title, url, thumbnail)
                    if (favorite) repository.toggleFavorite(added.id)
                    notify("Video added to your library.")
                } else {
                    repository.updateVideo(
                        current.copy(title = title, url = url, thumbnail = thumbnail, favorite = favorite)
                    )
                    notify("Video updated.")
                }
                editorOpen = false
            }
        )
    }

    pendingDelete?.let { video ->
        ConfirmDialog(
            title = "Delete video?",
            message = "\"${video.title}\" will be removed from your library, favorites, and playback history.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                repository.deleteVideo(video.id)
                notify("Video deleted.")
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun OrionBottomBar(
    selected: OrionTab,
    onSelect: (OrionTab) -> Unit
) {
    val palette = LocalOrionPalette.current
    NavigationBar(
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        tonalElevation = 0.dp
    ) {
        OrionTab.values().forEach { tab ->
            val isSelected = tab == selected
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        modifier = Modifier.size(23.dp)
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = palette.primary,
                    selectedTextColor = palette.primary,
                    indicatorColor = palette.primary.copy(alpha = 0.16f),
                    unselectedIconColor = palette.textTertiary,
                    unselectedTextColor = palette.textTertiary
                )
            )
        }
    }
}
