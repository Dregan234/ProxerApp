@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.SurfaceView
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import me.proxer.app.R
import me.proxer.app.anime.resolver.StreamResolutionResult
import me.proxer.app.util.data.StorageHelper
import me.proxer.library.enums.AnimeLanguage
import me.proxer.tv.NextEpisodeEndState
import me.proxer.tv.PreparedNextEpisode
import me.proxer.tv.TvSource
import me.proxer.tv.TvViewModel
import me.proxer.tv.WatchPlaybackState
import me.proxer.tv.aniskip.SkipTime
import me.proxer.tv.ui.components.TvBadge
import me.proxer.tv.ui.components.TvCardShape
import me.proxer.tv.ui.components.TvChoiceDialog
import me.proxer.tv.ui.components.TvEmptyState
import me.proxer.tv.ui.components.TvErrorState
import me.proxer.tv.ui.components.TvFocusableContainer
import me.proxer.tv.ui.components.TvListRowSkeleton
import me.proxer.tv.ui.components.TvOutlinedButton
import me.proxer.tv.ui.components.TvPrimaryButton
import me.proxer.tv.ui.label
import me.proxer.tv.ui.theme.ProxerRed
import kotlin.math.roundToInt

private const val NEXT_EPISODE_THRESHOLD = 0.9f
private const val AUTO_ADVANCE_COUNTDOWN_SECONDS = 10
private const val END_CARD_DURATION_MS = 2_000L

@Composable
fun WatchScreen(
    entryId: String,
    episode: Int,
    language: AnimeLanguage,
    viewModel: TvViewModel,
    onAutoAdvance: (episode: Int, language: AnimeLanguage) -> Unit,
    onExit: () -> Unit
) {
    val playbackState by viewModel.watchPlayback.collectAsState()
    val playback = playbackState.takeIf { it.matches(entryId, episode, language) }
        ?: WatchPlaybackState(
            entryId = entryId,
            episode = episode,
            language = language,
            isLoading = true
        )
    val sources = playback.sources
    val resolution = playback.resolution
    val loading = playback.isLoading
    val error = playback.error
    val skipTimes by viewModel.skipTimes.collectAsState()
    val endState by viewModel.nextEpisodeEnd.collectAsState()
    val anime = viewModel.animeFor(entryId)

    LaunchedEffect(entryId, episode, language) {
        viewModel.startWatch(entryId, episode, language)
    }

    when (val result = resolution) {
        is StreamResolutionResult.Video -> {
            AutoAdvancingVideoPlayer(
                video = result,
                title = anime?.title ?: "Anime",
                entryId = entryId,
                episode = episode,
                language = language,
                storage = viewModel.storage,
                skipTimes = skipTimes,
                onLoadSkipTimes = { length -> viewModel.loadSkipTimes(entryId, episode, length) },
                onProgress = { positionMs, durationMs ->
                    viewModel.recordPlaybackProgress(entryId, episode, language, positionMs, durationMs)
                    viewModel.advanceBookmarkIfNeeded(entryId, episode, language)
                },
                onCompleted = { viewModel.handleEpisodeCompleted(entryId, episode, language) },
                onEnded = { viewModel.prepareNextEpisode(entryId, episode, language) },
                endState = endState,
                consumePrepared = viewModel::consumeNextEpisodePreparation,
                cancelPreparation = viewModel::cancelNextEpisodePreparation,
                onAutoAdvance = onAutoAdvance,
                onExit = onExit
            )
        }
        is StreamResolutionResult.App -> {
            val context = androidx.compose.ui.platform.LocalContext.current
            var unavailable by remember(result.uri) { mutableStateOf(false) }
            LaunchedEffect(result.uri) {
                unavailable = runCatching {
                    context.startActivity(
                        android.content.Intent(android.content.Intent.ACTION_VIEW, result.uri)
                    )
                }.isFailure
            }
            WatchMessageScreen(
                title = anime?.title,
                episode = episode,
                message = if (unavailable) {
                    stringResource(R.string.tv_watch_tv_app_missing)
                } else {
                    stringResource(R.string.tv_watch_external_app_opened)
                },
                onBackToSources = { viewModel.clearResolution() }
            )
        }
        is StreamResolutionResult.Link -> WatchMessageScreen(
            title = anime?.title,
            episode = episode,
            message = stringResource(R.string.tv_watch_source_not_supported),
            onBackToSources = { viewModel.clearResolution() }
        )
        is StreamResolutionResult.Message -> WatchMessageScreen(
            title = anime?.title,
            episode = episode,
            message = result.message.toString(),
            onBackToSources = { viewModel.clearResolution() }
        )
        null -> SourceSelectionScreen(
            title = anime?.title ?: "Anime",
            episode = episode,
            language = language,
            sources = sources,
            loading = loading,
            error = error,
            onSourceClick = { source -> viewModel.resolve(source) },
            onRetry = { viewModel.loadSources(entryId, episode, language) }
        )
    }
}

