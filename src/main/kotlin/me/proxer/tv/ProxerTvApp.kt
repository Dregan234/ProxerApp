@file:Suppress("FunctionNaming")

package me.proxer.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import me.proxer.app.R
import me.proxer.app.util.data.StorageHelper
import me.proxer.library.ProxerApi
import me.proxer.library.enums.AnimeLanguage
import me.proxer.tv.aniskip.AniListApi
import me.proxer.tv.aniskip.AniSkipApi
import me.proxer.tv.ui.ContentFocusRestorer
import me.proxer.tv.ui.LocalContentFocusRestorer
import me.proxer.tv.ui.RecompositionDebug
import me.proxer.tv.ui.components.TvCardShape
import me.proxer.tv.ui.components.TvFocusableContainer
import me.proxer.tv.ui.screens.AccountScreen
import me.proxer.tv.ui.screens.AiringScreen
import me.proxer.tv.ui.screens.BookmarksScreen
import me.proxer.tv.ui.screens.DetailScreen
import me.proxer.tv.ui.screens.HomeScreen
import me.proxer.tv.ui.screens.SearchScreen
import me.proxer.tv.ui.screens.WatchScreen
import me.proxer.tv.ui.theme.ProxerNearBlack
import me.proxer.tv.ui.theme.ProxerRed
import me.proxer.tv.ui.theme.ProxerRedDeep
import me.proxer.tv.ui.theme.ProxerSurface
import me.proxer.tv.ui.theme.ProxerTvTheme
import me.proxer.tv.ui.update.UpdateDialogHost
import me.proxer.tv.update.TvUpdateViewModel
import me.proxer.tv.update.UpdateRepository
import me.proxer.tv.update.UpdateUiState
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val HOME_ROUTE = "home"
const val SEARCH_ROUTE = "search"
const val AIRING_ROUTE = "airing"
const val BOOKMARKS_ROUTE = "bookmarks"
const val ACCOUNT_ROUTE = "account"
const val INFO_ROUTE = "info/{id}/{focusEpisode}"
const val WATCH_ROUTE = "watch/{id}/{episode}/{language}"

private val RailCollapsedWidth = 76.dp
private val RailExpandedWidth = 208.dp

private fun infoRoute(id: String, focusEpisode: Int = 0) = "info/${encode(id)}/$focusEpisode"

private fun watchRoute(id: String, episode: Int, language: AnimeLanguage) =
    "watch/${encode(id)}/$episode/${language.name}"

@Composable
fun ProxerTvApp(
    api: ProxerApi,
    storage: StorageHelper,
    aniListApi: AniListApi,
    aniSkipApi: AniSkipApi,
    updateRepository: UpdateRepository,
    initialRoute: String? = null
) {
    val context = LocalContext.current.applicationContext
    val factory = remember(api, storage, context) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                TvViewModel(api, storage, aniListApi, aniSkipApi, context) as T
        }
    }
    val viewModel: TvViewModel = viewModel(factory = factory)
    val updateFactory = remember(updateRepository, context) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                TvUpdateViewModel(updateRepository, context) as T
        }
    }
    val updateViewModel: TvUpdateViewModel = viewModel(factory = updateFactory)
    val updateState by updateViewModel.uiState.collectAsState()
    val navController = rememberNavController()
    val currentRoute by navController.currentBackStackEntryAsState()
    val isWatch = currentRoute?.destination?.route == WATCH_ROUTE
    val loggedIn by viewModel.isLoggedIn.collectAsState()
    val username by viewModel.username.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    var railFocusedRoute by remember { mutableStateOf<String?>(null) }
    val contentFocusRestorer = remember { ContentFocusRestorer() }

    LaunchedEffect(Unit) {
        updateViewModel.checkAutomatically()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) updateViewModel.onAppResumed()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(initialRoute) {
        if (initialRoute != null) navController.navigate(initialRoute)
    }

    RecompositionDebug.track("App")
    ProxerTvTheme {
        androidx.tv.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            colors = androidx.tv.material3.SurfaceDefaults.colors(
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground
            )
        ) {
            CompositionLocalProvider(LocalContentFocusRestorer provides contentFocusRestorer) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isWatch) {
                        TvNavHost(navController, viewModel, updateViewModel, Modifier.fillMaxSize())
                    } else {
                        val railExpanded = railFocusedRoute != null

                        Box(modifier = Modifier.fillMaxSize()) {
                            TvNavHost(
                                navController = navController,
                                viewModel = viewModel,
                                updateViewModel = updateViewModel,
                                modifier = Modifier.fillMaxSize().padding(start = RailCollapsedWidth)
                            )

                            AnimatedVisibility(
                                visible = railExpanded,
                                enter = fadeIn(tween(180)),
                                exit = fadeOut(tween(180))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.45f))
                                )
                            }

                            TvRail(
                                navController = navController,
                                loggedIn = loggedIn,
                                username = username,
                                expanded = railExpanded,
                                onItemFocusChanged = { destinationRoute, focused ->
                                    if (focused) {
                                        railFocusedRoute = destinationRoute
                                    } else if (railFocusedRoute == destinationRoute) {
                                        railFocusedRoute = null
                                    }
                                },
                                modifier = Modifier.align(Alignment.CenterStart)
                            )
                        }
                    }

                    if (!(isWatch && updateState is UpdateUiState.Available)) {
                        UpdateDialogHost(
                            state = updateState,
                            onUpdate = updateViewModel::startUpdate,
                            onSkip = updateViewModel::skipVersion,
                            onDismiss = updateViewModel::dismissDialog,
                            onOpenInstallSettings = updateViewModel::openInstallSettings
                        )
                    }
                }
            }
        }
    }
}

