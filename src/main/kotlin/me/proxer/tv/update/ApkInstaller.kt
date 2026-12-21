package me.proxer.tv.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

class ApkInstaller(private val context: Context) {

    private val appContext = context.applicationContext

    fun isInstalledFromPlayStore(): Boolean {
        val packageManager = appContext.packageManager
        val installerPackage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                packageManager.getInstallSourceInfo(appContext.packageName).installingPackageName
            }.getOrNull()
        } else {
            @Suppress("DEPRECATION")
            runCatching { packageManager.getInstallerPackageName(appContext.packageName) }.getOrNull()
        }

        return installerPackage?.contains(PLAY_STORE_PACKAGE, ignoreCase = true) == true
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || appContext.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            )
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            runCatching { appContext.startActivity(intent) }
        }
    }

    fun pendingApkFile(): File = File(updateDirectory(), PENDING_APK_NAME)

    fun cleanupPendingApk(path: String?) {
        if (path != null) {
            runCatching { File(path).delete() }
        }
        runCatching { pendingApkFile().delete() }
    }

    fun verifyApk(file: File, minimumVersionCode: Long): Boolean {
        if (!file.exists() || file.length() <= 0L) return false

        val archiveInfo = runCatching {
            appContext.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }.getOrNull()
        val versionCode = archiveInfo?.let { info ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
        } ?: 0L

        return archiveInfo?.packageName == appContext.packageName && versionCode > minimumVersionCode
    }

    fun currentVersionCode(): Long {
        val packageInfo = appContext.packageManager.getPackageInfo(appContext.packageName, 0)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
    }

    fun installApk(file: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileProvider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setDataAndType(uri, APK_MIME_TYPE)
            }

            appContext.startActivity(intent)
        }.isSuccess
    }

    private fun updateDirectory(): File = File(appContext.filesDir, UPDATE_DIRECTORY_NAME).apply { mkdirs() }

    private companion object {
        const val PLAY_STORE_PACKAGE = "com.android.vending"
        const val UPDATE_DIRECTORY_NAME = "updates"
        const val PENDING_APK_NAME = "update.apk"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
