@file:Suppress("FunctionNaming")
@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package me.proxer.tv.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import me.proxer.app.R
import me.proxer.tv.HomeHero
import me.proxer.tv.TvAnime
import me.proxer.tv.TvBookmark
import me.proxer.tv.TvContinueEntry
import me.proxer.tv.TvSectionState
import me.proxer.tv.TvViewModel
import me.proxer.tv.tvQuantityString
import me.proxer.tv.tvString
import me.proxer.tv.ui.LocalContentFocusRestorer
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
import kotlin.math.roundToInt

private const val HERO_ACTION_KEY = "hero_action"
private const val HOME_REFRESH_KEY = "home_refresh"
private const val HERO_SECTION_HEIGHT = 312
private const val HERO_POSTER_WIDTH = 152
private const val SCROLL_ANIMATION_MS = 180
private val HomeRowSpacing = 16.dp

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

private class HomeNavState {
    var targetRowIndex: Int? = null
    var targetColumn: Int = 0
    var animationJob: Job? = null
}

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

    val scrollState = rememberScrollState()
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val rowStates = remember { mutableMapOf<String, LazyListState>() }
    val rowOffsets = remember { mutableMapOf<String, Int>() }
    val rowHeights = remember { mutableMapOf<String, Int>() }
    val navState = remember { HomeNavState() }
    var viewportHeight by remember { mutableIntStateOf(0) }
    var focusedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var focusedColumn by rememberSaveable { mutableStateOf(0) }
    val pendingFocusKey = remember { mutableStateOf<String?>(null) }
    var initialFocusPlanned by remember { mutableStateOf(false) }
    val skeletonFocusRequester = remember { FocusRequester() }

    val context = LocalContext.current
    val density = LocalDensity.current
    val contentFocusRestorer = LocalContentFocusRestorer.current
    val itemWidthPx = with(density) { TvDimens.HomePosterWidth.roundToPx() }
    val itemSpacingPx = with(density) { HomeRowSpacing.roundToPx() }
    val rowPaddingPx = with(density) { TvDimens.ScreenHorizontal.roundToPx() }
    val heroHeightPx = with(density) { HERO_SECTION_HEIGHT.dp.roundToPx() }

    RecompositionDebug.track("Home")

    LaunchedEffect(Unit) {
        viewModel.loadHome()
    }

    val slots = remember(
        context,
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
                        append(context.tvString(R.string.tv_episode_number, entry.episode))
                        entry.fraction?.let {
                            append(" · ")
                            append(context.tvString(R.string.tv_percent, (it * 100).toInt()))
                        }
                        entry.language?.let { append(" · ${it.label(context)}") }
                    },
                    progress = entry.fraction,
                    badge = null,
                    onClick = { onContinueSelected(entry) }
                )
            }
        val popularItems = popular.data.orEmpty().distinctBy { it.id }.map { anime ->
            anime.toHomeCardItem("popular", onAnimeSelected, context)
        }
        val topItems = topRated.data.orEmpty().distinctBy { it.id }.map { anime ->
            anime.toHomeCardItem("top", onAnimeSelected, context)
        }
        val airingItems = airing.data.orEmpty().distinctBy { it.entryId }.map { entry ->
            HomeCardItem(
                key = "airing:${entry.entryId}",
                title = entry.title,
                imageUrl = entry.coverUrl,
                subtitle = listOf(
                    context.tvString(R.string.tv_episode_number, entry.episode),
                    "${entry.weekDay.shortLabel(context)} ${entry.airTime.formatTime()}"
                ).joinToString(" · "),
                progress = null,
                badge = context.tvString(R.string.tv_airing_badge),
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
                subtitle = context.tvString(
                    R.string.tv_episode_language,
                    bookmark.episode,
                    bookmark.language.label(context)
                ),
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
            HomeRowSpec("continue", context.tvString(R.string.tv_home_continue), continueItems, continuePending),
            HomeRowSpec("popular", context.tvString(R.string.tv_home_popular), popularItems, popularPending),
            HomeRowSpec("top", context.tvString(R.string.tv_home_top_rated), topItems, topPending),
            HomeRowSpec("airing", context.tvString(R.string.tv_home_airing), airingItems, airingPending),
            HomeRowSpec("bookmarks", context.tvString(R.string.tv_home_watchlist), bookmarkItems, bookmarksPending)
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

    val scope = rememberCoroutineScope()
    val heroVisible by remember(heroHeightPx) {
        derivedStateOf { scrollState.value < heroHeightPx }
    }

    fun cancelNavAnimation() {
        navState.animationJob?.cancel()
        navState.animationJob = null
        navState.targetRowIndex = null
    }

    fun prefetchRow(row: HomeRowSpec) {
        if (row.items.isEmpty()) return
        val widthPx = itemWidthPx
        val heightPx = (widthPx * 3) / 2
        val loader = context.imageLoader
        row.items.take(8).forEach { item ->
            loader.enqueue(
                ImageRequest.Builder(context)
                    .data(item.imageUrl)
                    .size(widthPx, heightPx)
                    .build()
            )
        }
    }

    fun horizontalTarget(rowState: LazyListState, column: Int): Int {
        val info = rowState.layoutInfo
        val pitch = itemWidthPx + itemSpacingPx
        val currentScroll = rowState.firstVisibleItemIndex * pitch + rowState.firstVisibleItemScrollOffset
        val viewportWidth = info.viewportSize.width
        if (viewportWidth <= 0) return currentScroll

        val contentViewport = (viewportWidth - rowPaddingPx * 2).coerceAtLeast(1)
        val itemLeft = column * pitch
        val itemRight = itemLeft + itemWidthPx

        return when {
            itemLeft < currentScroll -> itemLeft
            itemRight > currentScroll + contentViewport -> itemRight - contentViewport
            else -> currentScroll
        }.coerceAtLeast(0)
    }

    fun navigateTo(rowIndex: Int, column: Int) {
        val isHero = rowIndex < 0
        navState.animationJob?.cancel()
        navState.targetRowIndex = if (isHero) -1 else rowIndex
        navState.targetColumn = if (isHero) 0 else column

        navState.animationJob = scope.launch {
            if (isHero) {
                if (scrollState.value != 0) {
                    scrollState.animateScrollTo(
                        value = 0,
                        animationSpec = tween(SCROLL_ANIMATION_MS, easing = FastOutSlowInEasing)
                    )
                }
                navState.targetRowIndex = null
                pendingFocusKey.value = null
                pendingFocusKey.value = HERO_ACTION_KEY
                return@launch
            }

            val slot = slots.getOrNull(rowIndex) ?: return@launch
            if (slot.items.isEmpty()) return@launch

            val targetColumn = column.coerceIn(0, slot.items.lastIndex)
            val rowState = rowStates[slot.key]
            val rowTop = rowOffsets[slot.key]
            val rowHeight = rowHeights[slot.key]

            if (rowTop != null && rowHeight != null && viewportHeight > 0) {
                val currentVertical = scrollState.value
                val targetVertical = when {
                    rowTop < currentVertical -> rowTop
                    rowTop + rowHeight > currentVertical + viewportHeight -> rowTop + rowHeight - viewportHeight
                    else -> currentVertical
                }.coerceIn(0, scrollState.maxValue)

                val pitch = itemWidthPx + itemSpacingPx
                val currentHorizontal = rowState?.let {
                    it.firstVisibleItemIndex * pitch + it.firstVisibleItemScrollOffset
                } ?: 0
                val targetHorizontal = rowState?.let { horizontalTarget(it, targetColumn) } ?: currentHorizontal

                coroutineScope {
                    if (targetVertical != currentVertical) {
                        launch {
                            scrollState.animateScrollTo(
                                value = targetVertical,
                                animationSpec = tween(SCROLL_ANIMATION_MS, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                    if (rowState != null && targetHorizontal != currentHorizontal) {
                        launch {
                            rowState.animateScrollBy(
                                (targetHorizontal - currentHorizontal).toFloat(),
                                tween(SCROLL_ANIMATION_MS, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                }
            }

            navState.targetRowIndex = null
            pendingFocusKey.value = null
            pendingFocusKey.value = slot.items[targetColumn].key
        }
    }

    fun currentTarget(): Pair<Int, Int>? {
        val pendingRow = navState.targetRowIndex
        if (pendingRow != null) return pendingRow to navState.targetColumn

        val key = focusedKey ?: return null
        if (key == HERO_ACTION_KEY) return -1 to 0
        if (key == HOME_REFRESH_KEY) return null

        val rowKey = key.substringBefore(':')
        val rowIndex = slots.indexOfFirst { it.key == rowKey }
        if (rowIndex < 0) return null
        return rowIndex to focusedColumn
    }

    fun moveVertical(direction: Int): Boolean {
        val base = currentTarget() ?: return false
        val rowIndex = base.first
        val column = base.second

        if (rowIndex < 0) {
            if (direction < 0) return true
            val firstRow = slots.indexOfFirst { it.items.isNotEmpty() }
            if (firstRow < 0) return true
            prefetchRow(slots[firstRow])
            navigateTo(firstRow, 0)
            return true
        }

        var target = rowIndex + direction
        while (target in slots.indices && slots[target].items.isEmpty()) {
            target += direction
        }

        if (target < 0) {
            navigateTo(-1, 0)
            return true
        }
        if (target !in slots.indices) return true

        prefetchRow(slots[target])
        navigateTo(target, column)
        return true
    }

    fun moveHorizontal(direction: Int): Boolean {
        val base = currentTarget() ?: return false
        val rowIndex = base.first
        val column = base.second
        if (rowIndex < 0) return false

        val slot = slots.getOrNull(rowIndex) ?: return false
        if (slot.items.isEmpty()) return false

        val targetColumn = column + direction
        if (targetColumn < 0) {
            cancelNavAnimation()
            return contentFocusRestorer?.focusRail?.invoke() == true
        }
        if (targetColumn > slot.items.lastIndex) return true

        prefetchRow(slot)
        navigateTo(rowIndex, targetColumn)
        return true
    }

    fun moveLeftFromHero(): Boolean {
        cancelNavAnimation()
        return contentFocusRestorer?.focusRail?.invoke() == true
    }

    fun moveDownFromHero() {
        val firstRow = slots.indexOfFirst { it.items.isNotEmpty() }
        if (firstRow >= 0) {
            prefetchRow(slots[firstRow])
            navigateTo(firstRow, 0)
        }
    }

    fun moveDownFromRefresh(): Boolean {
        val firstRow = slots.indexOfFirst { it.items.isNotEmpty() }
        if (firstRow >= 0) {
            prefetchRow(slots[firstRow])
            navigateTo(firstRow, 0)
        } else {
            navigateTo(-1, 0)
        }
        return true
    }

    fun restoreContentFocus(): Boolean {
        val key = focusedKey ?: return false
        if (key == HERO_ACTION_KEY) {
            if (scrollState.value != 0) {
                cancelNavAnimation()
                scope.launch {
                    scrollState.animateScrollTo(
                        value = 0,
                        animationSpec = tween(SCROLL_ANIMATION_MS, easing = FastOutSlowInEasing)
                    )
                    pendingFocusKey.value = null
                    pendingFocusKey.value = HERO_ACTION_KEY
                }
            } else {
                pendingFocusKey.value = null
                pendingFocusKey.value = HERO_ACTION_KEY
            }
            return true
        }
        if (key == HOME_REFRESH_KEY) {
            focusRequesters[HOME_REFRESH_KEY]?.let { requester ->
                runCatching { requester.requestFocus() }
                return true
            }
            return false
        }

        val rowKey = key.substringBefore(':')
        val rowIndex = slots.indexOfFirst { it.key == rowKey }
        if (rowIndex < 0) return false
        val column = slots[rowIndex].items.indexOfFirst { it.key == key }.coerceAtLeast(0)
        val rowState = rowStates[rowKey]
        val visible = rowState?.layoutInfo?.visibleItemsInfo?.any { it.index == column } == true

        if (visible) {
            pendingFocusKey.value = null
            pendingFocusKey.value = key
        } else {
            navigateTo(rowIndex, column)
        }
        return true
    }

    SideEffect {
        contentFocusRestorer?.restore = { restoreContentFocus() }
    }
    DisposableEffect(contentFocusRestorer) {
        onDispose {
            if (contentFocusRestorer?.restore != null) {
                contentFocusRestorer?.restore = null
            }
        }
    }

    LaunchedEffect(focusReady, slots) {
        if (initialFocusPlanned || !focusReady) return@LaunchedEffect

        val saved = focusedKey
        val savedRowIndex = saved
            ?.takeIf { it != HERO_ACTION_KEY && it != HOME_REFRESH_KEY }
            ?.substringBefore(':')
            ?.let { rowKey -> slots.indexOfFirst { it.key == rowKey } }
            ?: -1

        if (saved != null && savedRowIndex >= 0) {
            val column = slots[savedRowIndex].items.indexOfFirst { it.key == saved }.coerceAtLeast(0)
            delay(32)
            initialFocusPlanned = true
            navigateTo(savedRowIndex, column)
        } else {
            val target = saved?.takeIf { it == HERO_ACTION_KEY || it == HOME_REFRESH_KEY } ?: defaultFocusKey
            if (target != null) {
                pendingFocusKey.value = target
                initialFocusPlanned = true
            }
        }
    }

    LaunchedEffect(slots) {
        snapshotFlow { focusedKey }.collectLatest { key ->
            val currentIndex = slots.indexOfFirst { it.key == key?.substringBefore(':') }
            val next = slots.getOrNull(currentIndex + 1) ?: return@collectLatest
            prefetchRow(next)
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
        else -> {
            val minimalBringIntoViewSpec = remember { object : BringIntoViewSpec {} }
            CompositionLocalProvider(LocalBringIntoViewSpec provides minimalBringIntoViewSpec) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { viewportHeight = it.height }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                alpha = if (heroVisible) 1f else 0f
                            }
                        ) {
                            HomeHeroSection(
                                state = hero,
                                focusRequester = focusRequesters.getOrPut(HERO_ACTION_KEY) { FocusRequester() },
                                onFocused = {
                                    focusedKey = HERO_ACTION_KEY
                                    focusedColumn = 0
                                },
                                pendingFocusKey = pendingFocusKey,
                                onFocusRequestHandled = { pendingFocusKey.value = null },
                                onDetailsClick = { hero.data?.let { onAnimeSelected(it.anime) } },
                                onMoveDown = { moveDownFromHero() },
                                onMoveLeft = { moveLeftFromHero() }
                            )
                        }

                        slots.forEach { row ->
                            key(row.key) {
                                if (row.items.isNotEmpty()) {
                                    val rowState = rowStates.getOrPut(row.key) { LazyListState() }
                                    HomeRowSection(
                                        row = row,
                                        rowState = rowState,
                                        pendingFocusKey = pendingFocusKey,
                                        onPositioned = { top, height ->
                                            rowOffsets[row.key] = top
                                            rowHeights[row.key] = height
                                        },
                                        onFocusRequestHandled = { pendingFocusKey.value = null },
                                        onFocused = { key, column ->
                                            focusedKey = key
                                            focusedColumn = column
                                        },
                                        onVerticalMove = { direction -> moveVertical(direction) },
                                        onHorizontalMove = { direction -> moveHorizontal(direction) }
                                    )
                                } else {
                                    HomeSkeletonRow(title = row.title)
                                }
                            }
                        }

                        Spacer(Modifier.height(40.dp))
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
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) {
                                    false
                                } else {
                                    when (event.key) {
                                        Key.DirectionDown -> moveDownFromRefresh()
                                        Key.DirectionLeft -> contentFocusRestorer?.focusRail?.invoke() == true
                                        Key.DirectionUp, Key.DirectionRight -> true
                                        else -> false
                                    }
                                }
                            }
                            .onFocusChanged {
                                if (it.isFocused) {
                                    focusedKey = HOME_REFRESH_KEY
                                }
                            }
                    )
                }
            }
        }
    }
}

private fun TvAnime.toHomeCardItem(
    rowKey: String,
    onAnimeSelected: (TvAnime) -> Unit,
    context: android.content.Context
): HomeCardItem {
    val details = listOfNotNull(
        ratingLabel(context, rating),
        state?.label(context),
        if (episodeAmount > 0) {
            context.tvQuantityString(R.plurals.tv_episode_count, episodeAmount, episodeAmount)
        } else {
            null
        }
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
            horizontalArrangement = Arrangement.spacedBy(HomeRowSpacing)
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
    onMoveDown: () -> Unit,
    onMoveLeft: () -> Boolean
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
    val context = LocalContext.current
    val metadata = listOfNotNull(
        ratingLabel(context, anime.rating),
        info?.state?.label(context),
        info?.year?.toString(),
        info?.episodeAmount?.takeIf { it > 0 }?.let {
            context.tvQuantityString(R.plurals.tv_episode_count, it, it)
        }
    ).joinToString("  ·  ")
    val genres = (info?.genres ?: anime.genres).take(5).joinToString(" · ")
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
                    text = stringResource(R.string.tv_home_spotlight),
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.4.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
                if (info == null && state.isLoading) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.tv_home_loading),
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
                    text = stringResource(R.string.tv_details),
                    onClick = onDetailsClick,
                    icon = Icons.Default.Info,
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                when (event.key) {
                                    Key.DirectionDown -> {
                                        onMoveDown()
                                        true
                                    }
                                    Key.DirectionLeft -> onMoveLeft()
                                    else -> false
                                }
                            } else {
                                false
                            }
                        }
                        .onFocusChanged {
                            if (it.isFocused) {
                                onFocused()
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
    rowState: LazyListState,
    pendingFocusKey: State<String?>,
    onPositioned: (Int, Int) -> Unit,
    onFocusRequestHandled: () -> Unit,
    onFocused: (String, Int) -> Unit,
    onVerticalMove: (Int) -> Boolean,
    onHorizontalMove: (Int) -> Boolean
) {
    RecompositionDebug.track("Row:${row.key}")
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }

    Column(
        modifier = Modifier
            .padding(top = 22.dp)
            .graphicsLayer()
            .onGloballyPositioned { coordinates ->
                onPositioned(
                    coordinates.positionInParent().y.roundToInt(),
                    coordinates.size.height
                )
            }
    ) {
        TvSectionHeader(
            title = row.title,
            modifier = Modifier.padding(horizontal = TvDimens.ScreenHorizontal)
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            state = rowState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = TvDimens.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(HomeRowSpacing)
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
                                    Key.DirectionDown -> onVerticalMove(1)
                                    Key.DirectionUp -> onVerticalMove(-1)
                                    Key.DirectionLeft -> onHorizontalMove(-1)
                                    Key.DirectionRight -> onHorizontalMove(1)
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
