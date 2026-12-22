package me.proxer.tv.update

import android.content.Context
import com.squareup.moshi.Moshi
import io.reactivex.Observable
import io.reactivex.Single
import me.proxer.app.BuildConfig
import me.proxer.app.R
import me.proxer.tv.tvString
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

class UpdateRepository(
    private val context: Context,
    private val client: OkHttpClient,
    moshi: Moshi
) {

    private val preferences = UpdatePreferences(context)
    private val installer = ApkInstaller(context)
    private val releaseAdapter = moshi.adapter(GitHubRelease::class.java)
    private val currentVersion = BuildConfig.VERSION_NAME.substringBefore("-")

    val isEnabled: Boolean
        get() = !BuildConfig.DEBUG

    fun currentVersionName(): String = currentVersion

    fun checkForUpdate(force: Boolean): Single<UpdateCheckResult> =
        Single.create { emitter ->
            try {
                val result = performCheck(force)
                if (!emitter.isDisposed) emitter.onSuccess(result)
            } catch (error: Throwable) {
                if (!emitter.isDisposed) emitter.onError(error)
            }
        }

    private fun performCheck(force: Boolean): UpdateCheckResult = when {
        !isEnabled -> UpdateCheckResult.Disabled
        installer.isInstalledFromPlayStore() -> UpdateCheckResult.NotApplicable
        else -> {
            val now = System.currentTimeMillis()
            if (!force && !isCheckDue(preferences.lastCheckAt, now)) {
                UpdateCheckResult.Throttled
            } else {
                preferences.lastCheckAt = now
                evaluateRelease(fetchLatestRelease(), force)
            }
        }
    }

    private fun fetchLatestRelease(): GitHubRelease {
        val request = Request.Builder()
            .url(GITHUB_LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "ProxerAndroid/$currentVersion")
            .get()
            .build()

        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw UpdateException(httpErrorMessage(response.code))
            }

            parseRelease(response.body?.string())
        }
    }

    private fun parseRelease(body: String?): GitHubRelease {
        val json = body?.takeIf { it.isNotBlank() }
            ?: throw UpdateException(context.tvString(R.string.tv_update_empty_response))

        return releaseAdapter.fromJson(json)
            ?: throw UpdateException(context.tvString(R.string.tv_update_unreadable_response))
    }

    private fun evaluateRelease(release: GitHubRelease, force: Boolean): UpdateCheckResult {
        val asset = selectApkAsset(release.assets)
            ?: throw UpdateException(context.tvString(R.string.tv_update_no_matching_package))
        val version = candidateVersion(release)
            ?: throw UpdateException(context.tvString(R.string.tv_update_version_unknown))

        return when {
            !isNewerVersion(version, currentVersion) -> UpdateCheckResult.UpToDate
            !force && preferences.skippedVersion == version -> UpdateCheckResult.Suppressed
            else -> UpdateCheckResult.UpdateAvailable(
                UpdateInfo(
                    latestVersion = version,
                    currentVersion = currentVersion,
                    releaseName = release.name.trim().ifBlank { "Version $version" },
                    releaseNotes = summarizeReleaseNotes(release.body),
                    apkUrl = asset.browserDownloadUrl,
                    apkSize = asset.size
                )
            )
        }
    }

    fun downloadApk(update: UpdateInfo): Observable<UpdateDownloadEvent> =
        Observable.create { emitter ->
            val file = installer.pendingApkFile()
            file.parentFile?.mkdirs()
            if (file.exists()) file.delete()

            val request = Request.Builder()
                .url(update.apkUrl)
                .header("Accept-Encoding", "identity")
                .header("User-Agent", "ProxerAndroid/$currentVersion")
                .get()
                .build()
            val call = client.newCall(request)
            emitter.setCancellable { call.cancel() }

            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw UpdateException(httpErrorMessage(response.code))
                    }

                    val body = response.body ?: throw UpdateException(context.tvString(R.string.tv_update_empty_file))
                    val totalBytes = body.contentLength().takeIf { it > 0L }
                        ?: update.apkSize.takeIf { it > 0L }
                    var receivedBytes = 0L
                    var lastEmitAt = 0L

                    emitter.onNext(
                        UpdateDownloadEvent.Progress(DownloadProgress(0L, totalBytes))
                    )

                    body.byteStream().use { input ->
                        file.outputStream().use { output ->
                            val buffer = ByteArray(DOWNLOAD_BUFFER_SIZE)

                            while (true) {
                                if (emitter.isDisposed) {
                                    throw UpdateException(context.tvString(R.string.tv_update_download_cancelled))
                                }

                                val read = input.read(buffer)
                                if (read == -1) break

                                output.write(buffer, 0, read)
                                receivedBytes += read

                                val now = System.currentTimeMillis()
                                if (now - lastEmitAt >= PROGRESS_EMIT_INTERVAL_MS ||
                                    (totalBytes != null && receivedBytes >= totalBytes)
                                ) {
                                    lastEmitAt = now
                                    emitter.onNext(
                                        UpdateDownloadEvent.Progress(
                                            DownloadProgress(receivedBytes, totalBytes)
                                        )
                                    )
                                }
                            }
                        }
                    }

                    emitter.onNext(
                        UpdateDownloadEvent.Progress(
                            DownloadProgress(receivedBytes, totalBytes)
                        )
                    )

                    if (!installer.verifyApk(file, installer.currentVersionCode())) {
                        throw UpdateException(context.tvString(R.string.tv_update_no_newer_version))
                    }

                    preferences.pendingApkPath = file.absolutePath
                    emitter.onNext(UpdateDownloadEvent.Completed)
                    emitter.onComplete()
                }
            } catch (error: Throwable) {
                runCatching { file.delete() }
                if (!emitter.isDisposed) emitter.onError(error)
            }
        }

    fun installPendingApk(): InstallResult {
        val pendingPath = preferences.pendingApkPath
        return when {
            pendingPath == null -> {
                runCatching { installer.pendingApkFile().delete() }
                InstallResult.InvalidApk
            }
            !installer.verifyApk(File(pendingPath), installer.currentVersionCode()) -> {
                runCatching { File(pendingPath).delete() }
                preferences.pendingApkPath = null
                InstallResult.InvalidApk
            }
            !installer.canInstallPackages() -> InstallResult.NeedsPermission
            installer.installApk(File(pendingPath)) -> InstallResult.Started
            else -> InstallResult.Failed
        }
    }

    fun canInstallPackages(): Boolean = installer.canInstallPackages()

    fun openInstallPermissionSettings() = installer.openInstallPermissionSettings()

    fun skipVersion(version: String) {
        preferences.skippedVersion = version
    }

    fun cleanupPendingApk() {
        installer.cleanupPendingApk(preferences.pendingApkPath)
        preferences.pendingApkPath = null
    }

    private fun httpErrorMessage(code: Int): String = when (code) {
        403, 429 -> context.tvString(R.string.tv_update_rate_limited)
        404 -> context.tvString(R.string.tv_update_no_release)
        else -> context.tvString(R.string.tv_update_server_error, code)
    }

    private companion object {
        const val DOWNLOAD_BUFFER_SIZE = 16 * 1024
        const val PROGRESS_EMIT_INTERVAL_MS = 100L
    }
}
