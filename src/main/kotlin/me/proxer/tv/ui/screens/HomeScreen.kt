@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import me.proxer.tv.HomeHero
import me.proxer.tv.TvAnime
import me.proxer.tv.TvBookmark
import me.proxer.tv.TvContinueEntry
import me.proxer.tv.TvSectionState
import me.proxer.tv.TvViewModel
import me.proxer.tv.ui.components.TvCardShape
import me.proxer.tv.ui.components.TvErrorState
import me.proxer.tv.ui.components.TvLoadingState
import me.proxer.tv.ui.components.TvPosterCard
import me.proxer.tv.ui.components.TvPrimaryButton
import me.proxer.tv.ui.components.TvRefreshButton
import me.proxer.tv.ui.components.TvSectionHeader
import me.proxer.tv.ui.formatTime
import me.proxer.tv.ui.label
import me.proxer.tv.ui.ratingLabel
import me.proxer.tv.ui.shortLabel

private const val HERO_ACTION_KEY = "hero_action"
private const val HOME_REFRESH_KEY = "home_refresh"
private const val HERO_SECTION_HEIGHT = 280

private data class HomeCardItem(
    val key: String,
    val title: String,
    val imageUrl: String,
    val subtitle: String?,
    val progress: Float?,
    val badge: String?,
    val onClick: () -> Unit
)

private data class HomeRowSpec(
    val key: String,
    val title: String,
    val items: List<HomeCardItem>
)

