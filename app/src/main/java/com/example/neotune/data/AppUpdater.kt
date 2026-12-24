package com.example.neotune.data

import android.os.Build
import com.example.neotune.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.IOException

object AppUpdater {
    const val REPO_OWNER = "midhun956"
    const val REPO_NAME = "Neotune"
    const val REPO_URL = "https://github.com/$REPO_OWNER/$REPO_NAME"
    const val DEV_RELEASE_TAG = "dev-latest"
    const val RELEASES_URL = "$REPO_URL/releases"
    const val DEV_RELEASE_URL = "$REPO_URL/releases/tag/$DEV_RELEASE_TAG"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val DEV_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/tags/$DEV_RELEASE_TAG"
    private val DEV_BUILD_REGEX = Regex("""#?dev\.(\d+)""", RegexOption.IGNORE_CASE)

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    internal data class GitHubAsset(
        val name: String,
        val size: Long = 0L,
        @SerialName("browser_download_url") val browserDownloadUrl: String,
    )

    @Serializable
    internal data class GitHubRelease(
        @SerialName("tag_name") val tagName: String,
        val name: String = "",
        val body: String = "",
        @SerialName("html_url") val htmlUrl: String = RELEASES_URL,
        @SerialName("published_at") val publishedAt: String? = null,
        val prerelease: Boolean = false,
        val draft: Boolean = false,
        val assets: List<GitHubAsset> = emptyList(),
    )

    data class ApkAsset(
        val name: String,
        val downloadUrl: String,
        val sizeBytes: Long,
    )

    data class ReleaseInfo(
        val tagName: String,
        val title: String,
        val notes: String,
        val releaseUrl: String,
        val publishedAt: String?,
        val apkAsset: ApkAsset?,
    )

    sealed interface UpdateState {
        data object Idle : UpdateState
        data object Checking : UpdateState
        data class UpToDate(val currentVersion: String) : UpdateState
        data class UpdateAvailable(val release: ReleaseInfo) : UpdateState
        data class Error(val message: String) : UpdateState
    }

    fun isDevVersion(versionName: String = BuildConfig.VERSION_NAME): Boolean =
        versionName.contains("-dev", ignoreCase = true)

    suspend fun checkForUpdates(
        currentVersion: String = BuildConfig.VERSION_NAME,
        supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
    ): UpdateState = withContext(Dispatchers.IO) {
        val isDev = isDevVersion(currentVersion)
        val endpoint = if (isDev) DEV_RELEASE_API else LATEST_RELEASE_API
        val request = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "NeoTune/$currentVersion (Android; +$REPO_URL)")
            .build()

        try {
            Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val reason = when (response.code) {
                        403, 429 -> "GitHub API rate limit reached. Try again later."
                        404 -> if (isDev) "No dev build found." else "No published releases found."
                        else -> "Unable to check updates (HTTP ${response.code})."
                    }
                    return@withContext UpdateState.Error(reason)
                }

                val body = response.body.string()
                if (body.isBlank()) {
                    return@withContext UpdateState.Error("Empty response from GitHub.")
                }
                val release = json.decodeFromString(GitHubRelease.serializer(), body)
                if (release.draft || (!isDev && release.prerelease)) {
                    return@withContext UpdateState.UpToDate(currentVersion)
                }

                val hasUpdate = if (isDev) {
                    isNewerDevBuild(release.body, release.name, currentVersion)
                } else {
                    isNewerVersion(release.tagName, currentVersion)
                }

                if (hasUpdate) {
                    val apk = pickBestApk(release.assets, supportedAbis)?.let { asset ->
                        ApkAsset(
                            name = asset.name,
                            downloadUrl = asset.browserDownloadUrl,
                            sizeBytes = asset.size,
                        )
                    }
                    val remoteDevBuild = if (isDev) {
                        parseDevBuildNumber(release.body) ?: parseDevBuildNumber(release.name)
                    } else {
                        null
                    }
                    val fallbackUrl = if (isDev) DEV_RELEASE_URL else RELEASES_URL
                    UpdateState.UpdateAvailable(
                        ReleaseInfo(
                            tagName = remoteDevBuild?.let { "dev.$it" } ?: release.tagName,
                            title = release.name.ifBlank {
                                if (isDev) "NeoTune Dev" else "Neotune ${release.tagName}"
                            },
                            notes = release.body.trim(),
                            releaseUrl = release.htmlUrl.ifBlank { fallbackUrl },
                            publishedAt = release.publishedAt,
                            apkAsset = apk,
                        ),
                    )
                } else {
                    UpdateState.UpToDate(currentVersion)
                }
            }
        } catch (_: IOException) {
            UpdateState.Error("No internet connection. Check your network and try again.")
        } catch (_: Exception) {
            UpdateState.Error("Could not read update information.")
        }
    }

    internal fun parseDevBuildNumber(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        return DEV_BUILD_REGEX.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    internal fun isNewerDevBuild(
        releaseBody: String?,
        releaseName: String?,
        currentVersion: String,
    ): Boolean {
        val remote = parseDevBuildNumber(releaseBody) ?: parseDevBuildNumber(releaseName) ?: return false
        val local = parseDevBuildNumber(currentVersion) ?: return false
        return remote > local
    }

    internal fun pickBestApk(assets: List<GitHubAsset>, supportedAbis: List<String>): GitHubAsset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) return null

        for (abi in supportedAbis) {
            val match = apks.firstOrNull { it.name.contains(abi, ignoreCase = true) }
            if (match != null) return match
        }
        return apks.firstOrNull { it.name.equals("Neotune.apk", ignoreCase = true) }
            ?: apks.firstOrNull { it.name.contains("universal", ignoreCase = true) }
            ?: apks.first()
    }

    internal fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latest = parseVersion(latestTag)
        val current = parseVersion(currentVersion)
        val maxParts = maxOf(latest.parts.size, current.parts.size)
        for (i in 0 until maxParts) {
            val l = latest.parts.getOrElse(i) { 0 }
            val c = current.parts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        if (latest.isPreRelease != current.isPreRelease) {
            return !latest.isPreRelease
        }
        return false
    }

    private data class ParsedVersion(val parts: List<Int>, val isPreRelease: Boolean)

    private fun parseVersion(raw: String): ParsedVersion {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore('+')
        val core = cleaned.substringBefore('-')
        val isPreRelease = cleaned.contains('-')
        val parts = core.split('.').map { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
        return ParsedVersion(parts = parts, isPreRelease = isPreRelease)
    }
}
