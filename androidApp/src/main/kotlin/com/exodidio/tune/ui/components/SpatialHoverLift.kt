package com.exodidio.tune.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.runtime.rememberUpdatedState
import com.exodidio.tune.ui.theme.LocalTuneColors
import com.exodidio.tune.ui.theme.TuneRadii
import com.pico.spatial.ui.foundation.layout.zOffset
import kotlinx.coroutines.delay

import kotlin.time.Duration.Companion.milliseconds

@Immutable
internal data class SpatialLiftSpec(
    val restElevation: Dp = 0.dp,
    val hoverElevation: Dp,
    val pressedElevation: Dp = 0.dp,
    val enterDebounceMs: Long = 16L,
    val shadowBlur: Dp = 9.dp,
    val restShadowAlpha: Float = 0f,
    val shadowMaxAlpha: Float = 0.12f,
    val shadowSpread: Dp = 3.dp,
    val shadowOffsetY: Dp = 2.dp,
    val liftedSurfaceAlpha: Float = 0f,
    val restBorderAlpha: Float = 0.06f,
    val liftedBorderAlpha: Float = 0.12f,
)

internal val LocalSpatialLiftEnabled = androidx.compose.runtime.staticCompositionLocalOf { true }

internal object SpatialLiftDefaults {
    val FeaturedCard = SpatialLiftSpec(
        restElevation = 8.dp,
        hoverElevation = 18.dp,
        pressedElevation = 0.dp,
        enterDebounceMs = 18L,
        shadowBlur = 11.dp,
        restShadowAlpha = 0f,
        shadowMaxAlpha = 0.13f,
        shadowSpread = 4.dp,
        shadowOffsetY = 3.dp,
        liftedSurfaceAlpha = 0f,
        restBorderAlpha = 0.08f,
        liftedBorderAlpha = 0.14f,
    )

    val Cover = SpatialLiftSpec(
        restElevation = 8.dp,
        hoverElevation = 18.dp,
        pressedElevation = 0.dp,
        enterDebounceMs = 18L,
        shadowBlur = 10.dp,
        restShadowAlpha = 0f,
        shadowMaxAlpha = 0.13f,
        shadowSpread = 3.dp,
        shadowOffsetY = 3.dp,
        liftedSurfaceAlpha = 0f,
        restBorderAlpha = 0.08f,
        liftedBorderAlpha = 0.14f,
    )

    val ListRow = SpatialLiftSpec(
        restElevation = 0.dp,
        hoverElevation = 10.dp,
        pressedElevation = 0.dp,
        enterDebounceMs = 36L,
        shadowBlur = 7.dp,
        restShadowAlpha = 0f,
        shadowMaxAlpha = 0.08f,
        shadowSpread = 2.dp,
        shadowOffsetY = 2.dp,
        liftedSurfaceAlpha = 0.045f,
        restBorderAlpha = 0.04f,
        liftedBorderAlpha = 0.10f,
    )

    val TrackRow = SpatialLiftSpec(
        restElevation = 0.dp,
        hoverElevation = 8.dp,
        pressedElevation = 0.dp,
        enterDebounceMs = 36L,
        shadowBlur = 6.dp,
        restShadowAlpha = 0f,
        shadowMaxAlpha = 0.07f,
        shadowSpread = 1.dp,
        shadowOffsetY = 1.5.dp,
        liftedSurfaceAlpha = 0.04f,
        restBorderAlpha = 0.03f,
        liftedBorderAlpha = 0.09f,
    )

    val Button = SpatialLiftSpec(
        // 按钮整体高于普通卡片/歌单（即使歌单悬停抬升至 18dp），避免歌单遮挡按钮。
        restElevation = 22.dp,
        hoverElevation = 30.dp,
        pressedElevation = 0.dp,
        enterDebounceMs = 12L,
        shadowBlur = 9.dp,
        restShadowAlpha = 0f,
        shadowMaxAlpha = 0.11f,
        shadowSpread = 3.dp,
        shadowOffsetY = 2.5.dp,
        liftedSurfaceAlpha = 0f,
        restBorderAlpha = 0.08f,
        liftedBorderAlpha = 0.14f,
    )

