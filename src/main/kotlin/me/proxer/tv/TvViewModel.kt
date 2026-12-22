package me.proxer.tv

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import io.reactivex.Completable
import io.reactivex.Flowable
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.CompositeDisposable
import io.reactivex.schedulers.Schedulers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import me.proxer.app.R
import me.proxer.app.anime.resolver.StreamResolutionResult
import me.proxer.app.auth.LocalUser
import me.proxer.app.util.data.LocalWatchProgress
import me.proxer.app.util.data.StorageHelper
import me.proxer.app.util.extension.buildSingle
import me.proxer.app.util.extension.toAnimeLanguage
import me.proxer.app.util.extension.toLocalSettings
import me.proxer.app.util.extension.toMediaLanguage
import me.proxer.library.ProxerApi
import me.proxer.library.ProxerException
import me.proxer.library.ProxerException.ServerErrorType
import me.proxer.library.enums.AnimeLanguage
import me.proxer.library.util.ProxerUrls
import me.proxer.tv.aniskip.AniListApi
import me.proxer.tv.aniskip.AniSkipApi
import me.proxer.tv.aniskip.SkipTime
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val MAX_SKIP_TIMES_RETRIES = 1
private const val SKIP_TIMES_RETRY_DELAY_SECONDS = 3L
private const val SKIP_TIMES_TAG = "SkipTimes"
private const val PROGRESS_WRITE_INTERVAL_MS = 5_000L

private data class PreparedWatchStart(
    val entryId: String,
    val episode: Int,
    val language: AnimeLanguage,
    val sources: List<TvSource>,
    val resolution: StreamResolutionResult?,
    val error: String?,
    val hosterName: String?
) {
    fun matches(entryId: String, episode: Int, language: AnimeLanguage): Boolean =
        this.entryId == entryId && this.episode == episode && this.language == language
}

