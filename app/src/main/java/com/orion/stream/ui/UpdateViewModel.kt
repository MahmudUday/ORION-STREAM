package com.orion.stream.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.orion.stream.BuildConfig
import com.orion.stream.data.UpdateInfo
import com.orion.stream.data.UpdateManager
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UpdateUiState(
    val checking: Boolean = false,
    val info: UpdateInfo? = null,
    val checked: Boolean = false,
    val checkError: String? = null,
    val downloading: Boolean = false,
    val progress: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedFile: File? = null,
    val downloadError: String? = null,
    val message: String? = null
)

class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val manager = UpdateManager()
    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    val isUpdateAvailable: Boolean
        get() = (_state.value.info?.versionCode ?: 0) > BuildConfig.VERSION_CODE

    fun checkForUpdates() {
        if (_state.value.checking || _state.value.downloading) return
        _state.update {
            it.copy(
                checking = true,
                checked = false,
                info = null,
                checkError = null,
                message = null,
                downloading = false,
                progress = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                downloadedFile = null,
                downloadError = null
            )
        }
        viewModelScope.launch {
            manager.checkForUpdate()
                .onSuccess { info ->
                    val upToDate = info.versionCode <= BuildConfig.VERSION_CODE
                    _state.update {
                        it.copy(
                            checking = false,
                            info = info,
                            checked = true,
                            checkError = null,
                            message = if (upToDate) "ORION STREAM is up to date." else null
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            checking = false,
                            checked = true,
                            checkError = friendlyError(error, "check for updates")
                        )
                    }
                }
        }
    }

    fun downloadUpdate() {
        val current = _state.value
        val info = current.info ?: return
        if (current.downloading) return
        val target = File(getApplication<Application>().cacheDir, "updates/${UpdateManager.APK_NAME}")
        _state.update {
            it.copy(
                downloading = true,
                progress = 0,
                downloadedBytes = 0L,
                totalBytes = info.sizeBytes,
                downloadedFile = null,
                downloadError = null,
                message = null
            )
        }
        viewModelScope.launch {
            manager.downloadApk(info.downloadUrl, target) { percent, downloaded, total ->
                _state.update {
                    it.copy(
                        progress = percent,
                        downloadedBytes = downloaded,
                        totalBytes = if (total > 0L) total else it.totalBytes
                    )
                }
            }.onSuccess { file ->
                _state.update {
                    it.copy(
                        downloading = false,
                        progress = 100,
                        downloadedFile = file,
                        downloadError = null,
                        message = "Download complete. Tap Install update."
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        downloading = false,
                        downloadError = friendlyError(error, "download the update"),
                        message = null
                    )
                }
            }
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    fun setMessage(message: String) {
        _state.update { it.copy(message = message) }
    }

    private fun friendlyError(error: Throwable, action: String): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("rate limit", ignoreCase = true) -> "GitHub rate limit reached. Try again later."
            raw.contains("HTTP 404") || raw.contains("No release found", ignoreCase = true) ->
                "No release found yet. Run the Android build workflow first."
            raw.contains("Unable to resolve host", ignoreCase = true) || raw.contains("UnknownHost", ignoreCase = true) ->
                "No internet connection. Check your network and try again."
            raw.contains("timed out", ignoreCase = true) -> "The connection timed out. Try again."
            raw.isNotBlank() -> raw
            else -> "Could not $action. Try again."
        }
    }
}
