package com.orion.stream.data

import android.net.Uri
import org.json.JSONObject
import java.util.UUID

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    AMOLED("AMOLED"),
    DARK("Dark"),
    LIGHT("Light")
}

enum class AccentColor(val label: String, val primaryHex: Long, val secondaryHex: Long) {
    ORION_BLUE("Orion Blue", 0xFF4C8DFF, 0xFF8B5CF6),
    VIOLET("Violet", 0xFF9B6BFF, 0xFFE05CFF),
    CYAN("Cyan", 0xFF22D3EE, 0xFF4C8DFF),
    EMERALD("Emerald", 0xFF34D399, 0xFF22D3EE),
    ROSE("Rose", 0xFFFB7185, 0xFFA855F7),
    AMBER("Amber", 0xFFFBBF24, 0xFFFF7A45)
}

data class Video(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val thumbnail: String = "",
    val favorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastPlayedAt: Long = 0L
) {
    val inProgress: Boolean
        get() = lastPlayedAt > 0L && lastPositionMs > 3_000L &&
            (durationMs <= 0L || lastPositionMs < durationMs - 5_000L)

    val progressFraction: Float
        get() = if (durationMs > 0L) (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    fun resumePositionMs(autoResume: Boolean): Long {
        if (!autoResume) return 0L
        if (lastPositionMs < 5_000L) return 0L
        if (durationMs > 0L && lastPositionMs >= durationMs - 5_000L) return 0L
        return lastPositionMs
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("url", url)
        .put("thumbnail", thumbnail)
        .put("favorite", favorite)
        .put("addedAt", addedAt)
        .put("lastPositionMs", lastPositionMs)
        .put("durationMs", durationMs)
        .put("lastPlayedAt", lastPlayedAt)

    companion object {
        fun fromJson(json: JSONObject): Video {
            val rawId = json.optString("id", "").trim()
            return Video(
                id = rawId.ifBlank { UUID.randomUUID().toString() },
                title = json.optString("title", "").trim(),
                url = json.optString("url", "").trim(),
                thumbnail = json.optString("thumbnail", "").trim().let { if (it == "null") "" else it },
                favorite = json.optBoolean("favorite", false),
                addedAt = json.optLong("addedAt", System.currentTimeMillis()).let { if (it <= 0L) System.currentTimeMillis() else it },
                lastPositionMs = json.optLong("lastPositionMs", 0L).coerceAtLeast(0L),
                durationMs = json.optLong("durationMs", 0L).coerceAtLeast(0L),
                lastPlayedAt = json.optLong("lastPlayedAt", 0L).coerceAtLeast(0L)
            )
        }
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val accent: AccentColor = AccentColor.ORION_BLUE,
    val defaultSpeed: Float = 1.0f,
    val autoRotate: Boolean = false,
    val autoResume: Boolean = true,
    val keepAwake: Boolean = true,
    val subtitlesEnabled: Boolean = true,
    val subtitleLanguage: String = "",
    val subtitleTextSize: Float = 16f
)

val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

val SUBTITLE_LANGUAGES = listOf(
    "" to "Auto (device language)",
    "en" to "English",
    "es" to "Spanish",
    "fr" to "French",
    "de" to "German",
    "ar" to "Arabic",
    "hi" to "Hindi",
    "bn" to "Bengali",
    "ja" to "Japanese",
    "ko" to "Korean",
    "pt" to "Portuguese",
    "ru" to "Russian",
    "zh" to "Chinese"
)

val SUBTITLE_SIZES = listOf(14f, 16f, 18f, 20f, 24f)

private val YT_ID = Regex("^[A-Za-z0-9_-]{11}$")

fun parseYouTubeId(url: String): String? {
    val value = url.trim()
    if (YT_ID.matches(value)) return value
    return runCatching {
        val uri = Uri.parse(value)
        val host = uri.host.orEmpty().lowercase().removePrefix("www.").removePrefix("m.").removePrefix("music.")
        when {
            host == "youtu.be" -> uri.lastPathSegment?.takeIf { YT_ID.matches(it) }
            host == "youtube.com" || host == "youtube-nocookie.com" -> {
                val queryId = uri.getQueryParameter("v")
                if (queryId != null && YT_ID.matches(queryId)) {
                    queryId
                } else {
                    val segments = uri.pathSegments
                    val first = segments.firstOrNull()?.lowercase()
                    if (first == "shorts" || first == "embed" || first == "live" || first == "v") {
                        segments.getOrNull(1)?.takeIf { YT_ID.matches(it) }
                    } else null
                }
            }
            else -> null
        }
    }.getOrNull()
}

fun sourceKind(url: String): String {
    if (parseYouTubeId(url) != null) return "YouTube"
    val path = runCatching { Uri.parse(url).path.orEmpty().lowercase() }.getOrDefault(url.lowercase())
    return when {
        path.contains(".m3u8") -> "HLS"
        path.contains(".mpd") -> "DASH"
        path.contains(".mp4") || path.contains(".m4v") || path.contains(".mov") -> "MP4"
        path.contains(".mkv") -> "MKV"
        path.contains(".webm") -> "WEBM"
        else -> "Stream"
    }
}

fun sourceHost(url: String): String =
    runCatching { Uri.parse(url).host.orEmpty().removePrefix("www.") }.getOrDefault("").ifBlank { sourceKind(url) }

fun formatTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
}

fun formatPlaybackSpeed(speed: Float): String {
    val value = if (speed == speed.toInt().toFloat()) speed.toInt().toString() else speed.toString().trimEnd('0').trimEnd('.')
    return "${value}x"
}
