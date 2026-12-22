@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import me.proxer.app.R
import me.proxer.tv.AiringDayFilter
import me.proxer.tv.AiringSort
import me.proxer.tv.TvAiringEntry
import me.proxer.tv.TvViewModel
import me.proxer.tv.filterAndSortAiring
import me.proxer.tv.ui.components.TvEmptyState
import me.proxer.tv.ui.components.TvErrorState
import me.proxer.tv.ui.components.TvFilterChip
import me.proxer.tv.ui.components.TvOutlinedButton
import me.proxer.tv.ui.components.TvPosterCard
import me.proxer.tv.ui.components.TvPosterGridSkeleton
import me.proxer.tv.ui.components.TvRefreshButton
import me.proxer.tv.ui.formatTime
import me.proxer.tv.ui.ratingLabel
import me.proxer.tv.ui.shortLabel
import me.proxer.tv.ui.theme.TvDimens
import org.threeten.bp.Instant
import org.threeten.bp.ZoneId

private const val AIRING_GRID_COLUMNS = 5

@Composable
fun AiringScreen(
    viewModel: TvViewModel,
    onAnimeSelected: (TvAiringEntry) -> Unit
) {
    val state by viewModel.airingEntries.collectAsState()
    var selectedFilterName by rememberSaveable { mutableStateOf(AiringDayFilter.ALL.name) }
    var selectedSortName by rememberSaveable { mutableStateOf(AiringSort.AIR_TIME.name) }
    val selectedFilter = runCatching { AiringDayFilter.valueOf(selectedFilterName) }
        .getOrDefault(AiringDayFilter.ALL)
    val selectedSort = runCatching { AiringSort.valueOf(selectedSortName) }
        .getOrDefault(AiringSort.AIR_TIME)

    val gridState = rememberLazyGridState()
    val context = LocalContext.current
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var focusedEntryId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingFocusEntryId by remember { mutableStateOf<String?>(null) }
    var initialFocusHandled by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadAiring()
    }

    val now = Instant.now()
    val zoneId = ZoneId.systemDefault()
    val today = now.atZone(zoneId).toLocalDate()
    val entries = state.data.orEmpty()
    val filtered = remember(entries, selectedFilter, selectedSort) {
        filterAndSortAiring(entries, selectedFilter, selectedSort, now, zoneId)
    }

    val defaultEntryId = remember(filtered) {
        focusedEntryId?.takeIf { id -> filtered.any { it.entryId == id } }
            ?: filtered.firstOrNull()?.entryId
    }

    LaunchedEffect(defaultEntryId, initialFocusHandled) {
        if (!initialFocusHandled && defaultEntryId != null && filtered.isNotEmpty()) {
            pendingFocusEntryId = defaultEntryId
            initialFocusHandled = true
        }
    }

    LaunchedEffect(pendingFocusEntryId, filtered) {
        val target = pendingFocusEntryId ?: return@LaunchedEffect
        val index = filtered.indexOfFirst { it.entryId == target }
        if (index >= 0) {
            gridState.scrollToItem(index)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = TvDimens.ScreenHorizontal, vertical = TvDimens.ScreenVertical)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.tv_nav_airing), style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.tv_airing_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TvRefreshButton(
                refreshing = state.isLoading,
                onClick = { viewModel.loadAiring(force = true) }
            )
        }
        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.tv_airing_day_label),
                style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
            Spacer(Modifier.width(14.dp))
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AiringDayFilter.values().size) { index ->
                    val filter = AiringDayFilter.values()[index]
                    val label = when (filter) {
                        AiringDayFilter.ALL -> stringResource(R.string.tv_filter_all)
                        AiringDayFilter.TODAY -> stringResource(R.string.tv_filter_today)
                        else -> filter.day?.shortLabel(context).orEmpty()
                    }
                    TvFilterChip(
                        label = label,
                        selected = selectedFilter == filter,
                        onClick = { selectedFilterName = filter.name }
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.tv_airing_sort_label),
                style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
            Spacer(Modifier.width(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiringSort.values().forEach { sort ->
                    val label = when (sort) {
                        AiringSort.AIR_TIME -> stringResource(R.string.tv_sort_air_time)
                        AiringSort.RATING -> stringResource(R.string.tv_sort_rating)
                        AiringSort.NAME -> stringResource(R.string.tv_sort_name)
                    }
                    TvFilterChip(
                        label = label,
                        selected = selectedSort == sort,
                        onClick = { selectedSortName = sort.name }
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        val hasData = entries.isNotEmpty()
        when {
            state.isLoading && !hasData -> TvPosterGridSkeleton(
                columns = AIRING_GRID_COLUMNS,
                rows = 3,
                modifier = Modifier.fillMaxWidth()
            )
            state.error != null && !hasData -> TvErrorState(
                message = state.error.orEmpty(),
                onRetry = { viewModel.loadAiring(force = true) }
            )
            !hasData && state.isLoaded -> TvEmptyState(stringResource(R.string.tv_airing_empty))
            filtered.isEmpty() -> TvEmptyState(stringResource(R.string.tv_airing_empty_filter))
            else -> {
                if (state.error != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.error.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TvOutlinedButton(
                            text = stringResource(R.string.tv_retry),
                            onClick = { viewModel.loadAiring(force = true) }
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(AIRING_GRID_COLUMNS),
                    state = gridState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 36.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    itemsIndexed(filtered, key = { _, item -> item.entryId }) { _, entry ->
                        val requester = focusRequesters.getOrPut(entry.entryId) { FocusRequester() }

                        LaunchedEffect(pendingFocusEntryId, entry.entryId) {
                            if (pendingFocusEntryId == entry.entryId) {
                                delay(120)
                                runCatching { requester.requestFocus() }
                                pendingFocusEntryId = null
                            }
                        }

                        val isToday = entry.airTime.atZone(zoneId).toLocalDate() == today
                        val subtitle = listOfNotNull(
                            stringResource(R.string.tv_episode_number, entry.episode),
                            "${entry.weekDay.shortLabel(context)} ${entry.airTime.formatTime()}",
                            ratingLabel(context, entry.rating)
                        ).joinToString(" · ")

                        TvPosterCard(
                            title = entry.title,
                            imageUrl = entry.coverUrl,
                            subtitle = subtitle,
                            onClick = { onAnimeSelected(entry) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(requester)
                                .onFocusChanged { if (it.isFocused) focusedEntryId = entry.entryId },
                            badge = if (isToday) {
                                stringResource(R.string.tv_filter_today)
                            } else {
                                stringResource(R.string.tv_airing_badge)
                            },
                            width = 148.dp,
                            fillWidth = true
                        )
                    }
                }
            }
        }
    }
}
