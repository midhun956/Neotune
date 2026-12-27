package com.example.neotune

import android.app.Activity
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.example.neotune.ui.utils.rememberIosOverscrollFactory
import kotlinx.coroutines.guava.await
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.example.neotune.ui.components.PlaylistNameDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.perf.RememberJankStatsTracker
import com.example.neotune.playback.PlaybackPosition
import com.example.neotune.playback.rememberPlayerState
import com.example.neotune.playback.toSong
import com.example.neotune.ui.components.BottomTab
import com.example.neotune.ui.components.GlassNavBar
import com.example.neotune.ui.components.LocalAppBackdrop
import com.example.neotune.ui.components.LocalLiquidGlassEnabled
import com.example.neotune.ui.components.LocalLiveBackdropActive
import com.example.neotune.ui.components.backdrop.backdrops.layerBackdrop
import com.example.neotune.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.example.neotune.ui.components.floatingtabbar.rememberFloatingTabBarScrollConnection
import com.example.neotune.ui.components.isGlassSupported
import androidx.compose.ui.platform.LocalView
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.LocalDockClearance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.neotune.ui.components.AnimatedMiniPlayer
import com.example.neotune.ui.components.ExpandedPlayerSheet
import com.example.neotune.ui.screens.AlbumDetailScreen
import com.example.neotune.ui.screens.ArtistDetailScreen
import com.example.neotune.ui.screens.HomeScreen
import com.example.neotune.ui.screens.SettingsScreen
import com.example.neotune.ui.screens.LibraryScreen
import com.example.neotune.ui.screens.LikedSongsScreen
import com.example.neotune.ui.screens.DownloadsScreen
import com.example.neotune.ui.screens.PlaylistDetailScreen
import com.example.neotune.ui.screens.YouTubeMusicSearchScreen
import com.example.neotune.ui.theme.NeotuneTheme
import com.google.common.util.concurrent.ListenableFuture
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


class MainActivity : ComponentActivity() {

    private lateinit var controllerFuture: ListenableFuture<MediaController>

    @UnstableApi
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sessionToken = SessionToken(this, ComponentName(this, com.example.neotune.playback.PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()

        setContent {
            val viewModel = viewModel<SearchViewModel>()
            val themeStyle by AppSettings.themeStyle.collectAsStateWithLifecycle()
            val themeMode by AppSettings.themeMode.collectAsStateWithLifecycle()
            val glassStyle by AppSettings.glassStyle.collectAsStateWithLifecycle()
            val materialPalette by AppSettings.materialPalette.collectAsStateWithLifecycle()
            val pureBlackDark by AppSettings.pureBlackDark.collectAsStateWithLifecycle()
            val hapticsEnabled by AppSettings.hapticsEnabled.collectAsStateWithLifecycle()
            NeotuneTheme(
                themeStyle = themeStyle,
                themeMode = themeMode,
                glassStyle = glassStyle,
                materialPalette = materialPalette,
                pureBlackDark = pureBlackDark,
                hapticsEnabled = hapticsEnabled,
            ) {
                MainScreen(controllerFuture, viewModel)
            }
        }
    }

    override fun onDestroy() {
        MediaController.releaseFuture(controllerFuture)
        super.onDestroy()
    }
}

@UnstableApi
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(controllerFuture: ListenableFuture<MediaController>, viewModel: SearchViewModel) {

    // Connect MediaController → ViewModel once it's ready
    var controller by remember { mutableStateOf<MediaController?>(null) }
    LaunchedEffect(controllerFuture) {
        val connected = try {
            controllerFuture.await()
        } catch (e: java.util.concurrent.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("NeoTune", "Playback service connection failed", e)
            return@LaunchedEffect
        }
        controller = connected
        viewModel.exoPlayer = connected
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.exoPlayer = null }
    }

    val view = LocalView.current

    var showSheet by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var showLikedSongs by rememberSaveable { mutableStateOf(false) }
    var showDownloads by rememberSaveable { mutableStateOf(false) }
    var showPlaylistDetail by rememberSaveable { mutableStateOf(false) }
    var selectedPlaylistName by rememberSaveable { mutableStateOf<String?>(null) }
    var showArtistDetail by rememberSaveable { mutableStateOf(false) }
    var showAlbumDetail by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val playerState = rememberPlayerState(controller)
    val playbackPosition: PlaybackPosition = playerState.position
    val durationMs = playerState.durationMs
    val isPlaying = viewModel.isPlaying

