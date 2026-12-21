package me.proxer.tv.update

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlin.math.roundToInt

const val UPDATE_REPO_OWNER = "Dregan234"
const val UPDATE_REPO_NAME = "ProxerApp"
const val GITHUB_LATEST_RELEASE_URL =
    "https://api.github.com/repos/$UPDATE_REPO_OWNER/$UPDATE_REPO_NAME/releases/latest"
const val UPDATE_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L
const val UPDATE_CHECK_TIMEOUT_SECONDS = 10L

@JsonClass(generateAdapter = true)
data class GitHubRelease(
    @Json(name = "tag_name") val tagName: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "body") val body: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
    @Json(name = "assets") val assets: List<GitHubAsset> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubAsset(
    @Json(name = "name") val name: String = "",
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    @Json(name = "size") val size: Long = 0L
)

data class UpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val releaseName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkSize: Long
)

data class DownloadProgress(
    val receivedBytes: Long,
    val totalBytes: Long?
) {
    val fraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let {
            (receivedBytes.toFloat() / it.toFloat()).coerceIn(0f, 1f)
        }

    val percent: Int?
        get() = fraction?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
}

class UpdateException(message: String) : Exception(message)

sealed class UpdateCheckResult {
    object Disabled : UpdateCheckResult()
    object NotApplicable : UpdateCheckResult()
    object Throttled : UpdateCheckResult()
    object Suppressed : UpdateCheckResult()
    object UpToDate : UpdateCheckResult()
    data class UpdateAvailable(val update: UpdateInfo) : UpdateCheckResult()
}

sealed class UpdateDownloadEvent {
    data class Progress(val progress: DownloadProgress) : UpdateDownloadEvent()
    object Completed : UpdateDownloadEvent()
}

sealed class InstallResult {
    object Started : InstallResult()
    object NeedsPermission : InstallResult()
    object InvalidApk : InstallResult()
    object Failed : InstallResult()
}

sealed class UpdateUiState {
    object Idle : UpdateUiState()
    data class Available(val update: UpdateInfo) : UpdateUiState()
    data class Downloading(
        val update: UpdateInfo,
        val receivedBytes: Long,
        val totalBytes: Long?
    ) : UpdateUiState()
    object PermissionRequired : UpdateUiState()
    data class Error(val message: String) : UpdateUiState()
    data class UpToDate(val currentVersion: String) : UpdateUiState()
}
