package me.proxer.tv

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.ConfigurationCompat
import java.util.Locale

/**
 * Returns the locale currently active for the app, taking the AppCompat per-app locale override into account.
 */
fun Context.tvLocale(): Locale {
    val appLocales = AppCompatDelegate.getApplicationLocales()
    if (!appLocales.isEmpty) {
        appLocales[0]?.let { return it }
    }

    return ConfigurationCompat.getLocales(resources.configuration)[0] ?: Locale.getDefault()
}

private fun Context.localizedResources(): Resources {
    val appLocales = AppCompatDelegate.getApplicationLocales()
    if (appLocales.isEmpty) return resources

    val locale = appLocales[0] ?: return resources
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(locale)
    return createConfigurationContext(configuration).resources
}

/**
 * Resolves a localized string for non-Composable code (ViewModels, repositories, formatters).
 */
fun Context.tvString(@StringRes id: Int, vararg args: Any): String =
    localizedResources().getString(id, *args)

fun Context.tvQuantityString(@PluralsRes id: Int, quantity: Int, vararg args: Any): String =
    localizedResources().getQuantityString(id, quantity, *args)
