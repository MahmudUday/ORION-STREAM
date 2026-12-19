package com.orion.stream.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-only storage for ORION STREAM.
 * Library data and settings live in private SharedPreferences as JSON and key/value pairs.
 */
class OrionRepository(context: Context) {

    private val libraryPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("orion_stream_library", Context.MODE_PRIVATE)
    private val settingsPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("orion_stream_settings", Context.MODE_PRIVATE)

    private val _videos = MutableStateFlow(loadVideos())
    val videos: StateFlow<List<Video>> = _videos.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadVideos(): List<Video> {
        val raw = libraryPrefs.getString(KEY_VIDEOS, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { Video.fromJson(it) }
            }.filter { it.url.isNotBlank() && it.title.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun saveVideos(list: List<Video>) {
        val array = JSONArray()
        list.forEach { array.put(it.toJson()) }
        libraryPrefs.edit().putString(KEY_VIDEOS, array.toString()).apply()
        _videos.value = list
    }

    @Synchronized
    fun addVideo(title: String, url: String, thumbnail: String): Video {
        val video = Video(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            url = url.trim(),
            thumbnail = thumbnail.trim(),
            addedAt = System.currentTimeMillis()
        )
        saveVideos(listOf(video) + _videos.value)
        return video
    }

    @Synchronized
    fun updateVideo(video: Video) {
        val old = _videos.value.firstOrNull { it.id == video.id } ?: return
        val merged = if (old.url != video.url) {
            video.copy(lastPositionMs = 0L, durationMs = 0L)
        } else {
            video.copy(lastPositionMs = old.lastPositionMs, durationMs = old.durationMs, lastPlayedAt = old.lastPlayedAt)
        }
        saveVideos(_videos.value.map { if (it.id == video.id) merged else it })
    }

    @Synchronized
    fun deleteVideo(id: String) {
        saveVideos(_videos.value.filterNot { it.id == id })
    }

    @Synchronized
    fun toggleFavorite(id: String) {
        saveVideos(_videos.value.map { if (it.id == id) it.copy(favorite = !it.favorite) else it })
    }

    @Synchronized
    fun markPlayed(id: String) {
        saveVideos(_videos.value.map { if (it.id == id) it.copy(lastPlayedAt = System.currentTimeMillis()) else it })
    }

    @Synchronized
    fun saveProgress(id: String, positionMs: Long, durationMs: Long) {
        val now = System.currentTimeMillis()
        saveVideos(_videos.value.map { video ->
            if (video.id == id) {
                video.copy(
                    lastPositionMs = positionMs.coerceAtLeast(0L),
                    durationMs = if (durationMs > 0L) durationMs else video.durationMs,
                    lastPlayedAt = now
                )
            } else video
        })
    }

    @Synchronized
    fun clearHistory() {
        saveVideos(_videos.value.map { it.copy(lastPositionMs = 0L, durationMs = 0L, lastPlayedAt = 0L) })
    }

    @Synchronized
    fun resetLibrary() {
        saveVideos(emptyList())
    }

    @Synchronized
    fun exportJson(): String {
        val root = JSONObject()
            .put("app", "ORION STREAM")
            .put("backupVersion", 1)
            .put("exportedAt", System.currentTimeMillis())
            .put("videos", JSONArray().also { array -> _videos.value.forEach { array.put(it.toJson()) } })
        return root.toString(2)
    }

    @Synchronized
    fun importJson(raw: String): Int {
        val root = try {
            JSONObject(raw.trim())
        } catch (error: Exception) {
            throw IllegalArgumentException("This file is not valid JSON.")
        }
        val array = root.optJSONArray("videos")
            ?: throw IllegalArgumentException("This is not an ORION STREAM backup file.")
        val seenIds = mutableSetOf<String>()
        val imported = mutableListOf<Video>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            var video = runCatching { Video.fromJson(item) }.getOrNull() ?: continue
            if (video.title.isBlank() || !isHttpUrl(video.url)) continue
            if (!seenIds.add(video.id)) video = video.copy(id = UUID.randomUUID().toString())
            seenIds.add(video.id)
            imported.add(video)
        }
        if (array.length() > 0 && imported.isEmpty()) {
            throw IllegalArgumentException("The backup contains no valid video links.")
        }
        saveVideos(imported)
        return imported.size
    }

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

    private fun loadSettings(): AppSettings {
        val defaults = AppSettings()
        val theme = runCatching {
            ThemeMode.valueOf(settingsPrefs.getString(KEY_THEME, defaults.themeMode.name) ?: defaults.themeMode.name)
        }.getOrDefault(defaults.themeMode)
        val accent = runCatching {
            AccentColor.valueOf(settingsPrefs.getString(KEY_ACCENT, defaults.accent.name) ?: defaults.accent.name)
        }.getOrDefault(defaults.accent)
        return AppSettings(
            themeMode = theme,
            accent = accent,
            defaultSpeed = settingsPrefs.getFloat(KEY_SPEED, defaults.defaultSpeed).coerceIn(0.25f, 3f),
            autoRotate = settingsPrefs.getBoolean(KEY_AUTO_ROTATE, defaults.autoRotate),
            autoResume = settingsPrefs.getBoolean(KEY_AUTO_RESUME, defaults.autoResume),
            keepAwake = settingsPrefs.getBoolean(KEY_KEEP_AWAKE, defaults.keepAwake),
            subtitlesEnabled = settingsPrefs.getBoolean(KEY_SUBTITLES, defaults.subtitlesEnabled),
            subtitleLanguage = settingsPrefs.getString(KEY_SUBTITLE_LANGUAGE, defaults.subtitleLanguage).orEmpty(),
            subtitleTextSize = settingsPrefs.getFloat(KEY_SUBTITLE_SIZE, defaults.subtitleTextSize).coerceIn(12f, 28f)
        )
    }

    @Synchronized
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        settingsPrefs.edit()
            .putString(KEY_THEME, updated.themeMode.name)
            .putString(KEY_ACCENT, updated.accent.name)
            .putFloat(KEY_SPEED, updated.defaultSpeed)
            .putBoolean(KEY_AUTO_ROTATE, updated.autoRotate)
            .putBoolean(KEY_AUTO_RESUME, updated.autoResume)
            .putBoolean(KEY_KEEP_AWAKE, updated.keepAwake)
            .putBoolean(KEY_SUBTITLES, updated.subtitlesEnabled)
            .putString(KEY_SUBTITLE_LANGUAGE, updated.subtitleLanguage)
            .putFloat(KEY_SUBTITLE_SIZE, updated.subtitleTextSize)
            .apply()
        _settings.value = updated
    }

    private companion object {
        const val KEY_VIDEOS = "videos_json"
        const val KEY_THEME = "theme"
        const val KEY_ACCENT = "accent"
        const val KEY_SPEED = "default_speed"
        const val KEY_AUTO_ROTATE = "auto_rotate"
        const val KEY_AUTO_RESUME = "auto_resume"
        const val KEY_KEEP_AWAKE = "keep_awake"
        const val KEY_SUBTITLES = "subtitles_enabled"
        const val KEY_SUBTITLE_LANGUAGE = "subtitle_language"
        const val KEY_SUBTITLE_SIZE = "subtitle_size"
    }
}
