package com.exodidio.tune.ui.vr

import android.content.ContextWrapper
import android.database.ContentObserver
import android.media.MediaRouter2
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.HostDefaultKey
import androidx.compose.runtime.HostDefaultProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LocalHostDefaultProvider
import androidx.compose.runtime.ViewTreeHostDefaultKey
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.ViewModelStoreOwnerHostDefaultKey
import com.exodidio.tune.R
import com.exodidio.tune.TuneAppContainer
import com.exodidio.tune.lyrics.AndroidLyricsService
import com.exodidio.tune.lyrics.LyricsPreferences
import com.exodidio.tune.lyrics.LyricsSettings
import com.exodidio.tune.lyrics.PerSongLyricsConfigStore
import com.exodidio.tune.lyrics.preferredLyrics
import com.exodidio.tune.netease.NeteaseRepository
import com.exodidio.tune.player.AndroidPlaybackSession
import com.exodidio.tune.player.FunFeaturesSettings
import com.exodidio.tune.player.PlaybackPreferences
import com.exodidio.tune.player.PlaybackState
import com.exodidio.tune.currentSystemMusicVolume
import com.exodidio.tune.setSystemMusicVolume
import com.exodidio.tune.player.showsPauseGlyph
import com.exodidio.tune.player.withoutPosition
import com.exodidio.tune.settings.ControlStyle
import com.exodidio.tune.settings.IconStyle
import com.exodidio.tune.settings.ThemePreferences
import com.exodidio.tune.showSystemOutputSwitcher
import com.exodidio.tune.canShowSystemMediaOutputSwitcher
import com.exodidio.tune.sync.LibraryTrack
import com.exodidio.tune.sync.metadataObject
import com.exodidio.tune.ui.components.LocalControlStyle
import com.exodidio.tune.ui.components.LocalGlassAppearanceColor
import com.exodidio.tune.ui.components.LocalIconStyle
import com.exodidio.tune.ui.components.LocalLiquidGlassBlurDp
import com.exodidio.tune.ui.components.LocalReduceMotion
import com.exodidio.tune.ui.components.LocalSpatialLiftEnabled
import com.exodidio.tune.ui.components.LocalTuneBackdrop
import com.exodidio.tune.ui.components.MaterialSymbol
import com.exodidio.tune.ui.components.MaterialSymbols
import com.exodidio.tune.ui.components.SpatialLiftDefaults
import com.exodidio.tune.ui.components.rememberArtworkThumbnail
import com.exodidio.tune.ui.components.rememberSpatialLiftState
import com.exodidio.tune.ui.components.spatialLiftLayer
import com.exodidio.tune.ui.components.spatialLiftShadow
import com.exodidio.tune.ui.components.spatialLiftTarget
import com.exodidio.tune.ui.components.spatialLiftZIndex
import com.exodidio.tune.ui.navigation.FullScreenArtwork
import com.exodidio.tune.ui.navigation.FullScreenDominantCache
import com.exodidio.tune.ui.navigation.FullScreenPlayerControls
import com.exodidio.tune.ui.navigation.FullScreenPlayerLyricsPanel
import com.exodidio.tune.ui.navigation.artworkIdentity
import com.exodidio.tune.ui.navigation.canNavigateNext
import com.exodidio.tune.ui.navigation.canNavigatePrevious
import com.exodidio.tune.ui.navigation.parsePlayerLyricsDocument
import com.exodidio.tune.ui.navigation.rememberCoilArtwork
import com.exodidio.tune.ui.navigation.rememberFullscreenArtwork
import com.exodidio.tune.ui.theme.LocalSpatialGlassActive
import com.exodidio.tune.ui.theme.LocalTuneColors
import com.exodidio.tune.ui.theme.TuneColors
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.content.AttachmentPanelStyle
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.Material as PicoMaterial
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val VrConsoleWidthDp = 720.dp
private val VrConsoleHeightDp = 286.dp
private val VrLyricsPanelWidthDp = 640.dp
private val VrLyricsPanelHeightDp = 520.dp
private const val DefaultFallbackPixelsPerMeter = 1380f