@Composable
private fun SourceSelectionScreen(
    title: String,
    episode: Int,
    language: AnimeLanguage,
    sources: List<TvSource>,
    loading: Boolean,
    error: String?,
    onSourceClick: (TvSource) -> Unit,
    onRetry: () -> Unit
) {
    val firstRequester = remember { FocusRequester() }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 40.dp, vertical = 28.dp)
    ) {
        Text(
            text = stringResource(R.string.tv_watch_select_source),
            style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(
                R.string.tv_watch_episode_language,
                episode,
                language.label(context)
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))

        when {
            loading -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(4) { TvListRowSkeleton(showPoster = false) }
            }
            error != null && sources.isEmpty() -> TvErrorState(message = error, onRetry = onRetry)
            sources.isEmpty() -> TvEmptyState(stringResource(R.string.tv_watch_no_sources))
            else -> {
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(sources, key = { index, source -> "${source.id}-$index" }) { index, source ->
                        LaunchedEffect(Unit) {
                            if (index == 0) {
                                delay(120)
                                runCatching { firstRequester.requestFocus() }
                            }
                        }

                        SourceRow(
                            source = source,
                            modifier = if (index == 0) Modifier.focusRequester(firstRequester) else Modifier,
                            onClick = { onSourceClick(source) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceRow(
    source: TvSource,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    TvFocusableContainer(
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                colors = SurfaceDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = source.hosterName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (source.isAiring) {
                TvBadge(text = stringResource(R.string.tv_airing_badge), highlighted = true)
                Spacer(Modifier.width(8.dp))
            }
            if (source.isOfficial) {
                TvBadge(text = stringResource(R.string.tv_watch_source_official))
            }
        }
    }
}

@Composable
private fun WatchMessageScreen(
    title: String?,
    episode: Int,
    message: String,
    onBackToSources: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF15181E), Color.Black)))
            .padding(48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title ?: "Anime",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.tv_episode_number, episode),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.78f)
        )
        Spacer(Modifier.height(26.dp))
        TvOutlinedButton(text = stringResource(R.string.tv_watch_other_source), onClick = onBackToSources)
    }
}