@Composable
fun HomeScreen(
    viewModel: TvViewModel,
    onAnimeSelected: (TvAnime) -> Unit,
    onContinueSelected: (TvContinueEntry) -> Unit,
    onBookmarkSelected: (TvBookmark) -> Unit
) {
    val hero by viewModel.homeHero.collectAsState()
    val popular by viewModel.popularAnime.collectAsState()
    val topRated by viewModel.topRatedAnime.collectAsState()
    val airing by viewModel.airingEntries.collectAsState()
    val continueWatching by viewModel.continueWatching.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val bookmarksLoading by viewModel.bookmarksLoading.collectAsState()

    val listState = rememberLazyListState()
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var focusedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingFocusKey by remember { mutableStateOf<String?>(null) }
    var initialFocusPlanned by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadHome()
    }

    val rows = buildList {
        val continueItems = continueWatching.data.orEmpty().map { entry ->
            HomeCardItem(
                key = "continue:${entry.entryId}",
                title = entry.title,
                imageUrl = entry.coverUrl,
                subtitle = buildString {
                    append("Folge ${entry.episode}")
                    entry.fraction?.let { append(" · ${(it * 100).toInt()} %") }
                    entry.language?.let { append(" · ${it.label()}") }
                },
                progress = entry.fraction,
                badge = null,
                onClick = { onContinueSelected(entry) }
            )
        }
        if (continueItems.isNotEmpty()) {
            add(HomeRowSpec("continue", "Weiter schauen", continueItems))
        }

        val popularItems = popular.data.orEmpty().map { anime ->
            anime.toHomeCardItem("popular", onAnimeSelected)
        }
        if (popularItems.isNotEmpty()) {
            add(HomeRowSpec("popular", "Beliebt", popularItems))
        }

        val topItems = topRated.data.orEmpty().map { anime ->
            anime.toHomeCardItem("top", onAnimeSelected)
        }
        if (topItems.isNotEmpty()) {
            add(HomeRowSpec("top", "Top bewertet", topItems))
        }

        val airingItems = airing.data.orEmpty().map { entry ->
            HomeCardItem(
                key = "airing:${entry.entryId}",
                title = entry.title,
                imageUrl = entry.coverUrl,
                subtitle = "Folge ${entry.episode} · ${entry.weekDay.shortLabel()} ${entry.airTime.formatTime()}",
                progress = null,
                badge = "Airing",
                onClick = {
                    onAnimeSelected(
                        TvAnime(
                            id = entry.entryId,
                            title = entry.title,
                            episodeAmount = 0,
                            rating = entry.rating,
                            coverUrl = entry.coverUrl,
                            genres = entry.genres
                        )
                    )
                }
            )
        }
        if (airingItems.isNotEmpty()) {
            add(HomeRowSpec("airing", "Aktuell airing", airingItems))
        }

        val bookmarkItems = bookmarks.map { bookmark ->
            HomeCardItem(
                key = "bookmarks:${bookmark.id}",
                title = bookmark.title,
                imageUrl = bookmark.coverUrl,
                subtitle = "Folge ${bookmark.episode} · ${bookmark.language.label()}",
                progress = null,
                badge = null,
                onClick = { onBookmarkSelected(bookmark) }
            )
        }
        if (bookmarkItems.isNotEmpty()) {
            add(HomeRowSpec("bookmarks", "Meine Merkliste", bookmarkItems))
        }
    }

    val defaultFocusKey = remember(hero.data, rows) {
        when {
            hero.data != null -> HERO_ACTION_KEY
            else -> rows.firstOrNull()?.let { row -> row.items.firstOrNull()?.key }
        }
    }

    LaunchedEffect(defaultFocusKey, initialFocusPlanned) {
        if (!initialFocusPlanned && defaultFocusKey != null) {
            pendingFocusKey = focusedKey ?: defaultFocusKey
            initialFocusPlanned = true
        }
    }

    val rowKeys = rows.map { it.key }
    LaunchedEffect(pendingFocusKey, rowKeys) {
        val target = pendingFocusKey ?: return@LaunchedEffect
        if (target == HERO_ACTION_KEY || target == HOME_REFRESH_KEY) return@LaunchedEffect

        val rowKey = target.substringBefore(':')
        val index = rowKeys.indexOf(rowKey)
        if (index >= 0) {
            listState.scrollToItem(index + 1)
        }
    }

    val sections = listOf(popular, topRated, airing)
    val anyData = hero.data != null ||
        rows.isNotEmpty()
    val anyFinished = sections.any { it.isLoaded || it.error != null }
    val allFailed = !anyData && sections.all { it.error != null }
    val refreshing = hero.isLoading ||
        popular.isLoading ||
        topRated.isLoading ||
        airing.isLoading ||
        continueWatching.isLoading ||
        bookmarksLoading

    when {
        !anyData && !anyFinished -> TvLoadingState(message = "Startseite wird geladen …")
        allFailed -> TvErrorState(
            message = popular.error ?: topRated.error ?: airing.error.orEmpty(),
            onRetry = { viewModel.loadHome(force = true) }
        )
        else -> Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 40.dp)
            ) {
                item(key = "hero") {
                    HomeHeroSection(
                        state = hero,
                        focusRequester = focusRequesters.getOrPut(HERO_ACTION_KEY) { FocusRequester() },
                        onFocused = {
                            focusedKey = HERO_ACTION_KEY
                        },
                        pendingFocusKey = pendingFocusKey,
                        onFocusRequestHandled = { pendingFocusKey = null },
                        onDetailsClick = { hero.data?.let { onAnimeSelected(it.anime) } }
                    )
                }
                items(rows, key = { it.key }) { row ->
                    HomeRowSection(
                        row = row,
                        focusRequesters = focusRequesters,
                        pendingFocusKey = pendingFocusKey,
                        onFocusRequestHandled = { pendingFocusKey = null },
                        onFocused = { focusedKey = it }
                    )
                }
            }

            val refreshRequester = focusRequesters.getOrPut(HOME_REFRESH_KEY) { FocusRequester() }

            LaunchedEffect(pendingFocusKey, hero.data?.anime?.id) {
                if (pendingFocusKey == HOME_REFRESH_KEY) {
                    delay(100)
                    runCatching { refreshRequester.requestFocus() }
                    pendingFocusKey = null
                }
            }

            TvRefreshButton(
                refreshing = refreshing,
                onClick = { viewModel.loadHome(force = true) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 20.dp)
                    .focusRequester(refreshRequester)
                    .onFocusChanged { if (it.isFocused) focusedKey = HOME_REFRESH_KEY }
            )
        }
    }
}