private val VrConsoleDarkColors = TuneColors(
    background = Color(0xFF101218),
    playerBackdrop = Color(0xFF0A0B0F),
    card = Color(0xFF191C24),
    glass = Color(0xFF1C202A).copy(alpha = 0.65f),
    glassOpaque = Color(0xFF222633),
    glassElevated = Color(0xFF2B3040).copy(alpha = 0.72f),
    sliderInactive = Color.White.copy(alpha = 0.16f),
    buttonSecondary = Color.White.copy(alpha = 0.14f),
    textFieldClear = Color(0xFF3F3F46),
    borderGlass = Color.White.copy(alpha = 0.14f),
    textMain = Color.White,
    textMuted = Color(0xFFB4BAC8),
    primary = Color.White,
    onPrimary = Color.White,
    foregroundSubtle = Color.White.copy(alpha = 0.50f),
    success = Color(0xFF4ADE80),
    navigationActive = Color.White.copy(alpha = 0.12f),
)

@Composable
internal fun ImmersiveVrStageScreen() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val appContainer = remember(appContext) { TuneAppContainer.from(appContext) }
    val playbackController = remember(appContainer) { appContainer.playbackRuntime.controller() }
    val spatialNavigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val playbackPreferences = remember(appContext) { PlaybackPreferences(appContext) }
    val lyricsPreferences = remember(appContext) { LyricsPreferences(appContext) }
    val themePreferences = remember(appContext) { ThemePreferences(appContext) }
    val lyricsService = remember(appContainer, appContext) {
        AndroidLyricsService(appContainer.syncStore, appContext = appContext)
    }

    val playbackState by remember(playbackController) {
        playbackController.state
            .map { it.withoutPosition() }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = remember(playbackController) {
            playbackController.state.value.withoutPosition()
        },
    )
    val playbackQueue by playbackController.queue.collectAsStateWithLifecycle()
    val abLoopState by playbackController.abLoopState.collectAsStateWithLifecycle()
    val showVolumeSlider by themePreferences.showVolumeSlider.collectAsStateWithLifecycle(initialValue = true)
    val iconStyle by themePreferences.iconStyle.collectAsStateWithLifecycle(initialValue = IconStyle.Apple)
    val lyricsFontLevel by themePreferences.lyricsFontLevel.collectAsStateWithLifecycle(initialValue = 1)
    val showQualityBadge by playbackPreferences.showFullscreenQualityBadge.collectAsStateWithLifecycle(initialValue = false)
    val funFeatures by playbackPreferences.funFeatures.collectAsStateWithLifecycle(initialValue = FunFeaturesSettings())
    val lyricsSettings by lyricsPreferences.settings.collectAsStateWithLifecycle(initialValue = LyricsSettings())

    val allTracks by appContainer.syncStore.tracks.collectAsStateWithLifecycle(initialValue = emptyList())
    val playbackOnlyTracks by appContainer.syncStore.playbackOnlyTracksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val restoredQueueTracks by appContainer.syncStore.restoredQueueTracksFlow.collectAsStateWithLifecycle(initialValue = emptyMap())
    val queueTracks by produceState(
        initialValue = emptyList<LibraryTrack>(),
        allTracks,
        playbackOnlyTracks,
        restoredQueueTracks,
    ) {
        value = withContext(Dispatchers.Default) {
            (allTracks + playbackOnlyTracks + restoredQueueTracks.values).distinctBy { it.id }
        }
    }

    var systemVolume by remember(appContext) { mutableFloatStateOf(currentSystemMusicVolume(appContext)) }
    DisposableEffect(appContext) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                systemVolume = currentSystemMusicVolume(appContext)
            }
        }
        appContext.contentResolver.registerContentObserver(
            Settings.System.CONTENT_URI,
            true,
            observer,
        )
        onDispose { appContext.contentResolver.unregisterContentObserver(observer) }
    }

    val activeItem = when (val s = playbackState) {
        is PlaybackState.Preparing -> s.item
        is PlaybackState.Playing -> s.item
        is PlaybackState.Paused -> s.item
        else -> null
    }
    val trackId = activeItem?.trackId.orEmpty()
    val trackTitle = activeItem?.title.orEmpty().ifBlank { stringResource(R.string.app_name) }
    val trackArtist = activeItem?.artist.orEmpty()
    val isPlaying = playbackState is PlaybackState.Playing
    val isPreparing = playbackState is PlaybackState.Preparing
    val isBuffering = (playbackState as? PlaybackState.Playing)?.isBuffering == true
    val showsPause = playbackState.showsPauseGlyph()
    val durationMs = when (val s = playbackState) {
        is PlaybackState.Playing -> s.durationMs
        is PlaybackState.Paused -> s.durationMs
        else -> 0L
    }
    val contextTrack = remember(trackId, queueTracks) {
        if (trackId.isEmpty()) null else queueTracks.firstOrNull { it.id == trackId }
            ?: appContainer.syncStore.trackForPlayback(trackId)
    }
    val metadataDurationMs = remember(contextTrack?.metadataJson) {
        (contextTrack?.metadataObject()?.get("duration") as? JsonPrimitive)
            ?.contentOrNull
            ?.toLongOrNull()
            ?.takeIf { it > 0L }
            ?.times(1_000L)
    }
    val displayedDurationMs = durationMs.takeIf { it > 0L } ?: metadataDurationMs

    val providerLyricsFlow = remember(trackId) {
        if (trackId.isEmpty()) flowOf(null) else appContainer.syncStore.providerLyrics(trackId)
    }
    val rawProviderLyrics by providerLyricsFlow.collectAsStateWithLifecycle(initialValue = null)
    val rawLyrics = preferredLyrics(rawProviderLyrics)
    var lyricsLoading by remember(trackId) { mutableStateOf(false) }
    LaunchedEffect(trackId, rawProviderLyrics, lyricsSettings) {
        if (trackId.isNotEmpty() && rawProviderLyrics.isNullOrBlank()) {
            lyricsLoading = true
            try {
                PerSongLyricsConfigStore.load(appContext)
                runCatching { lyricsService.fetch(trackId, lyricsSettings) }
            } finally {
                lyricsLoading = false
            }
        } else {
            lyricsLoading = false
        }
    }

    val hasTranslation = remember(rawLyrics) {
        parsePlayerLyricsDocument(rawLyrics).lines.any { !it.secondary.isNullOrBlank() }
    }

    // Cover resolution matches FullScreenPlayer order: hi-res -> 600 -> 200 -> local fallback -> seed.
    val seedThumbnail = rememberArtworkThumbnail(activeItem?.artworkPath)
    val seedArtwork = remember(activeItem?.artworkPath, seedThumbnail) {
        seedThumbnail?.let { img ->
            val identity = artworkIdentity(activeItem?.artworkPath) ?: activeItem?.artworkPath
            val bmp = runCatching { img.asAndroidBitmap() }.getOrNull()
            val dom = FullScreenDominantCache.getOrSampleQuick(identity, bmp) ?: Color.Transparent
            FullScreenArtwork(img, dom, bmp, identity)
        }
    }
    val coverInfo by produceState<NeteaseRepository.PlaybackCoverInfo?>(initialValue = null, trackId) {
        value = if (trackId.isEmpty()) null else withContext(Dispatchers.IO) {
            runCatching { NeteaseRepository.playbackCoverInfo(trackId) }.getOrNull()
        }
    }
    val thumbArtwork = rememberCoilArtwork(coverInfo?.url, 200, coverInfo?.key)
    val previewArtwork = rememberCoilArtwork(coverInfo?.url, 600, coverInfo?.key)
    var hiResPath by remember(trackId) { mutableStateOf<String?>(null) }
    LaunchedEffect(trackId, previewArtwork != null) {
        if (trackId.isEmpty() || previewArtwork == null) return@LaunchedEffect
        delay(350)
        hiResPath = runCatching { NeteaseRepository.ensureHiResCover(trackId) }.getOrNull()
    }
    val hiResArtwork = rememberFullscreenArtwork(hiResPath)
    val fallbackArtwork = rememberFullscreenArtwork(
        if (thumbArtwork == null && previewArtwork == null) activeItem?.artworkPath else null,
    )
    val coverArtwork = hiResArtwork?.takeIf { it.identity != null && it.identity == coverInfo?.key }
        ?: previewArtwork
        ?: thumbArtwork
        ?: fallbackArtwork
        ?: seedArtwork
    val coverBitmap = coverArtwork?.sourceBitmap
    val dominantColor = remember(coverArtwork?.dominant) {
        coverArtwork?.dominant?.takeIf { it != Color.Transparent } ?: Color(0xFF8AA8FF)
    }

    val playbackPositionFlow = remember(playbackController) { playbackController.positionMs }
    val displayedPositionMs = remember { mutableLongStateOf(playbackPositionFlow.value) }
    LaunchedEffect(trackId, playbackPositionFlow) {
        displayedPositionMs.longValue = 0L
        playbackPositionFlow.collect { pos ->
            val transientZero = pos == 0L && displayedPositionMs.longValue > 1_500L
            if (!transientZero) displayedPositionMs.longValue = pos
        }
    }
    var seekPreviewPositionMs by remember(trackId) { mutableStateOf<Long?>(null) }
    var lyricsSeekRequestId by remember(trackId) { mutableLongStateOf(0L) }

    var sceneRig by remember { mutableStateOf<VrStageSceneRig?>(null) }
    var spatialContentRef by remember { mutableStateOf<SpatialViewContent?>(null) }

    fun exitImmersiveStage() {
        scope.launch {
            runCatching { spatialNavigator.restoreWindowContainer(MainWindowContainerId) }
            runCatching { spatialNavigator.closeStage() }
        }
    }

    BackHandler(enabled = true) {
        exitImmersiveStage()
    }

    DisposableEffect(Unit) {
        onDispose {
            sceneRig?.destroy(spatialContentRef)
            sceneRig = null
            spatialContentRef = null
        }
    }

    // Push updated cover art & dynamic cover light tint whenever resolved artwork changes.
    LaunchedEffect(sceneRig, coverBitmap, dominantColor) {
        val rig = sceneRig ?: return@LaunchedEffect
        val bmp = coverBitmap
        if (bmp != null && !bmp.isRecycled) {
            runCatching { rig.updateArtworkTexture(bmp, dominantColor) }
                .onFailure { Log.w("VrStage", "updateArtworkTexture failed: ${it.message}") }
        } else {
            rig.updateStageLightColors(dominantColor)
            val fallback = withContext(Dispatchers.Default) {
                createVrPlaceholderCoverBitmap(dominantColor.toArgb())
            }
            try {
                runCatching { rig.updateArtworkTexture(fallback, dominantColor) }
            } finally {
                if (!fallback.isRecycled) fallback.recycle()
            }
        }
    }

    val hostView = LocalView.current
    val hostViewModelStoreOwner = remember(hostView, context) {
        hostView.findViewTreeViewModelStoreOwner()
            ?: generateSequence(context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<ViewModelStoreOwner>()
                .firstOrNull()
    }
    // PICO ui-android 2.2.3 does not provide Compose 1.11's LocalHostDefaultProvider; bridge it
    // before SpatialView reads LocalViewModelStoreOwner.current inside Stage.
    val hostDefaultProvider = remember(hostView, hostViewModelStoreOwner) {
        object : HostDefaultProvider {
            @Suppress("UNCHECKED_CAST")
            override fun <T> getHostDefault(key: HostDefaultKey<T>): T {
                if (key === ViewModelStoreOwnerHostDefaultKey) {
                    return hostViewModelStoreOwner as T
                }
                if (key is ViewTreeHostDefaultKey<*>) {
                    var current: android.view.View? = hostView
                    while (current != null) {
                        val tagged = current.getTag(key.tagKey)
                        if (tagged != null) return tagged as T
                        current = current.parent as? android.view.View
                    }
                }
                return null as T
            }
        }
    }

    val panelSizePx = remember(density) {
        with(density) {
            IntSize(
                width = VrConsoleWidthDp.roundToPx(),
                height = VrConsoleHeightDp.roundToPx(),
            )
        }
    }
    val physicalConverter = LocalPhysicalLengthConverter.current
    val lyricsPanelSizePx = remember(density) {
        with(density) {
            IntSize(
                width = VrLyricsPanelWidthDp.roundToPx(),
                height = VrLyricsPanelHeightDp.roundToPx(),
            )
        }
    }
    val lyricsWorldScale = remember(physicalConverter, lyricsPanelSizePx) {
        val baseHeightMeters = physicalConverter.dpToLength(VrLyricsPanelHeightDp, LengthUnit.Meters)
            .takeIf { it > 0.05f }
            ?: (lyricsPanelSizePx.height.toFloat() / DefaultFallbackPixelsPerMeter)
        computeVrLyricsAttachmentScale(baseHeightMeters)
    }

    PicoTheme {
        val providedLocals = remember(hostDefaultProvider, hostViewModelStoreOwner) {
            buildList {
                add(LocalHostDefaultProvider provides hostDefaultProvider)
                if (hostViewModelStoreOwner != null) {
                    add(LocalViewModelStoreOwner provides hostViewModelStoreOwner)
                }
            }.toTypedArray()
        }
        CompositionLocalProvider(*providedLocals) {
            Box(modifier = Modifier.fillMaxSize()) {
                SpatialView(
                    modifier = Modifier.fillMaxSize(),
                    attachments = {
                        AttachmentPanel(
                            id = VrControlsAttachmentId,
                            style = AttachmentPanelStyle(
                                backgroundMaterial = PicoMaterial.None,
                                cornerRadius = 28.dp,
                            ),
                            size = panelSizePx,
                            alignment = AttachmentPanelComponent.Alignment.CENTER,
                        ) {
                            CompositionLocalProvider(
                                LocalHostDefaultProvider provides hostDefaultProvider,
                                LocalTuneColors provides VrConsoleDarkColors,
                                LocalSpatialGlassActive provides false,
                                LocalGlassAppearanceColor provides VrConsoleDarkColors.background,
                                LocalIconStyle provides iconStyle,
                                LocalControlStyle provides ControlStyle.Frosted,
                                LocalLiquidGlassBlurDp provides 0f,
                                LocalReduceMotion provides false,
                                LocalTuneBackdrop provides null,
                                LocalSpatialLiftEnabled provides true,
                            ) {
                                VrConsoleDeck(
                                    trackId = trackId,
                                    title = trackTitle,
                                    artist = trackArtist,
                                    hasTranslation = hasTranslation,
                                    translationVisible = lyricsSettings.translationVisible,
                                    onToggleTranslation = {
                                        scope.launch { lyricsPreferences.toggleTranslationVisible() }
                                    },
                                    onExitVr = ::exitImmersiveStage,
                                    positionState = displayedPositionMs,
                                    durationMs = durationMs,
                                    displayedDurationMs = displayedDurationMs,
                                    isPreparing = isPreparing,
                                    isPlaying = showsPause,
                                    isBuffering = isBuffering,
                                    canNavigatePrevious = playbackQueue.canNavigatePrevious(),
                                    canNavigateNext = playbackQueue.canNavigateNext(),
                                    volume = systemVolume,
                                    queue = playbackQueue,
                                    contextTrack = contextTrack,
                                    showQualityBadge = showQualityBadge,
                                    showVolumeSlider = showVolumeSlider,
                                    abLoopState = abLoopState,
                                    onSeekRequested = { pos ->
                                        seekPreviewPositionMs = pos
                                        lyricsSeekRequestId += 1
                                        playbackController.seekTo(pos)
                                    },
                                    onSeekConfirmed = { seekPreviewPositionMs = null },
                                    onVolumeChange = { vol ->
                                        setSystemMusicVolume(appContext, vol)
                                        systemVolume = currentSystemMusicVolume(appContext)
                                    },
                                    onPrevious = playbackController::previous,
                                    onPlayPause = playbackController::togglePlayPause,
                                    onNext = playbackController::next,
                                    onOpenMediaOutputSwitcher = {
                                        if (canShowSystemMediaOutputSwitcher(Build.VERSION.SDK_INT)) {
                                            showSystemOutputSwitcher(
                                                router = MediaRouter2.getInstance(context),
                                                sessionToken = AndroidPlaybackSession.tokenOrNull(),
                                            )
                                        }
                                    },
                                    onFineTuneAbLoop = playbackController::fineTuneAbLoop,
                                    onClearAbLoop = playbackController::clearAbLoop,
                                    knobDetentAndInertia = funFeatures.gyroSheenAndKnobDetent,
                                )
                            }
                        }
                        AttachmentPanel(
                            id = VrLyricsAttachmentId,
                            style = AttachmentPanelStyle(
                                backgroundMaterial = PicoMaterial.None,
                                cornerRadius = 0.dp,
                            ),
                            size = lyricsPanelSizePx,
                            alignment = AttachmentPanelComponent.Alignment.CENTER,
                        ) {
                            CompositionLocalProvider(
                                LocalHostDefaultProvider provides hostDefaultProvider,
                                LocalTuneColors provides VrConsoleDarkColors,
                                LocalSpatialGlassActive provides false,
                                LocalGlassAppearanceColor provides VrConsoleDarkColors.background,
                                LocalIconStyle provides iconStyle,
                                LocalControlStyle provides ControlStyle.Frosted,
                                LocalLiquidGlassBlurDp provides 0f,
                                LocalReduceMotion provides false,
                                LocalTuneBackdrop provides null,
                                LocalSpatialLiftEnabled provides true,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Transparent),
                                ) {
                                    FullScreenPlayerLyricsPanel(
                                        trackId = trackId,
                                        lyrics = rawLyrics,
                                        loading = lyricsLoading,
                                        isPlaying = isPlaying,
                                        translationVisible = lyricsSettings.translationVisible,
                                        onTranslationToggle = {
                                            scope.launch { lyricsPreferences.toggleTranslationVisible() }
                                        },
                                        springStrength = lyricsSettings.lyricSpringStrength,
                                        browseIdleReturnMs = lyricsSettings.lyricFocusReturnDelayMs,
                                        position = displayedPositionMs,
                                        initialPositionMs = displayedPositionMs.longValue,
                                        pendingSeekPositionMs = seekPreviewPositionMs,
                                        seekRequestId = lyricsSeekRequestId,
                                        onSeek = { pos ->
                                            lyricsSeekRequestId += 1
                                            playbackController.seekTo(pos)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        fullscreen = true,
                                        bottomInsetPx = 0f,
                                        controlsInsetPx = 0f,
                                        translationButtonVisible = false,
                                        fontLevel = lyricsFontLevel,
                                        lyricsGravityEnabled = funFeatures.lyricsGravity,
                                    )
                                }
                            }
                        }
                    },
                    initial = { content, attachments ->
                        spatialContentRef = content
                        val rig = VrStageSceneRig.createAndAttach(
                            content = content,
                            initialCoverBitmap = coverBitmap,
                            initialDominantColor = dominantColor,
                        )
                        rig.bindControlsAttachment(content, attachments.entity(VrControlsAttachmentId))
                        rig.bindLyricsAttachment(
                            content,
                            attachments.entity(VrLyricsAttachmentId),
                            lyricsWorldScale,
                        )
                        sceneRig = rig
                    },
                    update = { content, attachments ->
                        sceneRig?.bindControlsAttachment(content, attachments.entity(VrControlsAttachmentId))
                        sceneRig?.bindLyricsAttachment(
                            content,
                            attachments.entity(VrLyricsAttachmentId),
                            lyricsWorldScale,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun VrConsoleDeck(
    trackId: String,
    title: String,
    artist: String,
    hasTranslation: Boolean,
    translationVisible: Boolean,
    onToggleTranslation: () -> Unit,
    onExitVr: () -> Unit,
    positionState: androidx.compose.runtime.State<Long>,
    durationMs: Long,
    displayedDurationMs: Long?,
    isPreparing: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    canNavigatePrevious: Boolean,
    canNavigateNext: Boolean,
    volume: Float,
    queue: com.exodidio.tune.player.PlaybackQueueSnapshot,
    contextTrack: LibraryTrack?,
    showQualityBadge: Boolean,
    showVolumeSlider: Boolean,
    abLoopState: com.exodidio.tune.player.AbLoopState,
    onSeekRequested: (Long) -> Unit,
    onSeekConfirmed: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenMediaOutputSwitcher: () -> Unit,
    onFineTuneAbLoop: (Boolean, Long) -> Unit,
    onClearAbLoop: () -> Unit,
    knobDetentAndInertia: Boolean,
) {
    val consoleShape = RoundedCornerShape(28.dp)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(consoleShape)
            .background(Color(0xD811131B))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), consoleShape)
            .padding(horizontal = 24.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (artist.isNotBlank()) {
                    Text(
                        text = artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasTranslation) {
                    VrConsolePillButton(
                        label = stringResource(R.string.player_translate_lyrics),
                        selected = translationVisible,
                        onClick = onToggleTranslation,
                    ) {
                        MaterialSymbol(
                            symbol = MaterialSymbols.Translate,
                            contentDescription = null,
                            size = 18.dp,
                            tint = Color.White,
                        )
                    }
                }
                VrConsoleExitButton(
                    label = stringResource(R.string.exit_immersive_vr),
                    onClick = onExitVr,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        FullScreenPlayerControls(
            trackId = trackId,
            position = positionState,
            durationMs = durationMs,
            displayedDurationMs = displayedDurationMs,
            isPreparing = isPreparing,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            canNavigatePrevious = canNavigatePrevious,
            canNavigateNext = canNavigateNext,
            volume = volume,
            queue = queue,
            contextTrack = contextTrack,
            showQualityBadge = showQualityBadge,
            selectedPanel = null,
            isQueueReordering = false,
            onPanelSelected = {},
            onSeekRequested = onSeekRequested,
            onSeekConfirmed = onSeekConfirmed,
            onVolumeChange = onVolumeChange,
            onPrevious = onPrevious,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onOpenMediaOutputSwitcher = onOpenMediaOutputSwitcher,
            showVolumeSlider = showVolumeSlider,
            showLyricsButton = false,
            abLoopState = abLoopState,
            onFineTuneAbLoop = onFineTuneAbLoop,
            onClearAbLoop = onClearAbLoop,
            knobDetentAndInertia = knobDetentAndInertia,
            compactVerticalSpacing = true,
            showPanelToggleRow = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun VrConsolePillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val liftState = rememberSpatialLiftState(
        spec = SpatialLiftDefaults.PlayerFloatingButton,
        enabled = true,
        interactionSource = interactionSource,
    )
    Box(
        modifier = Modifier
            .size(36.dp)
            .spatialLiftZIndex(liftState)
            .spatialLiftTarget(liftState, enabled = true)
            .spatialLiftShadow(liftState, CircleShape)
            .spatialLiftLayer(liftState, CircleShape)
            .clip(CircleShape)
            .background(if (selected) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f))
            .border(0.6.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = label,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun VrConsoleExitButton(
    label: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val liftState = rememberSpatialLiftState(
        spec = SpatialLiftDefaults.PlayerFloatingButton,
        enabled = true,
        interactionSource = interactionSource,
    )
    val pillShape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .height(36.dp)
            .spatialLiftZIndex(liftState)
            .spatialLiftTarget(liftState, enabled = true)
            .spatialLiftShadow(liftState, pillShape)
            .spatialLiftLayer(liftState, pillShape)
            .clip(pillShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(0.6.dp, Color.White.copy(alpha = 0.22f), pillShape)
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = label,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MaterialSymbol(
            symbol = MaterialSymbols.Close,
            contentDescription = null,
            size = 16.dp,
            tint = Color.White,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = Color.White,
        )
    }
}
