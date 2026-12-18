package com.cgpatracker.app.data

import com.cgpatracker.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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
            when {
                code == HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    parseReleaseResponse(body, currentVersion)
                }
                code == HttpURLConnection.HTTP_NOT_FOUND -> {
                    UpdateCheckResult.UpToDate(normalizeVersion(currentVersion))
                }
                else -> {
                    UpdateCheckResult.Error("Unable to check for updates right now (HTTP $code).")
                }
            }
        } catch (_: Exception) {
            UpdateCheckResult.Error("No internet connection or GitHub is unreachable.")
        } finally {
            connection?.disconnect()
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

    private fun parseNumericParts(version: String): List<Int>? {
        val cleaned = normalizeVersion(version)
        if (cleaned.isBlank()) return null
        val segments = cleaned.split('.')
        val parsed = segments.map { segment -> segment.toIntOrNull() ?: return null }
        return parsed.takeIf { it.isNotEmpty() }
    }
}
