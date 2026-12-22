package me.proxer.tv

import android.content.Context
import io.reactivex.Flowable
import io.reactivex.Maybe
import io.reactivex.Single
import me.proxer.app.R
import me.proxer.app.anime.resolver.ProxerStreamAiringResolver
import me.proxer.app.anime.resolver.StreamResolutionResult
import me.proxer.app.anime.resolver.StreamResolverFactory
import me.proxer.app.util.extension.buildSingle
import me.proxer.app.util.extension.toAnimeLanguage
import me.proxer.app.util.extension.toInstantBP
import me.proxer.library.ProxerApi
import me.proxer.library.enums.AnimeLanguage
import me.proxer.library.enums.Category
import me.proxer.library.enums.MediaLanguage
import me.proxer.library.enums.MediaListSortCriteria
import me.proxer.library.enums.MediaSearchSortCriteria
import me.proxer.library.enums.MediaType
import me.proxer.library.enums.SortType
import me.proxer.library.util.ProxerUrls
import me.proxer.tv.aniskip.AniListApi
import me.proxer.tv.aniskip.AniSkipApi
import me.proxer.tv.aniskip.AniSkipMapping
import me.proxer.tv.aniskip.RelationRuleRange
import me.proxer.tv.aniskip.SkipTime
import me.proxer.tv.aniskip.TitleCandidate
import me.proxer.tv.aniskip.TitleMatcher
import org.threeten.bp.Instant
import java.util.concurrent.TimeUnit