    LaunchedEffect(view) {
        val activity = view.context as? Activity ?: return@LaunchedEffect
        val display = view.display ?: return@LaunchedEffect
        val currentMode = display.mode
        val sameResModes = display.supportedModes.filter {
            it.physicalWidth == currentMode.physicalWidth &&
                it.physicalHeight == currentMode.physicalHeight &&
                it.refreshRate in 50f..240f
        }
        val bestMode = (if (sameResModes.isNotEmpty()) sameResModes else display.supportedModes.filter { it.refreshRate in 50f..240f })
            .maxByOrNull { it.refreshRate }
        val maxRate = bestMode?.refreshRate ?: display.refreshRate
        activity.window.attributes = activity.window.attributes.apply {
            preferredRefreshRate = maxRate
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            activity.window.setFrameRatePowerSavingsBalanced(false)
            view.requestedFrameRate = maxRate
        }
    }

    var availableUpdate by remember { mutableStateOf<com.example.neotune.data.AppUpdater.ReleaseInfo?>(null) }
    val checkUpdatesOnStartup by AppSettings.checkUpdatesOnStartup.collectAsStateWithLifecycle()
    LaunchedEffect(checkUpdatesOnStartup) {
        if (!checkUpdatesOnStartup || BuildConfig.VERSION_NAME.contains("-dev")) return@LaunchedEffect
        delay(600L)
        val result = com.example.neotune.data.AppUpdater.checkForUpdates()
        if (result is com.example.neotune.data.AppUpdater.UpdateState.UpdateAvailable) {
            availableUpdate = result.release
        }
    }

    var showMiniCreatePlaylistDialog by remember { mutableStateOf(false) }
    val horizontalOffset = remember { Animatable(0f) }

    var parentHeightPx by remember { mutableStateOf(0f) }
    var isSheetActive by remember { mutableStateOf(false) }
    val sheetOffset = remember { Animatable(10000f) }

    var heldOffset by remember { mutableFloatStateOf(Float.NaN) }
    var releaseVelocity by remember { mutableFloatStateOf(0f) }
    var settleRequest by remember { mutableIntStateOf(0) }
    fun playerOffset() = if (heldOffset.isNaN()) sheetOffset.value else heldOffset
    fun dragPlayer(delta: Float): Float {
        if (parentHeightPx <= 0f) return 0f
        val start = playerOffset().coerceIn(0f, parentHeightPx)
        val next = (start + delta).coerceIn(0f, parentHeightPx)
        if (next != start) {
            heldOffset = next
            isSheetActive = true
        }
        return next - start
    }
    val density = LocalDensity.current
    fun releasePlayer(velocity: Float): Boolean {
        if (heldOffset.isNaN()) return false
        val travel = if (showSheet) heldOffset else parentHeightPx - heldOffset
        val threshold = minOf(parentHeightPx * 0.2f, with(density) { 96.dp.toPx() })
        val fling = with(density) { 650.dp.toPx() }
        val moved = travel >= with(density) { 12.dp.toPx() }
        showSheet = when {
            moved && velocity > fling -> false
            moved && velocity < -fling -> true
            travel >= threshold -> !showSheet
            else -> showSheet
        }
        releaseVelocity = velocity
        settleRequest++
        return true
    }

    // React to "View Artist" / "View Album" navigation triggered from long-press sheets
    val navigateToArtist by viewModel.navigateToArtistDetail
    val navigateToAlbum by viewModel.navigateToAlbumDetail
    LaunchedEffect(navigateToArtist) {
        if (navigateToArtist) {
            showSheet = false
            showAlbumDetail = false
            showArtistDetail = true
            viewModel.clearArtistNavigation()
        }
    }
    LaunchedEffect(navigateToAlbum) {
        if (navigateToAlbum) {
            showSheet = false
            showAlbumDetail = true
            viewModel.clearAlbumNavigation()
        }
    }

    val animationSpeed by AppSettings.animationSpeed.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()