@Composable
@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
private fun AutoAdvancingVideoPlayer(
    video: StreamResolutionResult.Video,
    title: String,
    entryId: String,
    episode: Int,
    language: AnimeLanguage,
    storage: StorageHelper,
    skipTimes: List<SkipTime>,
    onLoadSkipTimes: (Int) -> Unit,
    onProgress: (Long, Long) -> Unit,
    onCompleted: () -> Unit,
    onEnded: () -> Unit,
    endState: NextEpisodeEndState,
    consumePrepared: () -> PreparedNextEpisode?,
    cancelPreparation: () -> Unit,
    onAutoAdvance: (episode: Int, language: AnimeLanguage) -> Unit,
    onExit: () -> Unit
) {
    var remainingSeconds by remember(endState) {
        mutableIntStateOf(
            if (endState is NextEpisodeEndState.Countdown) AUTO_ADVANCE_COUNTDOWN_SECONDS else 0
        )
    }

    fun advanceNow() {
        val prepared = consumePrepared() ?: return
        onAutoAdvance(prepared.episode, prepared.language)
    }

    fun exitAfterEnd() {
        if (endState == NextEpisodeEndState.Idle) return
        cancelPreparation()
        onExit()
    }

    LaunchedEffect(endState) {
        when (endState) {
            is NextEpisodeEndState.Countdown -> {
                remainingSeconds = AUTO_ADVANCE_COUNTDOWN_SECONDS
                while (remainingSeconds > 0) {
                    delay(1_000)
                    remainingSeconds -= 1
                }
                advanceNow()
            }
            is NextEpisodeEndState.OpenSourceSelection -> advanceNow()
            NextEpisodeEndState.LastEpisode,
            NextEpisodeEndState.LookupFailed -> {
                delay(END_CARD_DURATION_MS)
                exitAfterEnd()
            }
            else -> Unit
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Media3VideoPlayer(
            video = video,
            title = title,
            entryId = entryId,
            episode = episode,
            language = language,
            storage = storage,
            skipTimes = skipTimes,
            onLoadSkipTimes = onLoadSkipTimes,
            onProgress = onProgress,
            onCompleted = onCompleted,
            onEnded = onEnded,
            overlayVisible = endState.isOverlayVisible(),
            onOverlayConfirm = {
                when (endState) {
                    is NextEpisodeEndState.Countdown -> advanceNow()
                    is NextEpisodeEndState.LanguageUnavailable -> exitAfterEnd()
                    else -> Unit
                }
            }
        )
        NextEpisodeEndOverlay(
            state = endState,
            remainingSeconds = remainingSeconds,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 36.dp, bottom = 32.dp)
        )
    }
}

private fun NextEpisodeEndState.isOverlayVisible(): Boolean = when (this) {
    NextEpisodeEndState.Idle,
    is NextEpisodeEndState.OpenSourceSelection -> false
    else -> true
}