    val CompactButton = SpatialLiftSpec(
        restElevation = 10.dp,
        hoverElevation = 18.dp,
        pressedElevation = 0.dp,
        enterDebounceMs = 12L,
        shadowBlur = 7.dp,
        restShadowAlpha = 0f,
        shadowMaxAlpha = 0.09f,
        shadowSpread = 2.dp,
        shadowOffsetY = 2.dp,
        liftedSurfaceAlpha = 0.045f,
        restBorderAlpha = 0.05f,
        liftedBorderAlpha = 0.11f,
    )

    val PlayerFloatingButton = SpatialLiftSpec(
        // 播放界面悬浮按钮默认更高（28dp 起步、悬停 38dp），既明显浮在背景与聚焦歌词（22dp）之上，又具备真实按压回程。
        restElevation = 28.dp,
        hoverElevation = 38.dp,
        pressedElevation = 0.dp,
        enterDebounceMs = 12L,
        shadowBlur = 11.dp,
        restShadowAlpha = 0f,
        shadowMaxAlpha = 0.14f,
        shadowSpread = 3.5.dp,
        shadowOffsetY = 3.dp,
        liftedSurfaceAlpha = 0.05f,
        restBorderAlpha = 0.09f,
        liftedBorderAlpha = 0.16f,
    )

    val Slider = SpatialLiftSpec(
        restElevation = 10.dp,
        hoverElevation = 20.dp,
        pressedElevation = 22.dp,
        enterDebounceMs = 12L,
        shadowBlur = 8.dp,
        restShadowAlpha = 0.04f,
        shadowMaxAlpha = 0.12f,
        shadowSpread = 2.dp,
        shadowOffsetY = 2.dp,
        liftedSurfaceAlpha = 0f,
        restBorderAlpha = 0.06f,
        liftedBorderAlpha = 0.14f,
    )

    val RowAction: SpatialLiftSpec
        get() = TrackRow

    val ListRowShape = RoundedCornerShape(14.dp)
    val TrackRowShape = RoundedCornerShape(12.dp)
    val CardShape = RoundedCornerShape(TuneRadii.LargeArtwork)
}

internal class SpatialBoundsHolder {
    var boundsInRoot: Rect? = null
}

@Stable
internal class SpatialLiftState(
    val spec: SpatialLiftSpec,
    val reduceMotion: Boolean,
    val hoverSource: MutableInteractionSource,
    val hoverProgressState: State<Float>,
    val elevationDpState: State<Float>,
    internal val boundsHolder: SpatialBoundsHolder,
    internal val updatePointerPressed: (Boolean) -> Unit,
) {
    internal var isTargetEnabled: Boolean = true
    val isHoveredVisualActive: Boolean by derivedStateOf {
        hoverProgressState.value > 0.01f
    }

    fun hoverBoostFraction(): Float {
        val rest = spec.restElevation.value
        val hover = spec.hoverElevation.value
        val span = (hover - rest).coerceAtLeast(0.1f)
        return ((elevationDpState.value - rest) / span).coerceIn(0f, 1f)
    }

    fun restPresenceFraction(): Float {
        val rest = spec.restElevation.value
        if (rest <= 0.05f) return if (elevationDpState.value > 0.05f) 1f else 0f
        return (elevationDpState.value / rest).coerceIn(0f, 1f)
    }

    fun liftZPx(density: Density): Float = with(density) {
        elevationDpState.value.coerceAtLeast(0f).dp.toPx()
    }
}

