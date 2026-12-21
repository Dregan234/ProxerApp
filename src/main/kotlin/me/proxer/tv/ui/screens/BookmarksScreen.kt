@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import me.proxer.tv.TvBookmark
import me.proxer.tv.TvViewModel
import me.proxer.tv.ui.components.TvCardShape
import me.proxer.tv.ui.components.TvConfirmDialog
import me.proxer.tv.ui.components.TvEmptyState
import me.proxer.tv.ui.components.TvErrorState
import me.proxer.tv.ui.components.TvIconButton
import me.proxer.tv.ui.components.TvListRowSkeleton
import me.proxer.tv.ui.label
import me.proxer.tv.ui.theme.TvDimens

@Composable
fun BookmarksScreen(
    viewModel: TvViewModel,
    onBookmarkSelected: (TvBookmark) -> Unit
) {
    val loggedIn by viewModel.isLoggedIn.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val loading by viewModel.bookmarksLoading.collectAsState()
    val error by viewModel.bookmarksError.collectAsState()
    var pendingDelete by remember { mutableStateOf<TvBookmark?>(null) }

    val listState = rememberLazyListState()
    val refreshRequester = remember { FocusRequester() }
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var focusedBookmarkId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingFocusId by remember { mutableStateOf<String?>(null) }
    var initialFocusHandled by remember { mutableStateOf(false) }

    LaunchedEffect(loggedIn) {
        if (loggedIn) viewModel.loadBookmarks()
    }

    LaunchedEffect(bookmarks.size, loading) {
        if (loggedIn && !loading && bookmarks.isEmpty() && initialFocusHandled) {
            delay(120)
            runCatching { refreshRequester.requestFocus() }
        }
    }

    val defaultBookmarkId = remember(bookmarks) {
        focusedBookmarkId?.takeIf { id -> bookmarks.any { it.id == id } }
            ?: bookmarks.firstOrNull()?.id
    }

    LaunchedEffect(defaultBookmarkId, initialFocusHandled, bookmarks.size) {
        if (defaultBookmarkId != null && (
                !initialFocusHandled || pendingFocusId == null &&
                    focusedBookmarkId != null && bookmarks.none { it.id == focusedBookmarkId }
                )
        ) {
            pendingFocusId = defaultBookmarkId
            initialFocusHandled = true
        }
    }

    LaunchedEffect(pendingFocusId, bookmarks) {
        val target = pendingFocusId ?: return@LaunchedEffect
        val index = bookmarks.indexOfFirst { it.id == target }
        if (index >= 0) {
            listState.scrollToItem(index)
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
                Text("Merkliste", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Deine gespeicherten Anime mit der zuletzt markierten Folge",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TvIconButton(
                icon = Icons.Default.Refresh,
                contentDescription = "Aktualisieren",
                onClick = { viewModel.loadBookmarks() },
                enabled = loggedIn && !loading,
                modifier = Modifier.focusRequester(refreshRequester)
            )
        }
        Spacer(Modifier.height(20.dp))

        when {
            !loggedIn -> TvEmptyState("Melde dich im Konto-Bereich an, um deine Merkliste zu sehen.")
            loading && bookmarks.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(4) { TvListRowSkeleton() }
            }
            error != null && bookmarks.isEmpty() -> TvErrorState(
                message = error.orEmpty(),
                onRetry = { viewModel.loadBookmarks() }
            )
            bookmarks.isEmpty() -> TvEmptyState("Deine Merkliste ist leer.")
            else -> LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 36.dp)
            ) {
                if (error != null) {
                    item(key = "error") {
                        Text(
                            text = error.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }
                itemsIndexed(bookmarks, key = { _, item -> item.id }) { _, bookmark ->
                    val requester = focusRequesters.getOrPut(bookmark.id) { FocusRequester() }

                    LaunchedEffect(pendingFocusId, bookmark.id) {
                        if (pendingFocusId == bookmark.id) {
                            delay(120)
                            runCatching { requester.requestFocus() }
                            pendingFocusId = null
                        }
                    }

                    BookmarkRow(
                        bookmark = bookmark,
                        onClick = { onBookmarkSelected(bookmark) },
                        onDelete = { pendingDelete = bookmark },
                        modifier = Modifier
                            .focusRequester(requester)
                            .onFocusChanged { if (it.isFocused) focusedBookmarkId = bookmark.id }
                    )
                }
            }
        }
    }

    pendingDelete?.let { bookmark ->
        TvConfirmDialog(
            title = "Aus Merkliste entfernen?",
            message = bookmark.title,
            confirmLabel = "Entfernen",
            dismissLabel = "Abbrechen",
            onConfirm = {
                pendingDelete = null
                viewModel.deleteBookmark(bookmark)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun BookmarkRow(
    bookmark: TvBookmark,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = CardDefaults.shape(shape = TvCardShape),
        colors = CardDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedContentColor = MaterialTheme.colorScheme.onSurface
        ),
        scale = CardDefaults.scale(scale = 1f, focusedScale = 1.03f),
        border = CardDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), shape = TvCardShape)
        ),
        glow = CardDefaults.glow(
            focusedGlow = Glow(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), 12.dp)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = bookmark.coverUrl,
                contentDescription = bookmark.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 64.dp, height = 88.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
            )
            Spacer(Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Folge ${bookmark.episode} · ${bookmark.language.label()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            TvIconButton(
                icon = Icons.Default.Delete,
                contentDescription = "Aus Merkliste entfernen",
                onClick = onDelete
            )
        }
    }
}