class TvRepository(
    private val api: ProxerApi,
    private val aniListApi: AniListApi,
    private val aniSkipApi: AniSkipApi,
    private val context: Context
) {

    fun search(query: String, page: Int): Single<List<TvAnime>> = api.list.mediaSearch()
        .sort(MediaSearchSortCriteria.NAME)
        .name(query)
        .type(MediaType.ALL_ANIME)
        .page(page)
        .limit(PAGE_SIZE)
        .buildSingle()
        .map { entries ->
            entries.map { entry ->
                TvAnime(
                    id = entry.id,
                    title = entry.name,
                    episodeAmount = entry.episodeAmount,
                    rating = entry.rating,
                    coverUrl = ProxerUrls.entryImage(entry.id).toString(),
                    state = entry.state
                )
            }
        }

    fun popularAnime(): Single<List<TvAnime>> = animeList(MediaListSortCriteria.CLICKS)

    fun topRatedAnime(): Single<List<TvAnime>> = animeList(MediaListSortCriteria.RATING)

    private fun animeList(sort: MediaListSortCriteria): Single<List<TvAnime>> = api.list.mediaList()
        .category(Category.ANIME)
        .includeHentai(false)
        .sort(sort)
        .sortType(SortType.DESCENDING)
        .page(0)
        .limit(HOME_LIST_LIMIT)
        .buildSingle()
        .map { entries ->
            entries.map { entry ->
                TvAnime(
                    id = entry.id,
                    title = entry.name,
                    episodeAmount = entry.episodeAmount,
                    rating = entry.rating,
                    coverUrl = ProxerUrls.entryImage(entry.id).toString(),
                    state = entry.state,
                    genres = entry.genres.toList()
                )
            }
        }

    fun airing(): Single<List<TvAiringEntry>> = api.media.calendar()
        .buildSingle()
        .map { entries ->
            val mapped = entries.map { entry ->
                TvAiringEntry(
                    entryId = entry.entryId,
                    title = entry.name,
                    episode = entry.episode,
                    episodeTitle = entry.episodeTitle,
                    airTime = entry.date.toInstantBP(),
                    uploadTime = entry.uploadDate.toInstantBP(),
                    weekDay = entry.weekDay,
                    genres = entry.genres.toList(),
                    rating = entry.rating,
                    coverUrl = ProxerUrls.entryImage(entry.entryId).toString()
                )
            }

            selectUpcomingAiring(mapped, Instant.now())
        }

    fun relations(entryId: String): Single<List<TvRelatedAnime>> = api.info
        .relations(entryId)
        .includeHentai(false)
        .buildSingle()
        .map { relations ->
            relations
                .filter { it.category == Category.ANIME }
                .map { relation ->
                    TvRelatedAnime(
                        id = relation.id,
                        title = relation.name,
                        coverUrl = ProxerUrls.entryImage(relation.id).toString(),
                        episodeAmount = relation.episodeAmount,
                        rating = relation.rating
                    )
                }
        }

    fun recommendations(entryId: String): Single<List<TvRelatedAnime>> = api.info
        .recommendations(entryId)
        .buildSingle()
        .map { recommendations ->
            recommendations
                .filter { it.category == Category.ANIME }
                .map { recommendation ->
                    TvRelatedAnime(
                        id = recommendation.id,
                        title = recommendation.name,
                        coverUrl = ProxerUrls.entryImage(recommendation.id).toString(),
                        episodeAmount = recommendation.episodeAmount,
                        rating = recommendation.rating
                    )
                }
        }

    fun history(): Single<List<TvContinueEntry>> = api.ucp.history()
        .page(0)
        .limit(HISTORY_LIMIT)
        .buildSingle()
        .map { entries ->
            entries
                .filter { it.category == Category.ANIME }
                .map { entry ->
                    TvContinueEntry(
                        entryId = entry.entryId,
                        title = entry.name,
                        coverUrl = ProxerUrls.entryImage(entry.entryId).toString(),
                        episode = entry.episode,
                        language = null,
                        positionMs = 0L,
                        fraction = null,
                        updatedAt = entry.date.toInstantBP().toEpochMilli(),
                        isLocal = false
                    )
                }
        }

    fun bookmarks(page: Int): Single<List<TvBookmark>> = api.ucp.bookmarks()
        .category(Category.ANIME)
        .filterAvailable(null)
        .page(page)
        .limit(PAGE_SIZE)
        .buildSingle()
        .map { entries ->
            entries.map { bookmark ->
                TvBookmark(
                    id = bookmark.id,
                    entryId = bookmark.entryId,
                    title = bookmark.name,
                    episode = bookmark.episode,
                    language = bookmark.language,
                    coverUrl = ProxerUrls.entryImage(bookmark.entryId).toString(),
                    isAvailable = bookmark.isAvailable
                )
            }
        }

    fun deleteBookmark(id: String) = api.ucp.deleteBookmark(id).buildSingle()

    fun setBookmark(entryId: String, episode: Int, language: MediaLanguage) = api.ucp
        .setBookmark(entryId, episode, language, Category.ANIME)
        .buildSingle()

    fun markAsFinished(entryId: String) = api.info
        .markAsFinished(entryId)
        .buildSingle()

    fun streams(entryId: String, episode: Int, language: AnimeLanguage): Single<List<TvSource>> = api.anime
        .streams(entryId, episode, language)
        .includeProxerStreams(true)
        .buildSingle()
        .map { streams ->
            streams
                .map { stream ->
                    // The API returns the airing hoster as type "ps-test" with the generic display name
                    // "Nachricht". Identify it by its hoster type so the original app's plain-text/fallback
                    // handling is replaced by the real Proxer-Stream Airing resolver.
                    val isAiring = stream.hoster.equals(
                        ProxerStreamAiringResolver.AIRING_HOSTER_TYPE,
                        ignoreCase = true
                    ) || stream.hosterName.equals(AIRING_HOSTER_NAME, ignoreCase = true)
                    val displayName = if (isAiring) AIRING_HOSTER_NAME else stream.hosterName
                    val resolver = StreamResolverFactory.resolverFor(displayName)
                    Triple(stream, displayName, resolver)
                }
                .filter { (_, _, resolver) -> resolver != null && !resolver.ignore }
                .map { (stream, displayName, resolver) ->
                    TvSource(
                        id = stream.id,
                        hosterName = displayName,
                        isOfficial = stream.isOfficial,
                        isSupported = resolver != null,
                        isAiring = displayName.equals(AIRING_HOSTER_NAME, ignoreCase = true)
                    )
                }
        }

    fun resolve(source: TvSource): Single<StreamResolutionResult> =
        StreamResolverFactory.resolverFor(source.hosterName)?.resolve(source.id)
            ?: Single.error(IllegalStateException(context.tvString(R.string.tv_error_unsupported_source)))

    fun episodes(entryId: String): Single<List<TvEpisode>> = api.info
        .episodeInfo(entryId)
        .limit(Int.MAX_VALUE)
        .buildSingle()
        .map { info ->
            info.episodes
                .groupBy { it.number }
                .map { (number, entries) ->
                    TvEpisode(number, entries.map { it.language.toAnimeLanguage() }.distinct())
                }
                .sortedBy { it.number }
        }

    fun info(entryId: String): Single<TvInfo> = api.info
        .entry(entryId)
        .buildSingle()
        .map { entry ->
            TvInfo(
                title = entry.name,
                description = entry.description,
                state = entry.state,
                rating = entry.rating,
                genres = entry.genres.map { it.name },
                episodeAmount = entry.episodeAmount,
                synonyms = entry.synonyms
                    .map { it.name }
                    .distinct()
                    .filterNot { it.equals(entry.name, ignoreCase = true) },
                year = entry.seasons.firstOrNull()?.year,
                languages = entry.languages.toList()
            )
        }

    fun resolveAniSkipMapping(entryId: String): Maybe<AniSkipMapping> {
        return api.info.entry(entryId)
            .buildSingle()
            .flatMapMaybe { entry ->
                val titles = listOf(entry.name) + entry.synonyms.map { it.name }
                aniListApi.search(entry.name)
                    .retrySearch()
                    .onErrorReturnItem(emptyList())
                    .flatMapMaybe { candidates ->
                        val match = TitleMatcher.bestMatch(titles, candidates)
                        if (match == null) {
                            Maybe.empty()
                        } else {
                            aniSkipApi.relationRules(match.malId)
                                .onErrorReturnItem(emptyList())
                                .map { rules -> AniSkipMapping(match.malId, rules) }
                                .toMaybe()
                        }
                    }
            }
            .onErrorResumeNext { _: Throwable -> Maybe.empty() }
    }

    fun skipTimes(mapping: AniSkipMapping, episode: Int, episodeLengthSeconds: Int): Single<List<SkipTime>> {
        val target = mapping.redirectEpisode(episode)
        return aniSkipApi.skipTimes(target.malId, target.episode, episodeLengthSeconds)
    }

    private fun AniSkipMapping.redirectEpisode(episode: Int): AniSkipEpisode {
        val rule = relationRules.firstOrNull { it.from.contains(episode) }
        return when {
            rule == null -> AniSkipEpisode(malId, episode)
            rule.to.end != null && rule.to.start + episode - rule.from.start > rule.to.end -> {
                AniSkipEpisode(malId, episode)
            }
            else -> AniSkipEpisode(rule.to.malId, rule.to.start + episode - rule.from.start)
        }
    }

    private fun RelationRuleRange.contains(episode: Int): Boolean =
        episode >= start && (end == null || episode <= end)

    private fun Single<List<TitleCandidate>>.retrySearch(attempts: Int = 3): Single<List<TitleCandidate>> {
        return retryWhen { errors ->
            errors.zipWith(Flowable.range(1, attempts - 1)) { _, retryCount -> retryCount }
                .flatMap { retryCount ->
                    Flowable.timer(retryCount.toLong() * 2L, TimeUnit.SECONDS)
                }
        }
    }

    private data class AniSkipEpisode(val malId: Long, val episode: Int)

    companion object {
        const val PAGE_SIZE = 30
        const val HOME_LIST_LIMIT = 30
        const val HISTORY_LIMIT = 30
    }
}
