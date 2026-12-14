package com.exodidio.tune.ui.navigation

import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import com.exodidio.tune.R
import com.exodidio.tune.netease.NeteaseRepository
import com.exodidio.tune.player.AbLoopState
import com.exodidio.tune.player.AndroidPlaybackRuntime
import com.exodidio.tune.player.AppleBackdropSettings
import com.exodidio.tune.player.ArtworkCrossfadeTransition
import com.exodidio.tune.player.DynamicBackdropSettings
import com.exodidio.tune.player.FunFeaturesSettings
import com.exodidio.tune.player.PlaybackQueueSnapshot
import com.exodidio.tune.player.PlaybackState
import com.exodidio.tune.player.RepeatMode
import com.exodidio.tune.player.SleepTimerState
import com.exodidio.tune.player.computeVinylWearProgress
import com.exodidio.tune.player.showsPauseGlyph
import com.exodidio.tune.settings.PlayerTheme
import com.exodidio.tune.sync.AndroidSyncRuntime
import com.exodidio.tune.sync.LibraryTrack
import com.exodidio.tune.sync.metadataObject
import com.exodidio.tune.ui.components.LocalReduceMotion
import com.exodidio.tune.ui.components.LocalTuneBackdrop
import com.exodidio.tune.ui.components.MaterialSymbol
import com.exodidio.tune.ui.components.MaterialSymbols
import com.exodidio.tune.ui.components.SpatialLiftDefaults
import com.exodidio.tune.ui.components.TrackContextBottomSheetRequest
import com.exodidio.tune.ui.components.rememberArtworkThumbnail
import com.exodidio.tune.ui.components.rememberSpatialLiftState
import com.exodidio.tune.ui.components.spatialLiftLayer
import com.exodidio.tune.ui.components.spatialLiftShadow
import com.exodidio.tune.ui.components.spatialLiftTarget
import com.exodidio.tune.ui.components.spatialLiftZIndex
import com.exodidio.tune.ui.components.spatialLiftZOffset
import com.exodidio.tune.ui.theme.LocalTuneColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private const val LyricsControlsIdleHideDelayMs = 3_000L
private const val LyricsControlsFadeMs = 180

