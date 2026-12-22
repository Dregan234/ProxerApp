@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import me.proxer.app.R
import me.proxer.app.util.extension.toAnimeLanguage
import me.proxer.library.enums.AnimeLanguage
import me.proxer.library.enums.MediaLanguage
import me.proxer.library.util.ProxerUrls
import me.proxer.tv.TvAnime
import me.proxer.tv.TvEpisode
import me.proxer.tv.TvInfo
import me.proxer.tv.TvRelatedAnime
import me.proxer.tv.TvSectionState
import me.proxer.tv.TvViewModel
import me.proxer.tv.tvQuantityString
import me.proxer.tv.tvString
import me.proxer.tv.ui.RecompositionDebug
import me.proxer.tv.ui.components.TvCardShape
import me.proxer.tv.ui.components.TvChoiceDialog
import me.proxer.tv.ui.components.TvEmptyState
import me.proxer.tv.ui.components.TvEpisodeGridSkeleton
import me.proxer.tv.ui.components.TvErrorState
import me.proxer.tv.ui.components.TvFocusableContainer
import me.proxer.tv.ui.components.TvMessageDialog
import me.proxer.tv.ui.components.TvOutlinedButton
import me.proxer.tv.ui.components.TvPosterCard
import me.proxer.tv.ui.components.TvPrimaryButton
import me.proxer.tv.ui.components.TvSectionHeader
import me.proxer.tv.ui.components.TvSkeletonBox
import me.proxer.tv.ui.components.TvSkeletonPosterCard
import me.proxer.tv.ui.components.rememberShimmerBrush
import me.proxer.tv.ui.label
import me.proxer.tv.ui.ratingLabel
import me.proxer.tv.ui.theme.ProxerSurfaceElevated
import me.proxer.tv.ui.theme.TvDimens

private const val PRIMARY_ACTION_KEY = "primary_action"
private const val WATCHLIST_ACTION_KEY = "watchlist_action"
private const val TAB_INFO_KEY = "tab_info"
private const val TAB_EPISODES_KEY = "tab_episodes"
private const val EPISODE_PREFIX = "episode:"
private const val RELATION_PREFIX = "relation:"
private const val RECOMMENDATION_PREFIX = "recommendation:"
private const val DETAIL_HERO_HEIGHT = 300
private const val DETAIL_HERO_POSTER_WIDTH = 144
private const val EPISODE_COLUMNS = 6

