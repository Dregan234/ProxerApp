@file:Suppress("FunctionNaming")

package me.proxer.tv

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import me.proxer.app.util.data.StorageHelper
import me.proxer.library.ProxerApi
import me.proxer.library.enums.AnimeLanguage
import me.proxer.tv.aniskip.AniListApi
import me.proxer.tv.aniskip.AniSkipApi
import me.proxer.tv.ui.components.TvCardShape
import me.proxer.tv.ui.screens.AccountScreen
import me.proxer.tv.ui.screens.AiringScreen
import me.proxer.tv.ui.screens.BookmarksScreen
import me.proxer.tv.ui.screens.DetailScreen
import me.proxer.tv.ui.screens.HomeScreen
import me.proxer.tv.ui.screens.SearchScreen
import me.proxer.tv.ui.screens.WatchScreen
import me.proxer.tv.ui.theme.ProxerTvTheme
import me.proxer.tv.ui.update.UpdateDialogHost
import me.proxer.tv.update.TvUpdateViewModel
import me.proxer.tv.update.UpdateRepository
import me.proxer.tv.update.UpdateUiState
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

const val HOME_ROUTE = "home"
const val SEARCH_ROUTE = "search"
const val AIRING_ROUTE = "airing"
const val BOOKMARKS_ROUTE = "bookmarks"
const val ACCOUNT_ROUTE = "account"
const val INFO_ROUTE = "info/{id}/{focusEpisode}"
const val WATCH_ROUTE = "watch/{id}/{episode}/{language}"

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
    val factory = remember(api, storage) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                TvViewModel(api, storage, aniListApi, aniSkipApi) as T
        }
    }
    val viewModel: TvViewModel = viewModel(factory = factory)
    val updateFactory = remember(updateRepository) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                TvUpdateViewModel(updateRepository) as T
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

    ProxerTvTheme {
        androidx.tv.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            colors = androidx.tv.material3.SurfaceDefaults.colors(
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isWatch) {
                    TvNavHost(navController, viewModel, updateViewModel, Modifier.fillMaxSize())
                } else {
                    Row(modifier = Modifier.fillMaxSize()) {
                        TvRail(navController, loggedIn, username)
                        TvNavHost(
                            navController = navController,
                            viewModel = viewModel,
                            updateViewModel = updateViewModel,
                            modifier = Modifier.weight(1f).fillMaxHeight()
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

private data class RailDestination(val route: String, val label: String, val icon: ImageVector)

private val railDestinations = listOf(
    RailDestination(HOME_ROUTE, "Start", Icons.Default.Home),
    RailDestination(SEARCH_ROUTE, "Suche", Icons.Default.Search),
    RailDestination(AIRING_ROUTE, "Airing", Icons.Default.LiveTv),
    RailDestination(BOOKMARKS_ROUTE, "Merkliste", Icons.Default.Bookmarks),
    RailDestination(ACCOUNT_ROUTE, "Konto", Icons.Default.AccountCircle)
)

@Composable
private fun TvRail(navController: NavHostController, loggedIn: Boolean, username: String) {
    val route = navController.currentBackStackEntryAsState().value?.destination?.route

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(184.dp)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = "Proxer",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "TV",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(18.dp))

        railDestinations.forEach { destination ->
            RailItem(
                destination = destination,
                selected = route == destination.route,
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
                }
            )
        }

        Spacer(Modifier.weight(1f))

        Column(modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = if (loggedIn) "Angemeldet" else "Gastmodus",
                style = MaterialTheme.typography.labelLarge,
                color = if (loggedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (loggedIn && username.isNotBlank()) {
                Text(
                    text = username,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RailItem(
    destination: RailDestination,
    selected: Boolean,
    onClick: () -> Unit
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

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = CardDefaults.shape(shape = TvCardShape),
        colors = CardDefaults.colors(
            containerColor = containerColor,
            contentColor = contentColor,
            focusedContainerColor = focusedContainerColor,
            focusedContentColor = contentColor,
            pressedContainerColor = focusedContainerColor,
            pressedContentColor = contentColor
        ),
        scale = CardDefaults.scale(scale = 1f, focusedScale = 1.04f),
        border = CardDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), shape = TvCardShape)
        ),
        glow = CardDefaults.glow(
            focusedGlow = Glow(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), 8.dp)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = destination.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1
            )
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
                    if (entry.isLocal && entry.language != null) {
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
                viewModel = viewModel
            )
            BackHandler { navController.popBackStack() }
        }
    }
}

private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.toString())