@Composable
internal fun FullScreenPlayer(
    visible: Boolean,
    prewarm: Boolean = false,
    dragProgress: Float,
    isDragging: Boolean,
    openingFromMiniPlayerSwipe: Boolean,
    playbackState: PlaybackState,
    queue: PlaybackQueueSnapshot = PlaybackQueueSnapshot(),
    queueTracks: List<LibraryTrack> = emptyList(),
    lyrics: String? = null,
    lyricsLoading: Boolean = false,
    translationVisible: Boolean = true,
    onTranslationToggle: () -> Unit = {},
    lyricSpringStrength: Float = 90f,
    lyricAutoFullscreen: Boolean = true,
    lyricFocusReturnDelayMs: Long = BrowseIdleReturnMs,
    lyricAutoFullscreenDelayMs: Long = LyricsControlsIdleHideDelayMs,
    artworkCrossfade: ArtworkCrossfadeTransition? = null,
    blendArtworkDuringCrossfade: Boolean = true,
    showQualityBadge: Boolean = false,
    appleBackdrop: AppleBackdropSettings = AppleBackdropSettings.Default,
    dynamicBackdrop: DynamicBackdropSettings = DynamicBackdropSettings.Default,
    adaptiveTextColor: Boolean = false,
    playerTheme: PlayerTheme = PlayerTheme.Standard,
    showVolumeSlider: Boolean = false,
    fullscreenArtwork: Boolean = false,
    fullscreenLyrics: Boolean = false,
    lyricsFontLevel: Int = 1,
    volume: Float,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onQueueTrackSelected: (String) -> Unit = {},
    onQueueReordered: (List<String>) -> Unit = {},
    onQueueTrackRemoved: (String) -> Unit = {},
    onShuffleChange: (Boolean) -> Unit = {},
    onRepeatModeChange: (RepeatMode) -> Unit = {},
    isFavorite: Boolean = false,
    onFavoriteToggle: (String, Boolean) -> Unit = { _, _ -> },
    isNeteaseTrack: Boolean? = null,
    isNeteaseLiked: Boolean = false,
    onNeteaseLikeToggle: (String, Boolean) -> Unit = { _, _ -> },
    onTrackPlayNext: (String) -> Unit = {},
    onTrackAddToQueue: (String) -> Unit = {},
    moodRadioEligibleTrackIds: Set<String> = emptySet(),
    onStartMoodRadio: (String) -> Unit = {},
    moodRadioActive: Boolean = false,
    onTrackGoToAlbum: (String) -> Unit = {},
    onTrackGoToArtist: (String) -> Unit = {},
    onTrackContextBottomSheet: (TrackContextBottomSheetRequest) -> Unit = {},
    onCloseFullscreenThen: ((() -> Unit) -> Unit) = { action -> action() },
    playbackSpeed: Float = 1f,
    abLoopState: AbLoopState = AbLoopState(),
    sleepTimerState: SleepTimerState = SleepTimerState(),
    onPlaybackSpeedSelected: (Float) -> Unit = {},
    onSetAbLoopPointA: () -> Unit = {},
    onSetAbLoopPointB: () -> Unit = {},
    onFineTuneAbLoop: (isPointA: Boolean, deltaMs: Long) -> Unit = { _, _ -> },
    onClearAbLoop: () -> Unit = {},
    onDeduplicateQueue: () -> Int = { 0 },
    onSleepTimerMinutes: (Int) -> Unit = {},
    onSleepTimerAfterTrack: () -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onExportLrc: (title: String, artist: String, rawLyrics: String?, offsetMs: Long) -> Unit = { _, _, _, _ -> },
    funFeatures: FunFeaturesSettings = FunFeaturesSettings(),
    currentTrackPlayCount: Int = 0,
    onCassetteScrubChange: (Boolean, Float) -> Unit = { _, _ -> },
    onOpenMediaOutputSwitcher: () -> Unit,
    onDismiss: () -> Unit,
    onClosePlayback: () -> Unit = onDismiss,
    onDismissAnimationFinished: () -> Unit = {},
    miniPlayerBounds: MiniPlayerTransitionBounds = MiniPlayerTransitionBounds(),
    onExpansionProgressChanged: (Float) -> Unit = {},
    focusedMode: Boolean = false,
    onToggleFocus: (() -> Unit)? = null,
    onEnterVrMode: (() -> Unit)? = null,
    onOpenMoreActions: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    val item = playbackState.fullScreenItemOrNull() ?: return
    val reduceMotion = LocalReduceMotion.current
    val fullScreenHazeState = rememberHazeState()
    val glassHazeState = fullScreenHazeState.takeIf { hazeState != null }
    val expansionProgress = remember { Animatable(if (visible) 1f else 0f) }
    val playerDescription = stringResource(R.string.full_screen_player)
    val minimizeLabel = stringResource(R.string.player_minimize)
    val closeLabel = stringResource(R.string.player_close)
    val focusLabel = stringResource(
        if (focusedMode) R.string.player_focus_dock_side else R.string.player_focus_expand,
    )
    var hasBeenVisible by remember { mutableStateOf(visible) }
    var artworkTargetRectInRoot by remember { mutableStateOf<Rect?>(null) }
    var compactArtworkTargetRectInRoot by remember { mutableStateOf<Rect?>(null) }
    var panelOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val latestOnExpansionProgressChanged by rememberUpdatedState(onExpansionProgressChanged)
    val playbackActive = playbackState is PlaybackState.Playing && !playbackState.isBuffering
    val isBackdropActive by remember(visible, playbackActive) {
        derivedStateOf {
            playbackActive && (visible || expansionProgress.value > 0f)
        }
    }

    LaunchedEffect(expansionProgress.value) {
        latestOnExpansionProgressChanged(expansionProgress.value)
    }

    LaunchedEffect(visible, reduceMotion) {
        if (visible) hasBeenVisible = true
        val target = if (visible) 1f else 0f
        if (expansionProgress.value != target) {
            val spec = if (reduceMotion) snap<Float>() else tween(180, easing = FastOutSlowInEasing)
            expansionProgress.animateTo(targetValue = target, animationSpec = spec)
        }
        if (!visible && hasBeenVisible) {
            hasBeenVisible = false
            onDismissAnimationFinished()
        }
    }

    if (expansionProgress.value <= 0f && !visible && !prewarm) return
    val seedThumbnail = rememberArtworkThumbnail(item.artworkPath)
    val seedArtwork = remember(item.artworkPath, seedThumbnail) {
        seedThumbnail?.let { img ->
            val identity = artworkIdentity(item.artworkPath) ?: item.artworkPath
            val bmp = runCatching { img.asAndroidBitmap() }.getOrNull()
            val dom = FullScreenDominantCache.getOrSampleQuick(identity, bmp) ?: Color.Transparent
            FullScreenArtwork(img, dom, bmp, identity)
        }
    }
    val coverInfo by produceState<NeteaseRepository.PlaybackCoverInfo?>(initialValue = null, item.trackId) {
        value = withContext(Dispatchers.IO) {
            runCatching { NeteaseRepository.playbackCoverInfo(item.trackId) }.getOrNull()
        }
    }
    val coverUrl = coverInfo?.url
    val coverKey = coverInfo?.key
    val thumbArtwork = rememberCoilArtwork(coverUrl, 200, coverKey)
    val previewArtwork = rememberCoilArtwork(coverUrl, 600, coverKey)
    var hiResPath by remember(item.trackId) { mutableStateOf<String?>(null) }
    LaunchedEffect(item.trackId, previewArtwork != null) {
        if (previewArtwork == null) return@LaunchedEffect
        delay(500)
        hiResPath = runCatching {
            NeteaseRepository.ensureHiResCover(item.trackId)
        }.getOrNull()?.also { path ->
            Log.d("HIRES", "use track=${item.trackId} file=${path.substringAfterLast('/')}")
        }
    }
    val hiResArtwork = rememberFullscreenArtwork(hiResPath)
    val fallbackArtwork = rememberFullscreenArtwork(
        if (thumbArtwork == null && previewArtwork == null) item.artworkPath else null,
    )
    val coverArtwork = hiResArtwork?.takeIf { it.identity != null && it.identity == coverKey }
        ?: previewArtwork
        ?: thumbArtwork
        ?: fallbackArtwork
        ?: seedArtwork
    var stableBackground by remember { mutableStateOf<FullScreenArtwork?>(null) }
    LaunchedEffect(previewArtwork) {
        if (previewArtwork != null) stableBackground = previewArtwork
    }
    val backgroundArtwork = stableBackground?.takeIf { it.identity == coverKey }
        ?: previewArtwork
        ?: coverArtwork
        ?: seedArtwork
    val artworkSwap = rememberArtworkSwap(coverArtwork)
    val activeArtworkCrossfade = artworkCrossfade.takeIf { blendArtworkDuringCrossfade }
    val incomingArtwork = rememberFullscreenArtwork(activeArtworkCrossfade?.toArtworkPath, keepPrevious = false)
    val crossfadeProgress = rememberArtworkCrossfadeProgress(artworkCrossfade)
    val outgoingArtwork = remember(activeArtworkCrossfade?.id) {
        activeArtworkCrossfade?.let { coverArtwork }
    }
    val isArtworkCrossfading = activeArtworkCrossfade != null &&
        outgoingArtwork != null && incomingArtwork != null
    val contextTrack = queueTracks.firstOrNull { it.id == item.trackId }
        ?: AndroidSyncRuntime.syncStore.trackForPlayback(item.trackId)
    val contextMetadata = remember(contextTrack?.metadataJson) { contextTrack?.metadataObject() }
    val metadataDurationMs = (contextMetadata?.get("duration") as? JsonPrimitive)
        ?.contentOrNull
        ?.toLongOrNull()
        ?.takeIf { it > 0L }
        ?.times(1_000L)
    val playbackPositionFlow = AndroidPlaybackRuntime.controller().positionMs
    val displayedPositionMs = remember { mutableLongStateOf(playbackPositionFlow.value) }
    LaunchedEffect(item.trackId) {
        displayedPositionMs.longValue = 0L
        playbackPositionFlow.collect { position ->
            val transientZero = position == 0L && displayedPositionMs.longValue > 1_500L
            if (!transientZero) displayedPositionMs.longValue = position
        }
    }
    var lastKnownDurationMs by remember { mutableLongStateOf(0L) }
    val durationMs = when (playbackState) {
        is PlaybackState.Playing -> playbackState.durationMs
        is PlaybackState.Paused -> playbackState.durationMs
        else -> 0L
    }
    LaunchedEffect(durationMs) {
        if (durationMs > 0L) lastKnownDurationMs = durationMs
    }
    val displayedDurationMs = lastKnownDurationMs.takeIf { it > 0L } ?: metadataDurationMs
    val isPreparing = playbackState is PlaybackState.Preparing
    val isBuffering = isPreparing || (playbackState as? PlaybackState.Playing)?.isBuffering == true
    val isPlaying = playbackActive
    val showsPause = playbackState.showsPauseGlyph()
    val canNavigatePrevious = queue.canNavigatePrevious()
    val canNavigateNext = queue.canNavigateNext()
    var isTrackContextMenuExpanded by remember(item.trackId) { mutableStateOf(false) }
    var isMoreActionsSheetOpen by remember { mutableStateOf(false) }
    var selectedPanel by remember(focusedMode) {
        mutableStateOf<FullScreenPlayerPanel?>(if (focusedMode) FullScreenPlayerPanel.Lyrics else null)
    }
    val isPanelOpen = selectedPanel != null
    var isQueueReordering by remember { mutableStateOf(false) }
    LaunchedEffect(selectedPanel, visible) {
        if (!visible || selectedPanel != FullScreenPlayerPanel.Queue) {
            isQueueReordering = false
        }
    }
    val artworkScale by animateFloatAsState(
        targetValue = if (playbackState is PlaybackState.Paused && (focusedMode || !isPanelOpen)) 0.85f else 1f,
        animationSpec = tween(if (isPanelOpen && !focusedMode) 320 else 500, easing = FastOutSlowInEasing),
        label = "full-screen-artwork-scale",
    )
    val artworkTransformOrigin by animateFloatAsState(
        targetValue = if (isPanelOpen) 0f else 0.5f,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "full-screen-artwork-transform-origin",
    )
    var lyricsSeekPositionMs by remember(item.trackId) { mutableStateOf<Long?>(null) }
    var lyricsSeekRequestId by remember(item.trackId) { mutableLongStateOf(0L) }
    val horizontalSwipeState = remember { FullScreenPlayerSwipeState() }
    val displayedHorizontalSwipeOffset by animateFloatAsState(
        targetValue = if (horizontalSwipeState.isDragging) horizontalSwipeState.dragOffset else 0f,
        animationSpec = spring(),
        label = "full-screen-player-swipe",
    )

    val lyricsView = selectedPanel == FullScreenPlayerPanel.Lyrics
    val lyricsAvailable = !lyrics.isNullOrBlank()
    var lyricsOverlayVisible by remember(lyricsView) { mutableStateOf(true) }
    var playerInteractionTick by remember { mutableLongStateOf(0L) }
    var lyricsOverlayHeightPx by remember { mutableIntStateOf(0) }
    var lyricsControlsHeightPx by remember { mutableIntStateOf(0) }
    val lyricsOverlayAlpha by animateFloatAsState(
        targetValue = if (lyricsOverlayVisible) 1f else 0f,
        animationSpec = tween(LyricsControlsFadeMs),
        label = "lyrics-overlay-alpha",
    )
    val lyricsControlsInteractive = !lyricsView || lyricsOverlayAlpha > 0.01f
    val showLyricsControls: () -> Unit = {
        playerInteractionTick += 1
        lyricsOverlayVisible = true
    }
    val hideLyricsControls: () -> Unit = { lyricsOverlayVisible = false }
    val noteLyricsInteraction: () -> Unit = { playerInteractionTick += 1 }
    LaunchedEffect(
        visible,
        lyricsView,
        isPlaying,
        lyricsAvailable,
        lyricsOverlayVisible,
        playerInteractionTick,
        lyricAutoFullscreen,
        lyricAutoFullscreenDelayMs,
    ) {
        if (!lyricAutoFullscreen) return@LaunchedEffect
        if (!visible || !lyricsView || !lyricsAvailable) {
            if (!lyricsOverlayVisible) lyricsOverlayVisible = true
            return@LaunchedEffect
        }
        if (!isPlaying || !lyricsOverlayVisible) return@LaunchedEffect
        delay(lyricAutoFullscreenDelayMs.coerceAtLeast(500L))
        lyricsOverlayVisible = false
    }
    LaunchedEffect(visible) {
        if (!visible) lyricsOverlayVisible = true
    }

    val adaptiveEnabled = playerTheme == PlayerTheme.Adaptive
    val fullscreenArtworkEnabled = fullscreenArtwork
    val adaptiveColors = rememberAdaptivePlayerColors(
        bitmap = backgroundArtwork?.sourceBitmap,
        enabled = adaptiveEnabled || adaptiveTextColor,
    )
    val basePlayerColors = LocalTuneColors.current
    val effectivePlayerColors = when {
        adaptiveEnabled -> basePlayerColors.copy(
            playerBackdrop = adaptiveColors.background,
            onPrimary = adaptiveColors.accent,
            textMain = adaptiveColors.accent,
            textMuted = adaptiveColors.dim,
            foregroundSubtle = adaptiveColors.faint,
        )
        adaptiveTextColor -> basePlayerColors.copy(
            onPrimary = adaptiveColors.accent,
            textMain = adaptiveColors.accent,
            textMuted = adaptiveColors.dim,
            foregroundSubtle = adaptiveColors.faint,
        )
        else -> basePlayerColors
    }
    val overlayDominant by animateColorAsState(
        targetValue = backgroundArtwork?.dominant ?: effectivePlayerColors.playerBackdrop,
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "lyrics-overlay-dominant",
    )
    val lyricsOverlayColor = remember(overlayDominant, fullscreenArtworkEnabled, effectivePlayerColors.playerBackdrop) {
        val base = if (fullscreenArtworkEnabled) overlayDominant else effectivePlayerColors.playerBackdrop
        val tinted = overlayDominant.copy(alpha = 0.66f).compositeOver(base)
        if (fullscreenArtworkEnabled) tinted
        else effectivePlayerColors.playerBackdrop.copy(alpha = 0.24f).compositeOver(tinted)
    }

    CompositionLocalProvider(
        LocalTuneColors provides effectivePlayerColors,
        LocalPlayerSurfaceColor provides lyricsOverlayColor,
        LocalTuneBackdrop provides null,
    ) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (prewarm && expansionProgress.value <= 0f && !visible) 0f else 1f
                }
                .onGloballyPositioned { panelOriginInRoot = it.positionInRoot() },
        ) {
            val containerMaxWidth = maxWidth
            val containerMaxHeight = maxHeight
            val expandedArtworkSize = minOf(
                containerMaxWidth - FullScreenArtworkHorizontalInset,
                (containerMaxHeight - FullScreenPlayerArtworkVerticalReserve).coerceAtLeast(0.dp),
            )
            val compactMetadataWidth = maxWidth - 20.dp
            val queuePanelWidth = maxWidth
            val artworkSize by animateDpAsState(
                targetValue = if (isPanelOpen || lyricsView) FullScreenPlayerCompactArtworkSize else expandedArtworkSize,
                animationSpec = tween(320, easing = FastOutSlowInEasing),
                label = "full-screen-artwork-size",
            )
            val artworkHorizontalOffset by animateDpAsState(
                targetValue = if (isPanelOpen || lyricsView) FullScreenPlayerCompactLeftInset else ((maxWidth - 40.dp) - expandedArtworkSize) / 2,
                animationSpec = tween(320, easing = FastOutSlowInEasing),
                label = "full-screen-artwork-horizontal-offset",
            )
            val artworkCornerRadius by animateDpAsState(
                targetValue = if (isPanelOpen || lyricsView) FullScreenPlayerCompactCornerRadius else FullScreenArtworkCornerRadius,
                animationSpec = tween(320, easing = FastOutSlowInEasing),
                label = "full-screen-artwork-corner-radius",
            )
            val topBlockHeight by animateDpAsState(
                targetValue = when {
                    lyricsView -> FullScreenPlayerCompactArtworkSize
                    isQueueReordering -> maxHeight
                    else -> expandedArtworkSize + FullScreenArtworkMetadataGap + FullScreenArtworkMetadataHeight
                },
                animationSpec = tween(
                    if (isQueueReordering) QueueReorderTransitionDurationMs else 320,
                    easing = FastOutSlowInEasing,
                ),
                label = "full-screen-header-height",
            )
            val density = LocalDensity.current
            val p = expansionProgress.value.coerceIn(0f, 1f)
            val useMorph = false
            val contentRevealAlpha = 1f
            val sliderOverhangPx = with(density) { SliderTrackTopOverhang.toPx() }
            val lyricsBottomInsetPx =
                ((lyricsOverlayHeightPx - sliderOverhangPx).coerceAtLeast(0f)) * lyricsOverlayAlpha
            val lyricsControlsInsetPx = (lyricsOverlayHeightPx - sliderOverhangPx).coerceAtLeast(0f)
            val lyricsBottomInsetDp = with(density) { lyricsBottomInsetPx.toDp() }
            var doubleTapSeekFeedback by remember(item.trackId) { mutableStateOf<Pair<Boolean, Long>?>(null) }
            LaunchedEffect(doubleTapSeekFeedback) {
                if (doubleTapSeekFeedback != null) {
                    delay(700L)
                    doubleTapSeekFeedback = null
                }
            }
            val useDesktopSplitLayout = focusedMode && maxWidth >= 740.dp
            var restingArtworkRectInRoot by remember { mutableStateOf<Rect?>(null) }
            var isCardInspectActive by remember(item.trackId) { mutableStateOf(false) }
            var cardInspectDragDelta by remember(item.trackId) { mutableStateOf(Offset.Zero) }
            var cardInspectLiftProgress by remember(item.trackId) { mutableFloatStateOf(0f) }
            val cardInspectEnabled = funFeatures.cardInspectPreview &&
                (useDesktopSplitLayout || (!isPanelOpen && !lyricsView)) &&
                !isPreparing &&
                visible &&
                p >= 0.99f
            LaunchedEffect(cardInspectEnabled) {
                if (!cardInspectEnabled) {
                    isCardInspectActive = false
                    cardInspectDragDelta = Offset.Zero
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = p }
                    .semantics { contentDescription = playerDescription },
            ) {
                FullScreenPlayerBackground(
                    artwork = backgroundArtwork,
                    outgoingArtwork = outgoingArtwork,
                    incomingArtwork = incomingArtwork,
                    crossfadeProgress = crossfadeProgress,
                    isArtworkCrossfading = isArtworkCrossfading,
                    adaptiveBackground = fullscreenArtworkEnabled,
                    playerTheme = playerTheme,
                    appleBackdrop = appleBackdrop,
                    dynamicBackdrop = dynamicBackdrop,
                    backdropActive = isBackdropActive,
                    lyricsVisible = lyricsView || useDesktopSplitLayout,
                    presetSeed = item.title,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (glassHazeState == null) Modifier else Modifier.hazeSource(glassHazeState)),
                )
                Column(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (useDesktopSplitLayout) 24.dp else 16.dp,
                                end = if (useDesktopSplitLayout) 24.dp else 16.dp,
                                top = if (useDesktopSplitLayout) 16.dp else 12.dp,
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerHeaderActionButton(
                            label = closeLabel,
                            onClick = onClosePlayback,
                            surfaceColor = fullScreenSecondaryControlBackground(effectivePlayerColors),
                            borderColor = effectivePlayerColors.borderGlass,
                        ) {
                            MaterialSymbol(
                                symbol = MaterialSymbols.Close,
                                contentDescription = null,
                                size = 18.dp,
                                tint = effectivePlayerColors.onPrimary,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (onEnterVrMode != null) {
                                val enterVrLabel = stringResource(R.string.enter_immersive_vr)
                                PlayerHeaderActionButton(
                                    label = enterVrLabel,
                                    onClick = onEnterVrMode,
                                    surfaceColor = fullScreenSecondaryControlBackground(effectivePlayerColors),
                                    borderColor = effectivePlayerColors.borderGlass,
                                ) {
                                    PlayerVrModeGlyph(
                                        tint = effectivePlayerColors.onPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (onToggleFocus != null) {
                                PlayerHeaderActionButton(
                                    label = focusLabel,
                                    onClick = onToggleFocus,
                                    surfaceColor = fullScreenSecondaryControlBackground(effectivePlayerColors),
                                    borderColor = effectivePlayerColors.borderGlass,
                                ) {
                                    PlayerFocusModeGlyph(
                                        isFocused = focusedMode,
                                        tint = effectivePlayerColors.onPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            PlayerHeaderActionButton(
                                label = minimizeLabel,
                                onClick = onDismiss,
                                surfaceColor = fullScreenSecondaryControlBackground(effectivePlayerColors),
                                borderColor = effectivePlayerColors.borderGlass,
                            ) {
                                MaterialSymbol(
                                    symbol = MaterialSymbols.ArrowDownward,
                                    contentDescription = null,
                                    size = 18.dp,
                                    tint = effectivePlayerColors.onPrimary,
                                )
                            }
                        }
                    }
                    if (useDesktopSplitLayout) {
                        val rightPanel = selectedPanel ?: FullScreenPlayerPanel.Lyrics
                        val leftColumnWidth = (containerMaxWidth * 0.34f).coerceIn(300.dp, 352.dp)
                        val desktopArtworkSize = minOf(
                            leftColumnWidth,
                            (containerMaxHeight - 360.dp).coerceAtLeast(180.dp),
                        ).coerceIn(200.dp, 320.dp)
                        val haptics = LocalHapticFeedback.current
                        val latestDurationMs = rememberUpdatedState(durationMs)
                        val latestOnSeek = rememberUpdatedState(onSeek)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 1040.dp)
                                    .fillMaxSize()
                                    .padding(horizontal = 40.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .width(leftColumnWidth)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    FullScreenPlayerSwipeTarget(
                                        testTag = FullScreenPlayerArtworkSwipeTestTag,
                                        swipeState = horizontalSwipeState,
                                        displayedOffset = displayedHorizontalSwipeOffset,
                                        onPrevious = onPrevious,
                                        onNext = onNext,
                                        canNavigatePrevious = canNavigatePrevious,
                                        canNavigateNext = canNavigateNext,
                                        enabled = false,
                                    ) {
                                        val coverShape = RoundedCornerShape(FullScreenArtworkCornerRadius)
                                        val coverLiftEnabled = !isCardInspectActive && cardInspectLiftProgress <= 0.01f
                                        val coverLiftState = rememberSpatialLiftState(
                                            spec = SpatialLiftDefaults.Cover,
                                            enabled = coverLiftEnabled,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(desktopArtworkSize)
                                                .spatialLiftZIndex(coverLiftState)
                                                .spatialLiftTarget(coverLiftState, enabled = coverLiftEnabled, observePointerPress = false)
                                                .onGloballyPositioned { coords ->
                                                    val rect = coords.boundsInRoot()
                                                    if (rect.width > 0f && rect.height > 0f) {
                                                        restingArtworkRectInRoot = rect
                                                    }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            // Keep zOffset unconditionally attached above pointerInput so toggling
                                            // coverLiftEnabled on long-press start never cancels artworkCardInspectGesture.
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .spatialLiftZOffset(coverLiftState)
                                                    .graphicsLayer {
                                                        alpha = if (cardInspectLiftProgress > 0.01f) 0f else 1f
                                                        scaleX = artworkScale
                                                        scaleY = artworkScale
                                                    }
                                                    .spatialLiftShadow(coverLiftState, coverShape)
                                                    .spatialLiftLayer(coverLiftState, coverShape, applyZOffset = false),
                                            ) {
                                                FullScreenPlayerArtwork(
                                                    artwork = coverArtwork,
                                                    outgoingArtwork = outgoingArtwork,
                                                    incomingArtwork = incomingArtwork,
                                                    crossfadeProgress = crossfadeProgress,
                                                    isArtworkCrossfading = isArtworkCrossfading,
                                                    fullscreen = fullscreenArtworkEnabled,
                                                    swap = artworkSwap,
                                                    cornerRadius = FullScreenArtworkCornerRadius,
                                                    vinylRingWearEnabled = funFeatures.vinylRingWear,
                                                    vinylWearProgress = computeVinylWearProgress(currentTrackPlayCount),
                                                    gyroSheenEnabled = funFeatures.gyroSheenAndKnobDetent,
                                                    isCompactPanelOpen = false,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .semantics { testTag = FullScreenPlayerArtworkTestTag }
                                                        .artworkCardInspectGesture(
                                                            enabled = cardInspectEnabled,
                                                            trackKey = item.trackId,
                                                            onInspectStart = { isCardInspectActive = true },
                                                            onInspectDragDelta = { cardInspectDragDelta = it },
                                                            onInspectEnd = {
                                                                isCardInspectActive = false
                                                                cardInspectDragDelta = Offset.Zero
                                                            },
                                                        )
                                                        .pointerInput(item.trackId, isPreparing) {
                                                            if (isPreparing) return@pointerInput
                                                            detectTapGestures(
                                                                onDoubleTap = { tapOffset ->
                                                                    val dur = latestDurationMs.value
                                                                    if (dur <= 0L) return@detectTapGestures
                                                                    val isForward = tapOffset.x >= size.width / 2f
                                                                    val targetMs = (displayedPositionMs.longValue + if (isForward) 10_000L else -10_000L)
                                                                        .coerceIn(0L, dur)
                                                                    lyricsSeekPositionMs = targetMs
                                                                    lyricsSeekRequestId += 1
                                                                    latestOnSeek.value(targetMs)
                                                                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                                                    doubleTapSeekFeedback = isForward to System.nanoTime()
                                                                },
                                                            )
                                                        },
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .spatialLiftZOffset(coverLiftState),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                DoubleTapSeekFeedbackBadge(feedback = doubleTapSeekFeedback)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(18.dp))
                                    FullScreenPlayerMetadataTransition(
                                        item = item,
                                        crossfade = artworkCrossfade,
                                        displayedHorizontalSwipeOffset = displayedHorizontalSwipeOffset,
                                        hazeState = glassHazeState,
                                        compact = false,
                                        isFavorite = isFavorite,
                                        onFavoriteToggle = onFavoriteToggle,
                                        isNeteaseTrack = isNeteaseTrack ?: (NeteaseRepository.songIdForTrack(item.trackId) != null),
                                        isNeteaseLiked = isNeteaseLiked,
                                        onNeteaseLikeToggle = onNeteaseLikeToggle,
                                        contextTrack = contextTrack,
                                        contextMenuExpanded = isTrackContextMenuExpanded,
                                        onContextMenuOpen = { isTrackContextMenuExpanded = true },
                                        onContextMenuDismiss = { isTrackContextMenuExpanded = false },
                                        playbackQueue = queue,
                                        onTrackPlayNext = onTrackPlayNext,
                                        onTrackAddToQueue = onTrackAddToQueue,
                                        moodRadioEligibleTrackIds = moodRadioEligibleTrackIds,
                                        onStartMoodRadio = onStartMoodRadio,
                                        onTrackGoToAlbum = onTrackGoToAlbum,
                                        onTrackGoToArtist = onTrackGoToArtist,
                                        onTrackContextBottomSheet = onTrackContextBottomSheet,
                                        onCloseFullscreenThen = onCloseFullscreenThen,
                                        onMoreClick = {
                                            if (onOpenMoreActions != null) {
                                                onOpenMoreActions()
                                            } else {
                                                isMoreActionsSheetOpen = true
                                            }
                                        },
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    FullScreenPlayerControls(
                                        trackId = item.trackId,
                                        position = displayedPositionMs,
                                        durationMs = durationMs,
                                        displayedDurationMs = displayedDurationMs,
                                        isPreparing = isPreparing,
                                        isPlaying = showsPause,
                                        isBuffering = isBuffering,
                                        canNavigatePrevious = canNavigatePrevious,
                                        canNavigateNext = canNavigateNext,
                                        volume = volume,
                                        queue = queue,
                                        contextTrack = contextTrack,
                                        showQualityBadge = showQualityBadge,
                                        selectedPanel = rightPanel,
                                        isQueueReordering = false,
                                        onPanelSelected = { panel -> selectedPanel = panel ?: FullScreenPlayerPanel.Lyrics },
                                        onSeekRequested = { positionMs ->
                                            lyricsSeekPositionMs = positionMs
                                            lyricsSeekRequestId += 1
                                            onSeek(positionMs)
                                        },
                                        onSeekConfirmed = { lyricsSeekPositionMs = null },
                                        onVolumeChange = onVolumeChange,
                                        onPrevious = onPrevious,
                                        onPlayPause = onPlayPause,
                                        onNext = onNext,
                                        onOpenMediaOutputSwitcher = onOpenMediaOutputSwitcher,
                                        showVolumeSlider = showVolumeSlider,
                                        showLyricsButton = true,
                                        abLoopState = abLoopState,
                                        onFineTuneAbLoop = onFineTuneAbLoop,
                                        onClearAbLoop = onClearAbLoop,
                                        knobDetentAndInertia = funFeatures.gyroSheenAndKnobDetent,
                                        onScrubVelocityChange = if (funFeatures.cassetteMode) onCassetteScrubChange else null,
                                        compactVerticalSpacing = true,
                                        showPanelToggleRow = false,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                    ) {
                                        FullScreenToggleIcon(
                                            selected = rightPanel == FullScreenPlayerPanel.Lyrics,
                                            symbol = MaterialSymbols.Lyrics,
                                            label = stringResource(R.string.player_lyrics),
                                            shape = RoundedCornerShape(8.dp),
                                            containerSize = 32.dp,
                                            iconSize = 24.dp,
                                            onClick = { selectedPanel = FullScreenPlayerPanel.Lyrics },
                                        )
                                        Box(Modifier.size(60.dp)) {
                                            FullScreenToggleIcon(
                                                selected = rightPanel == FullScreenPlayerPanel.Queue,
                                                symbol = MaterialSymbols.QueueMusic,
                                                label = stringResource(R.string.player_queue),
                                                shape = RoundedCornerShape(8.dp),
                                                containerSize = 32.dp,
                                                iconSize = 24.dp,
                                                onClick = {
                                                    selectedPanel = if (rightPanel == FullScreenPlayerPanel.Queue) {
                                                        FullScreenPlayerPanel.Lyrics
                                                    } else {
                                                        FullScreenPlayerPanel.Queue
                                                    }
                                                },
                                                modifier = Modifier.align(Alignment.Center),
                                            )
                                            if (rightPanel != FullScreenPlayerPanel.Queue) {
                                                queueStatusBadgeSymbol(queue)?.let { QueueStatusBadge(it) }
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                    ) {
                                        AnimatedContent(
                                            targetState = rightPanel,
                                            transitionSpec = {
                                                (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                                    slideInVertically(tween(220, easing = FastOutSlowInEasing)) { 10 }) togetherWith
                                                    (fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                                                        slideOutVertically(tween(150, easing = FastOutSlowInEasing)) { -8 })
                                            },
                                            label = "focused-player-right-panel",
                                        ) { panel ->
                                            if (panel == FullScreenPlayerPanel.Queue) {
                                                FullScreenQueuePanel(
                                                    queue = queue,
                                                    moodRadioActive = moodRadioActive,
                                                    tracks = queueTracks,
                                                    currentTrackId = item.trackId,
                                                    isPlaying = isPlaying,
                                                    onTrackSelected = onQueueTrackSelected,
                                                    onTrackRemoved = onQueueTrackRemoved,
                                                    onTrackPlayNext = onTrackPlayNext,
                                                    onReorder = onQueueReordered,
                                                    onReorderDragStateChange = { isQueueReordering = it },
                                                    onShuffleChange = onShuffleChange,
                                                    onRepeatModeChange = onRepeatModeChange,
                                                    onDeduplicateQueue = onDeduplicateQueue,
                                                    onFavoriteChange = onFavoriteToggle,
                                                    onTrackGoToAlbum = onTrackGoToAlbum,
                                                    onTrackGoToArtist = onTrackGoToArtist,
                                                    onTrackContextBottomSheet = onTrackContextBottomSheet,
                                                    onCloseFullscreenThen = onCloseFullscreenThen,
                                                    hazeState = glassHazeState,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                FullScreenPlayerLyricsPanel(
                                                    trackId = item.trackId,
                                                    lyrics = lyrics,
                                                    loading = lyricsLoading,
                                                    isPlaying = isPlaying,
                                                    translationVisible = translationVisible,
                                                    onTranslationToggle = onTranslationToggle,
                                                    springStrength = lyricSpringStrength,
                                                    browseIdleReturnMs = lyricFocusReturnDelayMs,
                                                    position = displayedPositionMs,
                                                    initialPositionMs = displayedPositionMs.longValue,
                                                    pendingSeekPositionMs = lyricsSeekPositionMs,
                                                    seekRequestId = lyricsSeekRequestId,
                                                    onSeek = onSeek,
                                                    modifier = Modifier.fillMaxSize(),
                                                    fullscreen = true,
                                                    bottomInsetPx = 0f,
                                                    controlsInsetPx = 0f,
                                                    translationButtonVisible = true,
                                                    onShowControls = {},
                                                    onHideControls = {},
                                                    onInteraction = noteLyricsInteraction,
                                                    onSeekInteraction = noteLyricsInteraction,
                                                    fontLevel = lyricsFontLevel,
                                                    lyricsGravityEnabled = funFeatures.lyricsGravity,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.height(16.dp))
                        FullScreenPlayerTopStage(
                            item = item,
                            topBlockHeight = topBlockHeight,
                            expandedArtworkSize = expandedArtworkSize,
                            compactMetadataWidth = compactMetadataWidth,
                            queuePanelWidth = queuePanelWidth,
                            artworkSize = artworkSize,
                            artworkHorizontalOffset = artworkHorizontalOffset,
                            artworkCornerRadius = artworkCornerRadius,
                            artworkScale = artworkScale,
                            artworkTransformOrigin = artworkTransformOrigin,
                            p = p,
                            useMorph = useMorph,
                            miniPlayerBounds = miniPlayerBounds,
                            artworkTargetRectInRoot = artworkTargetRectInRoot,
                            compactArtworkTargetRectInRoot = compactArtworkTargetRectInRoot,
                            onRestingArtworkRectChanged = { restingArtworkRectInRoot = it },
                            onArtworkTargetRectChanged = { artworkTargetRectInRoot = it },
                            onCompactArtworkTargetRectChanged = { compactArtworkTargetRectInRoot = it },
                            contentRevealAlpha = contentRevealAlpha,
                            displayedHorizontalSwipeOffset = displayedHorizontalSwipeOffset,
                            horizontalSwipeState = horizontalSwipeState,
                            canNavigatePrevious = canNavigatePrevious,
                            canNavigateNext = canNavigateNext,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            coverArtwork = coverArtwork,
                            outgoingArtwork = outgoingArtwork,
                            incomingArtwork = incomingArtwork,
                            crossfadeProgress = crossfadeProgress,
                            isArtworkCrossfading = isArtworkCrossfading,
                            artworkSwap = artworkSwap,
                            artworkCrossfade = artworkCrossfade,
                            fullscreenArtworkEnabled = fullscreenArtworkEnabled,
                            funFeatures = funFeatures,
                            currentTrackPlayCount = currentTrackPlayCount,
                            selectedPanel = selectedPanel,
                            onSelectedPanelChanged = { selectedPanel = it },
                            lyricsView = lyricsView,
                            isPreparing = isPreparing,
                            isPlaying = isPlaying,
                            cardInspectEnabled = cardInspectEnabled,
                            cardInspectLiftProgress = cardInspectLiftProgress,
                            onCardInspectActiveChanged = { isCardInspectActive = it },
                            onCardInspectDragDeltaChanged = { cardInspectDragDelta = it },
                            displayedPositionMs = displayedPositionMs,
                            durationMs = durationMs,
                            onSeek = onSeek,
                            onDoubleTapSeekFeedback = { doubleTapSeekFeedback = it },
                            doubleTapSeekFeedback = doubleTapSeekFeedback,
                            onLyricsSeekRequested = { targetMs ->
                                lyricsSeekPositionMs = targetMs
                                lyricsSeekRequestId += 1
                            },
                            isFavorite = isFavorite,
                            onFavoriteToggle = onFavoriteToggle,
                            isNeteaseTrack = isNeteaseTrack,
                            isNeteaseLiked = isNeteaseLiked,
                            onNeteaseLikeToggle = onNeteaseLikeToggle,
                            contextTrack = contextTrack,
                            isTrackContextMenuExpanded = isTrackContextMenuExpanded,
                            onContextMenuOpen = { isTrackContextMenuExpanded = true },
                            onContextMenuDismiss = { isTrackContextMenuExpanded = false },
                            queue = queue,
                            queueTracks = queueTracks,
                            moodRadioEligibleTrackIds = moodRadioEligibleTrackIds,
                            onStartMoodRadio = onStartMoodRadio,
                            moodRadioActive = moodRadioActive,
                            onTrackPlayNext = onTrackPlayNext,
                            onTrackAddToQueue = onTrackAddToQueue,
                            onTrackGoToAlbum = onTrackGoToAlbum,
                            onTrackGoToArtist = onTrackGoToArtist,
                            onTrackContextBottomSheet = onTrackContextBottomSheet,
                            onCloseFullscreenThen = onCloseFullscreenThen,
                            onMoreClick = {
                                if (onOpenMoreActions != null) {
                                    onOpenMoreActions()
                                } else {
                                    isMoreActionsSheetOpen = true
                                }
                            },
                            onQueueTrackSelected = onQueueTrackSelected,
                            onQueueTrackRemoved = onQueueTrackRemoved,
                            onQueueReordered = onQueueReordered,
                            onQueueReorderingChanged = { isQueueReordering = it },
                            onShuffleChange = onShuffleChange,
                            onRepeatModeChange = onRepeatModeChange,
                            onDeduplicateQueue = onDeduplicateQueue,
                            glassHazeState = glassHazeState,
                        )
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = lyricsView,
                                modifier = Modifier.fillMaxSize(),
                                enter = fadeIn(tween(240, delayMillis = 60)) + slideInVertically(tween(240, delayMillis = 60)) { 12 },
                                exit = ExitTransition.None,
                            ) {
                                FullScreenPlayerLyricsPanel(
                                    trackId = item.trackId,
                                    lyrics = lyrics,
                                    loading = lyricsLoading,
                                    isPlaying = isPlaying,
                                    translationVisible = translationVisible,
                                    onTranslationToggle = onTranslationToggle,
                                    springStrength = lyricSpringStrength,
                                    browseIdleReturnMs = lyricFocusReturnDelayMs,
                                    position = displayedPositionMs,
                                    initialPositionMs = displayedPositionMs.longValue,
                                    pendingSeekPositionMs = lyricsSeekPositionMs,
                                    seekRequestId = lyricsSeekRequestId,
                                    onSeek = onSeek,
                                    modifier = Modifier.fillMaxSize(),
                                    fullscreen = true,
                                    bottomInsetPx = lyricsBottomInsetPx,
                                    controlsInsetPx = lyricsControlsInsetPx,
                                    translationButtonVisible = lyricsOverlayVisible,
                                    onShowControls = showLyricsControls,
                                    onHideControls = hideLyricsControls,
                                    onInteraction = noteLyricsInteraction,
                                    onSeekInteraction = noteLyricsInteraction,
                                    fontLevel = lyricsFontLevel,
                                    lyricsGravityEnabled = funFeatures.lyricsGravity,
                                )
                            }
                        }
                    }
                }
                if (!useDesktopSplitLayout) {
                    FullScreenPlayerBottomControlsOverlay(
                        lyricsView = lyricsView,
                        lyricsOverlayAlpha = lyricsOverlayAlpha,
                        contentRevealAlpha = contentRevealAlpha,
                        lyricsBottomInsetPx = lyricsBottomInsetPx,
                        lyricsBottomInsetDp = lyricsBottomInsetDp,
                        lyricsControlsInteractive = lyricsControlsInteractive,
                        lyricsControlsHeightPx = lyricsControlsHeightPx,
                        playerTheme = playerTheme,
                        lyricsOverlayColor = lyricsOverlayColor,
                        onOverlayHeightChanged = { lyricsOverlayHeightPx = it },
                        onControlsHeightChanged = { lyricsControlsHeightPx = it },
                        onNoteLyricsInteraction = noteLyricsInteraction,
                    ) { controlsModifier ->
                        FullScreenPlayerControls(
                            trackId = item.trackId,
                            position = displayedPositionMs,
                            durationMs = durationMs,
                            displayedDurationMs = displayedDurationMs,
                            isPreparing = isPreparing,
                            isPlaying = showsPause,
                            isBuffering = isBuffering,
                            canNavigatePrevious = canNavigatePrevious,
                            canNavigateNext = canNavigateNext,
                            volume = volume,
                            queue = queue,
                            contextTrack = contextTrack,
                            showQualityBadge = showQualityBadge,
                            selectedPanel = selectedPanel,
                            isQueueReordering = isQueueReordering,
                            onPanelSelected = { selectedPanel = it },
                            onSeekRequested = { positionMs ->
                                lyricsSeekPositionMs = positionMs
                                lyricsSeekRequestId += 1
                                onSeek(positionMs)
                            },
                            onSeekConfirmed = { lyricsSeekPositionMs = null },
                            onVolumeChange = onVolumeChange,
                            onPrevious = onPrevious,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onOpenMediaOutputSwitcher = onOpenMediaOutputSwitcher,
                            showVolumeSlider = showVolumeSlider,
                            showLyricsButton = true,
                            abLoopState = abLoopState,
                            onFineTuneAbLoop = onFineTuneAbLoop,
                            onClearAbLoop = onClearAbLoop,
                            knobDetentAndInertia = funFeatures.gyroSheenAndKnobDetent,
                            onScrubVelocityChange = if (funFeatures.cassetteMode) onCassetteScrubChange else null,
                            modifier = controlsModifier,
                        )
                    }
                }
            }
            FullScreenPlayerCardInspectLayer(
                active = isCardInspectActive,
                dragDelta = cardInspectDragDelta,
                restingArtworkRectInRoot = restingArtworkRectInRoot,
                panelOriginInRoot = panelOriginInRoot,
                artworkScale = artworkScale,
                coverArtwork = coverArtwork,
                outgoingArtwork = outgoingArtwork,
                incomingArtwork = incomingArtwork,
                crossfadeProgress = crossfadeProgress,
                isArtworkCrossfading = isArtworkCrossfading,
                artworkSwap = artworkSwap,
                funFeatures = funFeatures,
                currentTrackPlayCount = currentTrackPlayCount,
                onLiftProgressChanged = { cardInspectLiftProgress = it },
            )
            if (onOpenMoreActions == null && isMoreActionsSheetOpen) {
                PlayerMoreActionsBottomSheet(
                    item = item,
                    contextTrack = contextTrack,
                    lyrics = lyrics,
                    playbackSpeed = playbackSpeed,
                    abLoopState = abLoopState,
                    sleepTimerState = sleepTimerState,
                    moodRadioEligibleTrackIds = moodRadioEligibleTrackIds,
                    onSpeedSelected = onPlaybackSpeedSelected,
                    onSetAbLoopPointA = onSetAbLoopPointA,
                    onSetAbLoopPointB = onSetAbLoopPointB,
                    onFineTuneAbLoop = onFineTuneAbLoop,
                    onClearAbLoop = onClearAbLoop,
                    onSleepTimerMinutes = onSleepTimerMinutes,
                    onSleepTimerAfterTrack = onSleepTimerAfterTrack,
                    onCancelSleepTimer = onCancelSleepTimer,
                    onExportLrc = onExportLrc,
                    onStartMoodRadio = onStartMoodRadio,
                    onTrackGoToAlbum = onTrackGoToAlbum,
                    onTrackGoToArtist = onTrackGoToArtist,
                    onTrackContextBottomSheet = onTrackContextBottomSheet,
                    onCloseFullscreenThen = onCloseFullscreenThen,
                    onDismiss = { isMoreActionsSheetOpen = false },
                )
            }
        }
    }
}

@Composable
private fun PlayerHeaderActionButton(
    label: String,
    onClick: () -> Unit,
    surfaceColor: Color,
    borderColor: Color,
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
            .size(44.dp)
            .spatialLiftZIndex(liftState)
            .spatialLiftTarget(liftState, enabled = true)
            .spatialLiftZOffset(liftState)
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
        Box(
            modifier = Modifier
                .size(34.dp)
                .spatialLiftShadow(liftState, CircleShape)
                .spatialLiftLayer(liftState, CircleShape, applyZOffset = false)
                .clip(CircleShape)
                .background(surfaceColor)
                .border(0.5.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun PlayerFocusModeGlyph(
    isFocused: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.6.dp.toPx()
        if (!isFocused) {
            // Diagonal expand arrows: enter focused overlay over main window.
            val m = w * 0.19f
            val arm = w * 0.28f
            val topRightTip = Offset(w - m, m)
            val bottomLeftTip = Offset(m, h - m)
            val topRightCorner = Path().apply {
                moveTo(w - m - arm, m)
                lineTo(topRightTip.x, topRightTip.y)
                lineTo(w - m, m + arm)
            }
            val bottomLeftCorner = Path().apply {
                moveTo(m + arm, h - m)
                lineTo(bottomLeftTip.x, bottomLeftTip.y)
                lineTo(m, h - m - arm)
            }
            drawPath(
                path = topRightCorner,
                color = tint,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = bottomLeftCorner,
                color = tint,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawLine(
                color = tint,
                start = Offset(w * 0.56f, h * 0.44f),
                end = topRightTip,
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(w * 0.44f, h * 0.56f),
                end = bottomLeftTip,
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        } else {
            // Split sidecar dock glyph: return to side Augment window.
            val corner = 2.dp.toPx()
            val gap = w * 0.10f
            val sideW = w * 0.24f
            val mainW = w * 0.54f
            val boxH = h * 0.62f
            val top = (h - boxH) / 2f
            val startX = (w - (mainW + gap + sideW)) / 2f
            drawRoundRect(
                color = tint.copy(alpha = 0.72f),
                topLeft = Offset(startX, top),
                size = Size(mainW, boxH),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = strokePx),
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(startX + mainW + gap, top),
                size = Size(sideW, boxH),
                cornerRadius = CornerRadius(corner * 0.7f, corner * 0.7f),
            )
        }
    }
}

@Composable
private fun PlayerVrModeGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.6.dp.toPx()
        // Outer rounded visor outline with lower nose bridge notch suggesting VR immersion.
        val left = w * 0.12f
        val right = w * 0.88f
        val top = h * 0.27f
        val bottom = h * 0.74f
        val r = w * 0.14f
        val bridgeHalf = w * 0.11f
        val bridgeHeight = h * 0.11f
        val path = Path().apply {
            moveTo(left + r, top)
            lineTo(right - r, top)
            quadraticTo(right, top, right, top + r)
            lineTo(right, bottom - r)
            quadraticTo(right, bottom, right - r, bottom)
            lineTo(w * 0.5f + bridgeHalf, bottom)
            quadraticTo(w * 0.5f, bottom - bridgeHeight, w * 0.5f - bridgeHalf, bottom)
            lineTo(left + r, bottom)
            quadraticTo(left, bottom, left, bottom - r)
            lineTo(left, top + r)
            quadraticTo(left, top, left + r, top)
            close()
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Subtle twin eye lenses inside the visor.
        drawCircle(
            color = tint.copy(alpha = 0.85f),
            radius = w * 0.06f,
            center = Offset(w * 0.35f, h * 0.49f),
        )
        drawCircle(
            color = tint.copy(alpha = 0.85f),
            radius = w * 0.06f,
            center = Offset(w * 0.65f, h * 0.49f),
        )
    }
}