@Composable
internal fun rememberSpatialLiftState(
    spec: SpatialLiftSpec,
    enabled: Boolean = true,
    interactionSource: InteractionSource? = null,
    isPressedOverride: Boolean? = null,
): SpatialLiftState {
    val reduceMotion = LocalReduceMotion.current
    val enabled = enabled && LocalSpatialLiftEnabled.current
    val menuHost = LocalAnchoredPopupMenuHost.current
    val wrappedMenuActive = LocalAnchoredMenuActive.current
    val boundsHolder = remember { SpatialBoundsHolder() }
    val hoverSource = remember { MutableInteractionSource() }
    val rawHovered by hoverSource.collectIsHoveredAsState()
    val externalHovered by interactionSource?.collectIsHoveredAsState() ?: remember { mutableStateOf(false) }
    val combinedHovered = rawHovered || externalHovered

    var debouncedHovered by remember { mutableStateOf(false) }
    LaunchedEffect(combinedHovered, enabled, spec.enterDebounceMs) {
        if (!enabled || !combinedHovered) {
            debouncedHovered = false
        } else if (spec.enterDebounceMs > 0L) {
            delay(spec.enterDebounceMs.milliseconds)
            debouncedHovered = true
        } else {
            debouncedHovered = true
        }
    }

    val externalPressed by interactionSource?.collectIsPressedAsState() ?: remember { mutableStateOf(false) }
    var pointerPressed by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (!enabled) {
            pointerPressed = false
            debouncedHovered = false
        }
    }
    val isMenuDepressed = enabled && (wrappedMenuActive || (menuHost?.isAnchorActiveFor(boundsHolder.boundsInRoot) == true))
    val isPressed = enabled && (isPressedOverride ?: (externalPressed || pointerPressed))
    val isDepressed = isPressed || isMenuDepressed

    val hoverAnim = remember { Animatable(0f) }
    val elevationDpAnim = remember(spec.restElevation) {
        Animatable(0f)
    }

    val targetHover = if (enabled && debouncedHovered && !isDepressed) 1f else 0f
    val targetElevationDp = when {
        !enabled -> 0f
        isDepressed -> spec.pressedElevation.value
        debouncedHovered -> spec.hoverElevation.value
        else -> spec.restElevation.value
    }

    LaunchedEffect(targetHover, reduceMotion) {
        if (reduceMotion) {
            hoverAnim.snapTo(targetHover)
        } else {
            hoverAnim.animateTo(
                targetValue = targetHover,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 460f, visibilityThreshold = 0.002f),
            )
        }
    }

    LaunchedEffect(targetElevationDp, isDepressed, reduceMotion) {
        if (reduceMotion) {
            elevationDpAnim.snapTo(targetElevationDp)
        } else {
            val animSpec = if (isDepressed) {
                // Snappy physical drop onto the background plane on press / menu open.
                spring(dampingRatio = 0.90f, stiffness = 860f, visibilityThreshold = 0.02f)
            } else {
                spring(dampingRatio = 0.80f, stiffness = 400f, visibilityThreshold = 0.02f)
            }
            elevationDpAnim.animateTo(targetValue = targetElevationDp, animationSpec = animSpec)
        }
    }

    return remember(spec, reduceMotion, hoverSource, boundsHolder, elevationDpAnim) {
        SpatialLiftState(
            spec = spec,
            reduceMotion = reduceMotion,
            hoverSource = hoverSource,
            hoverProgressState = hoverAnim.asState(),
            elevationDpState = elevationDpAnim.asState(),
            boundsHolder = boundsHolder,
            updatePointerPressed = { pressed -> pointerPressed = pressed },
        )
    }.apply {
        isTargetEnabled = enabled
    }
}

internal fun Modifier.spatialLiftZIndex(state: SpatialLiftState): Modifier =
    zIndex(if (state.isHoveredVisualActive) 1f else 0f)

