package me.proxer.tv.update

import android.content.Context
import androidx.core.content.edit

class UpdatePreferences(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    var lastCheckAt: Long?
        get() = preferences.getLong(KEY_LAST_CHECK_AT, 0L).takeIf { it > 0L }
        set(value) {
            preferences.edit {
                if (value != null) putLong(KEY_LAST_CHECK_AT, value) else remove(KEY_LAST_CHECK_AT)
            }
        }

    var skippedVersion: String?
        get() = preferences.getString(KEY_SKIPPED_VERSION, null)
        set(value) {
            preferences.edit {
                if (value != null) putString(KEY_SKIPPED_VERSION, value) else remove(KEY_SKIPPED_VERSION)
            }
        }

    var pendingApkPath: String?
        get() = preferences.getString(KEY_PENDING_APK_PATH, null)
        set(value) {
            preferences.edit {
                if (value != null) putString(KEY_PENDING_APK_PATH, value) else remove(KEY_PENDING_APK_PATH)
            }
        }

    private companion object {
        const val PREFERENCES_NAME = "proxer_tv_updates"
        const val KEY_LAST_CHECK_AT = "last_check_at"
        const val KEY_SKIPPED_VERSION = "skipped_version"
        const val KEY_PENDING_APK_PATH = "pending_apk_path"
    }
}
