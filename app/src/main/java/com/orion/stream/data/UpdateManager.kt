package com.orion.stream.data

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val changelog: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val htmlUrl: String
)

class UpdateManager {

    suspend fun checkForUpdate(): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ORION-STREAM-Android")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val hint = when (code) {
                        403 -> "GitHub API rate limit reached. Try again later."
                        404 -> "No release found yet. Run the Android build workflow first."
                        else -> "GitHub returned HTTP $code."
                    }
                    throw IOException(if (detail.isBlank()) hint else "$hint ($code)")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                parseRelease(body)
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun downloadApk(
        url: String,
        target: File,
        onProgress: (percent: Int, downloaded: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, "${target.name}.part")
            if (temp.exists()) temp.delete()
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 25_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "ORION-STREAM-Android")
                setRequestProperty("Accept", "application/octet-stream")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("Download failed with HTTP $code.")
                val total = connection.contentLengthLong.takeIf { it > 0L } ?: 0L
                var downloaded = 0L
                var lastPercent = -1
                connection.inputStream.use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val percent = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent, downloaded, total)
                            }
                        }
                        output.flush()
                    }
                }
                if (downloaded <= 0L) throw IOException("The downloaded APK is empty.")
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                onProgress(100, downloaded, if (total > 0L) total else downloaded)
                target
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun parseRelease(body: String): UpdateInfo {
        val root = org.json.JSONObject(body)
        val releaseName = root.optString("name", "")
        val rawBody = root.optString("body", "")
        val htmlUrl = root.optString("html_url", "https://github.com/MahmudUday/ORION-STREAM/releases/latest")

        val versionCode = Regex("""(?im)^Version code:\s*(\d+)\s*$""").find(rawBody)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: Regex("""(?i)build\s+(\d+)""").find(releaseName)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: 0
        val versionName = Regex("""(?im)^Version name:\s*([^\s]+)\s*$""").find(rawBody)?.groupValues?.getOrNull(1)
            ?: Regex("""(?i)ORION STREAM\s+(v?[0-9][0-9A-Za-z._-]*)""").find(releaseName)?.groupValues?.getOrNull(1)
            ?: "1.0.$versionCode"

        val assets = root.optJSONArray("assets")
        var downloadUrl: String? = null
        var sizeBytes = 0L
        if (assets != null) {
            var fallbackUrl: String? = null
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val assetName = asset.optString("name", "")
                val assetUrl = asset.optString("browser_download_url", "")
                if (assetName == APK_NAME) {
                    downloadUrl = assetUrl
                    sizeBytes = asset.optLong("size", 0L)
                    break
                }
                if (assetName.endsWith(".apk", ignoreCase = true) && fallbackUrl == null) fallbackUrl = assetUrl
            }
            if (downloadUrl == null) downloadUrl = fallbackUrl
        }
        if (downloadUrl.isNullOrBlank()) throw IOException("The latest release has no APK asset.")
        if (versionCode <= 0) throw IOException("The latest release does not contain a version code.")

        val changelog = rawBody.lines()
            .filterNot { line ->
                val trimmed = line.trim()
                trimmed.startsWith("Version code:", ignoreCase = true) ||
                    trimmed.startsWith("Version name:", ignoreCase = true)
            }
            .joinToString("\n")
            .trim()
            .ifBlank { "No changelog was provided for this release." }

        return UpdateInfo(
            versionName = versionName.removePrefix("v"),
            versionCode = versionCode,
            changelog = changelog,
            downloadUrl = downloadUrl,
            sizeBytes = sizeBytes,
            htmlUrl = htmlUrl
        )
    }

    companion object {
        const val GITHUB_REPO = "MahmudUday/ORION-STREAM"
        const val APK_NAME = "ORION-STREAM.apk"
        const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
        const val APK_DOWNLOAD_URL = "https://github.com/$GITHUB_REPO/releases/download/latest/$APK_NAME"
        const val RELEASES_URL = "https://github.com/$GITHUB_REPO/releases/latest"
        const val REPO_URL = "https://github.com/$GITHUB_REPO"
    }
}
