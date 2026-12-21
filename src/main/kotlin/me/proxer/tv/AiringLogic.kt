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