internal fun Modifier.spatialLiftTarget(
    state: SpatialLiftState,
    enabled: Boolean = true,
    observePointerPress: Boolean = false,
): Modifier = this
    .onGloballyPositioned { coords ->
        if (coords.isAttached) state.boundsHolder.boundsInRoot = coords.boundsInRoot()
    }
    .hoverable(interactionSource = state.hoverSource, enabled = enabled)
    .then(
        if (observePointerPress) {
            Modifier.pointerInput(state) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        state.updatePointerPressed(state.isTargetEnabled && event.changes.any { it.pressed })
                    }
                }
            }
        } else {
            Modifier
        },
    )

/** Triggers [onTrigger] on mouse secondary (right-button) click without interfering with primary tap/long-press. */
@Composable
internal fun Modifier.secondaryClickTrigger(
    enabled: Boolean = true,
    onTrigger: (() -> Unit)?,
): Modifier {
    val latestOnTrigger by rememberUpdatedState(onTrigger)
    if (!enabled || onTrigger == null) return this
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                if (downEvent.type != PointerEventType.Press || !downEvent.buttons.isSecondaryPressed) {
                    continue
                }
                val primaryChange = downEvent.changes.firstOrNull() ?: continue
                if (primaryChange.isConsumed) continue
                val pointerId = primaryChange.id
                primaryChange.consume()
                while (true) {
                    val upEvent = awaitPointerEvent(PointerEventPass.Initial)
                    val tracked = upEvent.changes.firstOrNull { it.id == pointerId } ?: break
                    val inside = tracked.position.x in 0f..size.width.toFloat() &&
                        tracked.position.y in 0f..size.height.toFloat()
                    tracked.consume()
                    if (!tracked.pressed || upEvent.type == PointerEventType.Release) {
                        if (inside) latestOnTrigger?.invoke()
                        break
                    }
                }
            }
        }
    }
}

@Composable
internal fun Modifier.spatialSoftShadow(
    shape: Shape,
    blur: Dp,
    shadowAlpha: () -> Float,
    spread: Density.() -> Float = { 0f },
    offsetY: Density.() -> Float = { 0f },
): Modifier {
    val density = LocalDensity.current
    val blurPx = remember(density, blur) {
        with(density) { blur.toPx() }.coerceAtLeast(1f)
    }
    val shadowPaint = remember(blurPx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        }
    }
    return drawBehind {
        val alpha = shadowAlpha().coerceIn(0f, 1f)
        if (alpha <= 0.003f) return@drawBehind
        val spreadPx = spread()
        val offsetYPx = offsetY()
        val outline = shape.createOutline(size, layoutDirection, this)
        shadowPaint.color = Color.Black.copy(alpha = alpha).toArgb()

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            when (outline) {
                is Outline.Rounded -> {
                    val rr = outline.roundRect
                    val rx = rr.topLeftCornerRadius.x
                    val ry = rr.topLeftCornerRadius.y
                    native.drawRoundRect(
                        rr.left - spreadPx,
                        rr.top - spreadPx + offsetYPx,
                        rr.right + spreadPx,
                        rr.bottom + spreadPx + offsetYPx,
                        rx,
                        ry,
                        shadowPaint,
                    )
                }
                is Outline.Rectangle -> {
                    native.drawRect(
                        outline.rect.left - spreadPx,
                        outline.rect.top - spreadPx + offsetYPx,
                        outline.rect.right + spreadPx,
                        outline.rect.bottom + spreadPx + offsetYPx,
                        shadowPaint,
                    )
                }
                is Outline.Generic -> {
                    native.save()
                    native.translate(0f, offsetYPx)
                    native.drawPath(outline.path.asAndroidPath(), shadowPaint)
                    native.restore()
                }
            }
        }
    }
}

@Composable
internal fun Modifier.spatialLiftShadow(
    state: SpatialLiftState,
    shape: Shape,
): Modifier = spatialSoftShadow(
    shape = shape,
    blur = state.spec.shadowBlur,
    shadowAlpha = {
        if (state.reduceMotion) {
            0f
        } else {
            val restP = state.restPresenceFraction()
            val hoverBoost = state.hoverBoostFraction()
            state.spec.restShadowAlpha * restP +
                (state.spec.shadowMaxAlpha - state.spec.restShadowAlpha).coerceAtLeast(0f) * hoverBoost
        }
    },
    spread = { state.spec.shadowSpread.toPx() * state.hoverBoostFraction() },
    offsetY = { state.spec.shadowOffsetY.toPx() * (0.35f * state.restPresenceFraction() + 0.65f * state.hoverBoostFraction()) },
)

