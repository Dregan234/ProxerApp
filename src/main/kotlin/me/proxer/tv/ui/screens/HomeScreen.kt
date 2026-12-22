@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import me.proxer.tv.HomeHero
import me.proxer.tv.TvAnime
import me.proxer.tv.TvBookmark
import me.proxer.tv.TvContinueEntry
import me.proxer.tv.TvSectionState
import me.proxer.tv.TvViewModel
import me.proxer.tv.ui.RecompositionDebug
import me.proxer.tv.ui.components.TvCardShape
import me.proxer.tv.ui.components.TvErrorState
import me.proxer.tv.ui.components.TvPosterCard
import me.proxer.tv.ui.components.TvPrimaryButton
import me.proxer.tv.ui.components.TvRefreshButton
import me.proxer.tv.ui.components.TvSectionHeader
import me.proxer.tv.ui.components.TvSkeletonBox
import me.proxer.tv.ui.components.TvSkeletonRow
import me.proxer.tv.ui.components.rememberShimmerBrush
import me.proxer.tv.ui.formatTime
import me.proxer.tv.ui.label
import me.proxer.tv.ui.ratingLabel
import me.proxer.tv.ui.shortLabel
import me.proxer.tv.ui.theme.TvDimens

private const val HERO_ACTION_KEY = "hero_action"
private const val HOME_REFRESH_KEY = "home_refresh"
private const val HERO_SECTION_HEIGHT = 312
private const val HERO_POSTER_WIDTH = 152

@Immutable
private data class HomeCardItem(
    val key: String,
    val title: String,
    val imageUrl: String,
    val subtitle: String?,
    val progress: Float?,
    val badge: String?,
    val onClick: () -> Unit
)

