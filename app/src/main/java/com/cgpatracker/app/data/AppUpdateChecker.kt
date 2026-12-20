package com.cgpatracker.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.cgpatracker.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

@Serializable
private data class GitHubReleaseResponse(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAsset> = emptyList()
)

@Serializable
private data class GitHubReleaseAsset(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

object AppUpdateChecker {

    const val GITHUB_REPO_OWNER = "Hadiuzzaman304"
    const val GITHUB_REPO_NAME = "CGPA-Tracker-Planner"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest"
    const val RELEASES_PAGE_URL =
        "https://github.com/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases"
    const val LATEST_RELEASE_WEB_URL = "$RELEASES_PAGE_URL/latest"
    const val DAILY_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    fun isDailyUpdateCheckDue(
        lastCheckMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return lastCheckMillis <= 0L || (nowMillis - lastCheckMillis) >= DAILY_CHECK_INTERVAL_MS
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun checkLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "$GITHUB_REPO_NAME-Android/$currentVersion")
            }

            val code = connection.responseCode
            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    parseReleaseResponse(body, currentVersion)
                }
                HttpURLConnection.HTTP_NOT_FOUND -> {
                    UpdateCheckResult.UpToDate(normalizeVersion(currentVersion))
                }
                else -> {
                    // Fallback to GitHub web redirect when API hits rate limits (HTTP 403/429) or transient blocks
                    checkLatestReleaseViaWeb(currentVersion, fallbackErrorCode = code)
                }
            }
        } catch (_: Exception) {
            checkLatestReleaseViaWeb(currentVersion, fallbackErrorCode = null)
        } finally {
            connection?.disconnect()
        }
    }

    private fun checkLatestReleaseViaWeb(
        currentVersion: String,
        fallbackErrorCode: Int?
    ): UpdateCheckResult {
        var redirectConn: HttpURLConnection? = null
        try {
            redirectConn = (URL(LATEST_RELEASE_WEB_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "$GITHUB_REPO_NAME-Android/$currentVersion")
            }
            val code = redirectConn.responseCode
            if (code in 300..399) {
                val location = redirectConn.getHeaderField("Location").orEmpty()
                val tagName = extractTagFromRedirectUrl(location)
                    ?: return UpdateCheckResult.UpToDate(normalizeVersion(currentVersion))
                val normalizedRemote = normalizeVersion(tagName)
                val normalizedCurrent = normalizeVersion(currentVersion)

                if (!isNewerVersion(remoteVersion = normalizedRemote, currentVersion = normalizedCurrent)) {
                    return UpdateCheckResult.UpToDate(normalizedCurrent)
                }

                val apkUrl = fetchExpandedAssetsApkUrl(tagName, currentVersion)
                    ?: "$RELEASES_PAGE_URL/download/$tagName/CGPA-Tracker-Planner.apk"

                return UpdateCheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        currentVersion = normalizedCurrent,
                        latestVersion = normalizedRemote,
                        tagName = tagName,
                        releaseTitle = "CGPA Tracker & Planner $tagName",
                        releaseNotes = "Update $tagName is available on GitHub.",
                        releasePageUrl = "$RELEASES_PAGE_URL/tag/$tagName",
                        apkDownloadUrl = apkUrl
                    )
                )
            }
            if (code == HttpURLConnection.HTTP_OK || code == HttpURLConnection.HTTP_NOT_FOUND) {
                return UpdateCheckResult.UpToDate(normalizeVersion(currentVersion))
            }
            val reportedCode = fallbackErrorCode ?: code
            return UpdateCheckResult.Error("Unable to check for updates right now (HTTP $reportedCode).")
        } catch (_: Exception) {
            return if (fallbackErrorCode != null) {
                UpdateCheckResult.Error("Unable to check for updates right now (HTTP $fallbackErrorCode).")
            } else {
                UpdateCheckResult.Error("No internet connection or GitHub is unreachable.")
            }
        } finally {
            redirectConn?.disconnect()
        }
    }

    private fun fetchExpandedAssetsApkUrl(tagName: String, currentVersion: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val url = "$RELEASES_PAGE_URL/expanded_assets/$tagName"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "$GITHUB_REPO_NAME-Android/$currentVersion")
            }
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val html = conn.inputStream.bufferedReader().use { it.readText() }
                extractApkUrlFromExpandedAssets(html)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    internal fun extractTagFromRedirectUrl(location: String): String? {
        val marker = "/releases/tag/"
        val idx = location.indexOf(marker)
        if (idx == -1) return null
        val tag = location.substring(idx + marker.length)
            .substringBefore('?')
            .substringBefore('#')
            .trim()
        return tag.takeIf { it.isNotEmpty() }
    }

    internal fun extractApkUrlFromExpandedAssets(html: String): String? {
        val match = Regex(
            """href=["']([^"']*?/releases/download/[^"']+\.apk)["']""",
            RegexOption.IGNORE_CASE
        ).find(html) ?: return null
        val href = match.groupValues.getOrNull(1)?.trim().orEmpty()
        if (href.isBlank()) return null
        return when {
            href.startsWith("https://") -> href
            href.startsWith("/") -> "https://github.com$href"
            else -> null
        }
    }

    internal fun parseReleaseResponse(
        responseBody: String,
        currentVersion: String
    ): UpdateCheckResult {
        val release = runCatching {
            json.decodeFromString<GitHubReleaseResponse>(responseBody)
        }.getOrElse {
            return UpdateCheckResult.Error("Could not read release details from GitHub.")
        }

        if (release.draft || release.prerelease || release.tagName.isBlank()) {
            return UpdateCheckResult.UpToDate(normalizeVersion(currentVersion))
        }

        val normalizedRemote = normalizeVersion(release.tagName)
        val normalizedCurrent = normalizeVersion(currentVersion)

        if (!isNewerVersion(remoteVersion = normalizedRemote, currentVersion = normalizedCurrent)) {
            return UpdateCheckResult.UpToDate(normalizedCurrent)
        }

        val apkAssetUrl = release.assets
            .firstOrNull { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) &&
                    asset.browserDownloadUrl.startsWith("https://")
            }
            ?.browserDownloadUrl

        val pageUrl = release.htmlUrl.ifBlank { "$RELEASES_PAGE_URL/tag/${release.tagName}" }

        return UpdateCheckResult.UpdateAvailable(
            AppUpdateInfo(
                currentVersion = normalizedCurrent,
                latestVersion = normalizedRemote,
                tagName = release.tagName.trim(),
                releaseTitle = release.name.ifBlank { release.tagName.trim() },
                releaseNotes = release.body.trim(),
                releasePageUrl = pageUrl,
                apkDownloadUrl = apkAssetUrl
            )
        )
    }

    internal fun normalizeVersion(rawVersion: String): String {
        return rawVersion
            .trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
    }

    internal fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val remoteParts = parseNumericParts(remoteVersion) ?: return false
        val currentParts = parseNumericParts(currentVersion) ?: return false

        val maxSize = maxOf(remoteParts.size, currentParts.size)
        for (index in 0 until maxSize) {
            val remotePart = remoteParts.getOrElse(index) { 0 }
            val currentPart = currentParts.getOrElse(index) { 0 }
            if (remotePart > currentPart) return true
            if (remotePart < currentPart) return false
        }
        return false
    }

    fun cleanupCachedUpdates(context: Context) {
        runCatching {
            File(context.cacheDir, "updates").listFiles()?.forEach { it.delete() }
        }
    }

    internal fun buildUpdateFileName(tagName: String): String {
        val safeTag = tagName.trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_')
            .ifBlank { "latest" }
        return "CGPA-Tracker-Planner-$safeTag.apk"
    }

    suspend fun downloadUpdateApk(
        context: Context,
        downloadUrl: String,
        tagName: String,
        onProgress: (Int?) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var tmpFile: File? = null
        try {
            if (!downloadUrl.startsWith("https://")) {
                return@withContext Result.failure(IllegalArgumentException("Invalid download URL."))
            }
            cleanupCachedUpdates(context)
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val finalFile = File(updatesDir, buildUpdateFileName(tagName))
            val stagingFile = File(updatesDir, "${finalFile.name}.tmp").also { tmpFile = it }

            var currentUrl = downloadUrl
            var connection: HttpURLConnection? = null
            var redirects = 0
            try {
                while (true) {
                    connection?.disconnect()
                    val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        instanceFollowRedirects = false
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        setRequestProperty("User-Agent", "$GITHUB_REPO_NAME-Android/${BuildConfig.VERSION_NAME}")
                    }
                    connection = conn
                    val code = conn.responseCode
                    if (code in 300..399) {
                        val location = conn.getHeaderField("Location").orEmpty()
                        if (location.isBlank() || redirects >= 5) {
                            error("Too many redirects while downloading update.")
                        }
                        currentUrl = URL(URL(currentUrl), location).toString()
                        redirects++
                        continue
                    }
                    if (code != HttpURLConnection.HTTP_OK) {
                        error("Download failed (HTTP $code).")
                    }

                    val totalBytes = conn.contentLengthLong
                    val buffer = ByteArray(8192)
                    var downloadedBytes = 0L
                    var lastReportedPct = -1

                    conn.inputStream.use { input ->
                        FileOutputStream(stagingFile).use { output ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloadedBytes += read
                                if (totalBytes > 0L) {
                                    val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                    if (pct != lastReportedPct) {
                                        lastReportedPct = pct
                                        onProgress(pct)
                                    }
                                } else if (lastReportedPct == -1) {
                                    lastReportedPct = 0
                                    onProgress(null)
                                }
                            }
                            output.flush()
                        }
                    }
                    break
                }
            } finally {
                connection?.disconnect()
            }

            if (!stagingFile.exists() || stagingFile.length() == 0L) {
                error("Downloaded file is empty.")
            }
            if (finalFile.exists()) finalFile.delete()
            if (!stagingFile.renameTo(finalFile)) {
                stagingFile.copyTo(finalFile, overwrite = true)
                stagingFile.delete()
            }
            onProgress(100)
            Result.success(finalFile)
        } catch (err: Exception) {
            tmpFile?.delete()
            Result.failure(err)
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun parseNumericParts(version: String): List<Int>? {
        val cleaned = normalizeVersion(version)
        if (cleaned.isBlank()) return null
        val segments = cleaned.split('.')
        val parsed = segments.map { segment -> segment.toIntOrNull() ?: return null }
        return parsed.takeIf { it.isNotEmpty() }
    }
}