internal fun Modifier.spatialLiftZOffset(state: SpatialLiftState): Modifier =
    zOffset { state.liftZPx(this) }

@Composable
internal fun Modifier.spatialLiftLayer(
    state: SpatialLiftState,
    shape: Shape,
    drawLiftedSurface: Boolean = false,
    applyZOffset: Boolean = true,
): Modifier {
    val colors = LocalTuneColors.current
    val isDarkSurface = colors.background.luminance() < 0.5f
    return this
        .then(if (applyZOffset) Modifier.spatialLiftZOffset(state) else Modifier)
        .drawWithContent {
            val hoverP = state.hoverProgressState.value.coerceIn(0f, 1f)
            if (drawLiftedSurface && state.spec.liftedSurfaceAlpha > 0f && hoverP > 0.01f) {
                val surfaceAlpha = state.spec.liftedSurfaceAlpha * hoverP
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(outline = outline, color = colors.textMain.copy(alpha = surfaceAlpha))
            }
            drawContent()
            if (!state.reduceMotion) {
                val restP = state.restPresenceFraction()
                val hoverBoost = state.hoverBoostFraction()
                val rimColor = if (isDarkSurface) Color.White else Color.Black
                val borderAlpha = state.spec.restBorderAlpha * restP +
                    (state.spec.liftedBorderAlpha - state.spec.restBorderAlpha).coerceAtLeast(0f) * hoverBoost
                if (borderAlpha > 0.005f) {
                    val strokePx = 0.65.dp.toPx()
                    val inset = strokePx * 0.5f
                    val outline = shape.createOutline(
                        Size((size.width - strokePx).coerceAtLeast(0f), (size.height - strokePx).coerceAtLeast(0f)),
                        layoutDirection,
                        this,
                    )
                    when (outline) {
                        is Outline.Rounded -> {
                            val rr = outline.roundRect
                            drawRoundRect(
                                color = rimColor.copy(alpha = borderAlpha),
                                topLeft = Offset(rr.left + inset, rr.top + inset),
                                size = Size(rr.width, rr.height),
                                cornerRadius = CornerRadius(rr.topLeftCornerRadius.x, rr.topLeftCornerRadius.y),
                                style = Stroke(width = strokePx),
                            )
                        }
                        is Outline.Rectangle -> {
                            drawRect(
                                color = rimColor.copy(alpha = borderAlpha),
                                topLeft = Offset(inset, inset),
                                size = Size((size.width - strokePx).coerceAtLeast(0f), (size.height - strokePx).coerceAtLeast(0f)),
                                style = Stroke(width = strokePx),
                            )
                        }
                        is Outline.Generic -> {
                            drawOutline(
                                outline = outline,
                                color = rimColor.copy(alpha = borderAlpha),
                                style = Stroke(width = strokePx),
                            )
                        }
                    }
                }
            }
        }
}

@Composable
internal fun Modifier.spatialLift(
    state: SpatialLiftState,
    shape: Shape,
    enabled: Boolean = true,
    observePointerPress: Boolean = false,
    elevateZIndex: Boolean = true,
    drawLiftedSurface: Boolean = false,
): Modifier = this
    .then(if (elevateZIndex) Modifier.spatialLiftZIndex(state) else Modifier)
    .spatialLiftTarget(state = state, enabled = enabled, observePointerPress = observePointerPress)
    .spatialLiftShadow(state = state, shape = shape)
    .spatialLiftLayer(state = state, shape = shape, drawLiftedSurface = drawLiftedSurface)
