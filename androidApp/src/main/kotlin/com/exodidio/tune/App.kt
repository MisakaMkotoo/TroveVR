package com.exodidio.tune

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.exodidio.tune.netease.NeteaseRepository
import com.exodidio.tune.player.PlaybackState
import com.exodidio.tune.settings.ControlStyle
import com.exodidio.tune.sync.metadataObject
import com.exodidio.tune.ui.components.AnchoredPopupMenuHost
import com.exodidio.tune.ui.components.BatchChromeHostState
import com.exodidio.tune.ui.components.BatchChromeOverlay
import com.exodidio.tune.ui.components.InWindowModalHost
import com.exodidio.tune.ui.components.LocalBatchChromeHost
import com.exodidio.tune.ui.components.LocalControlStyle
import com.exodidio.tune.ui.components.LocalFeaturedCardStyle
import com.exodidio.tune.ui.components.LocalGlassAppearanceColor
import com.exodidio.tune.ui.components.LocalIconStyle
import com.exodidio.tune.ui.components.LocalLiquidGlassBlurDp
import com.exodidio.tune.ui.components.LocalLyricsMenuActions
import com.exodidio.tune.ui.components.LocalMoodRadioMenuActions
import com.exodidio.tune.ui.components.LocalNeteaseEntityMenuActions
import com.exodidio.tune.ui.components.LocalPageHeaderScrollController
import com.exodidio.tune.ui.components.LocalPageTopBarHost
import com.exodidio.tune.ui.components.LocalReduceMotion
import com.exodidio.tune.ui.components.LocalSimilarSongsMenuActions
import com.exodidio.tune.ui.components.LocalSpatialLiftEnabled
import com.exodidio.tune.ui.components.LocalTuneBackdrop
import com.exodidio.tune.ui.components.PageHeaderScrollController
import com.exodidio.tune.ui.components.PageTopBarHostState
import com.exodidio.tune.ui.components.TrackContextBottomSheetRequest
import com.exodidio.tune.ui.components.spatialSoftShadow
import com.exodidio.tune.ui.navigation.AppBottomChrome
import com.exodidio.tune.ui.navigation.AppDestinationContent
import com.exodidio.tune.ui.navigation.AppHeaderChrome
import com.exodidio.tune.ui.navigation.AppModalOverlays
import com.exodidio.tune.ui.navigation.AppShell
import com.exodidio.tune.ui.navigation.AppTrackContextSheetHost
import com.exodidio.tune.ui.navigation.CardInspectHostOverlay
import com.exodidio.tune.ui.navigation.CardInspectHostState
import com.exodidio.tune.ui.navigation.EqualizerProfileSheet
import com.exodidio.tune.ui.navigation.FullScreenPlayer
import com.exodidio.tune.ui.navigation.LocalCardInspectHost
import com.exodidio.tune.ui.navigation.LocalMenuScrim
import com.exodidio.tune.ui.navigation.LocalPageEntryOwners
import com.exodidio.tune.ui.navigation.MenuScrimState
import com.exodidio.tune.ui.navigation.MiniPlayerTransitionBounds
import com.exodidio.tune.ui.navigation.NavPillMotionHost
import com.exodidio.tune.ui.navigation.NeteaseSessionExpiredBannerOverlay
import com.exodidio.tune.ui.navigation.OuterPillRadius
import com.exodidio.tune.ui.navigation.PageEntryOwners
import com.exodidio.tune.ui.navigation.PlayerMoreActionsAugmentPanel
import com.exodidio.tune.ui.navigation.TerminalPlayerScreen
import com.exodidio.tune.ui.navigation.fullScreenItemOrNull
import com.exodidio.tune.ui.navigation.showsMiniPlayer
import com.exodidio.tune.ui.screens.CreatePlaylistBottomSheet
import com.exodidio.tune.ui.screens.isFavoriteOf
import com.exodidio.tune.ui.theme.LocalSpatialGlassActive
import com.exodidio.tune.ui.theme.LocalTuneColors
import com.exodidio.tune.ui.vr.ImmersiveVrStageId
import com.exodidio.tune.ui.vr.MainWindowContainerId
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.minimizeWindowContainer
import com.pico.spatial.ui.platform.containers.openStage
import com.exodidio.tune.ui.theme.TuneColors
import com.exodidio.tune.ui.theme.TuneTheme
import com.exodidio.tune.ui.theme.adaptiveTuneColors
import com.exodidio.tune.ui.theme.rememberAnimatedTuneColors
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.foundation.layout.zOffset
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.foundation.window.WindowSizeBehaviors
import com.pico.spatial.ui.platform.LocalIsMaterialBackgroundEnabled
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

internal fun isSecondaryCanvasPage(
    stackPage: StackPageEntry,
    settingsReturnDestination: AppDestination?,
    accountReturnDestination: AppDestination?,
): Boolean =
    stackPage.page != AppStackPage.Root ||
        (stackPage.destination == AppDestination.Settings && settingsReturnDestination != null) ||
        (stackPage.destination == AppDestination.Account && accountReturnDestination != null)

internal fun backgroundRootDestinationFor(
    selectedDestination: AppDestination,
    settingsReturnDestination: AppDestination?,
    accountReturnDestination: AppDestination?,
): AppDestination = when (selectedDestination) {
    AppDestination.Settings -> settingsReturnDestination ?: AppDestination.Home
    AppDestination.Account -> accountReturnDestination ?: settingsReturnDestination ?: AppDestination.Home
    else -> selectedDestination
}

private val HeroDetailPages = setOf(
    AppStackPage.AlbumDetails,
    AppStackPage.PlaylistDetails,
    AppStackPage.ArtistDetails,
    AppStackPage.LibraryFolderDetails,
    AppStackPage.GenreDetails,
    AppStackPage.ComposerDetails,
    AppStackPage.NeteasePlaylistDetails,
    AppStackPage.NeteaseAlbumDetails,
    AppStackPage.NeteaseArtistDetails,
)

private val RootTabsWithoutHeaderTitle = setOf(
    AppDestination.Home,
    AppDestination.Library,
    AppDestination.Discover,
    AppDestination.Mine,
    AppDestination.Search,
)

internal fun shouldShowHeaderBlur(
    isContentScrolled: Boolean,
    destinationChanged: Boolean,
    previousHeaderWasBlurred: Boolean,
): Boolean = isContentScrolled || (destinationChanged && previousHeaderWasBlurred)

internal fun homeGreetingTitleRes(hour: Int): Int = when (hour) {
    in 0..11 -> R.string.home_greeting_morning
    in 12..16 -> R.string.home_greeting_afternoon
    in 17..20 -> R.string.home_greeting_evening
    else -> R.string.home_greeting_night
}

@Composable
private fun AlbumHeroHeaderGradient(color: Color?, visible: Boolean) {
    val fadeState = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(1500, easing = FastOutSlowInEasing),
        label = "album-header-glass-colour-fade",
    )
    val brush = remember(color) {
        color?.let {
            Brush.verticalGradient(
                0f to it.copy(alpha = 0.36f),
                1f to it.copy(alpha = 0f),
            )
        }
    }
    if (brush != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .graphicsLayer { alpha = fadeState.value }
                .background(brush),
        )
    }
}

@Composable
private fun LazyListState.resetAfterPagePop(generation: Int) {
    LaunchedEffect(generation) {
        if (generation > 0) scrollToItem(0)
    }
}

