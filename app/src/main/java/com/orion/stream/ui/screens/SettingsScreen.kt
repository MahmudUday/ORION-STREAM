package com.orion.stream.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.imageLoader
import com.orion.stream.BuildConfig
import com.orion.stream.data.AccentColor
import com.orion.stream.data.AppSettings
import com.orion.stream.data.OrionRepository
import com.orion.stream.data.PLAYBACK_SPEEDS
import com.orion.stream.data.SUBTITLE_LANGUAGES
import com.orion.stream.data.SUBTITLE_SIZES
import com.orion.stream.data.ThemeMode
import com.orion.stream.data.UpdateManager
import com.orion.stream.data.formatPlaybackSpeed
import com.orion.stream.ui.ConfirmDialog
import com.orion.stream.ui.UpdateUiState
import com.orion.stream.ui.UpdateViewModel
import com.orion.stream.ui.formatBytes
import com.orion.stream.ui.theme.LocalOrionPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class PendingLibraryAction { CLEAR_HISTORY, CLEAR_CACHE, RESET_LIBRARY }

@Composable
fun SettingsScreen(
    settings: AppSettings,
    repository: OrionRepository,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOrionPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateVm: UpdateViewModel = viewModel()
    val updateState by updateVm.state.collectAsState()

    var pendingAction by remember { mutableStateOf<PendingLibraryAction?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }

    LaunchedEffect(updateState.message) {
        val message = updateState.message
        if (message != null) {
            onMessage(message)
            updateVm.consumeMessage()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = repository.exportJson()
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: error("Cannot open the backup file for writing.")
                        output.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    }
                }
                exporting = false
                result.onSuccess { onMessage("Library backup exported.") }
                    .onFailure { onMessage("Export failed: ${it.message ?: "unknown error"}") }
            }
        } else {
            exporting = false
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val input = context.contentResolver.openInputStream(uri)
                            ?: error("Cannot read the selected backup file.")
                        val text = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        repository.importJson(text)
                    }
                }
                importing = false
                result.onSuccess { count ->
                    onMessage("Imported $count video${if (count == 1) "" else "s"} from backup.")
                }.onFailure {
                    onMessage("Import failed: ${it.message ?: "invalid backup file"}")
                }
            }
        } else {
            importing = false
        }
    }

    val openLink: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(context, "No app can open this link.", Toast.LENGTH_SHORT).show()
        }
    }

    val installDownloadedUpdate: () -> Unit = {
        val file = updateState.downloadedFile
        if (file == null || !file.exists()) {
            updateVm.setMessage("Download the update first.")
        } else if (!context.packageManager.canRequestPackageInstalls()) {
            updateVm.setMessage("Allow \"Install unknown apps\" for ORION STREAM, then tap Install update again.")
            runCatching {
                context.startActivity(
                    Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }.onFailure {
                updateVm.setMessage("Open Android Settings and allow \"Install unknown apps\" for ORION STREAM.")
            }
        } else {
            runCatching {
                val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.onFailure {
                updateVm.setMessage("Could not open the Android installer: ${it.message ?: "unknown error"}")
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings-header") {
            Column(modifier = Modifier.padding(bottom = 2.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "Make ORION STREAM yours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        item(key = "appearance") {
            SettingsCard(icon = Icons.Rounded.Palette, title = "Appearance") {
                FieldLabel("Theme")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ThemeMode.values().forEach { mode ->
                        ChoiceChip(
                            text = mode.label,
                            selected = settings.themeMode == mode,
                            onClick = { repository.updateSettings { it.copy(themeMode = mode) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                FieldLabel("Accent color · ${settings.accent.label}")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AccentColor.values().forEach { accent ->
                        val isSelected = settings.accent == accent
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { repository.updateSettings { it.copy(accent = accent) } }
                                .semantics {
                                    contentDescription = accent.label
                                    selected = isSelected
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 36.dp else 32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        androidx.compose.ui.graphics.Brush.linearGradient(
                                            listOf(Color(accent.primaryHex), Color(accent.secondaryHex))
                                        )
                                    )
                                    .then(
                                        if (isSelected) Modifier.border(2.dp, palette.textPrimary, CircleShape) else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "playback") {
            SettingsCard(icon = Icons.Rounded.PlayArrow, title = "Playback") {
                FieldLabel("Default playback speed")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PLAYBACK_SPEEDS.forEach { speed ->
                        ChoiceChip(
                            text = formatPlaybackSpeed(speed),
                            selected = settings.defaultSpeed == speed,
                            onClick = { repository.updateSettings { it.copy(defaultSpeed = speed) } }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SwitchRow(
                    title = "Auto-rotate",
                    subtitle = "Follow device rotation outside fullscreen.",
                    checked = settings.autoRotate,
                    onCheckedChange = { checked -> repository.updateSettings { it.copy(autoRotate = checked) } }
                )
                SwitchRow(
                    title = "Auto-resume",
                    subtitle = "Continue from the last saved position.",
                    checked = settings.autoResume,
                    onCheckedChange = { checked -> repository.updateSettings { it.copy(autoResume = checked) } }
                )
                SwitchRow(
                    title = "Keep screen awake",
                    subtitle = "Prevent sleep while a video is playing.",
                    checked = settings.keepAwake,
                    onCheckedChange = { checked -> repository.updateSettings { it.copy(keepAwake = checked) } }
                )
                HorizontalDivider(color = palette.outline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 6.dp))
                SwitchRow(
                    title = "Subtitles",
                    subtitle = "Turn on available subtitles automatically.",
                    checked = settings.subtitlesEnabled,
                    onCheckedChange = { checked -> repository.updateSettings { it.copy(subtitlesEnabled = checked) } }
                )
                ActionRow(
                    title = "Preferred subtitle language",
                    subtitle = SUBTITLE_LANGUAGES.firstOrNull { it.first == settings.subtitleLanguage }?.second ?: "Auto (device language)",
                    icon = Icons.Rounded.Palette,
                    trailingIcon = Icons.Rounded.ChevronRight,
                    onClick = { showLanguageDialog = true }
                )
                Spacer(Modifier.height(4.dp))
                FieldLabel("Subtitle size · ${settings.subtitleTextSize.toInt()} sp")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SUBTITLE_SIZES.forEach { size ->
                        ChoiceChip(
                            text = "${size.toInt()} sp",
                            selected = settings.subtitleTextSize == size,
                            onClick = { repository.updateSettings { it.copy(subtitleTextSize = size) } }
                        )
                    }
                }
            }
        }

        item(key = "library-actions") {
            SettingsCard(icon = Icons.Rounded.History, title = "Library") {
                ActionRow(
                    title = "Clear playback history",
                    subtitle = "Remove resume points and recently played items.",
                    icon = Icons.Rounded.History,
                    onClick = { pendingAction = PendingLibraryAction.CLEAR_HISTORY }
                )
                ActionRow(
                    title = "Clear cache",
                    subtitle = "Delete temporary images and downloaded update files.",
                    icon = Icons.Rounded.Delete,
                    onClick = { pendingAction = PendingLibraryAction.CLEAR_CACHE }
                )
                ActionRow(
                    title = if (exporting) "Preparing backup…" else "Export library backup",
                    subtitle = "Save your library, favorites, and progress as JSON.",
                    icon = Icons.Rounded.FileDownload,
                    onClick = {
                        if (!exporting) {
                            exporting = true
                            exportLauncher.launch("orion-stream-backup-${SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())}.json")
                        }
                    }
                )
                ActionRow(
                    title = if (importing) "Reading backup…" else "Import library backup",
                    subtitle = "Restore library data from an ORION STREAM JSON backup.",
                    icon = Icons.Rounded.FileUpload,
                    onClick = {
                        if (!importing) {
                            importing = true
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }
                    }
                )
                ActionRow(
                    title = "Reset library",
                    subtitle = "Delete every saved video from this device.",
                    icon = Icons.Rounded.Warning,
                    onClick = { pendingAction = PendingLibraryAction.RESET_LIBRARY },
                    danger = true
                )
            }
        }

        item(key = "app-info") {
            SettingsCard(icon = Icons.Rounded.Info, title = "App") {
                InfoRow("App name", "ORION STREAM")
                InfoRow("Installed version", BuildConfig.VERSION_NAME)
                InfoRow("Build number", BuildConfig.BUILD_NUMBER)
                InfoRow("Developer", "MAHMUD UDAY")
                HorizontalDivider(color = palette.outline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 6.dp))
                ActionRow(
                    title = "Developer information",
                    subtitle = "MAHMUD UDAY • GitHub profile",
                    icon = Icons.Rounded.Info,
                    trailingIcon = Icons.Rounded.OpenInNew,
                    onClick = { openLink("https://github.com/MahmudUday") }
                )
                ActionRow(
                    title = "GitHub repository",
                    subtitle = BuildConfig.GITHUB_REPO,
                    icon = Icons.Rounded.Code,
                    trailingIcon = Icons.Rounded.OpenInNew,
                    onClick = { openLink(UpdateManager.REPO_URL) }
                )
            }
        }

        item(key = "update") {
            UpdateSection(
                state = updateState,
                onCheck = { updateVm.checkForUpdates() },
                onDownload = { updateVm.downloadUpdate() },
                onInstall = installDownloadedUpdate,
                onOpenRelease = { openLink(updateState.info?.htmlUrl ?: UpdateManager.RELEASES_URL) }
            )
        }
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = palette.surfaceHigh,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Preferred subtitle language", style = MaterialTheme.typography.titleLarge) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 430.dp)) {
                    items(SUBTITLE_LANGUAGES, key = { it.first.ifBlank { "auto" } }) { (code, label) ->
                        val isSelected = settings.subtitleLanguage == code
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    repository.updateSettings { it.copy(subtitleLanguage = code) }
                                    showLanguageDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) palette.primary else palette.textPrimary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text("Close", color = palette.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    when (pendingAction) {
        PendingLibraryAction.CLEAR_HISTORY -> ConfirmDialog(
            title = "Clear playback history?",
            message = "Resume points and recently played items will be removed. Your saved videos and favorites stay.",
            confirmLabel = "Clear history",
            onConfirm = {
                repository.clearHistory()
                onMessage("Playback history cleared.")
            },
            onDismiss = { pendingAction = null }
        )

        PendingLibraryAction.CLEAR_CACHE -> ConfirmDialog(
            title = "Clear cache?",
            message = "Temporary images and downloaded update files will be deleted. Your library and settings stay.",
            confirmLabel = "Clear cache",
            onConfirm = {
                val wasDownloading = updateState.downloading
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            if (!wasDownloading) {
                                java.io.File(context.cacheDir, "updates").deleteRecursively()
                            }
                            context.imageLoader.memoryCache?.clear()
                            runCatching { context.imageLoader.diskCache?.clear() }
                        }
                    }
                    result.onSuccess { onMessage("Cache cleared.") }
                        .onFailure { onMessage("Could not clear all cache files.") }
                }
            },
            onDismiss = { pendingAction = null }
        )

        PendingLibraryAction.RESET_LIBRARY -> ConfirmDialog(
            title = "Reset library?",
            message = "Every saved video, favorite, and resume point will be permanently deleted from this device. This cannot be undone.",
            confirmLabel = "Reset library",
            onConfirm = {
                repository.resetLibrary()
                onMessage("Library reset. All saved videos were deleted.")
            },
            onDismiss = { pendingAction = null },
            destructive = true
        )

        null -> Unit
    }
}

@Composable
private fun UpdateSection(
    state: UpdateUiState,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenRelease: () -> Unit
) {
    val palette = LocalOrionPalette.current
    val info = state.info
    val updateAvailable = (info?.versionCode ?: 0) > BuildConfig.VERSION_CODE

    SettingsCard(icon = Icons.Rounded.Refresh, title = "Update") {
        InfoRow("Current version", "${BuildConfig.VERSION_NAME} (build ${BuildConfig.BUILD_NUMBER})")
        InfoRow("Latest version", info?.let { "${it.versionName} (build ${it.versionCode})" } ?: "Not checked yet")

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onCheck,
            enabled = !state.checking && !state.downloading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onAccent)
        ) {
            if (state.checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = palette.onAccent
                )
                Spacer(Modifier.width(9.dp))
                Text("Checking GitHub Releases…", fontWeight = FontWeight.SemiBold)
            } else {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (state.checked) "Check again" else "Check for Update", fontWeight = FontWeight.SemiBold)
            }
        }

        if (state.checkError != null) {
            Spacer(Modifier.height(12.dp))
            MessageBanner(
                text = state.checkError,
                icon = Icons.Rounded.ErrorOutline,
                tint = MaterialTheme.colorScheme.error,
                background = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            )
        }

        if (info != null && state.checked) {
            Spacer(Modifier.height(12.dp))
            if (updateAvailable) {
                MessageBanner(
                    text = "Update available: version ${info.versionName} (build ${info.versionCode}).",
                    icon = Icons.Rounded.Download,
                    tint = palette.primary,
                    background = palette.primary.copy(alpha = 0.13f)
                )
            } else {
                MessageBanner(
                    text = "You are using the latest version of ORION STREAM.",
                    icon = Icons.Rounded.CheckCircle,
                    tint = Color(0xFF34D399),
                    background = Color(0xFF34D399).copy(alpha = 0.12f)
                )
            }

            Spacer(Modifier.height(12.dp))
            FieldLabel("Changelog")
            SelectionContainer {
                Text(
                    text = info.changelog,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceHighest)
                        .padding(12.dp)
                )
            }

            if (state.downloading) {
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { state.progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = palette.primary,
                    trackColor = palette.surfaceHighest
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = "Downloading ORION-STREAM.apk • ${state.progress}%  (${formatBytes(state.downloadedBytes)} / ${formatBytes(state.totalBytes)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            if (state.downloadError != null) {
                Spacer(Modifier.height(12.dp))
                MessageBanner(
                    text = state.downloadError,
                    icon = Icons.Rounded.ErrorOutline,
                    tint = MaterialTheme.colorScheme.error,
                    background = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                )
            }

            if (updateAvailable) {
                Spacer(Modifier.height(14.dp))
                if (state.downloadedFile != null && state.downloadedFile.exists() && !state.downloading) {
                    Button(
                        onClick = onInstall,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34D399), contentColor = Color(0xFF04140E))
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Install update", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Downloaded ${formatBytes(state.downloadedFile.length())}. Android will ask you to confirm the install.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (!state.downloading) {
                    Button(
                        onClick = onDownload,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.secondary, contentColor = Color.White)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download latest APK", fontWeight = FontWeight.SemiBold)
                    }
                    if (info.sizeBytes > 0L) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "ORION-STREAM.apk • ${formatBytes(info.sizeBytes)} • Debug build",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = onOpenRelease,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Open GitHub release", color = palette.textSecondary, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: ImageVector,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalOrionPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(palette.surface)
            .border(BorderStroke(1.dp, palette.outline.copy(alpha = 0.55f)), RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(palette.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text.uppercase(Locale.US),
        style = MaterialTheme.typography.labelSmall,
        color = LocalOrionPalette.current.textSecondary,
        letterSpacing = 0.7.sp,
        modifier = Modifier.padding(bottom = 7.dp)
    )
}

@Composable
private fun ChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOrionPalette.current
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) palette.primary else palette.surfaceHighest)
            .then(if (selected) Modifier else Modifier.border(1.dp, palette.outline.copy(alpha = 0.6f), shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.onAccent else palette.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalOrionPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    onClick: () -> Unit,
    trailingIcon: ImageVector = Icons.Rounded.ChevronRight,
    danger: Boolean = false
) {
    val palette = LocalOrionPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (danger) Color(0xFFFF7A8A).copy(alpha = 0.12f) else palette.surfaceHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (danger) Color(0xFFFF7A8A) else palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (danger) Color(0xFFFF7A8A) else palette.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = palette.textTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val palette = LocalOrionPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun MessageBanner(
    text: String,
    icon: ImageVector,
    tint: Color,
    background: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = LocalOrionPalette.current.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