@Composable
fun DetailScreen(
    entryId: String,
    focusEpisode: Int?,
    viewModel: TvViewModel,
    onEpisodeSelected: (Int, AnimeLanguage) -> Unit,
    onRelatedSelected: (String) -> Unit
) {
    val info by viewModel.info.collectAsState()
    val infoLoading by viewModel.infoLoading.collectAsState()
    val infoError by viewModel.infoError.collectAsState()
    val episodes by viewModel.episodes.collectAsState()
    val episodesLoading by viewModel.episodesLoading.collectAsState()
    val episodesError by viewModel.episodesError.collectAsState()
    val relations by viewModel.relations.collectAsState()
    val recommendations by viewModel.recommendations.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val loggedIn by viewModel.isLoggedIn.collectAsState()
    val bookmarksError by viewModel.bookmarksError.collectAsState()

    RecompositionDebug.track("Detail")
    val context = LocalContext.current
    val loginRequiredMessage = stringResource(R.string.tv_detail_login_required)

    var tab by rememberSaveable(entryId, focusEpisode) { mutableIntStateOf(if (focusEpisode != null) 1 else 0) }
    var languageChooser by remember { mutableStateOf<TvEpisode?>(null) }
    var dialogMessage by remember { mutableStateOf<String?>(null) }
    var watchlistPending by remember { mutableStateOf(false) }
    var requestedEpisodeFocus by rememberSaveable(entryId, focusEpisode) {
        mutableStateOf(focusEpisode)
    }

    val focusRequesters = remember(entryId) { mutableMapOf<String, FocusRequester>() }
    var focusedKey by rememberSaveable(entryId) { mutableStateOf<String?>(null) }
    var pendingFocusKey by remember(entryId) { mutableStateOf<String?>(null) }
    var initialFocusPlanned by remember(entryId) { mutableStateOf(false) }

    val episodeGridState = rememberLazyGridState()
    val infoListState = rememberLazyListState()

    LaunchedEffect(entryId) {
        viewModel.loadDetail(entryId)
    }

    val safeInfo = info
    val knownAnime = viewModel.animeFor(entryId)
    val coverUrl = ProxerUrls.entryImage(entryId).toString()
    val anime = safeInfo?.let {
        TvAnime(entryId, it.title, it.episodeAmount, it.rating, coverUrl, it.state, it.genres)
    } ?: knownAnime ?: TvAnime(entryId, "Anime", 0, 0f, coverUrl)

    val localProgressEntries = remember(entryId, bookmarks, info, episodes) {
        viewModel.storage.getLocalWatchProgress().filter { it.entryId == entryId }
    }
    val localProgress = localProgressEntries.maxByOrNull { it.updatedAt }
    val localLanguage = localProgress?.let { runCatching { AnimeLanguage.valueOf(it.language) }.getOrNull() }
    val localProgressByEpisode = localProgressEntries
        .groupBy { it.episode }
        .mapValues { (_, entries) -> entries.maxByOrNull { it.updatedAt }?.fraction }
    val bookmark = bookmarks.firstOrNull { it.entryId == entryId }

    val infoTabRows = remember(relations.data, recommendations.data) {
        buildList {
            add("synopsis")
            add("metadata")
            if (!relations.data.isNullOrEmpty()) add("relations")
            if (!recommendations.data.isNullOrEmpty()) add("recommendations")
        }
    }
    val episodeItems = remember(episodes, anime.episodeAmount, episodesLoading, episodesError) {
        episodes.ifEmpty {
            if (!episodesLoading && episodesError == null && anime.episodeAmount > 0) {
                (1..anime.episodeAmount).map { number -> TvEpisode(number, emptyList()) }
            } else {
                emptyList()
            }
        }
    }
    val fallbackLanguages = remember(safeInfo, episodes) {
        safeInfo?.languages?.map { it.toAnimeLanguage() }?.distinct().orEmpty()
    }

    LaunchedEffect(bookmark?.id, bookmark?.episode) {
        watchlistPending = false
    }

    LaunchedEffect(bookmarksError, watchlistPending) {
        val message = bookmarksError
        if (message != null && watchlistPending) {
            watchlistPending = false
            dialogMessage = message
            viewModel.clearBookmarksError()
        }
    }

    fun defaultFocusKey(): String? = when {
        focusEpisode != null -> "$EPISODE_PREFIX$focusEpisode"
        else -> PRIMARY_ACTION_KEY
    }

    LaunchedEffect(safeInfo != null, episodeItems.isNotEmpty(), infoTabRows) {
        if (initialFocusPlanned) return@LaunchedEffect
        if (safeInfo == null && episodeItems.isEmpty()) return@LaunchedEffect

        val saved = focusedKey
        val target = when {
            saved != null && saved.startsWith(EPISODE_PREFIX) && episodeItems.isNotEmpty() -> {
                tab = 1
                saved
            }
            saved != null && (saved.startsWith(RELATION_PREFIX) || saved.startsWith(RECOMMENDATION_PREFIX)) -> {
                tab = 0
                saved
            }
            saved != null && saved in setOf(PRIMARY_ACTION_KEY, WATCHLIST_ACTION_KEY, TAB_INFO_KEY, TAB_EPISODES_KEY) -> saved
            focusEpisode != null -> "$EPISODE_PREFIX$focusEpisode"
            else -> defaultFocusKey()
        }

        if (target != null) {
            pendingFocusKey = target
        }
        initialFocusPlanned = true
    }

    LaunchedEffect(pendingFocusKey, tab, episodeItems.size, infoTabRows) {
        val target = pendingFocusKey ?: return@LaunchedEffect
        when {
            target.startsWith(EPISODE_PREFIX) && tab == 1 && episodeItems.isNotEmpty() -> {
                val number = target.removePrefix(EPISODE_PREFIX).toIntOrNull()
                val index = episodeItems.indexOfFirst { it.number == number }.takeIf { it >= 0 }
                    ?: episodeItems.indexOfFirst { it.number == requestedEpisodeFocus }.takeIf { it >= 0 }
                    ?: 0
                episodeGridState.scrollToItem(index)
            }
            target.startsWith(RELATION_PREFIX) && tab == 0 -> {
                val index = infoTabRows.indexOf("relations")
                if (index >= 0) infoListState.scrollToItem(index)
            }
            target.startsWith(RECOMMENDATION_PREFIX) && tab == 0 -> {
                val index = infoTabRows.indexOf("recommendations")
                if (index >= 0) infoListState.scrollToItem(index)
            }
        }
    }

    LaunchedEffect(episodeItems, requestedEpisodeFocus, tab) {
        if (tab == 1 && requestedEpisodeFocus != null && episodeItems.isNotEmpty()) {
            val target = requestedEpisodeFocus!!
            val index = episodeItems.indexOfFirst { it.number == target }.takeIf { it >= 0 }
                ?: episodeItems.indexOfFirst { it.number == 1 }.takeIf { it >= 0 }
                ?: 0
            val targetNumber = episodeItems[index].number
            episodeGridState.scrollToItem(index)
            pendingFocusKey = "$EPISODE_PREFIX$targetNumber"
            requestedEpisodeFocus = null
        }
    }

    fun handlePrimaryAction() {
        when {
            localProgress != null && localLanguage != null -> {
                onEpisodeSelected(localProgress.episode, localLanguage)
            }
            bookmark != null -> {
                onEpisodeSelected(bookmark.episode, bookmark.language.toAnimeLanguage())
            }
            else -> {
                tab = 1
                requestedEpisodeFocus = focusEpisode ?: episodeItems.firstOrNull()?.number ?: 1
            }
        }
    }

    fun handleWatchlistToggle() {
        if (!loggedIn) {
            dialogMessage = loginRequiredMessage
            return
        }
        viewModel.clearBookmarksError()
        watchlistPending = true
        if (bookmark != null) {
            viewModel.deleteBookmark(bookmark)
        } else {
            val targetEpisode = localProgress?.episode ?: 1
            val targetLanguage = localLanguage ?: fallbackLanguages.firstOrNull() ?: AnimeLanguage.ENGLISH_SUB
            viewModel.addBookmark(entryId, targetEpisode, targetLanguage)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DetailHero(
            anime = anime,
            info = safeInfo,
            loading = infoLoading && safeInfo == null,
            localProgress = localProgress?.let { it.episode to it.fraction },
            bookmark = bookmark?.let { it.episode to it.language },
            primaryFocusRequester = focusRequesters.getOrPut(PRIMARY_ACTION_KEY) { FocusRequester() },
            pendingFocusKey = pendingFocusKey,
            onFocusRequestHandled = { pendingFocusKey = null },
            onFocused = { focusedKey = PRIMARY_ACTION_KEY },
            onPrimaryClick = { handlePrimaryAction() },
            onWatchlistClick = { handleWatchlistToggle() }
        )

        val infoRequester = focusRequesters.getOrPut(TAB_INFO_KEY) { FocusRequester() }
        val episodesRequester = focusRequesters.getOrPut(TAB_EPISODES_KEY) { FocusRequester() }

        LaunchedEffect(pendingFocusKey, tab) {
            val target = pendingFocusKey ?: return@LaunchedEffect
            if (target == TAB_INFO_KEY && tab == 0) {
                delay(80)
                runCatching { infoRequester.requestFocus() }
                pendingFocusKey = null
            } else if (target == TAB_EPISODES_KEY && tab == 1) {
                delay(80)
                runCatching { episodesRequester.requestFocus() }
                pendingFocusKey = null
            }
        }

        TabRow(
            selectedTabIndex = tab,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = TvDimens.ScreenHorizontal, vertical = 2.dp),
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Tab(
                selected = tab == 0,
                onFocus = {},
                onClick = { tab = 0 },
                modifier = Modifier
                    .focusRequester(infoRequester)
                    .onFocusChanged { if (it.isFocused) focusedKey = TAB_INFO_KEY }
            ) {
                Text(
                    text = stringResource(R.string.tv_detail_tab_info),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (tab == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
            Tab(
                selected = tab == 1,
                onFocus = {},
                onClick = { tab = 1 },
                modifier = Modifier
                    .focusRequester(episodesRequester)
                    .onFocusChanged { if (it.isFocused) focusedKey = TAB_EPISODES_KEY }
            ) {
                Text(
                    text = if (anime.episodeAmount > 0) {
                        stringResource(R.string.tv_detail_tab_episodes, anime.episodeAmount)
                    } else {
                        stringResource(R.string.tv_detail_tab_episodes_plain)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (tab == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (tab == 0) {
                when {
                    infoLoading && safeInfo == null -> DetailInfoSkeleton()
                    infoError != null && safeInfo == null -> TvErrorState(
                        message = infoError.orEmpty(),
                        onRetry = { viewModel.loadDetail(entryId, force = true) }
                    )
                    safeInfo != null -> DetailInfoTab(
                        info = safeInfo,
                        relations = relations,
                        recommendations = recommendations,
                        listState = infoListState,
                        focusRequesters = focusRequesters,
                        pendingFocusKey = pendingFocusKey,
                        onFocusRequestHandled = { pendingFocusKey = null },
                        onFocused = { focusedKey = it },
                        onRelatedSelected = onRelatedSelected
                    )
                }
            } else {
                when {
                    episodesLoading && episodes.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = TvDimens.ScreenHorizontal, vertical = 14.dp)
                    ) {
                        TvEpisodeGridSkeleton(columns = EPISODE_COLUMNS, rows = 4, modifier = Modifier.fillMaxWidth())
                    }
                    episodesError != null && episodes.isEmpty() -> TvErrorState(
                        message = episodesError.orEmpty(),
                        onRetry = { viewModel.loadDetail(entryId, force = true) }
                    )
                    episodeItems.isEmpty() -> TvEmptyState(stringResource(R.string.tv_detail_no_episodes))
                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(EPISODE_COLUMNS),
                        state = episodeGridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 36.dp, end = 36.dp, top = 14.dp, bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(episodeItems, key = { _, episode -> episode.number }) { _, episode ->
                            val key = "$EPISODE_PREFIX${episode.number}"
                            val requester = focusRequesters.getOrPut(key) { FocusRequester() }

                            LaunchedEffect(pendingFocusKey, key) {
                                if (pendingFocusKey == key) {
                                    delay(100)
                                    runCatching { requester.requestFocus() }
                                    pendingFocusKey = null
                                }
                            }

                            EpisodeTile(
                                episode = episode,
                                partialFraction = localProgressByEpisode[episode.number],
                                bookmarkEpisode = bookmark?.episode,
                                modifier = Modifier
                                    .focusRequester(requester)
                                    .onFocusChanged { if (it.isFocused) focusedKey = key },
                                onClick = {
                                    val languages = episode.languages.ifEmpty { fallbackLanguages }
                                    when (languages.size) {
                                        0 -> onEpisodeSelected(episode.number, AnimeLanguage.ENGLISH_SUB)
                                        1 -> onEpisodeSelected(episode.number, languages.first())
                                        else -> languageChooser = episode.copy(languages = languages)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    languageChooser?.let { episode ->
        TvChoiceDialog(
            title = stringResource(R.string.tv_detail_language_for_episode, episode.number),
            options = episode.languages.map { it.label(context) },
            onSelect = { index ->
                languageChooser = null
                episode.languages.getOrNull(index)?.let { language ->
                    onEpisodeSelected(episode.number, language)
                }
            },
            onDismiss = { languageChooser = null }
        )
    }

    dialogMessage?.let { message ->
        TvMessageDialog(
            title = stringResource(R.string.tv_watchlist_title),
            message = message,
            onDismiss = { dialogMessage = null }
        )
    }
}

@Composable
private fun DetailHero(
    anime: TvAnime,
    info: TvInfo?,
    loading: Boolean,
    localProgress: Pair<Int, Float?>?,
    bookmark: Pair<Int, MediaLanguage>?,
    primaryFocusRequester: FocusRequester,
    pendingFocusKey: String?,
    onFocusRequestHandled: () -> Unit,
    onFocused: () -> Unit,
    onPrimaryClick: () -> Unit,
    onWatchlistClick: () -> Unit
) {
    val context = LocalContext.current
    val metadata = listOfNotNull(
        ratingLabel(context, anime.rating),
        info?.state?.label(context),
        info?.year?.toString(),
        info?.episodeAmount?.takeIf { it > 0 }?.let {
            context.tvQuantityString(R.plurals.tv_episode_count, it, it)
        }
    ).joinToString("  ·  ")
    val genres = (info?.genres ?: anime.genres).take(6).joinToString(" · ")
    val synonyms = info?.synonyms.orEmpty().take(2).joinToString(" / ")
    val backdropRequest = remember(anime.coverUrl) {
        ImageRequest.Builder(context)
            .data(anime.coverUrl)
            .size(96, 96)
            .build()
    }

    LaunchedEffect(pendingFocusKey, anime.id) {
        if (pendingFocusKey == PRIMARY_ACTION_KEY) {
            delay(100)
            runCatching { primaryFocusRequester.requestFocus() }
            onFocusRequestHandled()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = DETAIL_HERO_HEIGHT.dp)
            .background(MaterialTheme.colorScheme.surface)
    ) {
        AsyncImage(
            model = backdropRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0f to MaterialTheme.colorScheme.background.copy(alpha = 0.97f),
                            0.5f to MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            1f to MaterialTheme.colorScheme.background.copy(alpha = 0.30f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to MaterialTheme.colorScheme.background.copy(alpha = 0.18f),
                            0.55f to MaterialTheme.colorScheme.background.copy(alpha = 0.42f),
                            1f to MaterialTheme.colorScheme.background
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = TvDimens.ScreenHorizontal, vertical = 20.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 32.dp)) {
                Text(
                    text = info?.title ?: anime.title,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (synonyms.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.tv_detail_also_known_as, synonyms),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (metadata.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = metadata,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (genres.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = genres,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (loading) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.tv_detail_loading_details),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val primaryText = stringResource(
                        if (localProgress != null || bookmark != null) {
                            R.string.tv_home_continue
                        } else {
                            R.string.tv_detail_select_episode
                        }
                    )
                    TvPrimaryButton(
                        text = primaryText,
                        onClick = onPrimaryClick,
                        icon = Icons.Default.PlayArrow,
                        modifier = Modifier
                            .focusRequester(primaryFocusRequester)
                            .onFocusChanged { if (it.isFocused) onFocused() }
                    )
                    TvOutlinedButton(
                        text = stringResource(
                            if (bookmark != null) R.string.tv_detail_in_watchlist else R.string.tv_detail_add_to_watchlist
                        ),
                        onClick = onWatchlistClick,
                        icon = if (bookmark != null) Icons.Default.Bookmark else Icons.Default.BookmarkAdd
                    )
                }
                val hint = when {
                    localProgress != null -> localProgress.second?.let { fraction ->
                        context.tvString(
                            R.string.tv_detail_progress_hint,
                            localProgress.first,
                            (fraction * 100).toInt()
                        )
                    } ?: context.tvString(R.string.tv_episode_number, localProgress.first)
                    bookmark != null -> stringResource(
                        R.string.tv_detail_bookmark_hint,
                        bookmark.first,
                        bookmark.second.label(context)
                    )
                    else -> null
                }
                if (hint != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AsyncImage(
                model = anime.coverUrl,
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(DETAIL_HERO_POSTER_WIDTH.dp)
                    .aspectRatio(2f / 3f)
                    .clip(TvCardShape)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), TvCardShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}

@Composable
private fun DetailInfoSkeleton() {
    val brush = rememberShimmerBrush()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = TvDimens.ScreenHorizontal, vertical = 16.dp)
    ) {
        TvSkeletonBox(Modifier.width(170.dp).height(22.dp), RoundedCornerShape(6.dp), brush)
        Spacer(Modifier.height(14.dp))
        TvSkeletonBox(Modifier.fillMaxWidth().height(15.dp), RoundedCornerShape(5.dp), brush)
        Spacer(Modifier.height(9.dp))
        TvSkeletonBox(Modifier.fillMaxWidth().height(15.dp), RoundedCornerShape(5.dp), brush)
        Spacer(Modifier.height(9.dp))
        TvSkeletonBox(Modifier.fillMaxWidth(0.72f).height(15.dp), RoundedCornerShape(5.dp), brush)
        Spacer(Modifier.height(26.dp))
        TvSkeletonBox(Modifier.width(170.dp).height(22.dp), RoundedCornerShape(6.dp), brush)
        Spacer(Modifier.height(14.dp))
        TvSkeletonBox(Modifier.fillMaxWidth().height(132.dp), RoundedCornerShape(12.dp), brush)
    }
}

@Composable
private fun DetailInfoTab(
    info: TvInfo,
    relations: TvSectionState<List<TvRelatedAnime>>,
    recommendations: TvSectionState<List<TvRelatedAnime>>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    focusRequesters: MutableMap<String, FocusRequester>,
    pendingFocusKey: String?,
    onFocusRequestHandled: () -> Unit,
    onFocused: (String) -> Unit,
    onRelatedSelected: (String) -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = TvDimens.ScreenHorizontal, vertical = 16.dp)
    ) {
        item(key = "synopsis") {
            Column {
                TvSectionHeader(stringResource(R.string.tv_detail_description))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = info.description.ifBlank { stringResource(R.string.tv_detail_no_description) },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                )
            }
        }
        item(key = "metadata") {
            Column(modifier = Modifier.padding(top = 22.dp)) {
                TvSectionHeader(stringResource(R.string.tv_detail_information))
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    MetadataLine(
                        stringResource(R.string.tv_detail_status),
                        info.state?.label(context) ?: stringResource(R.string.tv_detail_unknown)
                    )
                    MetadataLine(
                        stringResource(R.string.tv_detail_year),
                        info.year?.toString() ?: stringResource(R.string.tv_detail_unknown)
                    )
                    MetadataLine(
                        stringResource(R.string.tv_detail_episodes),
                        info.episodeAmount.takeIf { it > 0 }?.toString() ?: stringResource(R.string.tv_detail_unknown)
                    )
                    MetadataLine(
                        stringResource(R.string.tv_detail_rating),
                        ratingLabel(context, info.rating) ?: stringResource(R.string.tv_detail_no_rating)
                    )
                    if (info.languages.isNotEmpty()) {
                        MetadataLine(
                            stringResource(R.string.tv_detail_languages),
                            info.languages.joinToString(" · ") { it.label(context) }
                        )
                    }
                    if (info.genres.isNotEmpty()) {
                        MetadataLine(stringResource(R.string.tv_detail_genres), info.genres.joinToString(" · "))
                    }
                }
            }
        }
        if (!relations.data.isNullOrEmpty()) {
            item(key = "relations") {
                RelatedRow(
                    title = stringResource(R.string.tv_detail_relations),
                    items = relations.data.orEmpty(),
                    keyPrefix = RELATION_PREFIX,
                    focusRequesters = focusRequesters,
                    pendingFocusKey = pendingFocusKey,
                    onFocusRequestHandled = onFocusRequestHandled,
                    onFocused = onFocused,
                    onRelatedSelected = onRelatedSelected,
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
        } else if (relations.isLoading) {
            item(key = "relations_loading") {
                RelatedLoadingRow(
                    title = stringResource(R.string.tv_detail_relations),
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
        }
        if (!recommendations.data.isNullOrEmpty()) {
            item(key = "recommendations") {
                RelatedRow(
                    title = stringResource(R.string.tv_detail_recommendations),
                    items = recommendations.data.orEmpty(),
                    keyPrefix = RECOMMENDATION_PREFIX,
                    focusRequesters = focusRequesters,
                    pendingFocusKey = pendingFocusKey,
                    onFocusRequestHandled = onFocusRequestHandled,
                    onFocused = onFocused,
                    onRelatedSelected = onRelatedSelected,
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
        } else if (recommendations.isLoading) {
            item(key = "recommendations_loading") {
                RelatedLoadingRow(
                    title = stringResource(R.string.tv_detail_recommendations),
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
        }
        item(key = "bottom_spacer") {
            Spacer(Modifier.height(36.dp))
        }
    }
}

@Composable
private fun MetadataLine(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(136.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun RelatedLoadingRow(title: String, modifier: Modifier = Modifier) {
    val brush = rememberShimmerBrush()
    Column(modifier = modifier) {
        TvSectionHeader(title)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(5) {
                TvSkeletonPosterCard(width = TvDimens.RelatedPosterWidth, brush = brush)
            }
        }
    }
}

@Composable
private fun RelatedRow(
    title: String,
    items: List<TvRelatedAnime>,
    keyPrefix: String,
    focusRequesters: MutableMap<String, FocusRequester>,
    pendingFocusKey: String?,
    onFocusRequestHandled: () -> Unit,
    onFocused: (String) -> Unit,
    onRelatedSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val rowState = rememberLazyListState()
    val context = LocalContext.current

    Column(modifier = modifier) {
        TvSectionHeader(title)
        Spacer(Modifier.height(12.dp))
        LazyRow(
            state = rowState,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(items, key = { it.id }) { related ->
                val key = "$keyPrefix${related.id}"
                val requester = focusRequesters.getOrPut(key) { FocusRequester() }

                LaunchedEffect(pendingFocusKey, key) {
                    if (pendingFocusKey == key) {
                        delay(120)
                        runCatching { requester.requestFocus() }
                        onFocusRequestHandled()
                    }
                }

                val subtitle = listOfNotNull(
                    ratingLabel(context, related.rating),
                    if (related.episodeAmount > 0) {
                        context.tvQuantityString(
                            R.plurals.tv_episode_count,
                            related.episodeAmount,
                            related.episodeAmount
                        )
                    } else {
                        null
                    }
                ).joinToString(" · ").ifBlank { null }

                TvPosterCard(
                    title = related.title,
                    imageUrl = related.coverUrl,
                    subtitle = subtitle,
                    onClick = { onRelatedSelected(related.id) },
                    modifier = Modifier
                        .focusRequester(requester)
                        .onFocusChanged { if (it.isFocused) onFocused(key) },
                    width = TvDimens.RelatedPosterWidth
                )
            }
        }
    }
}

@Composable
private fun EpisodeTile(
    episode: TvEpisode,
    partialFraction: Float?,
    bookmarkEpisode: Int?,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val isCurrent = partialFraction != null || (bookmarkEpisode != null && episode.number == bookmarkEpisode)
    val isWatched = !isCurrent && bookmarkEpisode != null && episode.number < bookmarkEpisode

    val containerColor = when {
        isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        isWatched -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (isWatched) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val restingBorder = if (isCurrent) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
    } else {
        null
    }

    TvFocusableContainer(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(88.dp),
        containerColor = containerColor,
        focusedContainerColor = ProxerSurfaceElevated,
        border = restingBorder
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 11.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.tv_episode_number, episode.number),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isCurrent) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.tv_detail_episode_current),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (isWatched) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.tv_detail_episode_watched),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        isCurrent -> stringResource(R.string.tv_detail_episode_current)
                        isWatched -> stringResource(R.string.tv_detail_episode_watched)
                        episode.languages.isNotEmpty() -> {
                            episode.languages.joinToString(" · ") { it.label(context) }
                        }
                        else -> stringResource(R.string.tv_detail_episode_watch)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (partialFraction != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(partialFraction.coerceIn(0f, 1f))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}