@Composable
internal fun App(
    uiState: AppUiState = AppUiState(),
    destinations: AppDestinationModels = AppDestinationModels(),
    playback: PlaybackModel = PlaybackModel(),
    onIntent: (AppIntent) -> Unit = {},
    restoreFullScreenPlayerNonce: Int = 0,
    openPlayerRequestNonce: Int = 0,
) {
    val library = destinations.library
    val settings = destinations.settings
    val tracksUiState = library.tracks.state
    val artistsUiState = library.artists.state
    val albumsUiState = library.albums.state
    val foldersUiState = library.folders.state
    val genresUiState = library.genres.state
    val composersUiState = library.composers.state
    val playbackState = playback.state
    val playbackQueue = playback.queue
    var isTerminalMode by rememberSaveable { mutableStateOf(false) }
    fun setTerminalMode(enabled: Boolean) {
        if (isTerminalMode == enabled) return
        isTerminalMode = enabled
    }
    // 终端模式只替换 shell 的显示：这两者必须活在分支之外，否则进出终端会丢页面 VM 与滚动位置。
    val pageEntryOwners = remember { PageEntryOwners() }
    val appContentStateHolder = rememberSaveableStateHolder()
    if (isTerminalMode) {
        BackHandler { setTerminalMode(false) }
        TerminalPlayerScreen(
            playback = playback,
            onExitTerminalMode = { setTerminalMode(false) },
        )
        return
    }
    appContentStateHolder.SaveableStateProvider("app-shell") {
        TuneTheme(
            themeMode = uiState.themeMode,
            accentColor = uiState.accentColor,
        ) {
            val context = LocalContext.current
            val isLowRamDevice = remember(context) {
                (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isLowRamDevice
            }
            val reduceMotion = uiState.reduceTransparency || isLowRamDevice
            val baseTuneColors = LocalTuneColors.current
            val currentStackPage = uiState.stackFor(uiState.selectedDestination).currentStackPage(uiState.selectedDestination)
            val currentPage = currentStackPage.page
            var albumHeroColor by remember { mutableStateOf<Color?>(null) }
            val isThemeTintedDetailPage = currentPage == AppStackPage.AlbumDetails ||
                currentPage == AppStackPage.PlaylistDetails ||
                currentPage == AppStackPage.NeteasePlaylistDetails ||
                currentPage == AppStackPage.NeteaseAlbumDetails
            val playlistTint = if (isThemeTintedDetailPage) albumHeroColor else null
            val targetHeaderTuneColors = remember(baseTuneColors, playlistTint) {
                adaptiveTuneColors(baseTuneColors, playlistTint)
            }
            val headerTuneColors = rememberAnimatedTuneColors(
                target = targetHeaderTuneColors,
                animate = !reduceMotion,
                durationMillis = 220,
            )
            val batchChromeHost = remember { BatchChromeHostState() }
            val cardInspectHost = remember { CardInspectHostState() }
            cardInspectHost.enabled = settings.funFeatures.cardInspectPreview
            LaunchedEffect(currentStackPage) {
                batchChromeHost.dismissAll()
                cardInspectHost.dismiss()
                albumHeroColor = null
            }
            val isBatchChromeActive = batchChromeHost.isActive
            val activeBackdrop: com.kyant.backdrop.backdrops.LayerBackdrop? = null
            val headerControlsBackdrop = activeBackdrop
            val headerScrollController = remember { PageHeaderScrollController() }
            val pageTopBarHost = remember { PageTopBarHostState() }
            val menuScrim = remember { MenuScrimState() }
            val densityForPill = LocalDensity.current
            val navPillScope = rememberCoroutineScope()
            val navPillHost = remember(densityForPill, reduceMotion, navPillScope) {
                NavPillMotionHost(densityForPill, reduceMotion, navPillScope)
            }
            val pageEntryActiveKeys = remember(uiState.destinationStacks) {
                buildSet {
                    uiState.destinationStacks.forEach { (destination, pages) ->
                        pages.forEachIndexed { index, page ->
                            add(pageEntryOwners.keyOf(destination, page, index))
                        }
                    }
                }
            }
            LaunchedEffect(pageEntryActiveKeys) {
                pageEntryOwners.retain(pageEntryActiveKeys)
            }
            val spatialGlassActive = LocalIsMaterialBackgroundEnabled.current && !uiState.reduceTransparency
            CompositionLocalProvider(
                LocalTuneColors provides baseTuneColors,
                LocalSpatialGlassActive provides spatialGlassActive,
                LocalGlassAppearanceColor provides baseTuneColors.background,
                LocalIconStyle provides uiState.iconStyle,
                LocalFeaturedCardStyle provides uiState.featuredCardStyle,
                LocalControlStyle provides ControlStyle.Frosted,
                LocalLiquidGlassBlurDp provides uiState.liquidGlassBlurDp,
                LocalPageHeaderScrollController provides headerScrollController,
                LocalPageTopBarHost provides pageTopBarHost,
                LocalMenuScrim provides menuScrim,
                LocalPageEntryOwners provides pageEntryOwners,
                LocalTuneBackdrop provides activeBackdrop,
                LocalBatchChromeHost provides batchChromeHost,
                LocalCardInspectHost provides cardInspectHost,
                LocalMoodRadioMenuActions provides com.exodidio.tune.ui.components.MoodRadioMenuActions(
                    playback.moodRadioEligibleTrackIds,
                    playback.onStartMoodRadio,
                ),
                LocalSimilarSongsMenuActions provides com.exodidio.tune.ui.components.SimilarSongsMenuActions(
                    available = true,
                    isAvailable = { trackId -> NeteaseRepository.songIdForTrack(trackId) != null },
                    onOpen = { trackId -> onIntent(AppIntent.OpenSimilarSongs(trackId)) },
                ),
                LocalReduceMotion provides reduceMotion,
                LocalNeteaseEntityMenuActions provides com.exodidio.tune.ui.components.NeteaseEntityMenuActions(
                    onOpenArtist = { artistId, name -> onIntent(AppIntent.OpenNeteaseArtist(artistId, name)) },
                    onOpenAlbum = { albumId, name, coverUrl ->
                        onIntent(AppIntent.OpenNeteaseAlbum(albumId, name, coverUrl.orEmpty()))
                    },
                ),
                LocalLyricsMenuActions provides playback.lyricsMenu,
            ) {
                val hazeState = if (uiState.reduceTransparency) null else rememberHazeState()
                val homeListState = remember(uiState.pageStateGenerationFor(AppDestination.Home, AppStackPage.Root)) { LazyListState() }
                val discoverListState = remember(uiState.pageStateGenerationFor(AppDestination.Discover, AppStackPage.Root)) { LazyListState() }
                val mineListState = remember(uiState.pageStateGenerationFor(AppDestination.Mine, AppStackPage.Root)) { LazyListState() }
                val insightListState = remember(uiState.pageStateGenerationFor(AppDestination.Insight, AppStackPage.Root)) { LazyListState() }
                val libraryListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.Root)) { LazyListState() }
                val tracksListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryTracks), tracksUiState.sortOption, tracksUiState.sortOrder) { LazyListState() }
                val artistsListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryArtists), artistsUiState.sortOption, artistsUiState.sortOrder) { LazyListState() }
                val albumsListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryAlbums), albumsUiState.sortOption, albumsUiState.sortOrder, albumsUiState.layoutMode) { LazyListState() }
                val artistDetailsListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.ArtistDetails), uiState.selectedArtistId) { LazyListState() }
                val folderDetailsListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryFolderDetails), uiState.selectedFolderId) { LazyListState() }
                val genreDetailsListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.GenreDetails), uiState.selectedGenreId) { LazyListState() }
                val composerDetailsListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.ComposerDetails), uiState.selectedComposerId) { LazyListState() }
                val foldersListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryFolders), foldersUiState.sortOption, foldersUiState.sortOrder) { LazyListState() }
                val genresListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryGenres), genresUiState.sortOption, genresUiState.sortOrder) { LazyListState() }
                val composersListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryComposers), composersUiState.sortOption, composersUiState.sortOrder) { LazyListState() }
                val playlistsListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryPlaylists)) { LazyListState() }
                val duplicatesListState = remember(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryDuplicates)) { LazyListState() }
                homeListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Home, AppStackPage.Root))
                discoverListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Discover, AppStackPage.Root))
                mineListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Mine, AppStackPage.Root))
                insightListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Insight, AppStackPage.Root))
                libraryListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.Root))
                tracksListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryTracks))
                artistsListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryArtists))
                albumsListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryAlbums))
                artistDetailsListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.ArtistDetails))
                folderDetailsListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryFolderDetails))
                genreDetailsListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.GenreDetails))
                composerDetailsListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.ComposerDetails))
                foldersListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryFolders))
                genresListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryGenres))
                composersListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryComposers))
                playlistsListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryPlaylists))
                duplicatesListState.resetAfterPagePop(uiState.pageStateGenerationFor(AppDestination.Library, AppStackPage.LibraryDuplicates))

                val coroutineScope = rememberCoroutineScope()
                var previousDestination by remember { mutableStateOf(uiState.selectedDestination) }
                var previousHeaderWasBlurred by remember { mutableStateOf(false) }
                val destinationChanged = previousDestination != uiState.selectedDestination
                val animateHeaderChanges = !destinationChanged
                var previousStackPage by remember { mutableStateOf(currentStackPage) }
                val isForwardHeaderTransition = currentStackPage.index >= previousStackPage.index
                val showsMiniPlayer = playbackState.showsMiniPlayer()
                var isFullScreenPlayerVisible by rememberSaveable { mutableStateOf(false) }
                var isFullScreenPlayerFocused by rememberSaveable { mutableStateOf(false) }
                var isPlayerMoreMenuOpen by rememberSaveable { mutableStateOf(false) }
                var pendingAutoOpenPlayer by remember { mutableStateOf(false) }
                var miniPlayerBounds by remember { mutableStateOf(MiniPlayerTransitionBounds()) }
                var trackContextSheet by remember { mutableStateOf<TrackContextBottomSheetRequest?>(null) }
                var playerTrackContextSheet by remember { mutableStateOf<TrackContextBottomSheetRequest?>(null) }
                var playerCreatePlaylistForTracks by remember { mutableStateOf<List<String>?>(null) }
                val persistedHiddenIds by com.exodidio.tune.sync.AndroidSyncRuntime.syncStore.hiddenIds
                    .collectAsStateWithLifecycle(initialValue = emptySet())
                var pendingRemovedTrackIds by remember { mutableStateOf(emptySet<String>()) }
                val removedTrackIds = persistedHiddenIds + pendingRemovedTrackIds
                var equalizerProfileSheet by remember { mutableStateOf<EqualizerProfileSheet?>(null) }
                fun setFullScreenPlayerVisible(visible: Boolean) {
                    isFullScreenPlayerVisible = visible
                    if (!visible) {
                        isFullScreenPlayerFocused = false
                        isPlayerMoreMenuOpen = false
                        playerTrackContextSheet = null
                        playerCreatePlaylistForTracks = null
                    }
                }
                fun closeFullScreenPlayerThen(action: () -> Unit) {
                    isPlayerMoreMenuOpen = false
                    playerTrackContextSheet = null
                    playerCreatePlaylistForTracks = null
                    if (isFullScreenPlayerFocused) {
                        isFullScreenPlayerFocused = false
                    }
                    action()
                }
                LaunchedEffect(restoreFullScreenPlayerNonce) {
                    if (restoreFullScreenPlayerNonce > 0 && showsMiniPlayer) {
                        pendingAutoOpenPlayer = false
                        setFullScreenPlayerVisible(true)
                    }
                }
                LaunchedEffect(openPlayerRequestNonce) {
                    if (openPlayerRequestNonce > 0) {
                        if (showsMiniPlayer) {
                            pendingAutoOpenPlayer = false
                            setFullScreenPlayerVisible(true)
                        } else {
                            pendingAutoOpenPlayer = true
                        }
                    }
                }
                LaunchedEffect(showsMiniPlayer) {
                    if (showsMiniPlayer && pendingAutoOpenPlayer) {
                        pendingAutoOpenPlayer = false
                        setFullScreenPlayerVisible(true)
                    }
                    if (!showsMiniPlayer) {
                        pendingAutoOpenPlayer = false
                        setFullScreenPlayerVisible(false)
                    }
                }
                val currentPlayingId = when (val state = playbackState) {
                    is PlaybackState.Preparing -> state.item.trackId
                    is PlaybackState.Playing -> state.item.trackId
                    is PlaybackState.Paused -> state.item.trackId
                    else -> ""
                }
                val currentPlayingTrack = playback.queueTracks.firstOrNull { it.id == currentPlayingId }
                    ?: com.exodidio.tune.sync.AndroidSyncRuntime.syncStore.trackForPlayback(currentPlayingId)
                val currentPlayingMetadata = remember(currentPlayingTrack?.metadataJson) {
                    currentPlayingTrack?.metadataObject()
                }
                val isCurrentFavorite = remember(currentPlayingMetadata) { isFavoriteOf(currentPlayingMetadata) }
                val neteaseLikedIds by NeteaseRepository.likedSongIds.collectAsStateWithLifecycle()
                val currentNeteaseSongId = remember(currentPlayingId) {
                    NeteaseRepository.songIdForTrack(currentPlayingId)
                }
                val isCurrentNeteaseTrack = currentNeteaseSongId != null
                val isCurrentNeteaseLiked = currentNeteaseSongId != null && currentNeteaseSongId in neteaseLikedIds
                @Composable
                fun PlayerHostOverlay(
                    focusedMode: Boolean,
                    onToggleFocus: () -> Unit,
                    containerModifier: Modifier,
                ) {
                    CompositionLocalProvider(
                        LocalTuneColors provides baseTuneColors,
                        LocalSpatialGlassActive provides false,
                        LocalGlassAppearanceColor provides baseTuneColors.background,
                        LocalIconStyle provides uiState.iconStyle,
                        LocalFeaturedCardStyle provides uiState.featuredCardStyle,
                        LocalControlStyle provides ControlStyle.Frosted,
                        LocalLiquidGlassBlurDp provides uiState.liquidGlassBlurDp,
                        LocalReduceMotion provides reduceMotion,
                        LocalTuneBackdrop provides null,
                        LocalMoodRadioMenuActions provides com.exodidio.tune.ui.components.MoodRadioMenuActions(
                            playback.moodRadioEligibleTrackIds,
                            playback.onStartMoodRadio,
                        ),
                        LocalSimilarSongsMenuActions provides com.exodidio.tune.ui.components.SimilarSongsMenuActions(
                            available = true,
                            isAvailable = { trackId -> NeteaseRepository.songIdForTrack(trackId) != null },
                            onOpen = { trackId ->
                                closeFullScreenPlayerThen {
                                    onIntent(AppIntent.OpenSimilarSongs(trackId, returnToPlayer = true))
                                }
                            },
                        ),
                        LocalNeteaseEntityMenuActions provides com.exodidio.tune.ui.components.NeteaseEntityMenuActions(
                            onOpenArtist = { artistId, name ->
                                closeFullScreenPlayerThen {
                                    onIntent(AppIntent.OpenNeteaseArtist(artistId, name, returnToPlayer = true))
                                }
                            },
                            onOpenAlbum = { albumId, name, coverUrl ->
                                closeFullScreenPlayerThen {
                                    onIntent(AppIntent.OpenNeteaseAlbum(albumId, name, coverUrl.orEmpty(), returnToPlayer = true))
                                }
                            },
                        ),
                        LocalLyricsMenuActions provides playback.lyricsMenu,
                    ) {
                        Box(modifier = containerModifier) {
                            AnchoredPopupMenuHost(
                                hazeState = null,
                                dismissKey = currentPlayingId,
                            ) {
                                InWindowModalHost(dismissKey = currentPlayingId) {
                                    FullScreenPlayer(
                                        visible = true,
                                        prewarm = false,
                                        dragProgress = 0f,
                                        isDragging = false,
                                        openingFromMiniPlayerSwipe = false,
                                        playbackState = playbackState,
                                        queue = playbackQueue,
                                        queueTracks = playback.queueTracks,
                                        lyrics = playback.lyrics,
                                        lyricsLoading = playback.lyricsLoading,
                                        translationVisible = playback.translationVisible,
                                        onTranslationToggle = playback.onTranslationToggle,
                                        lyricSpringStrength = playback.lyricSpringStrength,
                                        lyricAutoFullscreen = playback.lyricAutoFullscreen,
                                        lyricFocusReturnDelayMs = playback.lyricFocusReturnDelayMs,
                                        lyricAutoFullscreenDelayMs = playback.lyricAutoFullscreenDelayMs,
                                        artworkCrossfade = playback.artworkCrossfade,
                                        blendArtworkDuringCrossfade = playback.blendArtworkDuringCrossfade,
                                        showQualityBadge = playback.showFullscreenQualityBadge,
                                        appleBackdrop = playback.appleBackdrop,
                                        dynamicBackdrop = playback.dynamicBackdrop,
                                        adaptiveTextColor = playback.adaptiveTextColor,
                                        playerTheme = uiState.playerTheme,
                                        showVolumeSlider = uiState.showVolumeSlider,
                                        fullscreenArtwork = uiState.fullscreenArtwork,
                                        fullscreenLyrics = uiState.fullscreenLyrics,
                                        lyricsFontLevel = uiState.lyricsFontLevel,
                                        volume = playback.systemVolume,
                                        onSeek = playback.onSeek,
                                        onVolumeChange = playback.onSystemVolumeChange,
                                        onPrevious = playback.onPrevious,
                                        onPlayPause = playback.onPlayPause,
                                        onNext = playback.onNext,
                                        onQueueTrackSelected = playback.onQueueTrackSelected,
                                        onQueueReordered = playback.onQueueReordered,
                                        onQueueTrackRemoved = playback.onQueueTrackRemoved,
                                        onShuffleChange = playback.onShuffleChange,
                                        onRepeatModeChange = playback.onRepeatModeChange,
                                        moodRadioEligibleTrackIds = playback.moodRadioEligibleTrackIds,
                                        onStartMoodRadio = playback.onStartMoodRadio,
                                        moodRadioActive = playback.moodRadioActive,
                                        isFavorite = isCurrentFavorite,
                                        onFavoriteToggle = playback.onFavoriteToggle,
                                        isNeteaseTrack = isCurrentNeteaseTrack,
                                        isNeteaseLiked = isCurrentNeteaseLiked,
                                        onNeteaseLikeToggle = playback.onNeteaseLikeToggle,
                                        onTrackPlayNext = playback.onTrackPlayNext,
                                        onTrackAddToQueue = playback.onTrackAddToQueue,
                                        onTrackGoToAlbum = { albumId ->
                                            closeFullScreenPlayerThen {
                                                onIntent(AppIntent.OpenAlbumDetails(albumId, returnToPlayer = true))
                                            }
                                        },
                                        onTrackGoToArtist = { artistId ->
                                            closeFullScreenPlayerThen {
                                                onIntent(AppIntent.OpenArtistDetails(artistId, returnToPlayer = true))
                                            }
                                        },
                                        onTrackContextBottomSheet = { request ->
                                            playerTrackContextSheet = request
                                        },
                                        onCloseFullscreenThen = ::closeFullScreenPlayerThen,
                                        playbackSpeed = playback.playbackSpeed,
                                        abLoopState = playback.abLoopState,
                                        sleepTimerState = playback.sleepTimerState,
                                        onPlaybackSpeedSelected = playback.onPlaybackSpeedSelected,
                                        onSetAbLoopPointA = playback.onSetAbLoopPointA,
                                        onSetAbLoopPointB = playback.onSetAbLoopPointB,
                                        onFineTuneAbLoop = playback.onFineTuneAbLoop,
                                        onClearAbLoop = playback.onClearAbLoop,
                                        onDeduplicateQueue = playback.onDeduplicateQueue,
                                        onSleepTimerMinutes = playback.onSleepTimerMinutes,
                                        onSleepTimerAfterTrack = playback.onSleepTimerAfterTrack,
                                        onCancelSleepTimer = playback.onCancelSleepTimer,
                                        onExportLrc = playback.onExportLrc,
                                        funFeatures = playback.funFeatures,
                                        currentTrackPlayCount = playback.currentTrackPlayCount,
                                        onCassetteScrubChange = playback.onCassetteScrubChange,
                                        onOpenMediaOutputSwitcher = playback.onOpenMediaOutputSwitcher,
                                        onDismiss = { setFullScreenPlayerVisible(false) },
                                        onClosePlayback = {
                                            setFullScreenPlayerVisible(false)
                                            playback.onMiniPlayerDismiss()
                                        },
                                        miniPlayerBounds = miniPlayerBounds,
                                        focusedMode = focusedMode,
                                        onToggleFocus = onToggleFocus,
                                        onOpenMoreActions = { isPlayerMoreMenuOpen = !isPlayerMoreMenuOpen },
                                        onEnterVrMode = {
                                            coroutineScope.launch {
                                                val result = context.openStage(
                                                    id = ImmersiveVrStageId,
                                                    style = StageStyle.Full,
                                                )
                                                if (result == OpenStageResult.Allowed) {
                                                    context.minimizeWindowContainer(MainWindowContainerId)
                                                }
                                            }
                                        },
                                        hazeState = hazeState,
                                    )
                                    AppTrackContextSheetHost(
                                        request = playerTrackContextSheet,
                                        fromPlayer = true,
                                        playback = playback,
                                        library = library,
                                        onDismiss = { playerTrackContextSheet = null },
                                        onCreatePlaylistForTracks = { trackIds ->
                                            playerTrackContextSheet = null
                                            playerCreatePlaylistForTracks = trackIds
                                        },
                                        closeFullScreenPlayerThen = ::closeFullScreenPlayerThen,
                                        onIntent = onIntent,
                                    )
                                    playerCreatePlaylistForTracks?.let { trackIds ->
                                        CreatePlaylistBottomSheet(
                                            onDismiss = { playerCreatePlaylistForTracks = null },
                                            onCreate = { name, artworkUri ->
                                                playerCreatePlaylistForTracks = null
                                                library.playlists.onCreateWithTracks(name, artworkUri, trackIds)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                val navigationBottomPadding = 20.dp
                val showBack = currentPage != AppStackPage.Root ||
                    (uiState.selectedDestination == AppDestination.Settings && uiState.settingsReturnDestination != null) ||
                    (uiState.selectedDestination == AppDestination.Account && uiState.accountReturnDestination != null)
                val dockDestinations = remember(uiState.visibleTabs, uiState.mergeMineAndLibrary) {
                    uiState.visibleTabs
                        .distinct()
                        .filter { it in AppDestination.dockable && (!uiState.mergeMineAndLibrary || it != AppDestination.Mine) }
                        .ifEmpty {
                            AppDestination.dockable.filter { !uiState.mergeMineAndLibrary || it != AppDestination.Mine }
                        }
                }
                var mergedLibraryRootTab by rememberSaveable { mutableIntStateOf(0) }
                var mergedPlaylistsTab by rememberSaveable { mutableIntStateOf(0) }
                var mergedArtistsTab by rememberSaveable { mutableIntStateOf(1) }
                val showPlaylistAddAction = currentPage == AppStackPage.LibraryPlaylists &&
                    (!uiState.mergeMineAndLibrary || mergedPlaylistsTab == 2)
                val neteaseLoggedIn by NeteaseRepository.loggedIn.collectAsStateWithLifecycle()
                val neteaseSessionExpired by NeteaseRepository.sessionExpired.collectAsStateWithLifecycle()
                val reloginPromptNonce by NeteaseRepository.reloginPromptNonce.collectAsStateWithLifecycle()
                var sessionExpiredBannerDismissed by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(neteaseSessionExpired) {
                    sessionExpiredBannerDismissed = false
                }
                LaunchedEffect(reloginPromptNonce) {
                    if (reloginPromptNonce > 0) sessionExpiredBannerDismissed = false
                }
                val showMinePlaylistAddAction = (
                    currentPage == AppStackPage.MineCreatedPlaylists ||
                        (currentPage == AppStackPage.LibraryPlaylists && uiState.mergeMineAndLibrary && mergedPlaylistsTab == 0)
                    ) && neteaseLoggedIn
                var showCreatePlaylistSheet by rememberSaveable { mutableStateOf(false) }
                var showCreateNeteasePlaylistSheet by rememberSaveable { mutableStateOf(false) }
                var createNeteaseBusy by remember { mutableStateOf(false) }
                var createNeteaseError by remember { mutableStateOf<String?>(null) }
                var showLyricsInfoSheet by rememberSaveable { mutableStateOf(false) }
                var createPlaylistForTracks by remember { mutableStateOf<List<String>?>(null) }
                BackHandler(enabled = showBack) { onIntent(AppIntent.NavigateBack) }

                val showFocusedPlayerOnMain = showsMiniPlayer && isFullScreenPlayerVisible && isFullScreenPlayerFocused
                val isSecondaryCanvasActive = isSecondaryCanvasPage(
                    stackPage = currentStackPage,
                    settingsReturnDestination = uiState.settingsReturnDestination,
                    accountReturnDestination = uiState.accountReturnDestination,
                )
                val backgroundRootDestination = backgroundRootDestinationFor(
                    selectedDestination = uiState.selectedDestination,
                    settingsReturnDestination = uiState.settingsReturnDestination,
                    accountReturnDestination = uiState.accountReturnDestination,
                )
                val backgroundRootEntry = StackPageEntry(
                    destination = backgroundRootDestination,
                    page = AppStackPage.Root,
                    index = 0,
                )
                var retainedSecondaryPage by remember { mutableStateOf<StackPageEntry?>(null) }
                if (isSecondaryCanvasActive) {
                    retainedSecondaryPage = currentStackPage
                }
                val secondaryHazeState = if (uiState.reduceTransparency) null else rememberHazeState()
                val secondaryMenuScrim = remember { MenuScrimState() }
                LaunchedEffect(isSecondaryCanvasActive) {
                    if (isSecondaryCanvasActive) {
                        menuScrim.hide()
                    } else {
                        secondaryMenuScrim.hide()
                    }
                }
                LaunchedEffect(isFullScreenPlayerVisible, cardInspectHost.enabled) {
                    if (isFullScreenPlayerVisible || !cardInspectHost.enabled) {
                        cardInspectHost.dismiss()
                    }
                }
                val secondaryScrimAlpha = if (isSecondaryCanvasActive) 0.42f else 0f
                val secondaryVisibleState = remember { MutableTransitionState(isSecondaryCanvasActive) }
                secondaryVisibleState.targetState = isSecondaryCanvasActive
                LaunchedEffect(secondaryVisibleState.isIdle, secondaryVisibleState.targetState) {
                    if (secondaryVisibleState.isIdle && !secondaryVisibleState.targetState) {
                        retainedSecondaryPage = null
                    }
                }

                @Composable
                fun DestinationLayerShell(
                    layerPage: StackPageEntry,
                    previousLayerPage: StackPageEntry,
                    layerHazeState: HazeState?,
                    layerMenuScrim: MenuScrimState,
                    showHeroGradient: Boolean,
                    layerHeaderTuneColors: TuneColors,
                    showBatchOverlay: Boolean,
                    modifier: Modifier = Modifier,
                ) {
                    val layerDest = layerPage.destination
                    val layerAppPage = layerPage.page
                    val layerMetrics by remember(layerPage, headerScrollController) {
                        derivedStateOf { headerScrollController.metricsFor(layerPage) }
                    }
                    val layerIsHeroDetail = layerAppPage in HeroDetailPages
                    val layerIsRootWithoutTitle = layerAppPage == AppStackPage.Root &&
                        layerDest in RootTabsWithoutHeaderTitle
                    val layerIsSearch = layerAppPage == AppStackPage.LibrarySearch
                    val layerShowBack = layerAppPage != AppStackPage.Root ||
                        (layerDest == AppDestination.Settings && uiState.settingsReturnDestination != null) ||
                        (layerDest == AppDestination.Account && uiState.accountReturnDestination != null)
                    val layerShowSettingsButton = layerAppPage == AppStackPage.Root &&
                        layerDest != AppDestination.Settings
                    val layerShowCreatePlaylistAction = layerAppPage == AppStackPage.Root &&
                        layerDest == AppDestination.Library
                    val layerHideRootHeader = layerIsRootWithoutTitle
                    val layerShowPlaylistAddAction = layerAppPage == AppStackPage.LibraryPlaylists &&
                        (!uiState.mergeMineAndLibrary || mergedPlaylistsTab == 2)
                    val layerShowMinePlaylistAddAction = (
                        layerAppPage == AppStackPage.MineCreatedPlaylists ||
                            (layerAppPage == AppStackPage.LibraryPlaylists && uiState.mergeMineAndLibrary && mergedPlaylistsTab == 0)
                        ) && neteaseLoggedIn
                    val layerIsThemeTintedDetail = layerAppPage == AppStackPage.AlbumDetails ||
                        layerAppPage == AppStackPage.PlaylistDetails ||
                        layerAppPage == AppStackPage.NeteasePlaylistDetails ||
                        layerAppPage == AppStackPage.NeteaseAlbumDetails
                    val layerDestChanged = layerPage.destination != previousLayerPage.destination
                    val layerAnimateHeader = layerPage != previousLayerPage && !layerDestChanged
                    val layerForwardTransition = layerPage.index > previousLayerPage.index
                    CompositionLocalProvider(LocalMenuScrim provides layerMenuScrim) {
                        AnchoredPopupMenuHost(
                            hazeState = layerHazeState,
                            dismissKey = layerPage,
                        ) {
                            AppShell(
                                modifier = modifier.fillMaxSize(),
                                underHeaderScrim = {
                                    if (layerMenuScrim.active) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                ) { layerMenuScrim.onDismiss?.invoke() },
                                        )
                                    }
                                },
                                content = {
                                    AppDestinationContent(
                                        stackPage = layerPage,
                                        themeMode = uiState.themeMode,
                                        reduceTransparency = uiState.reduceTransparency,
                                        playerTheme = uiState.playerTheme,
                                        showVolumeSlider = uiState.showVolumeSlider,
                                        fullscreenArtwork = uiState.fullscreenArtwork,
                                        fullscreenLyrics = uiState.fullscreenLyrics,
                                        keepScreenOn = uiState.keepScreenOn,
                                        onKeepScreenOnChanged = { enabled -> onIntent(AppIntent.SetKeepScreenOn(enabled)) },
                                        lyricsFontLevel = uiState.lyricsFontLevel,
                                        visibleTabs = uiState.visibleTabs,
                                        onVisibleTabsChanged = { tabs -> onIntent(AppIntent.SetVisibleTabs(tabs)) },
                                        hazeState = layerHazeState,
                                        navigationBottomPadding = navigationBottomPadding,
                                        homeListState = homeListState,
                                        discoverListState = discoverListState,
                                        mineListState = mineListState,
                                        insightListState = insightListState,
                                        libraryListState = libraryListState,
                                        tracksListState = tracksListState,
                                        artistsListState = artistsListState,
                                        albumsListState = albumsListState,
                                        genresListState = genresListState,
                                        foldersListState = foldersListState,
                                        composersListState = composersListState,
                                        playlistsListState = playlistsListState,
                                        duplicatesListState = duplicatesListState,
                                        selectedAlbumId = uiState.selectedAlbumId,
                                        selectedPlaylistId = uiState.selectedPlaylistId,
                                        detailPageIdsByEntry = uiState.detailPageIdsByEntry,
                                        neteasePageIdsByEntry = uiState.neteasePageIdsByEntry,
                                        selectedSimilarSongId = uiState.selectedSimilarSongId,
                                        selectedArtistId = uiState.selectedArtistId,
                                        selectedFolderId = uiState.selectedFolderId,
                                        selectedGenreId = uiState.selectedGenreId,
                                        selectedComposerId = uiState.selectedComposerId,
                                        showGenres = uiState.showGenres,
                                        showComposers = uiState.showComposers,
                                        rememberTabPage = uiState.rememberTabPage,
                                        mergeBottomBars = uiState.mergeBottomBars,
                                        iconStyle = uiState.iconStyle,
                                        featuredCardStyle = uiState.featuredCardStyle,
                                        controlStyle = ControlStyle.Frosted,
                                        liquidGlassBlurDp = uiState.liquidGlassBlurDp,
                                        accentColor = uiState.accentColor,
                                        mergeMineAndLibrary = uiState.mergeMineAndLibrary,
                                        mergedLibraryRootTab = mergedLibraryRootTab,
                                        onMergedLibraryRootTabSelected = { mergedLibraryRootTab = it },
                                        mergedPlaylistsTab = mergedPlaylistsTab,
                                        onMergedPlaylistsTabSelected = { mergedPlaylistsTab = it },
                                        mergedArtistsTab = mergedArtistsTab,
                                        onMergedArtistsTabSelected = { mergedArtistsTab = it },
                                        artistDetailsListState = artistDetailsListState,
                                        folderDetailsListState = folderDetailsListState,
                                        genreDetailsListState = genreDetailsListState,
                                        composerDetailsListState = composerDetailsListState,
                                        onIntent = onIntent,
                                        destinations = destinations,
                                        playbackQueue = playbackQueue,
                                        onTrackPlayNext = playback.onTrackPlayNext,
                                        onTrackAddToQueue = playback.onTrackAddToQueue,
                                        onTrackFavoriteToggle = playback.onFavoriteToggle,
                                        onTrackContextBottomSheet = { request -> trackContextSheet = request },
                                        removedTrackIds = removedTrackIds,
                                        onTracksRemovedFromLibrary = { ids ->
                                            val idSet = ids.toSet()
                                            if (idSet.isNotEmpty()) {
                                                pendingRemovedTrackIds = pendingRemovedTrackIds + idSet
                                                ids.forEach(playback.onQueueTrackRemoved)
                                                coroutineScope.launch {
                                                    try {
                                                        com.exodidio.tune.sync.AndroidSyncRuntime.syncStore
                                                            .setHiddenBatch(ids, hide = true)
                                                    } finally {
                                                        pendingRemovedTrackIds = pendingRemovedTrackIds - idSet
                                                    }
                                                }
                                            }
                                        },
                                        onTracksDeletedFromDevice = { ids ->
                                            val idSet = ids.toSet()
                                            if (idSet.isNotEmpty()) {
                                                pendingRemovedTrackIds = pendingRemovedTrackIds + idSet
                                                ids.forEach(playback.onQueueTrackRemoved)
                                                coroutineScope.launch {
                                                    try {
                                                        com.exodidio.tune.sync.AndroidSyncRuntime.syncStore
                                                            .removeLocalTracks(ids)
                                                    } finally {
                                                        pendingRemovedTrackIds = pendingRemovedTrackIds - idSet
                                                    }
                                                }
                                            }
                                        },
                                        onAlbumHeroColorChanged = { color ->
                                            val resolved = color.takeIf { it != Color.Unspecified && it != Color.Transparent }
                                            albumHeroColor = resolved
                                            if (resolved != null) library.details.onHeroColorChanged(resolved)
                                        },
                                        onEnterTerminalMode = { setTerminalMode(true) },
                                        canReturnFromAccount = uiState.accountReturnDestination != null,
                                        onContentScroll = {},
                                        pageStateHolder = appContentStateHolder,
                                        pageEntryOwners = pageEntryOwners,
                                    )
                                    if (showHeroGradient) {
                                        AlbumHeroHeaderGradient(
                                            color = albumHeroColor,
                                            visible = layerIsHeroDetail && !layerIsThemeTintedDetail,
                                        )
                                    }
                                },
                                header = {
                                    AppHeaderChrome(
                                        currentStackPage = layerPage,
                                        selectedDestination = layerDest,
                                        currentPage = layerAppPage,
                                        previousStackPage = previousLayerPage,
                                        destinationChanged = layerDestChanged,
                                        animateHeaderChanges = layerAnimateHeader,
                                        isForwardHeaderTransition = layerForwardTransition,
                                        isHeroDetailPage = layerIsHeroDetail,
                                        isRootTabWithoutHeaderTitle = layerIsRootWithoutTitle,
                                        isSearchPage = layerIsSearch,
                                        hideRootHeader = layerHideRootHeader,
                                        showBack = layerShowBack,
                                        showSettingsButton = layerShowSettingsButton,
                                        showCreatePlaylistAction = layerShowCreatePlaylistAction,
                                        showPlaylistAddAction = layerShowPlaylistAddAction,
                                        showMinePlaylistAddAction = layerShowMinePlaylistAddAction,
                                        mergeMineAndLibrary = uiState.mergeMineAndLibrary,
                                        mergedArtistsTab = mergedArtistsTab,
                                        library = library,
                                        pageTopBarHost = pageTopBarHost,
                                        headerMetrics = layerMetrics,
                                        previousHeaderWasBlurred = previousHeaderWasBlurred,
                                        onPreviousHeaderWasBlurredChanged = { previousHeaderWasBlurred = it },
                                        hazeState = layerHazeState,
                                        headerControlsBackdrop = headerControlsBackdrop,
                                        headerTuneColors = layerHeaderTuneColors,
                                        onIntent = onIntent,
                                        onShowCreatePlaylistSheet = { showCreatePlaylistSheet = true },
                                        onShowCreateNeteasePlaylistSheet = {
                                            createNeteaseError = null
                                            showCreateNeteasePlaylistSheet = true
                                        },
                                        onOpenEqualizerMenu = { equalizerProfileSheet = EqualizerProfileSheet.Menu },
                                        onShowLyricsInfoSheet = { showLyricsInfoSheet = true },
                                    )
                                },
                                overlays = {},
                                bottom = {
                                    if (showBatchOverlay) {
                                        BatchChromeOverlay(
                                            host = batchChromeHost,
                                            hazeState = layerHazeState,
                                            reduceMotion = reduceMotion,
                                        )
                                    }
                                },
                                topOverlays = {},
                            )
                        }
                    }
                }

                var previousRootPage by remember { mutableStateOf(backgroundRootEntry) }
                SideEffect {
                    previousRootPage = backgroundRootEntry
                }
                var previousSecondaryPage by remember { mutableStateOf(currentStackPage) }
                LaunchedEffect(isSecondaryCanvasActive, currentStackPage) {
                    if (isSecondaryCanvasActive) {
                        previousSecondaryPage = currentStackPage
                    }
                }
                val secondarySheetShape = RoundedCornerShape(26.dp)

                SideEffect {
                    previousDestination = uiState.selectedDestination
                    previousStackPage = currentStackPage
                }

                var rootInspectOrigin by remember { mutableStateOf(Offset.Zero) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { rootInspectOrigin = it.positionInRoot() },
                ) {
                    // L1 + L2 + L3（主窗内模态层）共同位于 L4 聚焦播放器下方。
                    InWindowModalHost(
                        dismissKey = uiState.selectedDestination to currentStackPage,
                        modalZOffsetDp = 70.dp,
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // L1：一级主页常驻底板；进入 L2 或聚焦播放器时整层压平到 0dp，保持位置居中稳定不偏移。
                            val rootLiftEnabled = !showFocusedPlayerOnMain && !isSecondaryCanvasActive
                            CompositionLocalProvider(LocalSpatialLiftEnabled provides rootLiftEnabled) {
                                DestinationLayerShell(
                                    layerPage = backgroundRootEntry,
                                    previousLayerPage = previousRootPage,
                                    layerHazeState = hazeState,
                                    layerMenuScrim = menuScrim,
                                    showHeroGradient = false,
                                    layerHeaderTuneColors = baseTuneColors,
                                    showBatchOverlay = !isSecondaryCanvasActive,
                                )
                            }

                            // L1 与 L2 之间的压暗阻隔遮罩。
                            if (secondaryScrimAlpha > 0.001f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(8f)
                                        .background(baseTuneColors.playerBackdrop.copy(alpha = secondaryScrimAlpha))
                                        .then(
                                            if (isSecondaryCanvasActive) {
                                                Modifier.clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                ) {}
                                            } else {
                                                Modifier
                                            },
                                        ),
                                )
                            }

                            // L2：独立悬浮二级画布（固定 30dp Z 轴，纯淡入淡出避免 2D 缩放与 3D 图层错位）。
                            val displaySecondaryPage = if (isSecondaryCanvasActive) currentStackPage else retainedSecondaryPage
                            AnimatedVisibility(
                                visibleState = secondaryVisibleState,
                                enter = EnterTransition.None,
                                exit = ExitTransition.None,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(12f)
                                    .zOffset { 30.dp.toPx() },
                            ) {
                                if (displaySecondaryPage != null) {
                                    val shadowAlphaFactor = (secondaryScrimAlpha / 0.42f).coerceIn(0f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 24.dp, vertical = 18.dp)
                                            .spatialSoftShadow(
                                                shape = secondarySheetShape,
                                                blur = 22.dp,
                                                shadowAlpha = { 0.24f * shadowAlphaFactor },
                                                spread = { 4.dp.toPx() * shadowAlphaFactor },
                                                offsetY = { 8.dp.toPx() * shadowAlphaFactor },
                                            )
                                            .clip(secondarySheetShape)
                                            .border(0.75.dp, baseTuneColors.borderGlass, secondarySheetShape),
                                    ) {
                                        CompositionLocalProvider(
                                            LocalSpatialGlassActive provides false,
                                            LocalSpatialLiftEnabled provides !showFocusedPlayerOnMain,
                                        ) {
                                            DestinationLayerShell(
                                                layerPage = displaySecondaryPage,
                                                previousLayerPage = previousSecondaryPage,
                                                layerHazeState = secondaryHazeState,
                                                layerMenuScrim = secondaryMenuScrim,
                                                showHeroGradient = true,
                                                layerHeaderTuneColors = headerTuneColors,
                                                showBatchOverlay = isSecondaryCanvasActive,
                                            )
                                        }
                                    }
                                }
                            }

                            val showSessionExpiredBanner = neteaseLoggedIn &&
                                neteaseSessionExpired &&
                                !sessionExpiredBannerDismissed &&
                                !isBatchChromeActive &&
                                uiState.selectedDestination != AppDestination.Account &&
                                uiState.selectedDestination != AppDestination.Settings
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(20f)
                                    .zOffset { (if (isSecondaryCanvasActive) 34f else 4f).dp.toPx() },
                            ) {
                                NeteaseSessionExpiredBannerOverlay(
                                    visible = showSessionExpiredBanner,
                                    reduceMotion = reduceMotion,
                                    reduceTransparency = uiState.reduceTransparency,
                                    isFullScreenPlayerVisible = false,
                                    hazeState = if (isSecondaryCanvasActive) secondaryHazeState else hazeState,
                                    onRelogin = {
                                        closeFullScreenPlayerThen {
                                            onIntent(AppIntent.OpenAccount)
                                        }
                                    },
                                    onDismiss = { sessionExpiredBannerDismissed = true },
                                )
                            }

                            AppModalOverlays(
                                showCreatePlaylistSheet = showCreatePlaylistSheet,
                                createPlaylistForTracks = createPlaylistForTracks,
                                onDismissCreatePlaylist = {
                                    showCreatePlaylistSheet = false
                                    createPlaylistForTracks = null
                                },
                                library = library,
                                showCreateNeteasePlaylistSheet = showCreateNeteasePlaylistSheet,
                                createNeteaseBusy = createNeteaseBusy,
                                createNeteaseError = createNeteaseError,
                                onSetCreateNeteaseBusy = { createNeteaseBusy = it },
                                onSetCreateNeteaseError = { createNeteaseError = it },
                                onDismissCreateNeteasePlaylist = {
                                    showCreateNeteasePlaylistSheet = false
                                    createNeteaseError = null
                                },
                                showLyricsInfoSheet = showLyricsInfoSheet,
                                onDismissLyricsInfoSheet = { showLyricsInfoSheet = false },
                                equalizerProfileSheet = equalizerProfileSheet,
                                onEqualizerProfileSheetChange = { equalizerProfileSheet = it },
                                settings = settings,
                            )
                            AppTrackContextSheetHost(
                                request = trackContextSheet,
                                fromPlayer = false,
                                playback = playback,
                                library = library,
                                onDismiss = { trackContextSheet = null },
                                onCreatePlaylistForTracks = { trackIds ->
                                    trackContextSheet = null
                                    createPlaylistForTracks = trackIds
                                    showCreatePlaylistSheet = true
                                },
                                closeFullScreenPlayerThen = ::closeFullScreenPlayerThen,
                                onIntent = onIntent,
                            )
                        }
                    }

                    // 3D 卡片长按视检置于 L1/L2 裁切容器之外：遮罩贴近当前对应页面表面（L1 2dp / L2 32dp），卡面大幅抬高至 210dp，彻底避免穿模。
                    CardInspectHostOverlay(
                        host = cardInspectHost,
                        containerOriginInRoot = rootInspectOrigin,
                        scrimZOffset = if (isSecondaryCanvasActive) 32.dp else 2.dp,
                        liftZOffset = 210.dp,
                        modifier = Modifier.fillMaxSize().zIndex(35f),
                    )

                    // L4：聚焦播放器覆盖层（无进入动画、仅保留退出淡出，避免 PICO 空间图层首帧缩放跳变）。
                    val focusedPlayerShape = RoundedCornerShape(28.dp)
                    AnimatedVisibility(
                        visible = showFocusedPlayerOnMain,
                        enter = EnterTransition.None,
                        exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(160, easing = FastOutSlowInEasing)),
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(40f)
                            .zOffset { 84.dp.toPx() }
                            .clip(focusedPlayerShape),
                    ) {
                        CompositionLocalProvider(LocalSpatialLiftEnabled provides true) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {},
                            ) {
                                PlayerHostOverlay(
                                    focusedMode = true,
                                    onToggleFocus = { isFullScreenPlayerFocused = false },
                                    containerModifier = Modifier
                                        .fillMaxSize()
                                        .clip(focusedPlayerShape)
                                        .border(0.75.dp, baseTuneColors.borderGlass, focusedPlayerShape),
                                )
                            }
                        }
                    }
                }
                if (!isBatchChromeActive && !showFocusedPlayerOnMain) {
                        Augment(
                            anchor = NormalizedPoint3D.BottomFront,
                            alignment = AugmentContentAlignment.TopCenter,
                            offset = DpOffset3D(x = 0.dp, y = 20.dp, z = 0.dp),
                            enableMaterialBackground = false,
                            cornerRadius = OuterPillRadius,
                            windowSizeBehaviors = WindowSizeBehaviors.Adaptive,
                            focusable = true,
                        ) {
                            CompositionLocalProvider(
                                LocalTuneColors provides baseTuneColors,
                                LocalSpatialGlassActive provides false,
                                LocalGlassAppearanceColor provides baseTuneColors.background,
                                LocalIconStyle provides uiState.iconStyle,
                                LocalControlStyle provides ControlStyle.Frosted,
                                LocalLiquidGlassBlurDp provides uiState.liquidGlassBlurDp,
                                LocalReduceMotion provides reduceMotion,
                                LocalTuneBackdrop provides null,
                            ) {
                                AppBottomChrome(
                                    visible = true,
                                    isFullScreenPlayerVisible = isFullScreenPlayerVisible,
                                    selectedDestination = uiState.selectedDestination,
                                    visibleDestinations = dockDestinations,
                                    playbackState = playbackState,
                                    playbackQueue = playbackQueue,
                                    hazeState = null,
                                    reduceMotion = reduceMotion,
                                    onDestinationSelected = { destination ->
                                        if (destination == uiState.selectedDestination) {
                                            val targetList = when (destination) {
                                                AppDestination.Home -> homeListState
                                                AppDestination.Discover -> discoverListState
                                                AppDestination.Mine -> mineListState
                                                AppDestination.Insight -> insightListState
                                                AppDestination.Library -> if (currentPage == AppStackPage.Root) libraryListState else null
                                                else -> null
                                            }
                                            targetList?.let { list ->
                                                coroutineScope.launch { list.animateScrollToItem(0) }
                                            }
                                        }
                                        onIntent(AppIntent.SelectDestination(destination))
                                    },
                                    onPrevious = playback.onPrevious,
                                    onPlayPause = playback.onPlayPause,
                                    onNext = playback.onNext,
                                    onMiniPlayerDismiss = playback.onMiniPlayerDismiss,
                                    onOpenFullScreenPlayer = {
                                        setFullScreenPlayerVisible(true)
                                    },
                                    onMiniPlayerBoundsChanged = { miniPlayerBounds = it },
                                    pillHost = navPillHost,
                                )
                            }
                        }
                    }
                    if (showsMiniPlayer && isFullScreenPlayerVisible && !isFullScreenPlayerFocused) {
                        Augment(
                            anchor = NormalizedPoint3D.TopRightFront,
                            alignment = AugmentContentAlignment.TopLeft,
                            offset = DpOffset3D(x = 24.dp, y = 0.dp, z = 12.dp),
                            rotation3D = Rotation3D(
                                degree = 14f,
                                axis = -RotationAxis3D.Y,
                                pivot = NormalizedPoint3D.Left,
                            ),
                            windowSizeBehaviors = WindowSizeBehaviors.MatchContainerHeight,
                            enableMaterialBackground = false,
                            cornerRadius = 28.dp,
                            focusable = true,
                        ) {
                            PlayerHostOverlay(
                                focusedMode = false,
                                onToggleFocus = { isFullScreenPlayerFocused = true },
                                containerModifier = Modifier
                                    .width(400.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(28.dp)),
                            )
                        }
                    }
                    val playerMoreMenuItem = playbackState.fullScreenItemOrNull()
                    if (
                        showsMiniPlayer &&
                        isFullScreenPlayerVisible &&
                        !isBatchChromeActive &&
                        isPlayerMoreMenuOpen &&
                        playerMoreMenuItem != null
                    ) {
                        val isRightOfSidecar = !isFullScreenPlayerFocused
                        Augment(
                            anchor = NormalizedPoint3D.TopRightFront,
                            alignment = AugmentContentAlignment.TopLeft,
                            offset = if (isRightOfSidecar) {
                                DpOffset3D(x = 432.dp, y = 0.dp, z = 114.dp)
                            } else {
                                DpOffset3D(x = 24.dp, y = 0.dp, z = 12.dp)
                            },
                            rotation3D = Rotation3D(
                                degree = if (isRightOfSidecar) 24f else 14f,
                                axis = -RotationAxis3D.Y,
                                pivot = NormalizedPoint3D.Left,
                            ),
                            windowSizeBehaviors = WindowSizeBehaviors.MatchContainerHeight,
                            enableMaterialBackground = false,
                            cornerRadius = 28.dp,
                            focusable = true,
                        ) {
                            CompositionLocalProvider(
                                LocalTuneColors provides baseTuneColors,
                                LocalSpatialGlassActive provides false,
                                LocalGlassAppearanceColor provides baseTuneColors.background,
                                LocalIconStyle provides uiState.iconStyle,
                                LocalFeaturedCardStyle provides uiState.featuredCardStyle,
                                LocalControlStyle provides ControlStyle.Frosted,
                                LocalLiquidGlassBlurDp provides uiState.liquidGlassBlurDp,
                                LocalReduceMotion provides reduceMotion,
                                LocalTuneBackdrop provides null,
                                LocalSpatialLiftEnabled provides true,
                                LocalMoodRadioMenuActions provides com.exodidio.tune.ui.components.MoodRadioMenuActions(
                                    playback.moodRadioEligibleTrackIds,
                                    playback.onStartMoodRadio,
                                ),
                                LocalSimilarSongsMenuActions provides com.exodidio.tune.ui.components.SimilarSongsMenuActions(
                                    available = true,
                                    isAvailable = { trackId -> NeteaseRepository.songIdForTrack(trackId) != null },
                                    onOpen = { trackId ->
                                        isPlayerMoreMenuOpen = false
                                        closeFullScreenPlayerThen {
                                            onIntent(AppIntent.OpenSimilarSongs(trackId, returnToPlayer = true))
                                        }
                                    },
                                ),
                                LocalNeteaseEntityMenuActions provides com.exodidio.tune.ui.components.NeteaseEntityMenuActions(
                                    onOpenArtist = { artistId, name ->
                                        isPlayerMoreMenuOpen = false
                                        closeFullScreenPlayerThen {
                                            onIntent(AppIntent.OpenNeteaseArtist(artistId, name, returnToPlayer = true))
                                        }
                                    },
                                    onOpenAlbum = { albumId, name, coverUrl ->
                                        isPlayerMoreMenuOpen = false
                                        closeFullScreenPlayerThen {
                                            onIntent(AppIntent.OpenNeteaseAlbum(albumId, name, coverUrl.orEmpty(), returnToPlayer = true))
                                        }
                                    },
                                ),
                                LocalLyricsMenuActions provides playback.lyricsMenu,
                            ) {
                                PlayerMoreActionsAugmentPanel(
                                    item = playerMoreMenuItem,
                                    contextTrack = currentPlayingTrack,
                                    lyrics = playback.lyrics,
                                    playbackSpeed = playback.playbackSpeed,
                                    abLoopState = playback.abLoopState,
                                    sleepTimerState = playback.sleepTimerState,
                                    moodRadioEligibleTrackIds = playback.moodRadioEligibleTrackIds,
                                    onSpeedSelected = playback.onPlaybackSpeedSelected,
                                    onSetAbLoopPointA = playback.onSetAbLoopPointA,
                                    onSetAbLoopPointB = playback.onSetAbLoopPointB,
                                    onFineTuneAbLoop = playback.onFineTuneAbLoop,
                                    onClearAbLoop = playback.onClearAbLoop,
                                    onSleepTimerMinutes = playback.onSleepTimerMinutes,
                                    onSleepTimerAfterTrack = playback.onSleepTimerAfterTrack,
                                    onCancelSleepTimer = playback.onCancelSleepTimer,
                                    onExportLrc = playback.onExportLrc,
                                    onStartMoodRadio = playback.onStartMoodRadio,
                                    onTrackGoToAlbum = { albumId ->
                                        isPlayerMoreMenuOpen = false
                                        closeFullScreenPlayerThen {
                                            onIntent(AppIntent.OpenAlbumDetails(albumId, returnToPlayer = true))
                                        }
                                    },
                                    onTrackGoToArtist = { artistId ->
                                        isPlayerMoreMenuOpen = false
                                        closeFullScreenPlayerThen {
                                            onIntent(AppIntent.OpenArtistDetails(artistId, returnToPlayer = true))
                                        }
                                    },
                                    onTrackContextBottomSheet = { request ->
                                        isPlayerMoreMenuOpen = false
                                        playerTrackContextSheet = request
                                    },
                                    onCloseFullscreenThen = ::closeFullScreenPlayerThen,
                                    onDismiss = { isPlayerMoreMenuOpen = false },
                                    modifier = Modifier.width(440.dp).fillMaxHeight(),
                                )
                            }
                        }
                    }
                BackHandler(enabled = isFullScreenPlayerVisible) {
                    if (isFullScreenPlayerFocused) {
                        isFullScreenPlayerFocused = false
                    } else {
                        setFullScreenPlayerVisible(false)
                    }
                }
                BackHandler(enabled = isPlayerMoreMenuOpen) {
                    isPlayerMoreMenuOpen = false
                }
            }
        }
    }
}
