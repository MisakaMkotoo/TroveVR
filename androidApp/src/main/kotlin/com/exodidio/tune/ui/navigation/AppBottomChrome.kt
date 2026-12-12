package com.exodidio.tune.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.exodidio.tune.AppDestination
import com.exodidio.tune.player.PlaybackQueueSnapshot
import com.exodidio.tune.player.PlaybackState
import dev.chrisbanes.haze.HazeState

/**
 * VR 空间底栏 Dock：导航栏与迷你播放器在主窗口下方左右并排悬浮。
 */
@Composable
internal fun AppBottomChrome(
    visible: Boolean,
    isFullScreenPlayerVisible: Boolean,
    selectedDestination: AppDestination,
    visibleDestinations: List<AppDestination>,
    playbackState: PlaybackState,
    playbackQueue: PlaybackQueueSnapshot,
    hazeState: HazeState?,
    reduceMotion: Boolean,
    onDestinationSelected: (AppDestination) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onMiniPlayerDismiss: () -> Unit,
    onOpenFullScreenPlayer: () -> Unit,
    onMiniPlayerBoundsChanged: (MiniPlayerTransitionBounds) -> Unit,
    pillHost: NavPillMotionHost? = null,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) {
            EnterTransition.None
        } else {
            fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing))
        },
        exit = if (reduceMotion) {
            ExitTransition.None
        } else {
            fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing))
        },
        modifier = modifier,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingNavigationBar(
                selectedDestination = selectedDestination,
                visibleDestinations = visibleDestinations,
                hazeState = hazeState,
                onDestinationSelected = onDestinationSelected,
                fullNavigationContentAlpha = 1f,
                height = FloatingNavigationHeight,
                pillHost = pillHost,
                modifier = Modifier.width(380.dp),
            )
            AnimatedVisibility(
                visible = playbackState.showsMiniPlayer() && !isFullScreenPlayerVisible,
                enter = if (reduceMotion) {
                    EnterTransition.None
                } else {
                    fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                        expandHorizontally(
                            expandFrom = Alignment.Start,
                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                        )
                },
                exit = if (reduceMotion) {
                    ExitTransition.None
                } else {
                    fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                        shrinkHorizontally(
                            shrinkTowards = Alignment.Start,
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                        )
                },
            ) {
                MiniPlayer(
                    playbackState = playbackState,
                    playbackQueue = playbackQueue,
                    hazeState = hazeState,
                    compact = false,
                    onPreviousClick = onPrevious,
                    onPlayPauseClick = onPlayPause,
                    onNextClick = onNext,
                    onDismiss = onMiniPlayerDismiss,
                    onOpenFullScreenPlayer = onOpenFullScreenPlayer,
                    onFullScreenPlayerDrag = {},
                    onFullScreenPlayerDragEnd = {},
                    stableGlassWidth = null,
                    fullScreenExpansionProgress = 0f,
                    verticalDragEnabled = false,
                    onBoundsChanged = onMiniPlayerBoundsChanged,
                    modifier = Modifier.width(340.dp),
                )
            }
        }
    }
}