private data class RailDestination(val route: String, val labelRes: Int, val icon: ImageVector)

private val railDestinations = listOf(
    RailDestination(HOME_ROUTE, R.string.tv_nav_home, Icons.Default.Home),
    RailDestination(SEARCH_ROUTE, R.string.tv_nav_search, Icons.Default.Search),
    RailDestination(AIRING_ROUTE, R.string.tv_nav_airing, Icons.Default.LiveTv),
    RailDestination(BOOKMARKS_ROUTE, R.string.tv_nav_watchlist, Icons.Default.Bookmarks),
    RailDestination(ACCOUNT_ROUTE, R.string.tv_nav_account, Icons.Default.AccountCircle)
)

@Composable
private fun TvRail(
    navController: NavHostController,
    loggedIn: Boolean,
    username: String,
    expanded: Boolean,
    onItemFocusChanged: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val route = navController.currentBackStackEntryAsState().value?.destination?.route
    val selectedRoute = railDestinations.firstOrNull { it.route == route }?.route ?: HOME_ROUTE
    RecompositionDebug.track("Rail")
    val requesters = remember { railDestinations.associate { it.route to FocusRequester() } }
    val focusedRoutes = remember { mutableStateMapOf<String, Boolean>() }
    val scope = rememberCoroutineScope()
    var railHasFocus by remember { mutableStateOf(false) }
    val contentFocusRestorer = LocalContentFocusRestorer.current

    SideEffect {
        contentFocusRestorer?.focusRail = {
            val target = requesters[selectedRoute] ?: requesters[HOME_ROUTE]
            if (target != null) {
                runCatching { target.requestFocus() }
                true
            } else {
                false
            }
        }
    }
    DisposableEffect(contentFocusRestorer) {
        onDispose {
            if (contentFocusRestorer?.focusRail != null) {
                contentFocusRestorer?.focusRail = null
            }
        }
    }

    RailWidthContainer(expanded = expanded, modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(ProxerSurface, ProxerNearBlack.copy(alpha = 0.97f))
                    )
                )
                .padding(horizontal = 10.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = if (expanded) {
                    Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 10.dp)
                } else {
                    Modifier.width(56.dp).height(44.dp)
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(ProxerRedDeep, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_proxer),
                        contentDescription = "Proxer TV",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn(tween(140)),
                    exit = fadeOut(tween(90))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Proxer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "TV",
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                                color = ProxerRed,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            railDestinations.forEach { destination ->
                RailItem(
                    destination = destination,
                    selected = route == destination.route,
                    expanded = expanded,
                    focusRequester = requesters.getValue(destination.route),
                    onClick = {
                        if (destination.route != route) {
                            navController.navigate(destination.route) {
                                popUpTo(HOME_ROUTE) {
                                    saveState = true
                                    inclusive = false
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    onFocusChanged = { focused ->
                        if (focused) {
                            focusedRoutes[destination.route] = true
                            val wasInRail = railHasFocus
                            railHasFocus = true
                            if (!wasInRail && destination.route != selectedRoute) {
                                runCatching { requesters.getValue(selectedRoute).requestFocus() }
                            } else {
                                onItemFocusChanged(destination.route, true)
                            }
                        } else {
                            focusedRoutes.remove(destination.route)
                            onItemFocusChanged(destination.route, false)
                            scope.launch {
                                delay(80)
                                if (focusedRoutes.isEmpty()) railHasFocus = false
                            }
                        }
                    }
                )
            }

            Spacer(Modifier.weight(1f))

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(90))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (loggedIn) ProxerRed else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (loggedIn) {
                                stringResource(R.string.tv_logged_in)
                            } else {
                                stringResource(R.string.tv_guest_mode)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (loggedIn) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    if (loggedIn && username.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = username,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RailWidthContainer(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .width(RailExpandedWidth)
            .drawWithContent {
                val visibleWidth = if (expanded) size.width else RailCollapsedWidth.toPx()
                clipRect(right = visibleWidth) {
                    this@drawWithContent.drawContent()
                }
            }
    ) {
        content()
    }
}

@Composable
private fun RailItem(
    destination: RailDestination,
    selected: Boolean,
    expanded: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    } else {
        Color.Transparent
    }
    val focusedContainerColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val contentFocusRestorer = LocalContentFocusRestorer.current
    val label = stringResource(destination.labelRes)

    TvFocusableContainer(
        onClick = onClick,
        modifier = (if (expanded) Modifier.fillMaxWidth() else Modifier.width(56.dp))
            .height(54.dp)
            .focusRequester(focusRequester)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                    contentFocusRestorer?.restore?.invoke() == true
                } else {
                    false
                }
            }
            .onFocusChanged { onFocusChanged(it.isFocused) },
        containerColor = containerColor,
        focusedContainerColor = focusedContainerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (expanded) 16.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(90))
            ) {
                Row {
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = contentColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun TvNavHost(
    navController: NavHostController,
    viewModel: TvViewModel,
    updateViewModel: TvUpdateViewModel,
    modifier: Modifier
) {
    NavHost(navController = navController, startDestination = HOME_ROUTE, modifier = modifier) {
        composable(HOME_ROUTE) {
            HomeScreen(
                viewModel = viewModel,
                onAnimeSelected = { anime ->
                    viewModel.rememberAnime(anime)
                    navController.navigate(infoRoute(anime.id))
                },
                onContinueSelected = { entry ->
                    if (entry.language != null) {
                        navController.navigate(watchRoute(entry.entryId, entry.episode, entry.language))
                    } else {
                        navController.navigate(infoRoute(entry.entryId, entry.episode))
                    }
                },
                onBookmarkSelected = { bookmark ->
                    viewModel.rememberBookmark(bookmark)
                    navController.navigate(infoRoute(bookmark.entryId, bookmark.episode))
                }
            )
        }
        composable(SEARCH_ROUTE) {
            SearchScreen(
                viewModel = viewModel,
                onAnimeSelected = { anime ->
                    viewModel.rememberAnime(anime)
                    navController.navigate(infoRoute(anime.id))
                }
            )
        }
        composable(AIRING_ROUTE) {
            AiringScreen(
                viewModel = viewModel,
                onAnimeSelected = { entry ->
                    navController.navigate(infoRoute(entry.entryId))
                }
            )
        }
        composable(BOOKMARKS_ROUTE) {
            BookmarksScreen(
                viewModel = viewModel,
                onBookmarkSelected = { bookmark ->
                    viewModel.rememberBookmark(bookmark)
                    navController.navigate(infoRoute(bookmark.entryId, bookmark.episode))
                }
            )
        }
        composable(ACCOUNT_ROUTE) {
            AccountScreen(viewModel, updateViewModel)
        }
        composable(INFO_ROUTE) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val focusEpisode = entry.arguments?.getString("focusEpisode")?.toIntOrNull()?.takeIf { it > 0 }
            DetailScreen(
                entryId = id,
                focusEpisode = focusEpisode,
                viewModel = viewModel,
                onEpisodeSelected = { episode, language ->
                    navController.navigate(watchRoute(id, episode, language))
                },
                onRelatedSelected = { relatedId ->
                    navController.navigate(infoRoute(relatedId))
                }
            )
        }
        composable(WATCH_ROUTE) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val episode = entry.arguments?.getString("episode")?.toIntOrNull() ?: 1
            val language = entry.arguments?.getString("language")?.let {
                runCatching { AnimeLanguage.valueOf(it) }.getOrDefault(AnimeLanguage.ENGLISH_SUB)
            } ?: AnimeLanguage.ENGLISH_SUB
            WatchScreen(
                entryId = id,
                episode = episode,
                language = language,
                viewModel = viewModel,
                onAutoAdvance = { nextEpisode, nextLanguage ->
                    navController.navigate(watchRoute(id, nextEpisode, nextLanguage)) {
                        popUpTo(WATCH_ROUTE) { inclusive = true }
                    }
                },
                onExit = { navController.popBackStack() }
            )
            BackHandler {
                viewModel.cancelNextEpisodePreparation()
                navController.popBackStack()
            }
        }
    }
}

private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.toString())
