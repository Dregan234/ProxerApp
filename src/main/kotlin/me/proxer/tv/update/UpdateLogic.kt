package me.proxer.tv.update

import java.util.Locale

private val ASSET_VERSION_REGEX = Regex("(\\d+(?:\\.\\d+){1,3})")
private val RELEASE_APK_REGEX = Regex(".*-release\\.apk$", RegexOption.IGNORE_CASE)
private val WHITESPACE_REGEX = Regex("\\s+")

private const val MAX_RELEASE_NOTES_LENGTH = 280

fun normalizeVersion(version: String): String = version.trim().removePrefix("v").removePrefix("V")

fun parseVersionParts(version: String): List<Int> {
    val normalized = normalizeVersion(version)
    val numericPrefix = normalized.takeWhile { it.isDigit() || it == '.' }

    if (numericPrefix.isBlank()) return emptyList()

    return numericPrefix
        .split('.')
        .mapNotNull { part -> part.toIntOrNull() }
}

fun compareVersions(a: String, b: String): Int {
    val aParts = parseVersionParts(a)
    val bParts = parseVersionParts(b)
    val length = maxOf(aParts.size, bParts.size)

    for (index in 0 until length) {
        val aPart = aParts.getOrElse(index) { 0 }
        val bPart = bParts.getOrElse(index) { 0 }
        if (aPart != bPart) return aPart.compareTo(bPart)
    }

    return 0
}

fun isNewerVersion(latest: String, current: String): Boolean = compareVersions(latest, current) > 0

fun extractVersionFromAssetName(assetName: String): String? {
    if (!assetName.endsWith(".apk", ignoreCase = true)) return null

    return ASSET_VERSION_REGEX.find(assetName)?.groupValues?.get(1)
}

fun selectApkAsset(assets: List<GitHubAsset>): GitHubAsset? {
    val apkAssets = assets.filter { asset ->
        asset.name.endsWith(".apk", ignoreCase = true) &&
            !asset.name.contains("debug", ignoreCase = true) &&
            asset.browserDownloadUrl.startsWith("https://", ignoreCase = true)
    }

    return apkAssets.firstOrNull { RELEASE_APK_REGEX.matches(it.name) } ?: apkAssets.firstOrNull()
}

fun candidateVersion(release: GitHubRelease): String? {
    val asset = selectApkAsset(release.assets)
    val assetVersion = asset?.let { extractVersionFromAssetName(it.name) }
    val tagVersion = normalizeVersion(release.tagName).takeIf { parseVersionParts(it).isNotEmpty() }

    return assetVersion ?: tagVersion
}

fun isCheckDue(
    lastCheckAt: Long?,
    now: Long,
    intervalMs: Long = UPDATE_CHECK_INTERVAL_MS
): Boolean = lastCheckAt == null || now < lastCheckAt || now - lastCheckAt >= intervalMs

fun summarizeReleaseNotes(notes: String): String {
    val collapsed = notes.trim().replace(WHITESPACE_REGEX, " ")
    if (collapsed.length <= MAX_RELEASE_NOTES_LENGTH) return collapsed

    return collapsed.take(MAX_RELEASE_NOTES_LENGTH).trimEnd() + "…"
}

fun formatDownloadSize(bytes: Long): String {
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0

    return when {
        bytes < kb -> "$bytes B"
        bytes < mb -> "${formatOneDecimal(bytes / kb)} KB"
        bytes < gb -> "${formatOneDecimal(bytes / mb)} MB"
        else -> "${formatOneDecimal(bytes / gb)} GB"
    }
}

fun formatDownloadProgress(progress: DownloadProgress): String {
    val fraction = progress.fraction
    val total = progress.totalBytes
    val percent = progress.percent

    return if (fraction == null || total == null || percent == null) {
        "${formatDownloadSize(progress.receivedBytes)} heruntergeladen"
    } else {
        val received = formatDownloadSize(progress.receivedBytes)
        val totalText = formatDownloadSize(total)
        "$received / $totalText ($percent %)"
    }
}

private fun formatOneDecimal(value: Double): String = String.format(Locale.GERMANY, "%.1f", value)
