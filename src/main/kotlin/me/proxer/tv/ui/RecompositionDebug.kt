package me.proxer.tv.ui

import android.util.Log
import me.proxer.app.BuildConfig
import java.util.concurrent.ConcurrentHashMap

/**
 * Debug-only recomposition counter. Logs "Recomposition: <tag> #<count>" so recomposition behavior can be
 * verified with `adb logcat -s Recomposition` while navigating with a D-pad. No-op in release builds.
 */
object RecompositionDebug {
    private val counts = ConcurrentHashMap<String, Int>()

    fun track(tag: String) {
        if (!BuildConfig.DEBUG) return

        val count = counts.merge(tag, 1, Int::plus) ?: 1
        Log.d("Recomposition", "$tag #$count")
    }
}