@Immutable
private data class HomeRowSpec(
    val key: String,
    val title: String,
    val items: List<HomeCardItem>,
    val showSkeleton: Boolean = false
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
    val bookmarksError by viewModel.bookmarksError.collectAsState()
    val loggedIn by viewModel.isLoggedIn.collectAsState()

    val listState = rememberLazyListState()
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var focusedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var focusedColumn by rememberSaveable { mutableStateOf(0) }
    val pendingFocusKey = remember { mutableStateOf<String?>(null) }
    var initialFocusPlanned by remember { mutableStateOf(false) }
    val skeletonFocusRequester = remember { FocusRequester() }

    RecompositionDebug.track("Home")

    LaunchedEffect(Unit) {
        viewModel.loadHome()
    }

    val slots = remember(
        continueWatching,
        popular,
        topRated,
        airing,
        bookmarks,
        bookmarksLoading,
        bookmarksError,
        loggedIn,
        onAnimeSelected,
        onContinueSelected,
        onBookmarkSelected
    ) {
        val continueItems = continueWatching.data.orEmpty()
            .distinctBy { it.entryId }
            .map { entry ->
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
        val popularItems = popular.data.orEmpty().distinctBy { it.id }.map { anime ->
            anime.toHomeCardItem("popular", onAnimeSelected)
        }
        val topItems = topRated.data.orEmpty().distinctBy { it.id }.map { anime ->
            anime.toHomeCardItem("top", onAnimeSelected)
        }
        val airingItems = airing.data.orEmpty().distinctBy { it.entryId }.map { entry ->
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
        val bookmarkItems = bookmarks.distinctBy { it.id }.map { bookmark ->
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

        val continuePending = continueWatching.error == null &&
            (continueWatching.isLoading || !continueWatching.isLoaded)
        val popularPending = popular.error == null && (popular.isLoading || !popular.isLoaded)
        val topPending = topRated.error == null && (topRated.isLoading || !topRated.isLoaded)
        val airingPending = airing.error == null && (airing.isLoading || !airing.isLoaded)
        val bookmarksPending = loggedIn &&
            bookmarksError == null &&
            bookmarkItems.isEmpty() &&
            bookmarksLoading

        listOf(
            HomeRowSpec("continue", "Weiter schauen", continueItems, continuePending),
            HomeRowSpec("popular", "Beliebt", popularItems, popularPending),
            HomeRowSpec("top", "Top bewertet", topItems, topPending),
            HomeRowSpec("airing", "Aktuell airing", airingItems, airingPending),
            HomeRowSpec("bookmarks", "Meine Merkliste", bookmarkItems, bookmarksPending)
        ).filter { it.items.isNotEmpty() || it.showSkeleton }
    }

    val sections = listOf(popular, topRated, airing)
    val heroResolved = hero.data != null || hero.error != null ||
        ((airing.isLoaded || airing.error != null) && (topRated.isLoaded || topRated.error != null))
    val initialLoading = hero.data == null && hero.error == null && !heroResolved
    val mainHasData = hero.data != null || sections.any { !it.data.isNullOrEmpty() }
    val allFailed = !mainHasData && sections.all { it.error != null }
    val focusReady = hero.data != null || heroResolved || allFailed
    val defaultFocusKey = remember(hero.data, slots) {
        when {
            hero.data != null -> HERO_ACTION_KEY
            else -> slots.firstOrNull { it.items.isNotEmpty() }?.items?.firstOrNull()?.key
        }
    }

    LaunchedEffect(focusReady, defaultFocusKey, initialFocusPlanned) {
        if (!initialFocusPlanned && focusReady && defaultFocusKey != null) {
            pendingFocusKey.value = focusedKey ?: defaultFocusKey
            initialFocusPlanned = true
        }
    }

    val scope = rememberCoroutineScope()
    val heroScrollJob = remember { mutableStateOf<Job?>(null) }

    fun cancelHeroScroll() {
        heroScrollJob.value?.cancel()
        heroScrollJob.value = null
    }

    fun focusSlot(targetIndex: Int, preferredColumn: Int) {
        if (targetIndex < 0) {
            val heroRequester = focusRequesters[HERO_ACTION_KEY]
            if (heroRequester != null) {
                runCatching { heroRequester.requestFocus() }
            } else {
                pendingFocusKey.value = HERO_ACTION_KEY
            }
            return
        }
        if (targetIndex !in slots.indices) return

        val slot = slots[targetIndex]
        if (slot.items.isEmpty()) return

        val column = preferredColumn.coerceIn(0, slot.items.lastIndex)
        val targetKey = slot.items[column].key
        val lazyIndex = targetIndex + 1
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == lazyIndex }
        val fullyVisible = info != null &&
            info.offset >= 0 &&
            info.offset + info.size <= listState.layoutInfo.viewportEndOffset
        val requester = focusRequesters[targetKey]

        if (fullyVisible && requester != null) {
            runCatching { requester.requestFocus() }
        } else {
            cancelHeroScroll()
            pendingFocusKey.value = targetKey
        }
    }

    fun moveVertical(direction: Int) {
        val currentRowKey = focusedKey?.substringBefore(':') ?: return
        val currentIndex = slots.indexOfFirst { it.key == currentRowKey }
        if (currentIndex < 0) return

        var targetIndex = currentIndex + direction
        while (targetIndex in slots.indices && slots[targetIndex].items.isEmpty()) {
            targetIndex += direction
        }

        if (targetIndex < 0) {
            focusSlot(-1, focusedColumn)
        } else if (targetIndex in slots.indices) {
            focusSlot(targetIndex, focusedColumn)
        }
    }

    fun moveDownFromHero() {
        val targetIndex = slots.indexOfFirst { it.items.isNotEmpty() }
        if (targetIndex >= 0) focusSlot(targetIndex, 0)
    }

    val rowKeys = remember(slots) { slots.map { it.key } }
    LaunchedEffect(rowKeys) {
        snapshotFlow { pendingFocusKey.value }.collect { target ->
            if (target == null || target == HERO_ACTION_KEY || target == HOME_REFRESH_KEY) {
                return@collect
            }

            val rowKey = target.substringBefore(':')
            val index = rowKeys.indexOf(rowKey)
            if (index >= 0) {
                listState.scrollToItem(index + 1)
            }
        }
    }

    val context = LocalContext.current
    val density = LocalDensity.current
    LaunchedEffect(slots) {
        snapshotFlow { focusedKey }.collectLatest { key ->
            val currentIndex = slots.indexOfFirst { it.key == key?.substringBefore(':') }
            val next = slots.getOrNull(currentIndex + 1) ?: return@collectLatest
            if (next.items.isEmpty()) return@collectLatest

            val widthPx = with(density) { TvDimens.HomePosterWidth.roundToPx() }
            val heightPx = (widthPx * 3) / 2
            val imageLoader = context.imageLoader

            next.items.take(8).forEach { item ->
                imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(item.imageUrl)
                        .size(widthPx, heightPx)
                        .build()
                )
            }
        }
    }

    val refreshing = hero.isLoading ||
        popular.isLoading ||
        topRated.isLoading ||
        airing.isLoading ||
        continueWatching.isLoading ||
        bookmarksLoading

    when {
        initialLoading -> HomeLoadingSkeleton(skeletonFocusRequester)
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
                        onFocusRequestHandled = { pendingFocusKey.value = null },
                        onDetailsClick = { hero.data?.let { onAnimeSelected(it.anime) } },
                        onDetailsFocused = {
                            cancelHeroScroll()
                            heroScrollJob.value = scope.launch {
                                delay(120)
                                if (listState.firstVisibleItemIndex != 0 ||
                                    listState.firstVisibleItemScrollOffset != 0
                                ) {
                                    listState.animateScrollToItem(0)
                                }
                            }
                        },
                        onDetailsBlurred = { cancelHeroScroll() },
                        onMoveDown = { moveDownFromHero() }
                    )
                }
                items(slots, key = { it.key }) { row ->
                    if (row.items.isNotEmpty()) {
                        HomeRowSection(
                            row = row,
                            focusRequesters = focusRequesters,
                            pendingFocusKey = pendingFocusKey,
                            onFocusRequestHandled = { pendingFocusKey.value = null },
                            onFocused = { key, column ->
                                focusedKey = key
                                focusedColumn = column
                                cancelHeroScroll()
                            },
                            onVerticalMove = { direction -> moveVertical(direction) }
                        )
                    } else {
                        HomeSkeletonRow(title = row.title)
                    }
                }
            }

            val refreshRequester = focusRequesters.getOrPut(HOME_REFRESH_KEY) { FocusRequester() }

            LaunchedEffect(hero.data?.anime?.id) {
                snapshotFlow { pendingFocusKey.value }
                    .filter { it == HOME_REFRESH_KEY }
                    .collect {
                        delay(100)
                        runCatching { refreshRequester.requestFocus() }
                        pendingFocusKey.value = null
                    }
            }

            TvRefreshButton(
                refreshing = refreshing,
                onClick = { viewModel.loadHome(force = true) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 20.dp)
                    .focusRequester(refreshRequester)
                    .onFocusChanged {
                        if (it.isFocused) {
                            focusedKey = HOME_REFRESH_KEY
                            cancelHeroScroll()
                        }
                    }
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
private fun HomeLoadingSkeleton(focusRequester: FocusRequester) {
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
    ) {
        HomeHeroSkeleton()
        Spacer(Modifier.height(24.dp))
        TvSkeletonRow()
        Spacer(Modifier.height(22.dp))
        TvSkeletonRow()
        Spacer(Modifier.height(22.dp))
        TvSkeletonRow()
    }
}

