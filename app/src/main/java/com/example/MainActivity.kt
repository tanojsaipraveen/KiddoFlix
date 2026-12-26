package com.example

import android.app.ActivityManager
import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.util.AppUpdateInstaller
import java.io.File
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.remote.YouTubeUrlParser
import com.example.ui.screens.AddVideoScreen
import com.example.ui.screens.BrowseKidsScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KiddoSplashOverlay
import com.example.ui.screens.MyVideosScreen
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.ParentPinGate
import com.example.ui.screens.PlayerScreen
import com.example.ui.theme.AdaptiveSystemBars
import com.example.ui.theme.KiddoFlixTheme
import com.example.ui.theme.resolveDarkTheme
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.viewmodel.AppUpdateUiState
import com.example.ui.viewmodel.BrowseViewModel
import com.example.ui.viewmodel.DownloadsViewModel
import com.example.ui.viewmodel.KiddoFlixViewModelFactory
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.ParentViewModel
import com.example.ui.viewmodel.PlayerViewModel
import com.example.util.PipController

private object Routes {
    const val HOME = "home"
    const val BROWSE = "browse"
    const val MY_VIDEOS = "my_videos"
    const val DOWNLOADS = "downloads"
    const val PARENTS = "parents"
    const val ADD_VIDEO = "add_video/{tab}"
    const val PLAYER = "player/{videoId}?playlistId={playlistId}&favoritesOnly={favoritesOnly}&startFullscreen={startFullscreen}"

    fun addVideo(tab: Int = 0) = "add_video/$tab"
    fun player(
        videoId: Long,
        playlistId: Long = -1L,
        favoritesOnly: Boolean = false,
        startFullscreen: Boolean = false
    ) = "player/$videoId?playlistId=$playlistId&favoritesOnly=$favoritesOnly&startFullscreen=$startFullscreen"
}