@Composable
private fun NextEpisodeEndOverlay(
    state: NextEpisodeEndState,
    remainingSeconds: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    when (state) {
        NextEpisodeEndState.Preparing -> {
            EndOverlayCard(modifier) {
                OverlayHeader()
                Text(
                    text = stringResource(R.string.tv_next_episode_preparing),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                OverlayHint(stringResource(R.string.tv_hint_back_exit))
            }
        }
        is NextEpisodeEndState.Countdown -> {
            EndOverlayCard(modifier) {
                OverlayHeader()
                Text(
                    text = stringResource(
                        R.string.tv_watch_episode_language,
                        state.prepared.episode,
                        state.prepared.language.label(context)
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.tv_next_episode_in_seconds, remainingSeconds),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                OverlayHint(stringResource(R.string.tv_hint_ok_play_back_exit))
            }
        }
        is NextEpisodeEndState.LanguageUnavailable -> {
            EndOverlayCard(modifier) {
                OverlayHeader()
                Text(
                    text = stringResource(
                        R.string.tv_next_episode_language_unavailable,
                        state.language.label(context)
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                OverlayHint(stringResource(R.string.tv_hint_ok_or_back_exit))
            }
        }
        NextEpisodeEndState.LastEpisode -> {
            EndOverlayCard(modifier) {
                Text(
                    text = stringResource(R.string.tv_last_episode_finished),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                OverlayHint(stringResource(R.string.tv_hint_back_exit))
            }
        }
        NextEpisodeEndState.LookupFailed -> {
            EndOverlayCard(modifier) {
                Text(
                    text = stringResource(R.string.tv_next_episode_lookup_failed),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                OverlayHint(stringResource(R.string.tv_hint_back_exit))
            }
        }
        NextEpisodeEndState.Idle,
        is NextEpisodeEndState.OpenSourceSelection -> Unit
    }
}

@Composable
private fun EndOverlayCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .widthIn(max = 460.dp)
            .background(Color.Black.copy(alpha = 0.82f), RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
private fun OverlayHeader() {
    Text(
        text = stringResource(R.string.tv_next_episode_header),
        style = MaterialTheme.typography.labelMedium,
        color = ProxerRed
    )
}

@Composable
private fun OverlayHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White.copy(alpha = 0.7f)
    )
}

@Composable
@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
private fun Media3VideoPlayer(
    video: StreamResolutionResult.Video,
    title: String,
    entryId: String,
    episode: Int,
    language: AnimeLanguage,
    storage: StorageHelper,
    skipTimes: List<SkipTime>,
    onLoadSkipTimes: (Int) -> Unit,
    onProgress: (Long, Long) -> Unit,
    onCompleted: () -> Unit,
    onEnded: () -> Unit,
    overlayVisible: Boolean,
    onOverlayConfirm: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val savedPosition = remember(video.url.toString(), entryId, episode, language) {
        storage.getLastAnimePosition(entryId, episode, language) ?: 0L
    }
    var resumeDecision by rememberSaveable(video.url.toString(), entryId, episode, language.name) {
        mutableStateOf<Boolean?>(if (savedPosition > 30_000L) null else true)
    }
    val playerFocusRequester = remember { FocusRequester() }
    val skipButtonFocusRequester = remember { FocusRequester() }
    var feedbackIcon by remember { mutableStateOf<ImageVector?>(null) }
    var feedbackText by remember { mutableStateOf<String?>(null) }
    var feedbackGeneration by remember { mutableIntStateOf(0) }
    var controlsVisible by remember { mutableStateOf(false) }
    var controlsHiddenTick by remember { mutableIntStateOf(0) }
    var skipButtonFocused by remember { mutableStateOf(false) }
    val positionState = remember { mutableLongStateOf(0L) }
    val durationState = remember { mutableLongStateOf(0L) }
    var advancedToNext by remember(entryId, episode, language, video.url.toString()) { mutableStateOf(false) }
    var endHandled by remember(entryId, episode, language, video.url.toString()) { mutableStateOf(false) }
    var skipTimesRequested by remember(video.url.toString(), entryId, episode) { mutableStateOf(false) }
    var videoAspectRatio by remember(video.url.toString()) { mutableFloatStateOf(0f) }
    val activeSkipTime by remember(skipTimes) {
        derivedStateOf {
            val currentPosition = positionState.longValue
            skipTimes.firstOrNull { time ->
                currentPosition >= time.startTimeMs && currentPosition < time.endTimeMs
            }
        }
    }
    val activity = remember(context) {
        var current: Context = context
        while (current is ContextWrapper && current !is Activity) {
            current = current.baseContext
        }
        current as? Activity
    }
    val player = remember(video.url.toString(), resumeDecision) {
        val dataSourceFactory = DefaultHttpDataSource.Factory().apply {
            video.referer?.let { setDefaultRequestProperties(mapOf("Referer" to it)) }
        }
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(video.url.toString()))
                prepare()
                seekTo(if (resumeDecision == false) 0L else savedPosition)
                playWhenReady = resumeDecision != null
            }
    }

    DisposableEffect(player) {
        var hasPlayed = false
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    storage.putLastAnimePosition(entryId, episode, language, 0L)
                    if (!advancedToNext) {
                        advancedToNext = true
                        onCompleted()
                    }
                    if (!endHandled) {
                        endHandled = true
                        onEnded()
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val width = videoSize.width.toFloat()
                val height = videoSize.height.toFloat()
                if (width <= 0f || height <= 0f) return
                val pixelRatio = videoSize.pixelWidthHeightRatio.takeIf { it > 0f } ?: 1f
                videoAspectRatio = if (videoSize.unappliedRotationDegrees == 90 ||
                    videoSize.unappliedRotationDegrees == 270
                ) {
                    (height * pixelRatio) / width
                } else {
                    (width * pixelRatio) / height
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) hasPlayed = true
                val window = activity?.window ?: return
                if (isPlaying) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
        if (player.isPlaying) {
            hasPlayed = true
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        player.addListener(listener)
        onDispose {
            val lastPosition = player.currentPosition
            val lastDuration = player.duration
            if (lastPosition > 0L && lastDuration > 0L) {
                if (lastPosition < lastDuration * 0.95) {
                    storage.putLastAnimePosition(entryId, episode, language, lastPosition)
                }
                if (hasPlayed && !advancedToNext && lastPosition >= lastDuration * NEXT_EPISODE_THRESHOLD) {
                    advancedToNext = true
                    onCompleted()
                }
                onProgress(lastPosition, lastDuration)
            }
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (isActive) {
            delay(1_000)
            positionState.longValue = player.currentPosition
            durationState.longValue = player.duration
            if (!skipTimesRequested) {
                skipTimesRequested = true
                onLoadSkipTimes((durationState.longValue / 1_000.0).roundToInt())
            }
            if (player.currentPosition >= 30_000L) onProgress(player.currentPosition, player.duration)
            if (durationState.longValue > 0L &&
                positionState.longValue >= durationState.longValue * NEXT_EPISODE_THRESHOLD &&
                !advancedToNext
            ) {
                advancedToNext = true
                onCompleted()
            }
        }
    }

    LaunchedEffect(controlsHiddenTick) {
        if (controlsVisible) {
            delay(3_000)
            controlsVisible = false
        }
    }

    LaunchedEffect(resumeDecision) {
        if (resumeDecision != null) {
            delay(100)
            runCatching { playerFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(activeSkipTime?.startTimeMs, activeSkipTime?.endTimeMs) {
        if (activeSkipTime == null && skipButtonFocused) {
            skipButtonFocused = false
            runCatching { playerFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(overlayVisible) {
        if (overlayVisible) {
            skipButtonFocused = false
            runCatching { playerFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(feedbackGeneration) {
        if (feedbackGeneration > 0) {
            delay(800)
            feedbackIcon = null
            feedbackText = null
        }
    }

    fun showFeedback(icon: ImageVector? = null, text: String? = null) {
        feedbackIcon = icon
        feedbackText = text
        feedbackGeneration++
    }

    fun showControls() {
        controlsVisible = true
        controlsHiddenTick++
    }

    fun togglePlayback() {
        player.playWhenReady = !player.playWhenReady
        showFeedback(icon = if (player.playWhenReady) Icons.Default.PlayArrow else Icons.Default.Pause)
        showControls()
    }

    fun seekBy(delta: Long) {
        val targetDuration = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val targetPosition = (player.currentPosition + delta).coerceIn(0L, targetDuration)
        player.seekTo(targetPosition)
        showFeedback(text = formatPlaybackPosition(targetPosition))
        showControls()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(playerFocusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (event.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                    false
                } else if (overlayVisible) {
                    if (event.type == KeyEventType.KeyDown) {
                        when (event.nativeKeyEvent.keyCode) {
                            android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                            android.view.KeyEvent.KEYCODE_ENTER -> onOverlayConfirm()
                            else -> Unit
                        }
                    }
                    true
                } else if (event.type != KeyEventType.KeyDown) {
                    false
                } else {
                    when (event.nativeKeyEvent.keyCode) {
                        android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                        android.view.KeyEvent.KEYCODE_ENTER,
                        android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            togglePlayback()
                            true
                        }
                        android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> {
                            player.playWhenReady = true
                            showFeedback(icon = Icons.Default.PlayArrow)
                            showControls()
                            true
                        }
                        android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            player.playWhenReady = false
                            showFeedback(icon = Icons.Default.Pause)
                            showControls()
                            true
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                        android.view.KeyEvent.KEYCODE_MEDIA_REWIND -> {
                            seekBy(-10_000L)
                            true
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
                        android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            seekBy(10_000L)
                            true
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (activeSkipTime != null) {
                                runCatching { skipButtonFocusRequester.requestFocus() }
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { surfaceView ->
                    SurfaceView(surfaceView).also { surface -> player.setVideoSurfaceView(surface) }
                },
                update = { player.setVideoSurfaceView(it) },
                modifier = if (videoAspectRatio > 0f) {
                    Modifier.aspectRatio(videoAspectRatio)
                } else {
                    Modifier.fillMaxSize()
                }
            )
        }
        feedbackIcon?.let { icon ->
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(76.dp)
                    .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(38.dp))
                    .padding(20.dp)
            )
        }
        feedbackText?.let { text ->
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 136.dp)
                    .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.45f to Color.Black.copy(alpha = 0.55f),
                                1f to Color.Black.copy(alpha = 0.92f)
                            )
                        )
                    )
                    .padding(start = 28.dp, end = 28.dp, top = 44.dp, bottom = 20.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(
                                    R.string.tv_watch_episode_language,
                                    episode,
                                    language.label(context)
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    PlayerProgressBar(
                        position = positionState,
                        duration = durationState,
                        modifier = Modifier.fillMaxWidth().height(5.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PlayerTimeText(position = positionState)
                        PlayerTimeText(position = durationState, hideWhenZero = true)
                    }
                }
            }
        }
        activeSkipTime?.takeIf { !overlayVisible }?.let { skipTime ->
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 32.dp, bottom = 132.dp)
            ) {
                Text(
                    text = if (skipButtonFocused) {
                        stringResource(R.string.tv_skip_hint_focused)
                    } else {
                        stringResource(R.string.tv_skip_hint_select)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .padding(start = 4.dp, bottom = 6.dp)
                        .background(Color.Black.copy(alpha = 0.68f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
                TvPrimaryButton(
                    text = stringResource(
                        if (skipTime.type == "op") R.string.tv_skip_intro else R.string.tv_skip_outro
                    ),
                    onClick = {
                        player.seekTo(skipTime.endTimeMs)
                        skipButtonFocused = false
                        runCatching { playerFocusRequester.requestFocus() }
                    },
                    modifier = Modifier
                        .focusRequester(skipButtonFocusRequester)
                        .onFocusChanged { skipButtonFocused = it.isFocused }
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) {
                                false
                            } else {
                                when (event.nativeKeyEvent.keyCode) {
                                    android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                                        skipButtonFocused = false
                                        runCatching { playerFocusRequester.requestFocus() }
                                        true
                                    }
                                    android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                                    android.view.KeyEvent.KEYCODE_MEDIA_REWIND -> {
                                        seekBy(-10_000L)
                                        true
                                    }
                                    android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
                                    android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                                        seekBy(10_000L)
                                        true
                                    }
                                    android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                        togglePlayback()
                                        true
                                    }
                                    android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                        player.playWhenReady = true
                                        showFeedback(icon = Icons.Default.PlayArrow)
                                        showControls()
                                        true
                                    }
                                    android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                        player.playWhenReady = false
                                        showFeedback(icon = Icons.Default.Pause)
                                        showControls()
                                        true
                                    }
                                    else -> false
                                }
                            }
                        }
                )
            }
        }
        if (resumeDecision == null) {
            TvChoiceDialog(
                title = stringResource(R.string.tv_resume_title),
                options = listOf(
                    stringResource(R.string.tv_resume_continue),
                    stringResource(R.string.tv_resume_restart)
                ),
                onSelect = { index ->
                    resumeDecision = index == 0
                },
                onDismiss = { resumeDecision = false }
            )
        }
    }
}

@Composable
private fun PlayerProgressBar(
    position: State<Long>,
    duration: State<Long>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val total = duration.value
        val current = position.value
        val progress = if (total > 0L) (current / total.toFloat()).coerceIn(0f, 1f) else 0f
        val radius = CornerRadius(size.height / 2f, size.height / 2f)

        drawRoundRect(color = Color.White.copy(alpha = 0.22f), cornerRadius = radius)
        if (progress > 0f) {
            drawRoundRect(
                color = ProxerRed,
                size = Size(size.width * progress, size.height),
                cornerRadius = radius
            )
        }
    }
}

@Composable
private fun PlayerTimeText(
    position: State<Long>,
    modifier: Modifier = Modifier,
    hideWhenZero: Boolean = false
) {
    val value = position.value
    if (hideWhenZero && value <= 0L) return

    Text(
        text = formatPlaybackPosition(value),
        color = Color.White.copy(alpha = 0.85f),
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier
    )
}

private fun formatPlaybackPosition(position: Long): String {
    val totalSeconds = position.coerceAtLeast(0L) / 1_000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
