package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SleepTimerBottomSheet
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.SonicaTheme
import com.example.viewmodel.MusicViewModel

private const val ROUTE_HOME = "home"
private const val ROUTE_LIBRARY = "library"
private const val ROUTE_EQUALIZER = "equalizer"
private const val ROUTE_ALBUM_DETAIL = "album/{albumId}"

private data class TopNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SonicaApp()
        }
    }
}

@Composable
fun SonicaApp(viewModel: MusicViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }
    var isNowPlayingExpanded by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var showSleepSheet by rememberSaveable { mutableStateOf(false) }

    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    fun ensureNotificationPermissionIfNeeded() {
        if (!askedNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navItems = remember {
        listOf(
            TopNavItem(
                route = ROUTE_HOME,
                labelRes = R.string.nav_home,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home,
            ),
            TopNavItem(
                route = ROUTE_LIBRARY,
                labelRes = R.string.nav_library,
                selectedIcon = Icons.Rounded.LibraryMusic,
                unselectedIcon = Icons.Outlined.LibraryMusic,
            ),
            TopNavItem(
                route = ROUTE_EQUALIZER,
                labelRes = R.string.nav_equalizer,
                selectedIcon = Icons.Rounded.GraphicEq,
                unselectedIcon = Icons.Outlined.GraphicEq,
            ),
        )
    }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    SonicaTheme(darkTheme = uiState.darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 700.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!isWideScreen) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            uiState.playback.currentTrack?.let { activeTrack ->
                                MiniPlayerBar(
                                    track = activeTrack,
                                    isPlaying = uiState.playback.isPlaying,
                                    isFavorite = activeTrack.id in uiState.favoriteIds,
                                    positionMs = uiState.playback.positionMs,
                                    durationMs = uiState.playback.durationMs,
                                    loadEmbeddedArt = viewModel::loadEmbeddedArt,
                                    onOpenNowPlaying = { isNowPlayingExpanded = true },
                                    onTogglePlayPause = {
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.togglePlayPause()
                                    },
                                    onSkipNext = viewModel::skipNext,
                                    onToggleFavorite = { viewModel.toggleFavorite(activeTrack.id) },
                                )
                            }
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ) {
                                navItems.forEach { item ->
                                    val selected = currentRoute == item.route ||
                                        (item.route == ROUTE_HOME && currentRoute == ROUTE_ALBUM_DETAIL)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopTab(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = stringResource(item.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(item.labelRes)) },
                                        modifier = Modifier.testTag("nav_${item.route}"),
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isWideScreen) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route ||
                                    (item.route == ROUTE_HOME && currentRoute == ROUTE_ALBUM_DETAIL)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag("rail_${item.route}"),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(top = innerPadding.calculateTopPadding()),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        val contentBottomPadding = PaddingValues(
                            bottom = if (isWideScreen && uiState.playback.currentTrack != null) 96.dp
                            else innerPadding.calculateBottomPadding(),
                        )

                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME,
                            modifier = Modifier
                                .widthIn(max = 880.dp)
                                .fillMaxSize(),
                        ) {
                            composable(ROUTE_HOME) {
                                HomeScreen(
                                    uiState = uiState,
                                    bottomInsetPadding = contentBottomPadding,
                                    loadEmbeddedArt = viewModel::loadEmbeddedArt,
                                    onPlayTrack = { track, list ->
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.playTrackFromList(track, list)
                                    },
                                    onPlayAll = { shuffle ->
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.playAllTracks(shuffle)
                                    },
                                    onOpenAlbum = { album ->
                                        navController.navigate("album/${album.id}")
                                    },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onAddToQueue = viewModel::addToQueue,
                                    onToggleTheme = viewModel::toggleTheme,
                                )
                            }

                            composable(ROUTE_LIBRARY) {
                                LibraryScreen(
                                    uiState = uiState,
                                    bottomInsetPadding = contentBottomPadding,
                                    loadEmbeddedArt = viewModel::loadEmbeddedArt,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onFilterChange = viewModel::updateLibraryFilter,
                                    onImportUris = viewModel::importLocalAudio,
                                    onPlayTrack = { track, list ->
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.playTrackFromList(track, list)
                                    },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onAddToQueue = viewModel::addToQueue,
                                    onRemoveImported = viewModel::removeImportedTrack,
                                )
                            }

                            composable(ROUTE_EQUALIZER) {
                                EqualizerScreen(
                                    equalizer = uiState.equalizer,
                                    sleepTimerRemainingSec = uiState.playback.sleepTimerRemainingSec,
                                    sleepAtEndOfTrack = uiState.playback.sleepAtEndOfTrack,
                                    bottomInsetPadding = contentBottomPadding,
                                    onToggleEnabled = viewModel::setEqEnabled,
                                    onSelectPreset = viewModel::selectEqPreset,
                                    onBandLevelChange = viewModel::setEqBandLevel,
                                    onBassBoostChange = viewModel::setBassBoost,
                                    onOpenSleepTimer = { showSleepSheet = true },
                                )
                            }

                            composable(
                                route = ROUTE_ALBUM_DETAIL,
                                arguments = listOf(navArgument("albumId") { type = NavType.StringType }),
                            ) { backStack ->
                                val albumId = backStack.arguments?.getString("albumId")
                                val album = uiState.albums.find { it.id == albumId } ?: uiState.albums.first()
                                AlbumDetailScreen(
                                    album = album,
                                    uiState = uiState,
                                    bottomInsetPadding = contentBottomPadding,
                                    loadEmbeddedArt = viewModel::loadEmbeddedArt,
                                    onBack = { navController.popBackStack() },
                                    onPlayAlbum = { shuffle ->
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.playAlbum(album, shuffle)
                                    },
                                    onPlayTrack = { track, list ->
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.playTrackFromList(track, list)
                                    },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onAddToQueue = viewModel::addToQueue,
                                )
                            }
                        }

                        if (isWideScreen) {
                            uiState.playback.currentTrack?.let { activeTrack ->
                                MiniPlayerBar(
                                    track = activeTrack,
                                    isPlaying = uiState.playback.isPlaying,
                                    isFavorite = activeTrack.id in uiState.favoriteIds,
                                    positionMs = uiState.playback.positionMs,
                                    durationMs = uiState.playback.durationMs,
                                    loadEmbeddedArt = viewModel::loadEmbeddedArt,
                                    onOpenNowPlaying = { isNowPlayingExpanded = true },
                                    onTogglePlayPause = {
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.togglePlayPause()
                                    },
                                    onSkipNext = viewModel::skipNext,
                                    onToggleFavorite = { viewModel.toggleFavorite(activeTrack.id) },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .widthIn(max = 620.dp)
                                        .navigationBarsPadding(),
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = isNowPlayingExpanded && uiState.playback.currentTrack != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                BackHandler {
                    isNowPlayingExpanded = false
                }
                uiState.playback.currentTrack?.let { currentTrack ->
                    NowPlayingScreen(
                        track = currentTrack,
                        playback = uiState.playback,
                        isFavorite = currentTrack.id in uiState.favoriteIds,
                        loadEmbeddedArt = viewModel::loadEmbeddedArt,
                        onCollapse = { isNowPlayingExpanded = false },
                        onTogglePlayPause = {
                            ensureNotificationPermissionIfNeeded()
                            viewModel.togglePlayPause()
                        },
                        onSeekTo = viewModel::seekTo,
                        onSkipNext = viewModel::skipNext,
                        onSkipPrevious = viewModel::skipPrevious,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onToggleFavorite = { viewModel.toggleFavorite(currentTrack.id) },
                        onOpenQueue = { showQueueSheet = true },
                        onOpenEqualizer = {
                            isNowPlayingExpanded = false
                            navigateTopTab(ROUTE_EQUALIZER)
                        },
                        onOpenSleepTimer = { showSleepSheet = true },
                    )
                }
            }

            if (showQueueSheet) {
                QueueBottomSheet(
                    queue = uiState.playback.queue,
                    currentIndex = uiState.playback.currentIndex,
                    isPlaying = uiState.playback.isPlaying,
                    loadEmbeddedArt = viewModel::loadEmbeddedArt,
                    onSelectIndex = { index ->
                        viewModel.playQueueIndex(index)
                        showQueueSheet = false
                    },
                    onRemoveIndex = viewModel::removeFromQueue,
                    onDismiss = { showQueueSheet = false },
                )
            }

            if (showSleepSheet) {
                SleepTimerBottomSheet(
                    remainingSeconds = uiState.playback.sleepTimerRemainingSec,
                    sleepAtEndOfTrack = uiState.playback.sleepAtEndOfTrack,
                    onSelectMinutes = viewModel::startSleepTimer,
                    onSelectEndOfTrack = viewModel::setSleepAtEndOfTrack,
                    onCancel = viewModel::cancelSleepTimer,
                    onDismiss = { showSleepSheet = false },
                )
            }
        }
    }
}