private fun TvAnime.toHomeCardItem(rowKey: String, onAnimeSelected: (TvAnime) -> Unit): HomeCardItem {
    val details = listOfNotNull(
        ratingLabel(rating),
        state?.label(),
        "$episodeAmount Folgen".takeIf { episodeAmount > 0 }
    ).joinToString(" · ").ifBlank { null }

    return HomeCardItem(
        key = "$rowKey:$id",
        title = title,
        imageUrl = coverUrl,
        subtitle = details,
        progress = null,
        badge = null,
        onClick = { onAnimeSelected(this) }
    )
}

@Composable
private fun HomeHeroSection(
    state: TvSectionState<HomeHero>,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    pendingFocusKey: String?,
    onFocusRequestHandled: () -> Unit,
    onDetailsClick: () -> Unit
) {
    val hero = state.data
    if (hero == null) {
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxWidth().height(HERO_SECTION_HEIGHT.dp)) {
                TvLoadingState()
            }
        } else {
            Spacer(Modifier.height(24.dp))
        }
        return
    }

    val info = hero.info
    val anime = hero.anime
    val metadata = listOfNotNull(
        ratingLabel(anime.rating),
        info?.state?.label(),
        info?.year?.toString(),
        info?.episodeAmount?.takeIf { it > 0 }?.let { "$it Folgen" }
    ).joinToString(" · ")
    val genres = (info?.genres ?: anime.genres).take(5).joinToString(" · ")

    LaunchedEffect(pendingFocusKey, hero.anime.id) {
        if (pendingFocusKey == HERO_ACTION_KEY) {
            delay(100)
            runCatching { focusRequester.requestFocus() }
            onFocusRequestHandled()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(HERO_SECTION_HEIGHT.dp)
            .background(MaterialTheme.colorScheme.surface)
    ) {
        AsyncImage(
            model = anime.coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .blur(36.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 16.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            AsyncImage(
                model = anime.coverUrl,
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(112.dp)
                    .aspectRatio(2f / 3f)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), TvCardShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant, TvCardShape)
            )
            Spacer(Modifier.width(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (info == null && state.isLoading) {
                    Text(
                        text = "Wird geladen …",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    text = info?.title ?: anime.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (metadata.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = metadata,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (genres.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = genres,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!info?.description.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = info?.description.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(18.dp))
                TvPrimaryButton(
                    text = "Details",
                    onClick = onDetailsClick,
                    icon = Icons.Default.Info,
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .onFocusChanged { if (it.isFocused) onFocused() }
                )
            }
        }
    }
}

@Composable
private fun HomeRowSection(
    row: HomeRowSpec,
    focusRequesters: MutableMap<String, FocusRequester>,
    pendingFocusKey: String?,
    onFocusRequestHandled: () -> Unit,
    onFocused: (String) -> Unit
) {
    val rowState = rememberLazyListState()

    Column(modifier = Modifier.padding(top = 18.dp)) {
        TvSectionHeader(
            title = row.title,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            state = rowState,
            modifier = Modifier
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            items(row.items, key = { it.key }) { item ->
                val requester = focusRequesters.getOrPut(item.key) { FocusRequester() }

                LaunchedEffect(pendingFocusKey, item.key) {
                    if (pendingFocusKey == item.key) {
                        delay(120)
                        runCatching { requester.requestFocus() }
                        onFocusRequestHandled()
                    }
                }

                TvPosterCard(
                    title = item.title,
                    imageUrl = item.imageUrl,
                    subtitle = item.subtitle,
                    onClick = item.onClick,
                    modifier = Modifier
                        .focusRequester(requester)
                        .onFocusChanged { if (it.isFocused) onFocused(item.key) },
                    progress = item.progress,
                    badge = item.badge
                )
            }
        }
    }
}