private data class TopTab(
    val route: String,
    val label: String,
    val compactLabel: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopTabs = listOf(
    TopTab(Routes.HOME, "Home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    TopTab(Routes.BROWSE, "Browse", "Browse", Icons.Rounded.Explore, Icons.Outlined.Explore),
    TopTab(Routes.MY_VIDEOS, "My Videos", "Videos", Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary),
    TopTab(Routes.DOWNLOADS, "Downloads", "Offline", Icons.Rounded.Download, Icons.Outlined.Download),
    TopTab(Routes.PARENTS, "Parents", "Parents", Icons.Rounded.Shield, Icons.Outlined.Shield)
)

class MainActivity : ComponentActivity() {
    private var pendingSharedUrl by mutableStateOf<String?>(null)
    private var pendingWidgetPlay by mutableStateOf<Pair<Long, Boolean>?>(null)
    private var pendingShortcutAction by mutableStateOf<String?>(null)
    private var isInPipMode by mutableStateOf(false)
    private var pipCommandEvent by mutableStateOf<Pair<Long, Int>?>(null)

    private var pipParamsProvider: (() -> PictureInPictureParams?)? = null
    private var canAutoEnterPipProvider: () -> Boolean = { false }

    private val pipControlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != PipController.ACTION_PIP_CONTROL) return
            val cmd = intent.getIntExtra(PipController.EXTRA_PIP_COMMAND, -1)
            if (cmd > 0) {
                pipCommandEvent = System.nanoTime() to cmd
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        ContextCompat.registerReceiver(
            this,
            pipControlReceiver,
            IntentFilter(PipController.ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        handleIncomingIntent(intent)

        val app = application as KiddoFlixApp
        val factory = KiddoFlixViewModelFactory(app)

        setContent {
            val parentPrefs by app.parentPreferences.settings.collectAsStateWithLifecycle(
                initialValue = com.example.data.preferences.ParentSettings()
            )
            val isDarkTheme = resolveDarkTheme(parentPrefs.themeMode)

            KiddoFlixTheme(darkTheme = isDarkTheme) {
                var isScreenPinned by remember { mutableStateOf(checkIsLockTaskActive()) }

                val toggleScreenPin = {
                    if (checkIsLockTaskActive()) {
                        runCatching { stopLockTask() }
                        isScreenPinned = false
                    } else {
                        runCatching { startLockTask() }
                        isScreenPinned = true
                    }
                }

                val isDirectLaunch = pendingSharedUrl != null || pendingWidgetPlay != null || pendingShortcutAction != null
                var showSplash by rememberSaveable {
                    mutableStateOf(savedInstanceState == null && !isDirectLaunch)
                }
                var isRevealingMain by rememberSaveable { mutableStateOf(!showSplash) }

                val mainContentScale by animateFloatAsState(
                    targetValue = if (isRevealingMain) 1f else 0.96f,
                    animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing),
                    label = "main_content_scale"
                )
                val mainContentAlpha by animateFloatAsState(
                    targetValue = if (isRevealingMain) 1f else 0.72f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                    label = "main_content_alpha"
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = mainContentScale
                                scaleY = mainContentScale
                                alpha = mainContentAlpha
                            }
                    ) {
                        KiddoFlixRoot(
                            factory = factory,
                            isDarkTheme = isDarkTheme,
                            isSplashVisible = showSplash,
                            isScreenPinned = isScreenPinned,
                            isInPipMode = isInPipMode,
                            pipCommandEvent = pipCommandEvent,
                            onConsumePipCommand = { pipCommandEvent = null },
                            onRegisterPipCallbacks = { paramsProvider, canAutoEnter ->
                                pipParamsProvider = paramsProvider
                                canAutoEnterPipProvider = canAutoEnter
                            },
                            onEnterPip = { params ->
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    runCatching { enterPictureInPictureMode(params) }
                                }
                            },
                            onToggleScreenPin = toggleScreenPin,
                            incomingSharedUrl = pendingSharedUrl,
                            onConsumeSharedUrl = { pendingSharedUrl = null },
                            incomingWidgetPlay = pendingWidgetPlay,
                            onConsumeWidgetPlay = { pendingWidgetPlay = null },
                            incomingShortcutAction = pendingShortcutAction,
                            onConsumeShortcutAction = { pendingShortcutAction = null }
                        )
                    }

                    if (showSplash) {
                        KiddoSplashOverlay(
                            onTransitionStart = { isRevealingMain = true },
                            onFinished = {
                                isRevealingMain = true
                                showSplash = false
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipControlReceiver) }
        super.onDestroy()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            if (canAutoEnterPipProvider() && PipController.isPipSupported(this)) {
                pipParamsProvider?.invoke()?.let { params ->
                    runCatching { enterPictureInPictureMode(params) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        when {
            intent?.action == com.example.widget.KiddoFlixWidgetProvider.ACTION_PLAY_WIDGET_VIDEO -> {
                val videoId = intent.getLongExtra(
                    com.example.widget.KiddoFlixWidgetProvider.EXTRA_VIDEO_ID,
                    -1L
                )
                val startFullscreen = intent.getBooleanExtra(
                    com.example.widget.KiddoFlixWidgetProvider.EXTRA_START_FULLSCREEN,
                    true
                )
                if (videoId > 0L) {
                    pendingWidgetPlay = videoId to startFullscreen
                }
                intent.removeExtra(com.example.widget.KiddoFlixWidgetProvider.EXTRA_VIDEO_ID)
                intent.action = Intent.ACTION_MAIN
            }
            intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                val extractedUrl = YouTubeUrlParser.extractSharedUrl(sharedText)
                if (!extractedUrl.isNullOrBlank()) {
                    pendingSharedUrl = extractedUrl
                }
                // Clear consumed intent extra so screen rotation does not re-trigger the share sheet import
                intent.removeExtra(Intent.EXTRA_TEXT)
                intent.action = Intent.ACTION_MAIN
            }
            intent?.action in listOf(
                ACTION_SHORTCUT_CONTINUE,
                ACTION_SHORTCUT_FAVORITES,
                ACTION_SHORTCUT_OFFLINE
            ) -> {
                pendingShortcutAction = intent?.action
                intent?.action = Intent.ACTION_MAIN
            }
        }
    }

    companion object {
        const val ACTION_SHORTCUT_CONTINUE = "com.example.action.SHORTCUT_CONTINUE"
        const val ACTION_SHORTCUT_FAVORITES = "com.example.action.SHORTCUT_FAVORITES"
        const val ACTION_SHORTCUT_OFFLINE = "com.example.action.SHORTCUT_OFFLINE"
    }

    private fun checkIsLockTaskActive(): Boolean {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }
}

@Composable
private fun KiddoFlixRoot(
    factory: KiddoFlixViewModelFactory,
    isDarkTheme: Boolean,
    isSplashVisible: Boolean,
    isScreenPinned: Boolean,
    isInPipMode: Boolean,
    pipCommandEvent: Pair<Long, Int>?,
    onConsumePipCommand: () -> Unit,
    onRegisterPipCallbacks: ((() -> PictureInPictureParams?)?, () -> Boolean) -> Unit,
    onEnterPip: (PictureInPictureParams) -> Unit,
    onToggleScreenPin: () -> Unit,
    incomingSharedUrl: String?,
    onConsumeSharedUrl: () -> Unit,
    incomingWidgetPlay: Pair<Long, Boolean>?,
    onConsumeWidgetPlay: () -> Unit,
    incomingShortcutAction: String?,
    onConsumeShortcutAction: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeSharedUrlForAddScreen by remember { mutableStateOf<String?>(null) }
    var pendingPlayerMessage by remember { mutableStateOf<String?>(null) }

    val libraryViewModel: LibraryViewModel = viewModel(factory = factory)
    val browseViewModel: BrowseViewModel = viewModel(factory = factory)
    val downloadsViewModel: DownloadsViewModel = viewModel(factory = factory)
    val parentViewModel: ParentViewModel = viewModel(factory = factory)
    val playerViewModel: PlayerViewModel = viewModel(factory = factory)

    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val browseState by browseViewModel.uiState.collectAsStateWithLifecycle()
    val downloadsState by downloadsViewModel.uiState.collectAsStateWithLifecycle()
    val parentState by parentViewModel.uiState.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val previewState by parentViewModel.previewState.collectAsStateWithLifecycle()
    val isBusyAdding by parentViewModel.isBusyAdding.collectAsStateWithLifecycle()
    val addError by parentViewModel.addError.collectAsStateWithLifecycle()
    val isVerifyingChannel by parentViewModel.isVerifyingChannel.collectAsStateWithLifecycle()
    val channelError by parentViewModel.channelError.collectAsStateWithLifecycle()
    val updateState by parentViewModel.updateState.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val rootScope = rememberCoroutineScope()
    var lastLaunchedInstallToken by remember { mutableLongStateOf(0L) }
    var waitingForRootInstallPerm by remember { mutableStateOf(false) }
    var dismissedPermDialogToken by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        parentViewModel.autoCheckForUpdateOnStart()
    }

    LaunchedEffect(updateState) {
        val state = updateState
        if (state is AppUpdateUiState.ReadyToInstall &&
            !state.needsPermission &&
            state.installToken != lastLaunchedInstallToken
        ) {
            lastLaunchedInstallToken = state.installToken
            AppUpdateInstaller.launchPackageInstaller(context, File(state.apkPath))
                .onFailure { err ->
                    pendingPlayerMessage = err.message ?: "Could not open Android installer."
                }
        }
    }

    DisposableEffect(lifecycleOwner, waitingForRootInstallPerm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && waitingForRootInstallPerm) {
                waitingForRootInstallPerm = false
                parentViewModel.onInstallPermissionUpdated(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(parentState.feedbackMessage) {
        parentState.feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            parentViewModel.clearFeedback()
        }
    }
    LaunchedEffect(browseState.feedbackMessage) {
        browseState.feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            browseViewModel.clearFeedback()
        }
    }
    LaunchedEffect(downloadsState.statusMessage) {
        downloadsState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            downloadsViewModel.clearStatusMessage()
        }
    }
    LaunchedEffect(pendingPlayerMessage) {
        pendingPlayerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            pendingPlayerMessage = null
        }
    }
    LaunchedEffect(incomingSharedUrl) {
        if (!incomingSharedUrl.isNullOrBlank()) {
            activeSharedUrlForAddScreen = incomingSharedUrl
            parentViewModel.resetPreview()
            onConsumeSharedUrl()
            navController.navigate(Routes.addVideo(0)) {
                launchSingleTop = true
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val showTopLevelNav = !isInPipMode && TopTabs.any { it.route == currentRoute }
    val isPlayerRoute = currentRoute?.startsWith("player/") == true
    val isDarkSystemBarScreen =
        isDarkTheme || (isPlayerRoute && (!playerState.isTimeLimitReached || playerState.isBedtimeLocked))
    AdaptiveSystemBars(darkBackground = isDarkSystemBarScreen)

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openPlayer: (Long, Long, Boolean, Boolean) -> Unit = { videoId, playlistId, favoritesOnly, startFullscreen ->
        playerViewModel.loadQueue(
            startVideoId = videoId,
            playlistId = if (playlistId > 0L) playlistId else null,
            favoritesOnly = favoritesOnly
        )
        navController.navigate(Routes.player(videoId, playlistId, favoritesOnly, startFullscreen)) {
            launchSingleTop = true
        }
    }

    LaunchedEffect(incomingWidgetPlay) {
        incomingWidgetPlay?.let { (videoId, startFullscreen) ->
            onConsumeWidgetPlay()
            openPlayer(videoId, -1L, false, startFullscreen)
        }
    }

    LaunchedEffect(incomingShortcutAction, libraryState.isLoading) {
        val action = incomingShortcutAction ?: return@LaunchedEffect
        if (libraryState.isLoading && action == MainActivity.ACTION_SHORTCUT_CONTINUE) return@LaunchedEffect
        onConsumeShortcutAction()
        when (action) {
            MainActivity.ACTION_SHORTCUT_CONTINUE -> {
                val resumeVideo = libraryState.continueWatching.firstOrNull()
                if (resumeVideo != null) {
                    openPlayer(resumeVideo.id, -1L, false, false)
                } else {
                    navigateToTab(Routes.HOME)
                }
            }
            MainActivity.ACTION_SHORTCUT_FAVORITES -> {
                libraryViewModel.setMyVideosFavoritesOnly(true)
                navigateToTab(Routes.MY_VIDEOS)
            }
            MainActivity.ACTION_SHORTCUT_OFFLINE -> {
                navigateToTab(Routes.DOWNLOADS)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp
        val gridColumns = when {
            maxWidth >= 900.dp -> 3
            maxWidth >= 600.dp -> 2
            else -> 1
        }

        Row(modifier = Modifier.fillMaxSize()) {
            // Adaptive NavigationRail on tablets/foldables
            if (isWideScreen && showTopLevelNav) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    TopTabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("rail_${tab.route}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!isWideScreen && showTopLevelNav) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            TopTabs.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.compactLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (currentRoute?.startsWith("player/") == true) androidx.compose.foundation.layout.PaddingValues(0.dp) else innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                uiState = libraryState,
                                isWideScreen = isWideScreen,
                                gridColumns = gridColumns,
                                isScreenPinned = isScreenPinned,
                                onSearchChange = libraryViewModel::setSearchQuery,
                                onCategoryClick = libraryViewModel::selectCategory,
                                onClearFilters = libraryViewModel::clearFilters,
                                onVideoClick = { video -> openPlayer(video.id, -1L, false, false) },
                                onToggleFavorite = libraryViewModel::toggleFavorite,
                                onOpenAddVideo = { navController.navigate(Routes.addVideo(0)) },
                                onOpenParentSetup = { navigateToTab(Routes.PARENTS) },
                                onDismissParentTip = libraryViewModel::dismissParentTip,
                                onSeeAllVideos = {
                                    libraryViewModel.setMyVideosFavoritesOnly(false)
                                    navigateToTab(Routes.MY_VIDEOS)
                                },
                                onSeeFavorites = {
                                    libraryViewModel.setMyVideosFavoritesOnly(true)
                                    navigateToTab(Routes.MY_VIDEOS)
                                },
                                onImportLocal = { navController.navigate(Routes.addVideo(2)) },
                                onSelectProfile = parentViewModel::selectProfile
                            )
                        }

                        composable(Routes.BROWSE) {
                            BrowseKidsScreen(
                                uiState = browseState,
                                isWideScreen = isWideScreen,
                                gridColumns = gridColumns,
                                onEnsureLoaded = browseViewModel::ensureLoaded,
                                onSelectCategory = browseViewModel::selectCategory,
                                onSelectChannel = browseViewModel::selectChannel,
                                onSearchQueryChange = browseViewModel::onSearchQueryChange,
                                onClearSearch = browseViewModel::clearSearch,
                                onRetry = browseViewModel::retry,
                                onPlayVideo = { video ->
                                    browseViewModel.saveAndPlay(video) { videoId ->
                                        openPlayer(videoId, -1L, false, false)
                                    }
                                },
                                onSaveVideo = browseViewModel::saveToLibrary
                            )
                        }

                        composable(Routes.MY_VIDEOS) {
                            MyVideosScreen(
                                uiState = libraryState,
                                isWideScreen = isWideScreen,
                                gridColumns = gridColumns,
                                onSearchChange = libraryViewModel::setSearchQuery,
                                onSelectCategory = libraryViewModel::selectCategory,
                                onSelectPlaylist = libraryViewModel::selectPlaylist,
                                onSetFavoritesOnly = libraryViewModel::setMyVideosFavoritesOnly,
                                onVideoClick = { video, playlistId ->
                                    openPlayer(
                                        video.id,
                                        playlistId ?: -1L,
                                        libraryState.myVideosFavoritesOnly && playlistId == null,
                                        false
                                    )
                                },
                                onToggleFavorite = libraryViewModel::toggleFavorite,
                                onOpenAddVideo = { navController.navigate(Routes.addVideo(0)) },
                                onImportLocal = { navController.navigate(Routes.addVideo(2)) }
                            )
                        }

                        composable(Routes.DOWNLOADS) {
                            LaunchedEffect(Unit) { downloadsViewModel.refreshStorageUsage() }
                            DownloadsScreen(
                                uiState = downloadsState,
                                onPlayOffline = { video -> openPlayer(video.id, -1L, false, false) },
                                onPauseDownload = downloadsViewModel::pauseDownload,
                                onResumeDownload = downloadsViewModel::resumeDownload,
                                onCancelDownload = { taskId ->
                                    if (parentState.settings.hasPin && !parentState.isUnlocked) {
                                        pendingPlayerMessage = "Enter Parent PIN to remove downloads."
                                        navigateToTab(Routes.PARENTS)
                                    } else {
                                        downloadsViewModel.cancelDownload(taskId)
                                    }
                                },
                                onDeleteOfflineVideo = { video ->
                                    if (parentState.settings.hasPin && !parentState.isUnlocked) {
                                        pendingPlayerMessage = "Enter Parent PIN to remove offline videos."
                                        navigateToTab(Routes.PARENTS)
                                    } else {
                                        downloadsViewModel.deleteOfflineVideo(video)
                                    }
                                },
                                onImportLocal = { navController.navigate(Routes.addVideo(2)) },
                                onAddDirectUrl = { navController.navigate(Routes.addVideo(1)) }
                            )
                        }

                        composable(Routes.PARENTS) {
                            if (!parentState.isUnlocked) {
                                ParentPinGate(
                                    hasExistingPin = parentState.settings.hasPin,
                                    pinLockoutUntilMs = parentState.settings.pinLockoutUntilMs,
                                    errorMessage = parentState.pinError,
                                    onSubmitPin = parentViewModel::unlockWithPin,
                                    onSetupPin = parentViewModel::setupNewPin,
                                    onResetForgottenPin = parentViewModel::resetForgottenPin,
                                    onForgotPinFailed = parentViewModel::recordForgotPinFailure,
                                    onClearError = parentViewModel::clearPinError,
                                    onBackToKids = { navigateToTab(Routes.HOME) }
                                )
                            } else {
                                ParentDashboardScreen(
                                    uiState = parentState,
                                    isScreenPinned = isScreenPinned,
                                    onToggleScreenPin = onToggleScreenPin,
                                    onLockParentArea = parentViewModel::lockParentArea,
                                    onOpenAddVideo = { tab -> navController.navigate(Routes.addVideo(tab)) },
                                    onOpenDownloads = { navigateToTab(Routes.DOWNLOADS) },
                                    onPlayVideo = { video -> openPlayer(video.id, -1L, false, false) },
                                    onEditVideo = parentViewModel::updateVideoDetails,
                                    onObservePlaylistIdsForVideo = parentViewModel::observePlaylistIdsForVideo,
                                    onDeleteVideo = parentViewModel::deleteVideo,
                                    onCreatePlaylist = parentViewModel::createPlaylist,
                                    onUpdatePlaylist = parentViewModel::renamePlaylist,
                                    onDeletePlaylist = parentViewModel::deletePlaylist,
                                    onObservePlaylistVideos = parentViewModel::observeVideosForPlaylist,
                                    onToggleVideoInPlaylist = parentViewModel::toggleVideoInPlaylist,
                                    onAddCategory = parentViewModel::addCategory,
                                    onUpdateCategory = parentViewModel::updateCategory,
                                    onDeleteCategory = parentViewModel::deleteCategory,
                                    onSetDailyLimit = parentViewModel::setDailyLimitMinutes,
                                    onResetTodayUsage = parentViewModel::resetTodayUsage,
                                    onSetBedtime = parentViewModel::setBedtime,
                                    onSetAutoPlayNext = parentViewModel::setAutoPlayNext,
                                    onSetAllowExternalLinks = parentViewModel::setAllowExternalLinks,
                                    onSetWifiOnlyDownloads = parentViewModel::setWifiOnlyDownloads,
                                    onSetThemeMode = parentViewModel::setThemeMode,
                                    onSetFinishCurrentVideo = parentViewModel::setFinishCurrentVideoEnabled,
                                    isVerifyingChannel = isVerifyingChannel,
                                    channelError = channelError,
                                    onToggleBuiltInChannel = parentViewModel::toggleBuiltInChannel,
                                    onAddCustomChannel = parentViewModel::addCustomChannel,
                                    onRemoveCustomChannel = parentViewModel::removeCustomChannel,
                                    onClearChannelError = parentViewModel::clearChannelError,
                                    onSelectProfile = parentViewModel::selectProfile,
                                    onAddProfile = parentViewModel::addKidProfile,
                                    onUpdateProfile = parentViewModel::updateKidProfile,
                                    onDeleteProfile = parentViewModel::deleteKidProfile,
                                    onSetWidgetFavoritesOnly = parentViewModel::setWidgetFavoritesOnly,
                                    updateState = updateState,
                                    onCheckForUpdate = { parentViewModel.checkForAppUpdate(isAutoCheck = false) },
                                    onStartInAppUpdate = parentViewModel::startInAppUpdate,
                                    onCancelInAppUpdate = parentViewModel::cancelInAppUpdate,
                                    onInstallPermissionUpdated = parentViewModel::onInstallPermissionUpdated,
                                    onChangePin = parentViewModel::setupNewPin,
                                    onClearHistory = parentViewModel::clearWatchHistory
                                )
                            }
                        }

                        composable(
                            route = Routes.ADD_VIDEO,
                            arguments = listOf(navArgument("tab") { type = NavType.IntType })
                        ) { entry ->
                            val initialTab = entry.arguments?.getInt("tab") ?: 0
                            if (parentState.settings.hasPin && !parentState.isUnlocked) {
                                ParentPinGate(
                                    hasExistingPin = true,
                                    pinLockoutUntilMs = parentState.settings.pinLockoutUntilMs,
                                    errorMessage = parentState.pinError,
                                    onSubmitPin = parentViewModel::unlockWithPin,
                                    onSetupPin = parentViewModel::setupNewPin,
                                    onResetForgottenPin = parentViewModel::resetForgottenPin,
                                    onForgotPinFailed = parentViewModel::recordForgotPinFailure,
                                    onClearError = parentViewModel::clearPinError,
                                    onBackToKids = {
                                        activeSharedUrlForAddScreen = null
                                        navController.popBackStack()
                                    }
                                )
                            } else {
                                AddVideoScreen(
                                    initialTab = initialTab,
                                    initialYouTubeUrl = activeSharedUrlForAddScreen,
                                    categories = parentState.categories,
                                    playlists = parentState.playlists,
                                    previewState = previewState,
                                    isBusy = isBusyAdding,
                                    errorMessage = addError,
                                    onFetchYouTubePreview = parentViewModel::fetchYouTubePreview,
                                    onSaveYouTubeVideo = { preview, title, catId, plIds ->
                                        parentViewModel.saveYouTubeVideo(preview, title, catId, plIds) {
                                            activeSharedUrlForAddScreen = null
                                            navController.popBackStack()
                                        }
                                    },
                                    onEnqueueDirectDownload = { title, source, url, catId, plIds ->
                                        parentViewModel.enqueueDirectDownload(title, source, url, catId, plIds) {
                                            activeSharedUrlForAddScreen = null
                                            downloadsViewModel.refreshStorageUsage()
                                            navigateToTab(Routes.DOWNLOADS)
                                        }
                                    },
                                    onImportLocalVideo = { uri, title, catId, plIds ->
                                        parentViewModel.importLocalVideo(uri, title, catId, plIds) {
                                            activeSharedUrlForAddScreen = null
                                            downloadsViewModel.refreshStorageUsage()
                                            navigateToTab(Routes.DOWNLOADS)
                                        }
                                    },
                                    onResetPreview = parentViewModel::resetPreview,
                                    onBack = {
                                        activeSharedUrlForAddScreen = null
                                        parentViewModel.resetPreview()
                                        navController.popBackStack()
                                    }
                                )
                            }
                        }

                        composable(
                            route = Routes.PLAYER,
                            arguments = listOf(
                                navArgument("videoId") { type = NavType.LongType },
                                navArgument("playlistId") { type = NavType.LongType; defaultValue = -1L },
                                navArgument("favoritesOnly") { type = NavType.BoolType; defaultValue = false },
                                navArgument("startFullscreen") { type = NavType.BoolType; defaultValue = false }
                            )
                        ) { entry ->
                            val startFullscreen = entry.arguments?.getBoolean("startFullscreen") ?: false
                            PlayerScreen(
                                uiState = playerState,
                                isScreenPinned = isScreenPinned,
                                onToggleScreenPin = onToggleScreenPin,
                                onBack = { navController.popBackStack() },
                                onParentUnlock = {
                                    navController.popBackStack()
                                    navigateToTab(Routes.PARENTS)
                                },
                                onNext = playerViewModel::playNext,
                                onPrevious = playerViewModel::playPrevious,
                                onToggleFavorite = playerViewModel::toggleFavoriteCurrent,
                                onToggleAutoPlay = playerViewModel::toggleAutoPlayLocal,
                                onSaveProgress = playerViewModel::saveProgress,
                                onRecordWatchedSeconds = playerViewModel::recordWatchedSeconds,
                                initialFullscreen = startFullscreen,
                                isInPipMode = isInPipMode,
                                pipCommandEvent = pipCommandEvent,
                                onConsumePipCommand = onConsumePipCommand,
                                onRegisterPipCallbacks = onRegisterPipCallbacks,
                                onEnterPip = onEnterPip,
                                onShowMessage = { msg -> pendingPlayerMessage = msg },
                                onSetDefaultSleepTimer = playerViewModel::setDefaultSleepTimerMinutes,
                                onVideoFinished = playerViewModel::onCurrentVideoFinished,
                                onToggleLoopOne = playerViewModel::toggleLoopOne,
                                onToggleShuffle = playerViewModel::toggleShuffle
                            )
                        }
                    }
                }
            }
        }
    }

    // Show update prompt automatically when an update is found on app start or manual check
    val currentUpdateState = updateState
    if (currentUpdateState is AppUpdateUiState.UpdateAvailable &&
        currentUpdateState.promptNonce > 0L &&
        !isSplashVisible &&
        !isPlayerRoute &&
        !isInPipMode
    ) {
        UpdateAvailableDialog(
            release = currentUpdateState.release,
            onUpdateNow = {
                parentViewModel.dismissUpdatePrompt()
                parentViewModel.startInAppUpdate(context, currentUpdateState.release)
                rootScope.launch {
                    snackbarHostState.showSnackbar("Downloading update in KiddoFlix…")
                }
            },
            onDismiss = parentViewModel::dismissUpdatePrompt
        )
    } else if (currentUpdateState is AppUpdateUiState.ReadyToInstall &&
        currentUpdateState.needsPermission &&
        currentUpdateState.installToken != dismissedPermDialogToken &&
        currentRoute != Routes.PARENTS &&
        !isSplashVisible &&
        !isPlayerRoute &&
        !isInPipMode
    ) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { dismissedPermDialogToken = currentUpdateState.installToken },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Allow App Installs",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "The update is downloaded. Allow KiddoFlix to install updates once in Android Settings to finish.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = {
                        dismissedPermDialogToken = currentUpdateState.installToken
                        waitingForRootInstallPerm = true
                        AppUpdateInstaller.launchInstallUnknownAppsSettings(context)
                    }
                ) {
                    Text("Allow & Update")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { dismissedPermDialogToken = currentUpdateState.installToken }
                ) {
                    Text("Later")
                }
            }
        )
    }
}
