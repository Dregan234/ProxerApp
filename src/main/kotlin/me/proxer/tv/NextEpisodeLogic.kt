package me.proxer.tv

import me.proxer.library.enums.AnimeLanguage

fun nextAvailableEpisode(episodes: List<TvEpisode>, currentEpisode: Int): TvEpisode? =
    episodes.filter { it.number > currentEpisode }.minByOrNull { it.number }

fun TvEpisode.offersLanguage(language: AnimeLanguage): Boolean =
    languages.isEmpty() || language in languages

fun findReusableSource(sources: List<TvSource>, hosterName: String?): TvSource? {
    val preferredHoster = hosterName?.takeIf { it.isNotBlank() } ?: return null
    return sources.firstOrNull { source ->
        source.isSupported && source.hosterName.equals(preferredHoster, ignoreCase = true)
    }
}
