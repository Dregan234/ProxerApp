package me.proxer.tv.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Lets the navigation rail return focus to the exact item that was focused in the content area before the rail
 * was entered. Screens register a restore callback while they are on screen.
 */
class ContentFocusRestorer {
    var restore: (() -> Boolean)? = null
    var focusRail: (() -> Boolean)? = null
}

val LocalContentFocusRestorer = staticCompositionLocalOf<ContentFocusRestorer?> { null }
