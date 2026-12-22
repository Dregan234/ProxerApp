package me.proxer.tv

import me.proxer.app.util.data.LocalWatchProgress
import me.proxer.library.enums.AnimeLanguage
import org.threeten.bp.Instant
import org.threeten.bp.ZoneId

private const val MAX_CONTINUE_WATCHING_ENTRIES = 20

/**
 * Reduces calendar entries to one entry per anime, preferring the next upcoming episode.
 */
fun selectUpcomingAiring(entries: List<TvAiringEntry>, now: Instant): List<TvAiringEntry> {
    return entries
        .groupBy { it.entryId }
        .values
        .mapNotNull { animeEntries ->
            animeEntries.filter { !it.airTime.isBefore(now) }.minByOrNull { it.airTime }
                ?: animeEntries.maxByOrNull { it.airTime }
        }
        .sortedBy { it.airTime }
}

fun filterAndSortAiring(
    entries: List<TvAiringEntry>,
    filter: AiringDayFilter,
    sort: AiringSort,
    now: Instant,
    zoneId: ZoneId
): List<TvAiringEntry> {
    val today = now.atZone(zoneId).toLocalDate()

    val filtered = entries.filter { entry ->
        when (filter) {
            AiringDayFilter.ALL -> true
            AiringDayFilter.TODAY -> entry.airTime.atZone(zoneId).toLocalDate() == today
            else -> entry.weekDay == filter.day
        }
    }

    val sorted = when (sort) {
        AiringSort.AIR_TIME -> filtered.sortedBy { it.airTime }
        AiringSort.RATING -> filtered.sortedWith(
            compareByDescending<TvAiringEntry> { it.rating }.thenBy { it.airTime }
        )
        AiringSort.NAME -> filtered.sortedBy { it.title.lowercase() }
    }

    return sorted.distinctBy { it.entryId }
}

fun mergeContinueWatching(
    local: List<TvContinueEntry>,
    history: List<TvContinueEntry>
): List<TvContinueEntry> {
    val sortedLocal = local
        .sortedByDescending { it.updatedAt }
        .distinctBy { it.entryId }
    val localIds = sortedLocal.mapTo(mutableSetOf()) { it.entryId }
    val historyOnly = history
        .filter { it.entryId !in localIds }
        .sortedByDescending { it.updatedAt }
        .distinctBy { it.entryId }

    return (sortedLocal + historyOnly).take(MAX_CONTINUE_WATCHING_ENTRIES)
}

fun completedEpisodeKey(entryId: String, episode: Int): String = "$entryId:$episode"

data class ContinueBookmark(
    val entryId: String,
    val title: String,
    val coverUrl: String,
    val episode: Int,
    val language: AnimeLanguage?,
    val isAvailable: Boolean
)

/**
 * Builds the "Weiter schauen" row from active local progress, the current bookmarks (Merkliste) and history.
 *
 * - Local progress is the most recent activity and wins for its anime as long as it is not behind the bookmark.
 * - Available bookmarks represent the next episode to watch and are shown even without local progress.
 * - Unavailable bookmarks (episode not released yet) add no card but suppress older episodes of that anime.
 * - History is only a fallback for anime that are neither in local progress nor bookmarked.
 */
fun buildContinueWatching(
    local: List<TvContinueEntry>,
    history: List<TvContinueEntry>,
    bookmarks: List<ContinueBookmark>,
    completedEntries: Set<String> = emptySet(),
    completedEpisodes: Set<String> = emptySet(),
    episodeAmounts: Map<String, Int> = emptyMap()
): List<TvContinueEntry> {
    val bookmarkByEntryId = bookmarks.associateBy { it.entryId }

    fun isCompleted(entryId: String, episode: Int): Boolean {
        if (entryId in completedEntries) return true
        return completedEpisodeKey(entryId, episode) in completedEpisodes
    }

    fun isBehindBookmark(entryId: String, episode: Int): Boolean {
        val bookmark = bookmarkByEntryId[entryId] ?: return false
        return episode < bookmark.episode
    }

    fun exceedsEpisodeAmount(entryId: String, episode: Int): Boolean {
        val total = episodeAmounts[entryId]?.takeIf { it > 0 } ?: return false
        return episode > total
    }

    fun isWatchedHistory(entry: TvContinueEntry): Boolean {
        val total = episodeAmounts[entry.entryId]?.takeIf { it > 0 } ?: return false
        return entry.episode >= total
    }

    val filteredLocal = local
        .filterNot { isCompleted(it.entryId, it.episode) }
        .filterNot { isBehindBookmark(it.entryId, it.episode) }
        .sortedByDescending { it.updatedAt }
        .distinctBy { it.entryId }

    val localIds = filteredLocal.mapTo(mutableSetOf()) { it.entryId }

    val bookmarkEntries = bookmarks
        .filter { bookmark ->
            bookmark.isAvailable &&
                bookmark.entryId !in localIds &&
                !isCompleted(bookmark.entryId, bookmark.episode) &&
                !exceedsEpisodeAmount(bookmark.entryId, bookmark.episode)
        }
        .map { bookmark ->
            TvContinueEntry(
                entryId = bookmark.entryId,
                title = bookmark.title,
                coverUrl = bookmark.coverUrl,
                episode = bookmark.episode,
                language = bookmark.language,
                positionMs = 0L,
                fraction = null,
                updatedAt = 0L,
                isLocal = false
            )
        }
        .distinctBy { it.entryId }

    val bookmarkIds = bookmarkEntries.mapTo(mutableSetOf()) { it.entryId }

    val historyEntries = history
        .filterNot { isCompleted(it.entryId, it.episode) }
        .filterNot { isBehindBookmark(it.entryId, it.episode) }
        .filterNot { it.entryId in localIds || it.entryId in bookmarkIds }
        .filterNot(::isWatchedHistory)
        .sortedByDescending { it.updatedAt }
        .distinctBy { it.entryId }

    return (filteredLocal + bookmarkEntries + historyEntries).take(MAX_CONTINUE_WATCHING_ENTRIES)
}

fun LocalWatchProgress.toTvContinueEntry(coverUrl: String) = TvContinueEntry(
    entryId = entryId,
    title = title,
    coverUrl = coverUrl,
    episode = episode,
    language = runCatching { AnimeLanguage.valueOf(language) }.getOrNull(),
    positionMs = positionMs,
    fraction = fraction,
    updatedAt = updatedAt,
    isLocal = true
)