@Composable
private fun HomeHeroSkeleton() {
    val brush = rememberShimmerBrush()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HERO_SECTION_HEIGHT.dp)
            .padding(horizontal = TvDimens.ScreenHorizontal, vertical = 24.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 36.dp)) {
            TvSkeletonBox(Modifier.width(96.dp).height(14.dp), RoundedCornerShape(5.dp), brush)
            Spacer(Modifier.height(14.dp))
            TvSkeletonBox(Modifier.fillMaxWidth(0.78f).height(34.dp), RoundedCornerShape(8.dp), brush)
            Spacer(Modifier.height(12.dp))
            TvSkeletonBox(Modifier.fillMaxWidth(0.45f).height(16.dp), RoundedCornerShape(5.dp), brush)
            Spacer(Modifier.height(16.dp))
            TvSkeletonBox(Modifier.fillMaxWidth().height(14.dp), RoundedCornerShape(5.dp), brush)
            Spacer(Modifier.height(8.dp))
            TvSkeletonBox(Modifier.fillMaxWidth(0.92f).height(14.dp), RoundedCornerShape(5.dp), brush)
            Spacer(Modifier.height(8.dp))
            TvSkeletonBox(Modifier.fillMaxWidth(0.6f).height(14.dp), RoundedCornerShape(5.dp), brush)
            Spacer(Modifier.height(20.dp))
            TvSkeletonBox(Modifier.width(128.dp).height(44.dp), RoundedCornerShape(10.dp), brush)
        }
        TvSkeletonBox(
            modifier = Modifier.width(HERO_POSTER_WIDTH.dp).aspectRatio(2f / 3f),
            shape = TvCardShape,
            brush = brush
        )
    }
}