    LaunchedEffect(showSheet, parentHeightPx, settleRequest) {
        if (parentHeightPx <= 0f) return@LaunchedEffect
        if (!showSheet && !isSheetActive) {
            sheetOffset.snapTo(parentHeightPx)
            return@LaunchedEffect
        }
        val start = playerOffset().coerceIn(0f, parentHeightPx)
        sheetOffset.snapTo(start)
        heldOffset = Float.NaN
        isSheetActive = true
        val velocity = releaseVelocity
        releaseVelocity = 0f
        if (reduceAnimation) {
            sheetOffset.snapTo(if (showSheet) 0f else parentHeightPx)
        } else {
            sheetOffset.animateTo(
                targetValue = if (showSheet) 0f else parentHeightPx,
                animationSpec = com.example.neotune.ui.components.scaledSpring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    baseStiffness = 210f,
                    speed = animationSpeed,
                    reduceMotion = false,
                ),
                initialVelocity = velocity,
            )
        }
        if (!showSheet && heldOffset.isNaN()) isSheetActive = false
    }

    BackHandler(enabled = showSheet || showSettings || showAlbumDetail || showArtistDetail || selectedTab != 0) {
        when {
            showSheet -> showSheet = false
            showSettings -> showSettings = false
            showAlbumDetail -> showAlbumDetail = false
            showArtistDetail -> showArtistDetail = false
            selectedTab == 1 && showPlaylistDetail -> {
                showPlaylistDetail = false
                selectedPlaylistName = null
            }
            selectedTab == 1 && showLikedSongs -> showLikedSongs = false
            selectedTab == 1 && showDownloads -> showDownloads = false
            else -> selectedTab = 0
        }
    }

    val liquidGlassEnabled by AppSettings.liquidGlassEnabled.collectAsStateWithLifecycle()
    val useLiquidGlass = isGlassSupported() && liquidGlassEnabled
    val reduceBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val windowBackground = MaterialTheme.colorScheme.background
    val paintBackdrop: androidx.compose.ui.graphics.drawscope.ContentDrawScope.() -> Unit = remember(windowBackground) {
        {
            drawRect(windowBackground)
            drawContent()
        }
    }
    val appBackdrop = rememberLayerBackdrop(onDraw = paintBackdrop)
    val miniBoundsHolder = remember { object { var rect: Rect = Rect.Zero } }
    fun collapsedFraction() = (playerOffset() / parentHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val sheetShape = remember {
        object : Shape {
            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
                val t = collapsedFraction()
                val anchor = miniBoundsHolder.rect
                if (anchor.isEmpty || size.width == 0f) return Outline.Rectangle(Rect(Offset.Zero, size))
                val scale = 1f + (anchor.width / size.width - 1f) * t
                val height = (size.height * (1f - t) + anchor.height * t) / scale
                val radius = anchor.height * t / (2f * scale)
                return Outline.Rounded(RoundRect(Rect(0f, 0f, size.width, height), CornerRadius(radius)))
            }
        }
    }
    val miniModifier = remember(miniBoundsHolder, isSheetActive) {
        val positioned = Modifier.onPlaced { coordinates ->
            val bounds = coordinates.boundsInRoot()
            if (!bounds.isEmpty) miniBoundsHolder.rect = bounds
        }
        if (isSheetActive) {
            positioned.graphicsLayer { alpha = collapsedFraction() * collapsedFraction() }
        } else {
            positioned
        }
    }
    val hasSelectedSong by remember(viewModel) {
        derivedStateOf { viewModel.selectedSong.value != null }
    }
    val glassHeightPx = remember { mutableIntStateOf(0) }
    var focusSearch by remember { mutableStateOf(false) }
    val scrollConnection = rememberFloatingTabBarScrollConnection()
    val glassTabs = remember {
        listOf(
            BottomTab("Home", Icons.Filled.Home),
            BottomTab("Library", Icons.Filled.LibraryMusic),
            BottomTab("Search", Icons.Filled.Search),
        )
    }

    val tabStates = rememberSaveableStateHolder()
    val homeListState = rememberLazyListState()
    val homeShelfRowStates = remember { mutableMapOf<String, LazyListState>() }
    val rowStateFor: (String) -> LazyListState = remember {
        { key -> homeShelfRowStates.getOrPut(key) { LazyListState() } }
    }
    var homeOptionsSong by remember { mutableStateOf<SongResult?>(null) }
    val homeUiState by viewModel.homeUiState.collectAsStateWithLifecycle()
    val imeInsets = WindowInsets.ime
    val keyboardVisible by remember(imeInsets, density) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }
    val showTabs = !showSettings && !keyboardVisible
    val playerCoversScreen by remember {
        derivedStateOf { isSheetActive && collapsedFraction() <= 0.001f }
    }
    RememberJankStatsTracker(
        screenTag = when {
            showSettings -> "settings"
            showAlbumDetail -> "album_detail"
            showArtistDetail -> "artist_detail"
            selectedTab == 0 -> "home"
            selectedTab == 1 -> "library"
            else -> "search"
        },
        playerExpanded = showSheet,
    )
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(showSheet, showSettings, showAlbumDetail, showArtistDetail) {
        if (showSheet || showSettings || showAlbumDetail || showArtistDetail) {
            focusSearch = false
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }
    val suppressKeyboardOnResume by rememberUpdatedState(
        showSheet || showSettings || showAlbumDetail || showArtistDetail || selectedTab != 2,
    )
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && suppressKeyboardOnResume) {
                focusSearch = false
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val selectTab: (Int) -> Unit = remember(scrollConnection) {
        { index ->
            showAlbumDetail = false
            showArtistDetail = false
            if (index == 1 && selectedTab == 1) {
                showPlaylistDetail = false
                selectedPlaylistName = null
                showLikedSongs = false
                showDownloads = false
            }
            if (index != 2) {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
            }
            selectedTab = index
            focusSearch = index == 2 && !showSheet
            scrollConnection.expand()
        }
    }

    val glassVisible = useLiquidGlass && showTabs
    val isHomeFeed = selectedTab == 0 && !showAlbumDetail && !showArtistDetail
    var pillAnimating by remember { mutableStateOf(false) }
    val liveBackdropActive = glassVisible && !reduceBlur && !playerCoversScreen && (!isHomeFeed || pillAnimating)
    val clearance = remember(glassVisible, hasSelectedSong) {
        derivedStateOf {
            if (!glassVisible) 0.dp
            else if (hasSelectedSong) 136.dp else 80.dp
        }
    }
    val iosOverscrollFactory = rememberIosOverscrollFactory()
    CompositionLocalProvider(
        LocalOverscrollFactory provides iosOverscrollFactory,
        LocalAppBackdrop provides appBackdrop,
        LocalLiquidGlassEnabled provides useLiquidGlass,
        LocalLiveBackdropActive provides liveBackdropActive,
        LocalDockClearance provides clearance,
        com.example.neotune.ui.components.LocalAnimationSpeed provides animationSpeed,
        com.example.neotune.ui.components.LocalReduceMotion provides reduceAnimation,
    ) {
    Box(
            modifier =
                    Modifier.fillMaxSize().onSizeChanged { size ->
                        parentHeightPx = size.height.toFloat()
                    }
    ) {
        val surfaceColor = MaterialTheme.colorScheme.background
        CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground
        ) {
        Column(modifier = Modifier.fillMaxSize().background(surfaceColor)) {
            val isEdgeToEdgeScreen = isHomeFeed ||
                showArtistDetail ||
                showAlbumDetail ||
                (selectedTab == 1 && (showPlaylistDetail || showLikedSongs || showDownloads))
            val contentInsetsModifier = when {
                !showTabs -> Modifier.statusBarsPadding().navigationBarsPadding().imePadding()
                isEdgeToEdgeScreen -> Modifier
                else -> Modifier.statusBarsPadding()
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .let { m ->
                        if (liveBackdropActive) {
                            m.layerBackdrop(appBackdrop)
                        } else {
                            m
                        }
                    }
                    .then(if (useLiquidGlass) Modifier.nestedScroll(scrollConnection) else Modifier)
                    .then(contentInsetsModifier)
            ) {

            val currentDestination = when {
                showAlbumDetail -> NeoDestination.AlbumDetail
                showArtistDetail -> NeoDestination.ArtistDetail
                selectedTab == 1 && showPlaylistDetail && selectedPlaylistName != null ->
                    NeoDestination.PlaylistDetail(selectedPlaylistName!!)
                selectedTab == 1 && showLikedSongs -> NeoDestination.LikedSongs
                selectedTab == 1 && showDownloads -> NeoDestination.Downloads
                else -> NeoDestination.Tab(selectedTab)
            }

            AnimatedContent(
                targetState = currentDestination,
                contentKey = { it.key },
                transitionSpec = {
                    val tabSwap = initialState is NeoDestination.Tab && targetState is NeoDestination.Tab
                    if (tabSwap) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val ms = com.example.neotune.ui.components.scaledDurationMs(200, animationSpeed, reduceAnimation)
                        fadeIn(tween(ms)) togetherWith fadeOut(tween(ms))
                    }
                },
                modifier = Modifier.fillMaxSize(),
                label = "mainContent",
            ) { destination ->
                tabStates.SaveableStateProvider(destination.key) {
                    when (destination) {
                        NeoDestination.AlbumDetail -> AlbumDetailScreen(
                            viewModel = viewModel,
                            onBack = { showAlbumDetail = false },
                        )
                        NeoDestination.ArtistDetail -> ArtistDetailScreen(
                            viewModel = viewModel,
                            onBack = { showArtistDetail = false },
                            onSongClick = { song ->
                                viewModel.selectSong(song)
                                showSheet = true
                            },
                            onAlbumClick = { album ->
                                album.browseId?.let {
                                    viewModel.loadAlbumDetails(it)
                                    showAlbumDetail = true
                                }
                            },
                        )
                        is NeoDestination.PlaylistDetail -> {
                            val playlistName = destination.name
                            val songs = viewModel.playlists.value[playlistName] ?: emptyList()
                            PlaylistDetailScreen(
                                playlistName = playlistName,
                                songs = songs,
                                onBack = {
                                    showPlaylistDetail = false
                                    selectedPlaylistName = null
                                },
                                onSongClick = { song ->
                                    viewModel.playPlaylistSong(playlistName, song)
                                    showSheet = true
                                },
                                onRemoveSong = { song ->
                                    viewModel.removeSongFromPlaylist(playlistName, song)
                                },
                                onPlaylistRenamed = { newName ->
                                    selectedPlaylistName = newName
                                },
                                viewModel = viewModel,
                                isPlaying = isPlaying.value,
                                onPlayPauseToggle = { viewModel.togglePlayback() },
                            )
                        }
                        NeoDestination.LikedSongs -> LikedSongsScreen(
                            likedSongs = viewModel.likedSongs.value,
                            onBack = { showLikedSongs = false },
                            onSongClick = { song ->
                                viewModel.selectSong(song)
                                showSheet = true
                            },
                            viewModel = viewModel,
                        )
                        NeoDestination.Downloads -> DownloadsScreen(
                            onBack = { showDownloads = false },
                            onSongClick = { song ->
                                viewModel.selectSong(song)
                                showSheet = true
                            },
                            viewModel = viewModel,
                        )
                        is NeoDestination.Tab -> when (destination.index) {
                            0 -> {
                                val onHomeSongClick = remember(viewModel) {
                                    { song: SongResult ->
                                        viewModel.selectSong(song)
                                        showSheet = true
                                    }
                                }
                                val onHomeSongLongClick = remember {
                                    { song: SongResult -> homeOptionsSong = song }
                                }
                                val onHomeChartClick = remember(viewModel) {
                                    { id: String ->
                                        viewModel.loadAlbumDetails(id)
                                        showAlbumDetail = true
                                    }
                                }
                                val onHomeRefresh = remember(viewModel) { { viewModel.refreshHome() } }
                                val onHomeRetry = remember(viewModel) { { viewModel.retryHome() } }
                                val onHomeSearchClick = remember(selectTab) { { selectTab(2) } }
                                val onHomeSettingsClick = remember { { showSettings = true } }
                                HomeScreen(
                                    state = homeUiState,
                                    listState = homeListState,
                                    rowStateFor = rowStateFor,
                                    onSongClick = onHomeSongClick,
                                    onSongLongClick = onHomeSongLongClick,
                                    onChartClick = onHomeChartClick,
                                    onRefresh = onHomeRefresh,
                                    onRetry = onHomeRetry,
                                    onSearchClick = onHomeSearchClick,
                                    onSettingsClick = onHomeSettingsClick,
                                    artworkMotion = !showSheet,
                                    likedSongs = viewModel.likedSongs.value,
                                    playlists = viewModel.playlists.value,
                                    playCounts = viewModel.playCounts.value,
                                )
                            }
                            2 -> YouTubeMusicSearchScreen(
                                focusRequested = focusSearch && !showSheet && !showSettings && !showAlbumDetail && !showArtistDetail,
                                onFocusHandled = { focusSearch = false },
                                searchResults = viewModel.searchResults.value,
                                isLoading = viewModel.isLoading.value,
                                error = viewModel.error.value,
                                onSongClick = { song ->
                                    focusSearch = false
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    viewModel.selectSong(song)
                                    showSheet = true
                                },
                                onArtistClick = { artist ->
                                    focusSearch = false
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    artist.browseId?.let {
                                        viewModel.loadArtistDetails(it)
                                        showArtistDetail = true
                                    }
                                },
                                onCollectionClick = { browseId ->
                                    focusSearch = false
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    viewModel.loadAlbumDetails(browseId)
                                    showAlbumDetail = true
                                },
                                viewModel = viewModel,
                            )
                            else -> LibraryScreen(
                                onPlaylistClick = { playlistName ->
                                    selectedPlaylistName = playlistName
                                    showPlaylistDetail = true
                                },
                                onLikedSongsClick = { showLikedSongs = true },
                                onDownloadsClick = { showDownloads = true },
                                onAlbumClick = { browseId ->
                                    viewModel.loadAlbumDetails(browseId)
                                    showAlbumDetail = true
                                },
                                onArtistClick = { browseId ->
                                    viewModel.loadArtistDetails(browseId)
                                    showArtistDetail = true
                                },
                                viewModel = viewModel,
                            )
                        }
                    }
                }
            }
        }

        homeOptionsSong?.let { song ->
            val isDownloaded = viewModel.downloadedSongs.value.containsKey(song.videoId)
            val isDownloading = viewModel.activeDownloads.value.contains(song.videoId)
            SongOptionsSheet(
                song = song,
                isLiked = viewModel.isLiked(song),
                onDismiss = { homeOptionsSong = null },
                onPlayNext = { viewModel.playNext(song) },
                onAddToPlaylist = {
                    viewModel.songToAddToPlaylist.value = song
                    viewModel.showAddToPlaylistSheet.value = true
                },
                onAddToQueue = { viewModel.addToQueue(song) },
                onLike = { viewModel.toggleLike(song) },
                onViewArtist = { viewModel.openArtistForSong(song) },
                onViewArtistName = { artistName -> viewModel.openArtistByName(artistName, song) },
                onViewAlbum = { viewModel.openAlbumForSong(song) },
                onSongDetails = { viewModel.songForDetails.value = song },
                isDownloaded = isDownloaded,
                isDownloading = isDownloading,
                onDownloadToggle = { viewModel.toggleDownload(song) },
            )
        }

        viewModel.songForDetails.value?.let { detailsSong ->
            com.example.neotune.ui.components.SongDetailsBottomSheet(
                song = detailsSong,
                durationMs = if (viewModel.selectedSong.value?.videoId == detailsSong.videoId) durationMs else 0L,
                viewModel = viewModel,
                onViewArtist = {
                    viewModel.songForDetails.value = null
                    viewModel.openArtistForSong(detailsSong)
                },
                onViewAlbum = {
                    viewModel.songForDetails.value = null
                    viewModel.openAlbumForSong(detailsSong)
                },
                onDismiss = { viewModel.songForDetails.value = null },
            )
        }

        availableUpdate?.let { release ->
            val context = androidx.compose.ui.platform.LocalContext.current
            com.example.neotune.ui.components.UpdateAvailableDialog(
                release = release,
                onUpdate = {
                    availableUpdate = null
                    val targetUrl = release.apkAsset?.downloadUrl ?: release.releaseUrl
                    runCatching {
                        val intent = android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(targetUrl),
                        )
                        context.startActivity(intent)
                    }
                },
                onDismiss = { availableUpdate = null },
            )
        }

        // Mini Playlist Selection Sheet
        val showAddToPlaylistSheet by viewModel.showAddToPlaylistSheet
        val songToAddToPlaylist by viewModel.songToAddToPlaylist
        if (showAddToPlaylistSheet && songToAddToPlaylist != null && !showMiniCreatePlaylistDialog) {
            AddToPlaylistSheet(
                    playlists = viewModel.playlists.value,
                    onPlaylistSelected = { playlistName ->
                        viewModel.addSongToPlaylist(playlistName, songToAddToPlaylist!!)
                        viewModel.showAddToPlaylistSheet.value = false
                        viewModel.songToAddToPlaylist.value = null
                    },
                    onCreatePlaylist = {
                        showMiniCreatePlaylistDialog = true
                    },
                    onDismiss = {
                        viewModel.showAddToPlaylistSheet.value = false
                        viewModel.songToAddToPlaylist.value = null
                    }
            )
        }

        if (showMiniCreatePlaylistDialog) {
            PlaylistNameDialog(viewModel.playlists.value.keys, onDismiss = { showMiniCreatePlaylistDialog = false }) { name ->
                songToAddToPlaylist?.let { viewModel.addSongToPlaylist(name, it) }
                viewModel.showAddToPlaylistSheet.value = false
                viewModel.songToAddToPlaylist.value = null
                showMiniCreatePlaylistDialog = false
            }
        }
        if (!useLiquidGlass && showTabs) {
            Column {
                val coroutineScope = rememberCoroutineScope()
                val miniSong = viewModel.selectedSong.value
                AnimatedVisibility(
                    visible = miniSong != null,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
                ) {
                    Box(
                        modifier =
                            miniModifier.offset { IntOffset(horizontalOffset.value.roundToInt(), 0) }
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = rememberDraggableState { dragPlayer(it) },
                                    onDragStopped = { releasePlayer(it) }
                                ).draggable(
                                    orientation = Orientation.Horizontal,
                                    state = rememberDraggableState { delta ->
                                        coroutineScope.launch {
                                            horizontalOffset.snapTo(horizontalOffset.value + delta)
                                        }
                                    },
                                    onDragStarted = {
                                        NeotuneHaptics.playGestureStart(view)
                                        coroutineScope.launch {
                                            horizontalOffset.snapTo(0f)
                                        }
                                    },
                                    onDragStopped = { velocity ->
                                        coroutineScope.launch {
                                            if (horizontalOffset.value < -150f || velocity < -500f) {
                                                NeotuneHaptics.playGestureActivate(view)
                                                viewModel.playNext()
                                            } else if (horizontalOffset.value > 150f || velocity > 500f) {
                                                NeotuneHaptics.playGestureActivate(view)
                                                viewModel.playPrevious()
                                            }
                                            horizontalOffset.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                    }
                                )
                    ) {
                        if (miniSong != null) AnimatedMiniPlayer(
                            song = miniSong,
                            isPlaying = isPlaying.value,
                            onPlayPause = { viewModel.togglePlayback() },
                            onClick = { showSheet = true },
                            isLiked = viewModel.isLiked(miniSong),
                            onLike = { viewModel.toggleLike(miniSong) },
                            onAddToPlaylist = {
                                viewModel.songToAddToPlaylist.value = viewModel.selectedSong.value
                                viewModel.showAddToPlaylistSheet.value = true
                            },
                            position = playbackPosition,
                            durationMs = durationMs,
                        )
                    }
                }
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp,
                ) {
                    glassTabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = {
                                NeotuneHaptics.playTick(view)
                                selectTab(index)
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }

    } // End the page and its in-layout navigation bar.

    if (useLiquidGlass && showTabs) {
        com.example.neotune.ui.components.BottomFadeScrim(
            withMiniPlayer = hasSelectedSong,
            pageColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        com.example.neotune.ui.components.FloatingBarsTapGuard(
            barsHeight = { glassHeightPx.intValue },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        GlassNavBarHost(
            viewModel = viewModel,
            isPlaying = isPlaying,
            modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 600.dp)
                .onSizeChanged { glassHeightPx.intValue = it.height },
            miniModifier = miniModifier,
            tabs = glassTabs,
            selectedIndex = selectedTab,
            onTabSelected = selectTab,
            scrollConnection = scrollConnection,
            onExpand = remember { { showSheet = true } },
            onPull = ::dragPlayer,
            onPullEnd = ::releasePlayer,
            onPillAnimatingChanged = remember { { animating -> pillAnimating = animating } },
        )
    }

    // Settings Screen Overlay (placed in outer Box so its Scaffold handles insets cleanly)
    val settingsDuration = com.example.neotune.ui.components.scaledDurationMs(260, animationSpeed, reduceAnimation)
    AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(tween(settingsDuration)) + androidx.compose.animation.slideInHorizontally(
                animationSpec = com.example.neotune.ui.components.scaledSpring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    baseStiffness = 380f,
                    speed = animationSpeed,
                    reduceMotion = reduceAnimation,
                ),
                initialOffsetX = { it / 6 },
            ),
            exit = fadeOut(tween((settingsDuration * 0.8f).toInt().coerceAtLeast(1))) +
                androidx.compose.animation.slideOutHorizontally(
                    animationSpec = tween(settingsDuration),
                    targetOffsetX = { it / 6 },
                ),
            modifier = Modifier.fillMaxSize()
    ) {
        SettingsScreen(
                viewModel = viewModel,
                onBack = { showSettings = false }
        )
    }

    // Expanded Player Sheet
    if (isSheetActive && viewModel.selectedSong.value != null) {
        // Scrim background — skipped when opaque player covers the full viewport
        Box(
                modifier =
                        Modifier.fillMaxSize()
                                .drawBehind {
                                    val fraction = (playerOffset() / parentHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                    val alpha = (1f - fraction) * 0.6f
                                    if (fraction > 0.001f && alpha > 0f) {
                                        drawRect(Color.Black.copy(alpha = alpha))
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectTapGestures { showSheet = false }
                                }
        )

        Box(
                modifier =
                        Modifier.fillMaxSize()
                                .graphicsLayer {
                                    val t = collapsedFraction()
                                    val bounds = miniBoundsHolder.rect
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    translationX = bounds.left * t
                                    translationY = (if (bounds.isEmpty) size.height else bounds.top) * t
                                    if (!bounds.isEmpty) {
                                        scaleX = 1f + (bounds.width / size.width - 1f) * t
                                        scaleY = scaleX
                                    }
                                    if (t > 0.001f) {
                                        shape = sheetShape
                                        clip = true
                                    } else {
                                        clip = false
                                    }
                                    alpha = (1f - t * t).coerceIn(0f, 1f)
                                }

        ) {
            key(viewModel.selectedSong.value!!.videoId) {
                ExpandedPlayerSheet(
                        song = viewModel.selectedSong.value!!,
                        isPlaying = isPlaying.value,
                        position = playbackPosition,
                        duration = durationMs,
                        onPlayPause = {
                            viewModel.togglePlayback()
                        },
                        onSeek = { position: Long -> controller?.seekTo(position) },
                        onClose = { showSheet = false },
                        onPull = ::dragPlayer,
                        onPullEnd = ::releasePlayer,
                        onNext = { viewModel.playNext() },
                        onPrevious = { viewModel.playPrevious() },
                        isLiked = viewModel.isLiked(viewModel.selectedSong.value!!),
                        onLike = { viewModel.toggleLike(viewModel.selectedSong.value!!) },
                        repeatMode = viewModel.loopMode.intValue,
                        onToggleLoop = { viewModel.toggleLoop() },
                        onAddToPlaylist = {
                            viewModel.songToAddToPlaylist.value = viewModel.selectedSong.value
                            viewModel.showAddToPlaylistSheet.value = true
                        },
                        viewModel = viewModel
                )
            }
        }
    }
    }
    }
}
}