class TvViewModel(
    private val api: ProxerApi,
    val storage: StorageHelper,
    aniListApi: AniListApi,
    aniSkipApi: AniSkipApi,
    private val context: Context
) : ViewModel() {

    private val repository = TvRepository(api, aniListApi, aniSkipApi, context)
    private val disposables = CompositeDisposable()
    private val knownAnime = mutableMapOf<String, TvAnime>()
    private val pendingBookmarkAdvances = mutableMapOf<String, Int>()
    private val pendingFinish = mutableSetOf<String>()
    private var searchPage = 0
    private var activeSearchQuery = ""
    private var canLoadMore = true
    private var detailEntryId: String? = null
    private var heroEntryId: String? = null
    private var historyCache: List<TvContinueEntry>? = null
    private var lastProgressWrite = 0L
    private val historyInfoRequested = mutableSetOf<String>()

    private val _searchResults = MutableStateFlow<List<TvAnime>>(emptyList())
    val searchResults: StateFlow<List<TvAnime>> = _searchResults.asStateFlow()

    private val _bookmarks = MutableStateFlow<List<TvBookmark>>(emptyList())
    val bookmarks: StateFlow<List<TvBookmark>> = _bookmarks.asStateFlow()

    private val _bookmarksLoading = MutableStateFlow(false)
    val bookmarksLoading: StateFlow<Boolean> = _bookmarksLoading.asStateFlow()

    private val _bookmarksError = MutableStateFlow<String?>(null)
    val bookmarksError: StateFlow<String?> = _bookmarksError.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _watchPlayback = MutableStateFlow(WatchPlaybackState())
    val watchPlayback: StateFlow<WatchPlaybackState> = _watchPlayback.asStateFlow()

    private val _nextEpisodeEnd = MutableStateFlow<NextEpisodeEndState>(NextEpisodeEndState.Idle)
    val nextEpisodeEnd: StateFlow<NextEpisodeEndState> = _nextEpisodeEnd.asStateFlow()

    private val _skipTimes = MutableStateFlow<List<SkipTime>>(emptyList())
    val skipTimes: StateFlow<List<SkipTime>> = _skipTimes.asStateFlow()

    private val _episodes = MutableStateFlow<List<TvEpisode>>(emptyList())
    val episodes: StateFlow<List<TvEpisode>> = _episodes.asStateFlow()

    private val _episodesLoading = MutableStateFlow(false)
    val episodesLoading: StateFlow<Boolean> = _episodesLoading.asStateFlow()

    private val _episodesError = MutableStateFlow<String?>(null)
    val episodesError: StateFlow<String?> = _episodesError.asStateFlow()

    private val _info = MutableStateFlow<TvInfo?>(null)
    val info: StateFlow<TvInfo?> = _info.asStateFlow()

    private val _infoLoading = MutableStateFlow(false)
    val infoLoading: StateFlow<Boolean> = _infoLoading.asStateFlow()

    private val _infoError = MutableStateFlow<String?>(null)
    val infoError: StateFlow<String?> = _infoError.asStateFlow()

    private val _relations = MutableStateFlow(TvSectionState<List<TvRelatedAnime>>())
    val relations: StateFlow<TvSectionState<List<TvRelatedAnime>>> = _relations.asStateFlow()

    private val _recommendations = MutableStateFlow(TvSectionState<List<TvRelatedAnime>>())
    val recommendations: StateFlow<TvSectionState<List<TvRelatedAnime>>> = _recommendations.asStateFlow()

    private val _homeHero = MutableStateFlow(TvSectionState<HomeHero>())
    val homeHero: StateFlow<TvSectionState<HomeHero>> = _homeHero.asStateFlow()

    private val _popularAnime = MutableStateFlow(TvSectionState<List<TvAnime>>())
    val popularAnime: StateFlow<TvSectionState<List<TvAnime>>> = _popularAnime.asStateFlow()

    private val _topRatedAnime = MutableStateFlow(TvSectionState<List<TvAnime>>())
    val topRatedAnime: StateFlow<TvSectionState<List<TvAnime>>> = _topRatedAnime.asStateFlow()

    private val _airingEntries = MutableStateFlow(TvSectionState<List<TvAiringEntry>>())
    val airingEntries: StateFlow<TvSectionState<List<TvAiringEntry>>> = _airingEntries.asStateFlow()

    private val _continueWatching = MutableStateFlow(TvSectionState<List<TvContinueEntry>>())
    val continueWatching: StateFlow<TvSectionState<List<TvContinueEntry>>> = _continueWatching.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(storage.isLoggedIn)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _username = MutableStateFlow(storage.user?.name.orEmpty())
    val username: StateFlow<String> = _username.asStateFlow()

    private val _twoFactorEnabled = MutableStateFlow(false)
    val twoFactorEnabled: StateFlow<Boolean> = _twoFactorEnabled.asStateFlow()

    private val _recentSearches = MutableStateFlow(storage.getRecentSearches())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private var loginUsername = ""
    private var allBookmarks: List<TvBookmark> = emptyList()
    private var bookmarksRequestId = 0
    private var skipRequestId = 0
    private var skipTimesRetryCount = 0
    private var watchRequestId = 0
    private var nextEpisodeRequestId = 0
    private var prefetchRequestId = 0
    private var activeWatchHoster: String? = null
    private var pendingPreparedWatch: PreparedWatchStart? = null
    private var prefetchedEpisodesEntryId: String? = null
    private var prefetchedEpisodes: List<TvEpisode>? = null
    private var episodePrefetchStartedEntryId: String? = null

    init {
        if (storage.isLoggedIn) loadBookmarks()
    }

    // region Search

    fun search(query: String) {
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            _error.value = null
            return
        }

        searchPage = 0
        activeSearchQuery = query.trim()
        canLoadMore = true
        storage.addRecentSearch(activeSearchQuery)
        _recentSearches.value = storage.getRecentSearches()

        _isLoading.value = true
        _error.value = null
        disposables.add(
            repository.search(activeSearchQuery, searchPage)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .doFinally { _isLoading.value = false }
                .subscribe(
                    {
                        knownAnime.putAll(it.associateBy { anime -> anime.id })
                        _searchResults.value = it.distinctBy { anime -> anime.id }
                        canLoadMore = it.size == TvRepository.PAGE_SIZE
                    },
                    { _error.value = it.message ?: context.tvString(R.string.tv_error_search) }
                )
        )
    }

    fun clearRecentSearches() {
        storage.clearRecentSearches()
        _recentSearches.value = emptyList()
    }

    fun loadNextSearchPage() {
        if (_isLoading.value || _isLoadingMore.value || activeSearchQuery.isBlank() || !canLoadMore) return

        val nextPage = searchPage + 1
        val requestQuery = activeSearchQuery
        _isLoadingMore.value = true
        disposables.add(
            repository.search(requestQuery, nextPage)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .doFinally { _isLoadingMore.value = false }
                .subscribe(
                    {
                        if (requestQuery != activeSearchQuery) {
                            canLoadMore = false
                            return@subscribe
                        }
                        searchPage = nextPage
                        knownAnime.putAll(it.associateBy { anime -> anime.id })
                        _searchResults.value = (_searchResults.value + it).distinctBy { anime -> anime.id }
                        canLoadMore = it.size == TvRepository.PAGE_SIZE
                    },
                    { canLoadMore = false }
                )
        )
    }

    // endregion

    // region Home

    fun loadHome(force: Boolean = false) {
        if (force) {
            heroEntryId = null
            _homeHero.update { it.copy(isLoading = true, error = null) }
        }

        loadAiring(force)
        loadPopularAnime(force)
        loadTopRatedAnime(force)
        loadContinueWatching(force)
        loadBookmarks()
    }

    fun loadAiring(force: Boolean = false) {
        if (_airingEntries.value.isLoading) return
        if (_airingEntries.value.isLoaded && !force) return

        _airingEntries.update { it.copy(isLoading = true, error = null) }
        disposables.add(
            repository.airing()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { entries ->
                        knownAnime.putAll(
                            entries.associate { entry ->
                                entry.entryId to TvAnime(
                                    entry.entryId,
                                    entry.title,
                                    0,
                                    entry.rating,
                                    entry.coverUrl,
                                    genres = entry.genres
                                )
                            }
                        )
                        _airingEntries.value = TvSectionState(isLoaded = true, data = entries)
                        refreshHeroCandidate()
                    },
                    { error ->
                        _airingEntries.update {
                            it.copy(
                                isLoading = false,
                                error = error.message ?: context.tvString(R.string.tv_error_airing_load)
                            )
                        }
                        refreshHeroCandidate()
                    }
                )
        )
    }

    fun loadPopularAnime(force: Boolean = false) {
        if (_popularAnime.value.isLoading) return
        if (_popularAnime.value.isLoaded && !force) return

        _popularAnime.update { it.copy(isLoading = true, error = null) }
        disposables.add(
            repository.popularAnime()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { anime ->
                        knownAnime.putAll(anime.associateBy { it.id })
                        _popularAnime.value = TvSectionState(isLoaded = true, data = anime)
                    },
                    { error ->
                        _popularAnime.update {
                            it.copy(
                                isLoading = false,
                                error = error.message ?: context.tvString(R.string.tv_error_popular_load)
                            )
                        }
                    }
                )
        )
    }

    fun loadTopRatedAnime(force: Boolean = false) {
        if (_topRatedAnime.value.isLoading) return
        if (_topRatedAnime.value.isLoaded && !force) return

        _topRatedAnime.update { it.copy(isLoading = true, error = null) }
        disposables.add(
            repository.topRatedAnime()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { anime ->
                        knownAnime.putAll(anime.associateBy { it.id })
                        _topRatedAnime.value = TvSectionState(isLoaded = true, data = anime)
                        refreshHeroCandidate()
                    },
                    { error ->
                        _topRatedAnime.update {
                            it.copy(
                                isLoading = false,
                                error = error.message ?: context.tvString(R.string.tv_error_top_rated_load)
                            )
                        }
                        refreshHeroCandidate()
                    }
                )
        )
    }

    fun loadContinueWatching(force: Boolean = false) {
        when {
            !storage.isLoggedIn -> {
                historyCache = emptyList()
                applyContinueWatching(emptyList(), _continueWatching.value.error)
            }
            !force && _continueWatching.value.isLoaded -> {
                applyContinueWatching(historyCache.orEmpty(), _continueWatching.value.error)
            }
            _continueWatching.value.isLoading -> Unit
            else -> {
                _continueWatching.update { it.copy(isLoading = true, error = null) }
                disposables.add(
                    repository.history()
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(
                            { history ->
                                historyCache = history
                                applyContinueWatching(history, null)
                            },
                            { error ->
                                val cached = historyCache.orEmpty()
                                applyContinueWatching(
                                    cached,
                                    if (cached.isEmpty() && storage.getLocalWatchProgress().isEmpty()) {
                                        error.message ?: context.tvString(R.string.tv_error_history_load)
                                    } else {
                                        null
                                    }
                                )
                            }
                        )
                )
            }
        }
    }

    private fun applyContinueWatching(history: List<TvContinueEntry>, error: String?) {
        val local = storage.getLocalWatchProgress()
            .map { progress -> progress.toTvContinueEntry(ProxerUrls.entryImage(progress.entryId).toString()) }

        val episodeAmounts = (local + history)
            .map { it.entryId }
            .plus(allBookmarks.map { it.entryId })
            .distinct()
            .mapNotNull { entryId ->
                val total = knownAnime[entryId]?.episodeAmount?.takeIf { it > 0 }
                    ?: storage.getEpisodeAmount(entryId)?.takeIf { it > 0 }
                    ?: return@mapNotNull null
                entryId to total
            }
            .toMap()

        val continueBookmarks = allBookmarks.map { bookmark ->
            ContinueBookmark(
                entryId = bookmark.entryId,
                title = bookmark.title,
                coverUrl = bookmark.coverUrl,
                episode = bookmark.episode,
                language = bookmark.language.toAnimeLanguage(),
                isAvailable = bookmark.isAvailable
            )
        }

        val merged = buildContinueWatching(
            local = local,
            history = history,
            bookmarks = continueBookmarks,
            completedEntries = storage.getCompletedEntries(),
            completedEpisodes = storage.getCompletedEpisodes(),
            episodeAmounts = episodeAmounts
        )

        _continueWatching.value = TvSectionState(
            isLoaded = true,
            data = merged,
            error = error
        )

        enrichHistoryEpisodeAmounts(merged.filter { !it.isLocal })
    }

    private fun refreshContinueWatching() {
        val state = _continueWatching.value
        if (!state.isLoaded || state.isLoading) return
        applyContinueWatching(historyCache.orEmpty(), state.error)
    }

    private fun enrichHistoryEpisodeAmounts(entries: List<TvContinueEntry>) {
        val unknownIds = entries
            .map { it.entryId }
            .distinct()
            .filter { entryId ->
                storage.getEpisodeAmount(entryId) == null &&
                    knownAnime[entryId]?.episodeAmount?.let { it > 0 } != true &&
                    historyInfoRequested.add(entryId)
            }

        if (unknownIds.isEmpty()) return

        disposables.add(
            Flowable.fromIterable(unknownIds)
                .flatMap(
                    { entryId ->
                        repository.info(entryId)
                            .subscribeOn(Schedulers.io())
                            .map { entryId to it.episodeAmount }
                            .onErrorReturnItem(entryId to 0)
                            .toFlowable()
                    },
                    4
                )
                .toList()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { results ->
                        results.forEach { (entryId, episodeAmount) ->
                            storage.putEpisodeAmount(entryId, episodeAmount)
                            if (episodeAmount > 0) {
                                val existing = knownAnime[entryId]
                                val updated = existing?.copy(episodeAmount = episodeAmount) ?: TvAnime(
                                    id = entryId,
                                    title = "",
                                    episodeAmount = episodeAmount,
                                    rating = 0f,
                                    coverUrl = ProxerUrls.entryImage(entryId).toString()
                                )
                                knownAnime[entryId] = updated
                            }
                        }
                        applyContinueWatching(historyCache.orEmpty(), _continueWatching.value.error)
                    },
                    { }
                )
        )
    }

    private fun refreshHeroCandidate() {
        val airingCandidate = _airingEntries.value.data.orEmpty()
            .maxByOrNull { it.rating }
            ?.let { entry ->
                TvAnime(
                    id = entry.entryId,
                    title = entry.title,
                    episodeAmount = 0,
                    rating = entry.rating,
                    coverUrl = entry.coverUrl,
                    genres = entry.genres
                )
            }
        val candidate = airingCandidate ?: _topRatedAnime.value.data?.firstOrNull()
        if (candidate == null) {
            _homeHero.update { it.copy(isLoading = false) }
            return
        }
        val current = _homeHero.value

        if (heroEntryId == candidate.id && (current.isLoading || current.isLoaded)) return

        val existingHero = current.data?.takeIf { it.anime.id == candidate.id }

        heroEntryId = candidate.id
        _homeHero.value = TvSectionState(
            isLoading = true,
            data = existingHero ?: HomeHero(candidate, null)
        )
        disposables.add(
            repository.info(candidate.id)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { info ->
                        if (heroEntryId == candidate.id) {
                            val anime = candidate.copy(
                                title = info.title,
                                episodeAmount = info.episodeAmount,
                                rating = info.rating,
                                state = info.state,
                                genres = info.genres
                            )
                            knownAnime[anime.id] = anime
                            _homeHero.value = TvSectionState(isLoaded = true, data = HomeHero(anime, info))
                        }
                    },
                    {
                        if (heroEntryId == candidate.id) {
                            _homeHero.value = TvSectionState(
                                isLoaded = true,
                                data = existingHero ?: HomeHero(candidate, null)
                            )
                        }
                    }
                )
        )
    }

    // endregion

    // region Detail

    fun loadDetail(entryId: String, force: Boolean = false) {
        if (!force && detailEntryId == entryId) return

        detailEntryId = entryId
        _info.value = null
        _infoError.value = null
        _episodes.value = emptyList()
        _episodesError.value = null
        _relations.value = TvSectionState(isLoading = true)
        _recommendations.value = TvSectionState(isLoading = true)
        _error.value = null

        loadInfo(entryId)
        loadEpisodes(entryId)
        loadRelations(entryId)
        loadRecommendations(entryId)
    }

    private fun loadInfo(entryId: String) {
        _infoLoading.value = true
        disposables.add(
            repository.info(entryId)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { info ->
                        if (detailEntryId == entryId) {
                            _info.value = info
                            _infoLoading.value = false
                            knownAnime[entryId] = TvAnime(
                                id = entryId,
                                title = info.title,
                                episodeAmount = info.episodeAmount,
                                rating = info.rating,
                                coverUrl = ProxerUrls.entryImage(entryId).toString(),
                                state = info.state,
                                genres = info.genres
                            )
                        }
                    },
                    { error ->
                        if (detailEntryId == entryId) {
                            _infoLoading.value = false
                            _infoError.value = error.message ?: context.tvString(R.string.tv_error_info_load)
                        }
                    }
                )
        )
    }

    private fun loadEpisodes(entryId: String) {
        _episodesLoading.value = true
        disposables.add(
            repository.episodes(entryId)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { episodes ->
                        if (detailEntryId == entryId) {
                            _episodes.value = episodes
                            _episodesLoading.value = false
                        }
                    },
                    { error ->
                        if (detailEntryId == entryId) {
                            _episodesLoading.value = false
                            _episodesError.value = error.message ?: context.tvString(R.string.tv_error_episodes_load)
                        }
                    }
                )
        )
    }

    private fun loadRelations(entryId: String) {
        disposables.add(
            repository.relations(entryId)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { relations ->
                        if (detailEntryId == entryId) {
                            _relations.value = TvSectionState(isLoaded = true, data = relations)
                        }
                    },
                    { error ->
                        if (detailEntryId == entryId) {
                            _relations.value = TvSectionState(isLoaded = true, error = error.message)
                        }
                    }
                )
        )
    }

    private fun loadRecommendations(entryId: String) {
        disposables.add(
            repository.recommendations(entryId)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { recommendations ->
                        if (detailEntryId == entryId) {
                            _recommendations.value = TvSectionState(isLoaded = true, data = recommendations)
                        }
                    },
                    { error ->
                        if (detailEntryId == entryId) {
                            _recommendations.value = TvSectionState(isLoaded = true, error = error.message)
                        }
                    }
                )
        )
    }

    // endregion

    // region Bookmarks and account

    fun rememberAnime(anime: TvAnime) {
        knownAnime[anime.id] = anime
    }

    fun rememberBookmark(bookmark: TvBookmark) {
        if (knownAnime[bookmark.entryId] == null) {
            knownAnime[bookmark.entryId] = TvAnime(
                bookmark.entryId,
                bookmark.title,
                0,
                0f,
                bookmark.coverUrl
            )
        }
    }

    fun animeFor(id: String): TvAnime? = knownAnime[id]

    fun loadBookmarks() {
        if (!storage.isLoggedIn) {
            allBookmarks = emptyList()
            _bookmarks.value = emptyList()
            _bookmarksLoading.value = false
            return
        }

        val requestId = ++bookmarksRequestId
        _bookmarksLoading.value = true
        _bookmarksError.value = null
        disposables.add(
            repository.bookmarks(0)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .doFinally {
                    if (requestId == bookmarksRequestId) {
                        _bookmarksLoading.value = false
                    }
                }
                .subscribe(
                    { bookmarks ->
                        if (requestId == bookmarksRequestId) {
                            allBookmarks = bookmarks
                            bookmarks.forEach { bookmark ->
                                if (knownAnime[bookmark.entryId] == null) {
                                    knownAnime[bookmark.entryId] = TvAnime(
                                        bookmark.entryId,
                                        bookmark.title,
                                        0,
                                        0f,
                                        bookmark.coverUrl
                                    )
                                }
                            }
                            _bookmarks.value = bookmarks.filter { it.isAvailable }
                            refreshContinueWatching()
                        }
                    },
                    { error ->
                        if (requestId == bookmarksRequestId) {
                            _bookmarksError.value = error.message ?: context.tvString(R.string.tv_error_watchlist_load)
                        }
                    }
                )
        )
    }

    private fun isLastEpisode(entryId: String, episode: Int): Boolean {
        val total = _info.value?.episodeAmount?.takeIf { it > 0 && detailEntryId == entryId }
            ?: _episodes.value.maxOfOrNull { it.number }?.takeIf { detailEntryId == entryId && it > 0 }
            ?: knownAnime[entryId]?.episodeAmount?.takeIf { it > 0 }
            ?: storage.getEpisodeAmount(entryId)?.takeIf { it > 0 }
            ?: return false
        return episode >= total
    }

    fun handleEpisodeCompleted(entryId: String, episode: Int, language: AnimeLanguage) {
        advanceBookmarkIfNeeded(entryId, episode + 1, language)
        storage.addCompletedEpisode(entryId, episode)

        val lastEpisode = isLastEpisode(entryId, episode)
        if (lastEpisode) {
            storage.removeLocalWatchProgressForEntry(entryId)
            storage.addCompletedEntry(entryId)
        } else {
            storage.removeLocalWatchProgressUpTo(entryId, episode)
        }
        applyContinueWatching(historyCache.orEmpty(), _continueWatching.value.error)

        if (lastEpisode && pendingFinish.add(entryId)) {
            disposables.add(
                repository.markAsFinished(entryId)
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(
                        { pendingFinish.remove(entryId) },
                        { pendingFinish.remove(entryId) }
                    )
            )
        }
    }

    fun advanceBookmarkIfNeeded(entryId: String, episode: Int, language: AnimeLanguage) {
        val bookmark = allBookmarks.firstOrNull { it.entryId == entryId } ?: return
        if (episode <= bookmark.episode || pendingBookmarkAdvances[entryId] ?: 0 >= episode) return

        val mediaLanguage = language.toMediaLanguage()
        pendingBookmarkAdvances[entryId] = episode
        disposables.add(
            repository.setBookmark(entryId, episode, mediaLanguage)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { _ ->
                        pendingBookmarkAdvances.remove(entryId)
                        loadBookmarks()
                    },
                    { pendingBookmarkAdvances.remove(entryId) }
                )
        )
    }

    fun addBookmark(entryId: String, episode: Int, language: AnimeLanguage) {
        if (!storage.isLoggedIn) return

        _bookmarksError.value = null
        disposables.add(
            repository.setBookmark(entryId, episode, language.toMediaLanguage())
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { loadBookmarks() },
                    { _bookmarksError.value = it.message ?: context.tvString(R.string.tv_error_watchlist_save) }
                )
        )
    }

    fun clearBookmarksError() {
        _bookmarksError.value = null
    }

    fun deleteBookmark(bookmark: TvBookmark) {
        disposables.add(
            repository.deleteBookmark(bookmark.id)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    {
                        allBookmarks = allBookmarks.filterNot { it.id == bookmark.id }
                        _bookmarks.value = _bookmarks.value.filterNot { it.id == bookmark.id }
                        refreshContinueWatching()
                    },
                    { _bookmarksError.value = it.message ?: context.tvString(R.string.tv_error_watchlist_delete) }
                )
        )
    }

    // endregion

    // region Playback

    fun startWatch(entryId: String, episode: Int, language: AnimeLanguage) {
        nextEpisodeRequestId++
        prefetchRequestId++
        _nextEpisodeEnd.value = NextEpisodeEndState.Idle
        _skipTimes.value = emptyList()
        prefetchedEpisodesEntryId = null
        prefetchedEpisodes = null
        episodePrefetchStartedEntryId = null
        watchRequestId++

        val prepared = pendingPreparedWatch?.takeIf { it.matches(entryId, episode, language) }
        pendingPreparedWatch = null

        if (prepared != null) {
            activeWatchHoster = prepared.hosterName
            _watchPlayback.value = WatchPlaybackState(
                entryId = entryId,
                episode = episode,
                language = language,
                isLoading = false,
                sources = prepared.sources,
                resolution = prepared.resolution,
                error = prepared.error
            )
        } else {
            loadSources(entryId, episode, language)
        }
    }

    fun loadSources(entryId: String, episode: Int, language: AnimeLanguage) {
        val requestId = ++watchRequestId
        activeWatchHoster = null
        _watchPlayback.value = WatchPlaybackState(
            entryId = entryId,
            episode = episode,
            language = language,
            isLoading = true
        )
        disposables.add(
            repository.streams(entryId, episode, language)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { sources ->
                        if (requestId == watchRequestId) {
                            _watchPlayback.update { state ->
                                if (state.matches(entryId, episode, language)) {
                                    state.copy(isLoading = false, sources = sources, error = null)
                                } else {
                                    state
                                }
                            }
                        }
                    },
                    { error ->
                        if (requestId == watchRequestId) {
                            _watchPlayback.update { state ->
                                if (state.matches(entryId, episode, language)) {
                                    state.copy(
                                        isLoading = false,
                                        sources = emptyList(),
                                        error = error.message ?: context.tvString(R.string.tv_error_no_sources)
                                    )
                                } else {
                                    state
                                }
                            }
                        }
                    }
                )
        )
    }

    fun clearResolution() {
        watchRequestId++
        _watchPlayback.update { state ->
            if (state.entryId != null) {
                state.copy(resolution = null, error = null, isLoading = false)
            } else {
                state
            }
        }
    }

    fun resolve(source: TvSource) {
        val playback = _watchPlayback.value
        val entryId = playback.entryId ?: return
        val episode = playback.episode
        val language = playback.language ?: return
        val requestId = ++watchRequestId

        _watchPlayback.update { state ->
            if (state.matches(entryId, episode, language)) {
                state.copy(isLoading = true, error = null, resolution = null)
            } else {
                state
            }
        }
        disposables.add(
            repository.resolve(source)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { resolution ->
                        if (requestId == watchRequestId &&
                            _watchPlayback.value.matches(entryId, episode, language)
                        ) {
                            activeWatchHoster = source.hosterName
                            _watchPlayback.update { state ->
                                if (state.matches(entryId, episode, language)) {
                                    state.copy(isLoading = false, resolution = resolution, error = null)
                                } else {
                                    state
                                }
                            }
                        }
                    },
                    { error ->
                        if (requestId == watchRequestId) {
                            _watchPlayback.update { state ->
                                if (state.matches(entryId, episode, language)) {
                                    state.copy(
                                        isLoading = false,
                                        error = error.message ?: context.tvString(R.string.tv_error_source_open)
                                    )
                                } else {
                                    state
                                }
                            }
                        }
                    }
                )
        )
    }

    fun prepareNextEpisode(entryId: String, currentEpisode: Int, language: AnimeLanguage) {
        val requestId = ++nextEpisodeRequestId
        val hosterName = activeWatchHoster
        _nextEpisodeEnd.value = NextEpisodeEndState.Preparing

        val cachedEpisodes = prefetchedEpisodes.takeIf { prefetchedEpisodesEntryId == entryId }
        prefetchedEpisodesEntryId = null
        prefetchedEpisodes = null

        if (cachedEpisodes != null) {
            handleNextEpisodeList(requestId, entryId, cachedEpisodes, currentEpisode, language, hosterName)
            return
        }

        disposables.add(
            repository.episodes(entryId)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { episodes ->
                        handleNextEpisodeList(requestId, entryId, episodes, currentEpisode, language, hosterName)
                    },
                    {
                        if (requestId == nextEpisodeRequestId) {
                            _nextEpisodeEnd.value = NextEpisodeEndState.LookupFailed
                        }
                    }
                )
        )
    }

    private fun handleNextEpisodeList(
        requestId: Int,
        entryId: String,
        episodes: List<TvEpisode>,
        currentEpisode: Int,
        language: AnimeLanguage,
        hosterName: String?
    ) {
        if (requestId != nextEpisodeRequestId) return

        val nextEpisode = nextAvailableEpisode(episodes, currentEpisode)
        when {
            nextEpisode == null -> {
                _nextEpisodeEnd.value = NextEpisodeEndState.LastEpisode
            }
            !nextEpisode.offersLanguage(language) -> {
                _nextEpisodeEnd.value = NextEpisodeEndState.LanguageUnavailable(nextEpisode.number, language)
            }
            else -> {
                prepareNextEpisodeSources(
                    requestId = requestId,
                    entryId = entryId,
                    nextEpisode = nextEpisode.number,
                    language = language,
                    hosterName = hosterName
                )
            }
        }
    }

    private fun prefetchNextEpisodeEpisodes(entryId: String) {
        if (prefetchedEpisodesEntryId == entryId || episodePrefetchStartedEntryId == entryId) return
        val requestId = prefetchRequestId
        episodePrefetchStartedEntryId = entryId
        disposables.add(
            repository.episodes(entryId)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { episodes ->
                        if (requestId == prefetchRequestId && _watchPlayback.value.entryId == entryId) {
                            prefetchedEpisodesEntryId = entryId
                            prefetchedEpisodes = episodes
                        }
                    },
                    { }
                )
        )
    }

    private fun prepareNextEpisodeSources(
        requestId: Int,
        entryId: String,
        nextEpisode: Int,
        language: AnimeLanguage,
        hosterName: String?
    ) {
        disposables.add(
            repository.streams(entryId, nextEpisode, language)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { sources ->
                        if (requestId != nextEpisodeRequestId) return@subscribe

                        val reusableSource = findReusableSource(sources, hosterName)
                        when {
                            sources.isEmpty() -> {
                                _nextEpisodeEnd.value = NextEpisodeEndState.OpenSourceSelection(
                                    PreparedNextEpisode.SourceChoice(nextEpisode, language, sources)
                                )
                            }
                            reusableSource != null -> {
                                resolveNextEpisodeSource(
                                    requestId = requestId,
                                    entryId = entryId,
                                    nextEpisode = nextEpisode,
                                    language = language,
                                    sources = sources,
                                    source = reusableSource
                                )
                            }
                            else -> {
                                _nextEpisodeEnd.value = NextEpisodeEndState.Countdown(
                                    PreparedNextEpisode.SourceChoice(nextEpisode, language, sources)
                                )
                            }
                        }
                    },
                    { error ->
                        if (requestId == nextEpisodeRequestId) {
                            _nextEpisodeEnd.value = NextEpisodeEndState.OpenSourceSelection(
                                PreparedNextEpisode.SourceChoice(
                                    episode = nextEpisode,
                                    language = language,
                                    sources = emptyList(),
                                    error = error.message ?: context.tvString(R.string.tv_error_no_sources)
                                )
                            )
                        }
                    }
                )
        )
    }

    private fun resolveNextEpisodeSource(
        requestId: Int,
        entryId: String,
        nextEpisode: Int,
        language: AnimeLanguage,
        sources: List<TvSource>,
        source: TvSource
    ) {
        disposables.add(
            repository.resolve(source)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { resolution ->
                        if (requestId != nextEpisodeRequestId) return@subscribe

                        if (resolution is StreamResolutionResult.Video) {
                            _nextEpisodeEnd.value = NextEpisodeEndState.Countdown(
                                PreparedNextEpisode.Video(
                                    episode = nextEpisode,
                                    language = language,
                                    sources = sources,
                                    hosterName = source.hosterName,
                                    resolution = resolution
                                )
                            )
                        } else {
                            _nextEpisodeEnd.value = NextEpisodeEndState.OpenSourceSelection(
                                PreparedNextEpisode.SourceChoice(nextEpisode, language, sources)
                            )
                        }
                    },
                    { error ->
                        if (requestId == nextEpisodeRequestId) {
                            _nextEpisodeEnd.value = NextEpisodeEndState.OpenSourceSelection(
                                PreparedNextEpisode.SourceChoice(
                                    episode = nextEpisode,
                                    language = language,
                                    sources = sources,
                                    error = error.message ?: context.tvString(R.string.tv_error_source_open)
                                )
                            )
                        }
                    }
                )
        )
    }

    fun consumeNextEpisodePreparation(): PreparedNextEpisode? {
        val prepared = when (val state = _nextEpisodeEnd.value) {
            is NextEpisodeEndState.Countdown -> state.prepared
            is NextEpisodeEndState.OpenSourceSelection -> state.prepared
            else -> return null
        }
        val entryId = _watchPlayback.value.entryId ?: return null

        nextEpisodeRequestId++
        _nextEpisodeEnd.value = NextEpisodeEndState.Idle
        pendingPreparedWatch = when (prepared) {
            is PreparedNextEpisode.Video -> PreparedWatchStart(
                entryId = entryId,
                episode = prepared.episode,
                language = prepared.language,
                sources = prepared.sources,
                resolution = prepared.resolution,
                error = null,
                hosterName = prepared.hosterName
            )
            is PreparedNextEpisode.SourceChoice -> PreparedWatchStart(
                entryId = entryId,
                episode = prepared.episode,
                language = prepared.language,
                sources = prepared.sources,
                resolution = null,
                error = prepared.error,
                hosterName = null
            )
        }
        return prepared
    }

    fun cancelNextEpisodePreparation() {
        nextEpisodeRequestId++
        _nextEpisodeEnd.value = NextEpisodeEndState.Idle
        pendingPreparedWatch = null
    }

    fun recordPlaybackProgress(
        entryId: String,
        episode: Int,
        language: AnimeLanguage,
        positionMs: Long,
        durationMs: Long
    ) {
        if (positionMs <= 0L || durationMs <= 0L) return
        if (positionMs >= durationMs * 0.9) {
            if (_watchPlayback.value.matches(entryId, episode, language)) {
                prefetchNextEpisodeEpisodes(entryId)
            }
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastProgressWrite < PROGRESS_WRITE_INTERVAL_MS) return
        lastProgressWrite = now

        val title = _info.value?.takeIf { detailEntryId == entryId }?.title
            ?: knownAnime[entryId]?.title
            ?: "Anime"

        storage.removeCompletedEntry(entryId)
        storage.removeCompletedEpisode(entryId, episode)
        storage.putLocalWatchProgress(
            LocalWatchProgress(
                entryId = entryId,
                title = title,
                episode = episode,
                language = language.name,
                positionMs = positionMs,
                durationMs = durationMs,
                updatedAt = now
            )
        )
        applyContinueWatching(historyCache.orEmpty(), _continueWatching.value.error)
    }

    // endregion

    // region Skip times

    fun loadSkipTimes(entryId: String, episode: Int, episodeLengthSeconds: Int) {
        skipRequestId++
        skipTimesRetryCount = 0
        _skipTimes.value = emptyList()
        requestSkipTimes(entryId, episode, episodeLengthSeconds, skipRequestId)
    }

    private fun requestSkipTimes(entryId: String, episode: Int, episodeLengthSeconds: Int, requestId: Int) {
        disposables.add(
            repository.resolveAniSkipMapping(entryId)
                .flatMap { mapping -> repository.skipTimes(mapping, episode, episodeLengthSeconds).toMaybe() }
                .toSingle(emptyList())
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    { result ->
                        if (requestId == skipRequestId) {
                            if (result.isNotEmpty()) {
                                skipTimesRetryCount = 0
                                _skipTimes.value = result
                                Log.d(
                                    SKIP_TIMES_TAG,
                                    "skip times: ${result.size} entries for entry $entryId ep $episode"
                                )
                            } else {
                                _skipTimes.value = emptyList()
                                Log.d(
                                    SKIP_TIMES_TAG,
                                    "skip times: empty (no data) for entry $entryId ep $episode"
                                )
                            }
                        }
                    },
                    { error ->
                        if (requestId == skipRequestId) {
                            if (error.isTransient()) {
                                Log.d(
                                    SKIP_TIMES_TAG,
                                    "skip times: transient failure, retrying (entry $entryId ep $episode)",
                                    error
                                )
                                retrySkipTimes(entryId, episode, episodeLengthSeconds, requestId)
                            } else {
                                _skipTimes.value = emptyList()
                                Log.e(
                                    SKIP_TIMES_TAG,
                                    "skip times: terminal failure (entry $entryId ep $episode)",
                                    error
                                )
                            }
                        }
                    }
                )
        )
    }

    private fun retrySkipTimes(entryId: String, episode: Int, episodeLengthSeconds: Int, requestId: Int) {
        if (skipTimesRetryCount < MAX_SKIP_TIMES_RETRIES) {
            skipTimesRetryCount++
            disposables.add(
                Completable.timer(SKIP_TIMES_RETRY_DELAY_SECONDS, TimeUnit.SECONDS)
                    .subscribeOn(Schedulers.computation())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe { requestSkipTimes(entryId, episode, episodeLengthSeconds, requestId) }
            )
        } else {
            _skipTimes.value = emptyList()
        }
    }

    private fun Throwable.isTransient(): Boolean = when (this) {
        is IOException -> true
        is ProxerException -> when (errorType) {
            ProxerException.ErrorType.IO,
            ProxerException.ErrorType.TIMEOUT,
            ProxerException.ErrorType.SERVER -> true
            else -> false
        }
        else -> false
    }

    // endregion

    // region Login

    fun login(username: String, password: String, secretKey: String, onSuccess: () -> Unit) {
        if (username.isBlank() || password.isBlank()) {
            _error.value = context.tvString(R.string.tv_error_login_credentials)
            return
        }

        val normalizedUsername = username.trim()
        if (normalizedUsername != loginUsername) {
            _twoFactorEnabled.value = false
        }
        loginUsername = normalizedUsername
        _isLoading.value = true
        _error.value = null
        disposables.add(
            api.user.login(normalizedUsername, password)
                .secretKey(secretKey.trim().ifBlank { null })
                .buildSingle()
                .doOnSuccess { storage.temporaryToken = it.loginToken }
                .flatMap { user -> api.ucp.settings().buildSingle().map { settings -> user to settings } }
                .doOnSuccess { (user, settings) ->
                    storage.user = LocalUser(user.loginToken, user.id, normalizedUsername, user.image)
                    storage.profileSettings = settings.toLocalSettings()
                }
                .doFinally { storage.temporaryToken = null }
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .doFinally { _isLoading.value = false }
                .subscribe(
                    {
                        _isLoggedIn.value = true
                        _username.value = normalizedUsername
                        _bookmarksError.value = null
                        loadBookmarks()
                        loadContinueWatching(force = true)
                        onSuccess()
                    },
                    {
                        if (it is ProxerException && it.serverErrorType == ServerErrorType.USER_2FA_SECRET_REQUIRED) {
                            _twoFactorEnabled.value = true
                            _error.value = context.tvString(R.string.tv_error_login_2fa)
                        } else {
                            _error.value = it.message ?: context.tvString(R.string.tv_error_login_failed)
                        }
                    }
                )
        )
    }

    fun logout() {
        storage.user = null
        storage.reset()
        _isLoggedIn.value = false
        _username.value = ""
        allBookmarks = emptyList()
        _bookmarks.value = emptyList()
        _bookmarksError.value = null
        historyCache = emptyList()
        _continueWatching.value = TvSectionState(isLoaded = true, data = emptyList())
    }

    // endregion

    override fun onCleared() {
        skipRequestId++
        nextEpisodeRequestId++
        disposables.clear()
        super.onCleared()
    }
}
