package com.a2z.studio.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.a2z.studio.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

data class UpdateInfo(
    val versionName: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val assetName: String,
    val assetSizeBytes: Long,
    val htmlUrl: String
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val currentVersion: String) : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val downloadedBytes: Long, val totalBytes: Long) : UpdateState {
        val progress: Float get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    }
    data class ReadyToInstall(val info: UpdateInfo, val apkFile: File) : UpdateState
    data class Error(val message: String) : UpdateState
}

/**
 * Privacy-first opt-in in-app updater backed by GitHub Releases API (zero external dependencies).
 * Only contacts GitHub when the user explicitly checks or downloads an update.
 */
object AppUpdater {
    private const val RELEASES_LATEST_URL = "https://api.github.com/repos/Mansoor9635/a2z-studio/releases/latest"

    /** Pure version comparator safe for JVM unit tests (strips leading 'v' and '-debug'/'-beta' suffixes). */
    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = parseVersionNumbers(remote)
        val cParts = parseVersionNumbers(current)
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val cv = cParts.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    private fun parseVersionNumbers(raw: String): List<Int> {
        val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        return clean.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    }

    suspend fun checkForUpdates(currentVersion: String = BuildConfig.VERSION_NAME): UpdateState = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(RELEASES_LATEST_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "A2ZStudio/${currentVersion.substringBefore('-')}")
            }
            try {
                val code = conn.responseCode
                if (code == 403 || code == 429) {
                    return@withContext UpdateState.Error("Update check rate-limited. Try again in a few minutes.")
                }
                if (code !in 200..299) {
                    return@withContext UpdateState.Error("Could not check updates (HTTP $code).")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").ifBlank { json.optString("name", "") }
                if (tag.isBlank()) {
                    return@withContext UpdateState.Error("Release metadata was empty.")
                }
                if (!isNewerVersion(tag, currentVersion)) {
                    return@withContext UpdateState.UpToDate(currentVersion.substringBefore('-'))
                }
                val htmlUrl = json.optString("html_url", "https://github.com/Mansoor9635/a2z-studio/releases/latest")
                val notes = json.optString("body", "").trim()
                val assets = json.optJSONArray("assets")
                val supported = Build.SUPPORTED_ABIS ?: emptyArray()
                val wantsArm64 = supported.any { it.equals("arm64-v8a", ignoreCase = true) }

                var chosenName = ""
                var chosenUrl = ""
                var chosenSize = 0L
                var universalName = ""
                var universalUrl = ""
                var universalSize = 0L

                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val name = a.optString("name", "")
                        val url = a.optString("browser_download_url", "")
                        val size = a.optLong("size", 0L)
                        if (!name.endsWith(".apk", ignoreCase = true) || url.isBlank()) continue
                        if (wantsArm64 && name.contains("arm64-v8a", ignoreCase = true)) {
                            chosenName = name; chosenUrl = url; chosenSize = size
                            break
                        }
                        if (name.contains("universal", ignoreCase = true)) {
                            universalName = name; universalUrl = url; universalSize = size
                        }
                    }
                }
                if (chosenUrl.isBlank()) {
                    chosenName = universalName
                    chosenUrl = universalUrl
                    chosenSize = universalSize
                }
                if (chosenUrl.isBlank()) {
                    return@withContext UpdateState.Error("New version $tag found, but no compatible APK asset is attached.")
                }
                UpdateState.Available(
                    UpdateInfo(
                        versionName = tag.removePrefix("v").removePrefix("V"),
                        releaseNotes = notes,
                        downloadUrl = chosenUrl,
                        assetName = chosenName,
                        assetSizeBytes = chosenSize,
                        htmlUrl = htmlUrl
                    )
                )
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            UpdateState.Error("Unable to reach GitHub. Check your internet connection and retry.")
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (Long, Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply {
            if (!exists()) mkdirs()
            listFiles()?.forEach { runCatching { it.delete() } }
        }
        val safeName = info.assetName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "a2z-update.apk" }
        val target = File(dir, safeName)
        runCatching {
            val conn = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "A2ZStudio/${BuildConfig.VERSION_NAME.substringBefore('-')}")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("Download failed (HTTP ${conn.responseCode}).")
                }
                val expected = conn.contentLengthLong.takeIf { it > 0L } ?: info.assetSizeBytes
                var totalRead = 0L
                var lastEmit = 0L
                conn.inputStream.use { inp ->
                    FileOutputStream(target).use { out ->
                        val buf = ByteArray(8 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = inp.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            totalRead += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L || (expected > 0L && totalRead >= expected)) {
                                lastEmit = now
                                onProgress(totalRead, expected)
                            }
                        }
                        out.flush()
                    }
                }
                if (target.length() < 1_000_000L || (expected > 0L && target.length() != expected)) {
                    target.delete()
                    throw IllegalStateException("Downloaded APK was incomplete. Please try again.")
                }
                target
            } finally {
                conn.disconnect()
            }
        }.onFailure {
            runCatching { target.delete() }
        }
    }

    /** Returns true if installer opened; false if user needs to grant "Install unknown apps" first. */
    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(permIntent) }
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }

    fun clearCachedUpdates(context: Context) {
        runCatching { File(context.cacheDir, "updates").listFiles()?.forEach { it.delete() } }
    }
}