@Composable
private fun GlassNavBarHost(
    viewModel: SearchViewModel,
    isPlaying: State<Boolean>,
    modifier: Modifier,
    miniModifier: Modifier,
    tabs: List<com.example.neotune.ui.components.BottomTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    scrollConnection: com.example.neotune.ui.components.floatingtabbar.FloatingTabBarScrollConnection,
    onExpand: () -> Unit,
    onPull: (Float) -> Unit,
    onPullEnd: (Float) -> Unit,
    onPillAnimatingChanged: (Boolean) -> Unit = {},
) {
    val currentTrack = viewModel.selectedSong.value
    val dockSong = remember(currentTrack) { currentTrack?.toSong() }
    val playing = isPlaying.value
    val buffering = viewModel.isBuffering.value
    val onPlayPause = remember(viewModel) { { viewModel.togglePlayback() } }
    val onNext = remember(viewModel) { { viewModel.playNext() } }
    val handlePull = remember(onPull) { { delta: Float -> onPull(delta) } }
    val handlePullEnd = remember(onPullEnd) { { velocity: Float -> onPullEnd(velocity) } }
    GlassNavBar(
        modifier = modifier,
        miniModifier = miniModifier,
        tabs = tabs,
        selectedIndex = selectedIndex,
        onTabSelected = onTabSelected,
        scrollConnection = scrollConnection,
        song = dockSong,
        isPlaying = playing,
        isLoading = buffering,
        onPlayPause = onPlayPause,
        onNext = onNext,
        onExpand = onExpand,
        onPull = handlePull,
        onPullEnd = handlePullEnd,
        onPillAnimatingChanged = onPillAnimatingChanged,
    )
}

private sealed interface NeoDestination {
    val key: String
    data class Tab(val index: Int) : NeoDestination { override val key = "tab:$index" }
    data class PlaylistDetail(val name: String) : NeoDestination { override val key = "detail:playlist:$name" }
    data object LikedSongs : NeoDestination { override val key = "detail:liked" }
    data object Downloads : NeoDestination { override val key = "detail:downloads" }
    data object ArtistDetail : NeoDestination { override val key = "detail:artist" }
    data object AlbumDetail : NeoDestination { override val key = "detail:album" }
}