@Composable
private fun HomeSkeletonRow(title: String) {
    Column(modifier = Modifier.padding(top = 22.dp)) {
        TvSectionHeader(
            title = title,
            modifier = Modifier.padding(horizontal = TvDimens.ScreenHorizontal)
        )
        Spacer(Modifier.height(12.dp))
        val brush = rememberShimmerBrush()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .padding(horizontal = TvDimens.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            repeat(6) {
                Column(modifier = Modifier.width(TvDimens.HomePosterWidth)) {
                    TvSkeletonBox(
                        modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                        shape = TvCardShape,
                        brush = brush
                    )
                    Spacer(Modifier.height(10.dp))
                    TvSkeletonBox(
                        modifier = Modifier.fillMaxWidth(0.85f).height(14.dp),
                        shape = RoundedCornerShape(5.dp),
                        brush = brush
                    )
                    Spacer(Modifier.height(7.dp))
                    TvSkeletonBox(
                        modifier = Modifier.fillMaxWidth(0.55f).height(12.dp),
                        shape = RoundedCornerShape(5.dp),
                        brush = brush
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeroSection(
    state: TvSectionState<HomeHero>,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    pendingFocusKey: State<String?>,
    onFocusRequestHandled: () -> Unit,
    onDetailsClick: () -> Unit,
    onDetailsFocused: () -> Unit,
    onDetailsBlurred: () -> Unit,
    onMoveDown: () -> Unit
) {
    val hero = state.data
    if (hero == null) {
        if (state.isLoading) {
            HomeHeroSkeleton()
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
    ).joinToString("  ·  ")
    val genres = (info?.genres ?: anime.genres).take(5).joinToString(" · ")
    val context = LocalContext.current
    val backdropRequest = remember(anime.coverUrl) {
        ImageRequest.Builder(context)
            .data(anime.coverUrl)
            .size(96, 96)
            .build()
    }

    LaunchedEffect(hero.anime.id) {
        snapshotFlow { pendingFocusKey.value }
            .filter { it == HERO_ACTION_KEY }
            .collect {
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
            model = backdropRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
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
                .fillMaxSize()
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
                .padding(horizontal = TvDimens.ScreenHorizontal, vertical = 22.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 32.dp)) {
                Text(
                    text = "IM FOKUS",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.4.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
                if (info == null && state.isLoading) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Wird geladen …",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = info?.title ?: anime.title,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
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
                if (!info?.description.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = info?.description.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(16.dp))
                TvPrimaryButton(
                    text = "Details",
                    onClick = onDetailsClick,
                    icon = Icons.Default.Info,
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                onMoveDown()
                                true
                            } else {
                                false
                            }
                        }
                        .onFocusChanged {
                            if (it.isFocused) {
                                onFocused()
                                onDetailsFocused()
                            } else {
                                onDetailsBlurred()
                            }
                        }
                )
            }

            AsyncImage(
                model = anime.coverUrl,
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(HERO_POSTER_WIDTH.dp)
                    .aspectRatio(2f / 3f)
                    .clip(TvCardShape)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), TvCardShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}

@Composable
private fun HomeRowSection(
    row: HomeRowSpec,
    focusRequesters: MutableMap<String, FocusRequester>,
    pendingFocusKey: State<String?>,
    onFocusRequestHandled: () -> Unit,
    onFocused: (String, Int) -> Unit,
    onVerticalMove: (Int) -> Unit
) {
    RecompositionDebug.track("Row:${row.key}")
    val rowState = rememberLazyListState()

    Column(modifier = Modifier.padding(top = 22.dp)) {
        TvSectionHeader(
            title = row.title,
            modifier = Modifier.padding(horizontal = TvDimens.ScreenHorizontal)
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            state = rowState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = TvDimens.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            itemsIndexed(row.items, key = { _, item -> item.key }) { index, item ->
                val requester = focusRequesters.getOrPut(item.key) { FocusRequester() }

                LaunchedEffect(item.key) {
                    snapshotFlow { pendingFocusKey.value }
                        .filter { it == item.key }
                        .collect {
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
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                when (event.key) {
                                    Key.DirectionDown -> {
                                        onVerticalMove(1)
                                        true
                                    }
                                    Key.DirectionUp -> {
                                        onVerticalMove(-1)
                                        true
                                    }
                                    else -> false
                                }
                            } else {
                                false
                            }
                        }
                        .onFocusChanged { if (it.isFocused) onFocused(item.key, index) },
                    progress = item.progress,
                    badge = item.badge,
                    width = TvDimens.HomePosterWidth
                )
            }
        }
    }
}
