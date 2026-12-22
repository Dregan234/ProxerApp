package me.proxer.tv.update

import com.squareup.moshi.Moshi
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicTest {

    @Test
    fun `compares dotted versions numerically`() {
        assertTrue(compareVersions("2.10.0", "2.9.9") > 0)
        assertTrue(compareVersions("2.3.1", "2.3.0") > 0)
        assertEquals(0, compareVersions("2.3", "2.3.0"))
        assertEquals(0, compareVersions("v2.3.1", "2.3.1"))
        assertEquals(0, compareVersions("2.3.1-debug", "2.3.1"))
        assertTrue(compareVersions("2.3.1", "2.10.0") < 0)
    }

    @Test
    fun `detects newer versions`() {
        assertTrue(isNewerVersion("2.4.0", "2.3.1"))
        assertFalse(isNewerVersion("2.3.1", "2.3.1"))
        assertFalse(isNewerVersion("2.3.0", "2.3.1"))
    }

    @Test
    fun `extracts versions only from apk asset names`() {
        assertEquals("2.3.1", extractVersionFromAssetName("app-2.3.1-release.apk"))
        assertEquals("4.5.6", extractVersionFromAssetName("ProxerApp-4.5.6.apk"))
        assertNull(extractVersionFromAssetName("app-debug.apk"))
        assertNull(extractVersionFromAssetName("release-2.3.1.aab"))
    }

    @Test
    fun `prefers release apk assets and ignores debug or insecure assets`() {
        val assets = listOf(
            GitHubAsset("app-2.3.1-debug.apk", "https://example.com/debug.apk", 1L),
            GitHubAsset("app-2.3.1.aab", "https://example.com/app.aab", 1L),
            GitHubAsset("app-2.3.1.apk", "http://example.com/insecure.apk", 1L),
            GitHubAsset("ProxerApp-2.4.0.apk", "https://example.com/plain.apk", 1L),
            GitHubAsset("app-2.3.1-release.apk", "https://example.com/release.apk", 1L)
        )

        assertEquals("app-2.3.1-release.apk", selectApkAsset(assets)?.name)
        assertEquals(
            "ProxerApp-2.4.0.apk",
            selectApkAsset(assets.filterNot { it.name.contains("release") })?.name
        )
        assertNull(selectApkAsset(assets.filter { it.name.contains("debug") || it.name.endsWith(".aab") }))
    }

    @Test
    fun `uses asset version when release tag was not bumped`() {
        val release = GitHubRelease(
            tagName = "2.3.2",
            name = "2.3.2",
            assets = listOf(
                GitHubAsset(
                    name = "app-2.3.1-release.apk",
                    browserDownloadUrl = "https://example.com/app-2.3.1-release.apk",
                    size = 100L
                )
            )
        )

        val version = candidateVersion(release)

        assertEquals("2.3.1", version)
        assertFalse(isNewerVersion(version!!, "2.3.1"))
    }

    @Test
    fun `falls back to release tag when asset name has no version`() {
        val release = GitHubRelease(
            tagName = "v2.4.0",
            name = "Release 2.4.0",
            assets = listOf(
                GitHubAsset(
                    name = "ProxerApp-release.apk",
                    browserDownloadUrl = "https://example.com/ProxerApp-release.apk",
                    size = 100L
                )
            )
        )

        assertEquals("2.4.0", candidateVersion(release))
    }

    @Test
    fun `parses github release json`() {
        val json = """
            {
              "tag_name": "2.3.2",
              "name": "Release 2.3.2",
              "body": "Bug fixes\nand improvements",
              "html_url": "https://github.com/Dregan234/ProxerApp/releases/tag/2.3.2",
              "assets": [
                {
                  "name": "app-2.3.1-release.apk",
                  "browser_download_url": "https://github.com/Dregan234/ProxerApp/releases/download/2.3.2/app-2.3.1-release.apk",
                  "size": 19809599
                }
              ]
            }
        """.trimIndent()

        val release = Moshi.Builder().build().adapter(GitHubRelease::class.java).fromJson(json)

        assertEquals("2.3.2", release?.tagName)
        assertEquals("Release 2.3.2", release?.name)
        assertEquals("Bug fixes\nand improvements", release?.body)
        assertEquals(1, release?.assets?.size)
        assertEquals("app-2.3.1-release.apk", release?.assets?.first()?.name)
        assertEquals(19_809_599L, release?.assets?.first()?.size)
    }

    @Test
    fun `throttles automatic checks for twelve hours`() {
        val now = 1_000_000_000L
        assertTrue(isCheckDue(null, now))
        assertFalse(isCheckDue(now - 60_000L, now))
        assertTrue(isCheckDue(now - UPDATE_CHECK_INTERVAL_MS, now))
        assertTrue(isCheckDue(now + 1_000L, now))
    }

    @Test
    fun `summarizes release notes and truncates long bodies`() {
        assertEquals("Line one Line two", summarizeReleaseNotes("  Line one\n\nLine   two  "))

        val summary = summarizeReleaseNotes("x".repeat(400))
        assertEquals(281, summary.length)
        assertTrue(summary.endsWith("…"))
    }

    @Test
    fun `computes download progress fractions and percentages`() {
        val progress = DownloadProgress(4_800_000L, 48_000_000L)
        assertEquals(0.1f, progress.fraction!!, 0.0001f)
        assertEquals(10, progress.percent)

        val unknown = DownloadProgress(100L, null)
        assertNull(unknown.fraction)
        assertNull(unknown.percent)

        val complete = DownloadProgress(48_000_000L, 48_000_000L)
        assertEquals(1f, complete.fraction!!, 0.0001f)
        assertEquals(100, complete.percent)
    }

    @Test
    fun `formats download sizes in german notation`() {
        assertEquals("0 B", formatDownloadSize(0L, Locale.GERMANY))
        assertEquals("512 B", formatDownloadSize(512L, Locale.GERMANY))
        assertEquals("1,0 KB", formatDownloadSize(1024L, Locale.GERMANY))
        assertEquals("1,5 KB", formatDownloadSize(1536L, Locale.GERMANY))
        assertEquals("1,0 MB", formatDownloadSize(1024L * 1024L, Locale.GERMANY))
        assertEquals("45,8 MB", formatDownloadSize(48_000_000L, Locale.GERMANY))
        assertEquals("1,0 GB", formatDownloadSize(1024L * 1024L * 1024L, Locale.GERMANY))
    }

    @Test
    fun `formats download sizes in english notation`() {
        assertEquals("1.0 KB", formatDownloadSize(1024L, Locale.US))
        assertEquals("1.5 KB", formatDownloadSize(1536L, Locale.US))
        assertEquals("45.8 MB", formatDownloadSize(48_000_000L, Locale.US))
    }
}
