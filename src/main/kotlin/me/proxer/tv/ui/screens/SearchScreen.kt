@file:Suppress("FunctionNaming")
@file:OptIn(ExperimentalLayoutApi::class)

package me.proxer.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.proxer.app.R
import me.proxer.tv.TvAnime
import me.proxer.tv.TvViewModel
import me.proxer.tv.tvQuantityString
import me.proxer.tv.ui.components.TvEmptyState
import me.proxer.tv.ui.components.TvErrorState
import me.proxer.tv.ui.components.TvFilterChip
import me.proxer.tv.ui.components.TvPosterCard
import me.proxer.tv.ui.components.TvPosterGridSkeleton
import me.proxer.tv.ui.components.TvPrimaryButton
import me.proxer.tv.ui.components.TvTextField
import me.proxer.tv.ui.label
import me.proxer.tv.ui.ratingLabel
import me.proxer.tv.ui.theme.TvDimens

private const val SEARCH_GRID_COLUMNS = 4

@Composable
fun SearchScreen(
    viewModel: TvViewModel,
    onAnimeSelected: (TvAnime) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results by viewModel.searchResults.collectAsState()
    val loading by viewModel.isLoading.collectAsState()
    val loadingMore by viewModel.isLoadingMore.collectAsState()
    val error by viewModel.error.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    val context = LocalContext.current

    val gridState = rememberLazyGridState()
    val searchFieldRequester = remember { FocusRequester() }
    val searchButtonRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    var focusedIndex by rememberSaveable { mutableIntStateOf(-1) }
    var pendingFocusIndex by remember { mutableIntStateOf(-1) }
    var focusResultsWhenLoaded by remember { mutableStateOf(false) }
    var hasSearched by rememberSaveable { mutableStateOf(false) }
    var searchFieldFocused by remember { mutableStateOf(false) }
    var openKeyboardAfterFocus by remember { mutableStateOf(false) }

    fun submitSearch() {
        if (query.isNotBlank()) {
            hasSearched = true
            focusResultsWhenLoaded = true
            viewModel.search(query)
        }
    }

    LaunchedEffect(Unit) {
        if (results.isNotEmpty()) {
            pendingFocusIndex = focusedIndex.takeIf { it in results.indices } ?: 0
        } else {
            delay(120)
            runCatching { searchButtonRequester.requestFocus() }
        }
    }

    LaunchedEffect(openKeyboardAfterFocus) {
        if (openKeyboardAfterFocus) {
            delay(120)
            keyboardController?.show()
            openKeyboardAfterFocus = false
        }
    }

    LaunchedEffect(results.size) {
        if (focusResultsWhenLoaded && results.isNotEmpty()) {
            focusResultsWhenLoaded = false
            pendingFocusIndex = 0
        }
        if (focusedIndex > results.lastIndex) {
            focusedIndex = -1
        }
    }

    LaunchedEffect(pendingFocusIndex) {
        val index = pendingFocusIndex
        if (index >= 0 && index < results.size) {
            gridState.scrollToItem(index)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = TvDimens.ScreenHorizontal, vertical = TvDimens.ScreenVertical)
    ) {
        Text(stringResource(R.string.tv_nav_search), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.tv_search_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.tv_search_placeholder),
                modifier = Modifier.weight(1f),
                focusRequester = searchFieldRequester,
                onSubmit = { submitSearch() },
                onFocusedChange = { focused ->
                    searchFieldFocused = focused
                    if (focused) focusedIndex = -1
                },
                imeAction = ImeAction.Search,
                leadingIcon = Icons.Default.Search
            )
            Spacer(Modifier.size(14.dp))
            TvPrimaryButton(
                text = stringResource(R.string.tv_search_action),
                onClick = {
                    if (query.isBlank()) {
                        runCatching { searchFieldRequester.requestFocus() }
                        openKeyboardAfterFocus = true
                    } else {
                        submitSearch()
                    }
                },
                icon = Icons.Default.Search,
                modifier = Modifier
                    .focusRequester(searchButtonRequester)
                    .onFocusChanged { if (it.isFocused) focusedIndex = -1 },
                enabled = !loading
            )
        }
        if (searchFieldFocused && query.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.tv_keyboard_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (query.isBlank() && recentSearches.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.tv_search_recent),
                style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                recentSearches.forEach { term ->
                    TvFilterChip(
                        label = term,
                        selected = false,
                        onClick = {
                            query = term
                            submitSearch()
                        }
                    )
                }
                TvFilterChip(
                    label = stringResource(R.string.tv_search_clear_history),
                    selected = false,
                    onClick = {
                        viewModel.clearRecentSearches()
                        scope.launch {
                            delay(80)
                            runCatching { searchButtonRequester.requestFocus() }
                        }
                    }
                )
            }
        }
        Spacer(Modifier.height(20.dp))

        if (hasSearched && error != null && results.isNotEmpty()) {
            Text(
                text = error.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }

        when {
            loading && results.isEmpty() -> TvPosterGridSkeleton(
                columns = SEARCH_GRID_COLUMNS,
                rows = 3,
                modifier = Modifier.fillMaxWidth()
            )
            hasSearched && error != null && results.isEmpty() -> TvErrorState(
                message = error.orEmpty(),
                onRetry = { submitSearch() }
            )
            results.isEmpty() -> TvEmptyState(
                message = if (!hasSearched || query.isBlank()) {
                    stringResource(R.string.tv_search_prompt)
                } else {
                    stringResource(R.string.tv_search_no_results, query.trim())
                }
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(SEARCH_GRID_COLUMNS),
                state = gridState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 36.dp, top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                itemsIndexed(results, key = { _, item -> item.id }) { index, anime ->
                    val requester = remember(anime.id) { FocusRequester() }

                    LaunchedEffect(index, results.size) {
                        if (index >= results.lastIndex - 4) viewModel.loadNextSearchPage()
                    }

                    LaunchedEffect(pendingFocusIndex, index) {
                        if (pendingFocusIndex == index) {
                            delay(120)
                            runCatching { requester.requestFocus() }
                            pendingFocusIndex = -1
                        }
                    }

                    val subtitle = listOfNotNull(
                        ratingLabel(context, anime.rating),
                        anime.state?.label(context),
                        if (anime.episodeAmount > 0) {
                            context.tvQuantityString(
                                R.plurals.tv_episode_count,
                                anime.episodeAmount,
                                anime.episodeAmount
                            )
                        } else {
                            null
                        }
                    ).joinToString(" · ")

                    TvPosterCard(
                        title = anime.title,
                        imageUrl = anime.coverUrl,
                        subtitle = subtitle.ifBlank { null },
                        onClick = { onAnimeSelected(anime) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(requester)
                            .onFocusChanged { if (it.isFocused) focusedIndex = index },
                        width = TvDimens.SearchPosterWidth,
                        fillWidth = true
                    )
                }
                if (loadingMore) {
                    item(key = "loading-more", span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(
                                text = stringResource(R.string.tv_search_loading_more),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
