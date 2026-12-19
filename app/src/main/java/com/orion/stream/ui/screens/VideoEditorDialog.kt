package com.orion.stream.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.orion.stream.data.Video
import com.orion.stream.ui.orionTextFieldColors
import com.orion.stream.ui.theme.LocalOrionPalette
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VideoEditorDialog(
    initial: Video?,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String, thumbnail: String, favorite: Boolean) -> Unit
) {
    val palette = LocalOrionPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var url by remember(initial?.id) { mutableStateOf(initial?.url.orEmpty()) }
    var thumbnail by remember(initial?.id) { mutableStateOf(initial?.thumbnail.orEmpty()) }
    var favorite by remember(initial?.id) { mutableStateOf(initial?.favorite ?: false) }
    var error by remember(initial?.id) { mutableStateOf<String?>(null) }
    var savingImage by remember(initial?.id) { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            savingImage = true
            error = null
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val dir = File(context.filesDir, "thumbnails").apply { mkdirs() }
                        val file = File(dir, "thumb_${System.currentTimeMillis()}.jpg")
                        val input = context.contentResolver.openInputStream(uri)
                            ?: error("Cannot open the selected image.")
                        input.use { source ->
                            file.outputStream().use { target -> source.copyTo(target) }
                        }
                        Uri.fromFile(file).toString()
                    }.getOrNull()
                }
                savingImage = false
                if (saved != null) thumbnail = saved else error = "Could not save that image. Try another one."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceHigh,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = if (initial == null) "Add video" else "Edit video",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    palette.primary.copy(alpha = 0.42f),
                                    palette.secondary.copy(alpha = 0.28f),
                                    palette.surfaceHighest
                                )
                            )
                        )
                        .border(1.dp, palette.outline, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = palette.textPrimary.copy(alpha = 0.35f),
                        modifier = Modifier.size(38.dp)
                    )
                    if (thumbnail.isNotBlank()) {
                        AsyncImage(
                            model = thumbnail,
                            contentDescription = "Thumbnail preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Title") },
                    placeholder = { Text("e.g. Open Movie Night") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = orionTextFieldColors()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Video link") },
                    placeholder = { Text("https://… .mp4, .m3u8, .mpd or YouTube") },
                    supportingText = { Text("Direct video, HLS, DASH, or YouTube link.", style = MaterialTheme.typography.labelSmall) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = orionTextFieldColors()
                )
                OutlinedTextField(
                    value = thumbnail,
                    onValueChange = {
                        thumbnail = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Thumbnail link (optional)") },
                    placeholder = { Text("https://…/poster.jpg") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = orionTextFieldColors()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { imagePicker.launch("image/*") },
                        enabled = !savingImage,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(5.dp))
                        Text(if (savingImage) "Saving…" else "Pick image", style = MaterialTheme.typography.labelMedium)
                    }
                    if (thumbnail.isNotBlank()) {
                        TextButton(onClick = { thumbnail = "" }) {
                            Text("Remove", color = palette.textSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Add to favorites", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text("Show this video in the Favorites tab.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                    Switch(checked = favorite, onCheckedChange = { favorite = it })
                }
                if (error != null) {
                    Text(
                        text = error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanUrl = url.trim()
                    val cleanThumb = thumbnail.trim()
                    error = when {
                        cleanTitle.isEmpty() -> "Enter a title for this video."
                        !cleanUrl.startsWith("http://", ignoreCase = true) &&
                            !cleanUrl.startsWith("https://", ignoreCase = true) ->
                            "Enter a valid http:// or https:// stream link."
                        cleanUrl.length < 12 -> "Enter a complete stream link."
                        else -> null
                    }
                    if (error == null) {
                        onSave(cleanTitle, cleanUrl, cleanThumb, favorite)
                    }
                }
            ) {
                Text(
                    text = if (initial == null) "Add video" else "Save changes",
                    color = palette.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}
