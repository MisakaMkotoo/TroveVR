package com.exodidio.tune.ui.navigation

import android.graphics.BitmapShader
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.exodidio.tune.ui.components.LocalReduceMotion
import com.exodidio.tune.ui.theme.LocalTuneColors
import com.pico.spatial.ui.foundation.layout.zOffset
import kotlin.math.ceil
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.sqrt

internal data class LyricClockState(
    var lastTick: Long,
    var base: Long,
    var startedAtFrameNs: Long,
    var currentMs: Long,
)

internal fun stepLyricClock(
    clock: LyricClockState,
    tick: Long,
    isPlaying: Boolean,
    frameNs: Long,
): Long {
    if (!isPlaying) {
        clock.lastTick = tick
        clock.base = tick
        clock.startedAtFrameNs = frameNs
        clock.currentMs = tick
        return tick
    }
    if (tick != clock.lastTick) {
        val current = clock.currentMs
        val backwardDelta = current - tick
        clock.lastTick = tick
        if ((tick == 0L && current > 50L) || backwardDelta > 500L || tick > current + 600L) {
            clock.base = tick
            clock.startedAtFrameNs = frameNs
            clock.currentMs = tick
        } else if (tick >= current) {
            clock.base = tick
            clock.startedAtFrameNs = frameNs
            clock.currentMs = tick
        } else {
            // 轻微超前（<=500ms）时不向后回缩，停在当前视觉进度并降速等待真实音频进度追上。
            clock.base = current
            clock.startedAtFrameNs = frameNs
            clock.currentMs = current
        }
    } else {
        val elapsed = ((frameNs - clock.startedAtFrameNs) / 1_000_000L).coerceAtLeast(0L)
        val step = if (clock.base > clock.lastTick) elapsed / 2L else elapsed
        clock.currentMs = minOf(clock.base + step, clock.lastTick + 280L)
    }
    return clock.currentMs
}

/**
 * 播放位置插值时钟：200ms 的进度 tick 之间按帧补齐，抗抖动单调不回退，暂停即冻结。
 * 位置通过 provider 读取，不进入组合参数，tick 不会触发调用方重组。
 */
@Composable
internal fun rememberLyricClock(
    positionProvider: () -> Long,
    initialPositionMs: Long,
    isPlaying: Boolean,
    trackKey: Any? = Unit,
): State<Long> {
    val state = remember(trackKey) { mutableLongStateOf(initialPositionMs) }
    val latestPosition = rememberUpdatedState(positionProvider)
    val latestPlaying = rememberUpdatedState(isPlaying)
    // 播放时才逐帧插值；暂停后不再请求帧，只在位置变化（seek/偏移）时更新。
    LaunchedEffect(trackKey) {
        val initial = initialPositionMs
        val clock = LyricClockState(
            lastTick = initial,
            base = initial,
            startedAtFrameNs = withFrameNanos { it },
            currentMs = initial,
        )
        snapshotFlow { latestPlaying.value }
            .distinctUntilChanged()
            .collectLatest { playing ->
                if (playing) {
                    val start = latestPosition.value()
                    clock.lastTick = start
                    clock.base = start
                    clock.currentMs = start
                    clock.startedAtFrameNs = withFrameNanos { it }
                    while (true) {
                        val frame = withFrameNanos { it }
                        state.longValue = stepLyricClock(
                            clock = clock,
                            tick = latestPosition.value(),
                            isPlaying = true,
                            frameNs = frame,
                        )
                    }
                } else {
                    val frozen = latestPosition.value()
                    clock.lastTick = frozen
                    clock.base = frozen
                    clock.currentMs = frozen
                    state.longValue = frozen
                    snapshotFlow { latestPosition.value() }.collect { state.longValue = it }
                }
            }
    }
    return state
}

/**
 * 间奏三点（AMLL 参数）：0.3em 直径、0.18em 间距，未亮 0.2 / 已亮 0.9，
 * 呼吸缩放 0.4–1.25（周期 4s），逐点错峰 80ms 入场、单点淡入 750ms。
 * 每个点按三等分时间依次点亮；呼吸与点亮都由歌词时钟驱动，暂停即冻结。
 */
@Composable
private fun InterludeDots(
    words: List<PlayerLyricWord>,
    clock: State<Long>?,
    color: Color,
    rowAlpha: Float,
    emPx: Float,
    slotHeightPx: Float,
) {
    val density = LocalDensity.current
    val diameterPx = emPx * InterludeDotDiameterEm
    val gapPx = emPx * InterludeDotGapEm
    val dotsWidthPx = diameterPx * 3f + gapPx * 2f
    val dotsHeightPx = maxOf(slotHeightPx, diameterPx * InterludeBreathMaxScale)
    val totalEntryMs = InterludeDotFadeInMs + InterludeDotStaggerMs * 2f
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = totalEntryMs.toInt(),
                easing = LinearEasing,
            ),
        )
    }
    Canvas(
        Modifier
            .width(with(density) { dotsWidthPx.toDp() })
            .height(with(density) { dotsHeightPx.toDp() }),
    ) {
        val positionMs = clock?.value ?: 0L
        val entryElapsedMs = enterProgress.value * totalEntryMs
        repeat(3) { index ->
            val dotEntry = ((entryElapsedMs - index * InterludeDotStaggerMs) / InterludeDotFadeInMs)
                .coerceIn(0f, 1f)
            if (dotEntry <= 0f) return@repeat
            val startMs = words.getOrNull(index)?.startMs ?: 0L
            val lit = ((positionMs - startMs).toFloat() / InterludeDotLitRampMs).coerceIn(0f, 1f)
            val alpha = (InterludeDotDimAlpha + (InterludeDotLitAlpha - InterludeDotDimAlpha) * lit) *
                dotEntry * rowAlpha
            val phaseRadians = ((positionMs.toFloat() + index * InterludeDotStaggerMs) % InterludeBreathPeriodMs) /
                InterludeBreathPeriodMs * (2f * PI.toFloat())
            val breath = 0.5f - 0.5f * cos(phaseRadians)
            val scale = InterludeBreathMinScale + (InterludeBreathMaxScale - InterludeBreathMinScale) * breath
            drawCircle(
                color = color,
                radius = diameterPx * scale / 2f,
                center = Offset(
                    x = diameterPx / 2f + index * (diameterPx + gapPx),
                    y = size.height / 2f,
                ),
                alpha = alpha,
            )
        }
    }
}

private const val KaraokeSweepShader = """
uniform shader glyph;
uniform float dy;
uniform float fadeStart;
uniform float fadeWidth;
uniform float brightAlpha;
half4 main(float2 coord) {
    half4 c = glyph.eval(float2(coord.x, coord.y - dy));
    float mask = clamp((fadeStart + fadeWidth - coord.x) / max(fadeWidth, 1.0), 0.0, 1.0);
    return c * half(mask * brightAlpha);
}
"""

private class KaraokeDrawPaints {
    val bitmapPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        color = android.graphics.Color.WHITE
    }
    val maskPaint = android.graphics.Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val maskMatrix = android.graphics.Matrix()
    private var cachedFadeWidth = -1f
    private var cachedShader: android.graphics.LinearGradient? = null

    private val sweepShader: RuntimeShader? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { RuntimeShader(KaraokeSweepShader) }.getOrNull()
    } else {
        null
    }
    private val sweepPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
    }
    private var cachedGlyphBitmap: android.graphics.Bitmap? = null
    private var cachedGlyphShader: BitmapShader? = null

    fun sweepPaintFor(
        lineBitmap: android.graphics.Bitmap,
        dy: Float,
        fadeStart: Float,
        fadeWidth: Float,
        brightAlpha: Int,
    ): android.graphics.Paint? {
        val shader = sweepShader ?: return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val glyphShader = if (cachedGlyphBitmap === lineBitmap && cachedGlyphShader != null) {
            cachedGlyphShader!!
        } else {
            BitmapShader(lineBitmap, Shader.TileMode.DECAL, Shader.TileMode.DECAL).also {
                cachedGlyphBitmap = lineBitmap
                cachedGlyphShader = it
            }
        }
        shader.setInputShader("glyph", glyphShader)
        shader.setFloatUniform("dy", dy)
        shader.setFloatUniform("fadeStart", fadeStart)
        shader.setFloatUniform("fadeWidth", fadeWidth.coerceAtLeast(1f))
        shader.setFloatUniform("brightAlpha", (brightAlpha / 255f).coerceIn(0f, 1f))
        sweepPaint.shader = shader
        return sweepPaint
    }

    fun maskPaintFor(fadeStart: Float, fadeWidth: Float): android.graphics.Paint {
        val shader = if (cachedShader != null && cachedFadeWidth == fadeWidth) {
            cachedShader!!
        } else {
            cachedFadeWidth = fadeWidth
            android.graphics.LinearGradient(
                0f,
                0f,
                fadeWidth,
                0f,
                0xFFFFFFFF.toInt(),
                0x00FFFFFF,
                Shader.TileMode.CLAMP,
            ).also { cachedShader = it }
        }
        maskMatrix.setTranslate(fadeStart, 0f)
        shader.setLocalMatrix(maskMatrix)
        maskPaint.shader = shader
        return maskPaint
    }
}

private data class KaraokeLayoutKey(
    val words: List<PlayerLyricWord>,
    val lineText: String,
    val style: TextStyle,
    val color: Color,
    val maxWidthPx: Int,
    val alignEnd: Boolean,
)

private object KaraokeWordLayoutCache {
    private val cache = LruCache<KaraokeLayoutKey, KaraokeWordLayout>(8)

    fun getOrCreate(
        words: List<PlayerLyricWord>,
        lineText: String,
        style: TextStyle,
        color: Color,
        maxWidthPx: Int,
        measurer: TextMeasurer,
        alignEnd: Boolean,
    ): KaraokeWordLayout {
        val key = KaraokeLayoutKey(words, lineText, style, color, maxWidthPx, alignEnd)
        synchronized(cache) {
            cache.get(key)?.takeIf { !it.lineBitmap.isRecycled }?.let { return it }
        }
        val created = layoutKaraokeWords(words, lineText, style, color, maxWidthPx, measurer, alignEnd)
        synchronized(cache) {
            cache.put(key, created)
        }
        return created
    }
}

private val WordKaraokeLiftZ = 18.dp
private val WordKaraokeInnerHorizontalBleed = 2.dp
private val WordKaraokeInnerVerticalBleed = 6.dp
internal val LyricRowHorizontalBleed = 28.dp
internal val LyricRowBaseVerticalPadding = 10.dp
internal val LyricRowVerticalOverscan = 72.dp
private const val LyricActiveFocusMaxScale = 1.07f

internal fun wordKaraokeLiftFactor(
    positionMs: Long,
    startMs: Long,
    durationMs: Long,
): Float {
    if (positionMs < startMs) return 0f
    val liftDuration = (durationMs.coerceAtLeast(1L).toFloat() + 320f).coerceAtLeast(1f)
    val liftProgress = ((positionMs - startMs).toFloat() / liftDuration).coerceIn(0f, 1f)
    return liftProgress * liftProgress * liftProgress *
        (liftProgress * (liftProgress * 6f - 15f) + 10f)
}

/**
 * 当前行的逐字扫亮 + 逐词真实 3D 上浮。
 * - 外层容器直接保有正向全量留白尺寸（无负坐标 `.offset`/`.layout` 折叠），
 * - 每个词单层挂接组合后的 `.zOffset`（无嵌套 `.zOffset` 与父 `graphicsLayer` RenderNode），
 * - 1.07x 聚焦缩放与边缘透明度直接在词 `Canvas` 内应用，彻底避免 PICO `PXR-HWUI` 下半截裁切。
 */
@Composable
private fun WordKaraokeLine(
    words: List<PlayerLyricWord>,
    lineText: String,
    clock: State<Long>,
    style: TextStyle,
    color: Color,
    rowAlpha: Float,
    rowZOffsetDp: () -> Float = { 0f },
    rowScale: () -> Float = { 1f },
    rowCompositeAlpha: () -> Float = { 1f },
    applyPerWordZOffset: Boolean = true,
    maxWidthPx: Int,
    alignEnd: Boolean = false,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val reduceMotion = LocalReduceMotion.current
    val layout = remember(words, lineText, style, color, maxWidthPx, textMeasurer, alignEnd) {
        KaraokeWordLayoutCache.getOrCreate(words, lineText, style, color, maxWidthPx, textMeasurer, alignEnd)
    }
    val textBoxWidthPx = if (alignEnd) maxOf(maxWidthPx, layout.widthPx) else layout.widthPx
    val textBoxHeightPx = layout.heightPx
    if (!applyPerWordZOffset) {
        val boxWidthDp = with(density) { textBoxWidthPx.toDp() }
        val boxHeightDp = with(density) { textBoxHeightPx.toDp() }
        val lineBitmap = layout.lineBitmap
        val drawPaints = remember { KaraokeDrawPaints() }
        Canvas(
            modifier = Modifier
                .width(boxWidthDp)
                .height(boxHeightDp),
        ) {
            val effectiveAlpha = (rowAlpha * rowCompositeAlpha()).coerceIn(0f, 1f)
            if (effectiveAlpha <= 0.001f) return@Canvas
            val dimAlpha = (255 * effectiveAlpha * 0.26f).roundToInt().coerceIn(0, 255)
            val brightAlpha = (255 * effectiveAlpha).roundToInt().coerceIn(0, 255)
            val positionMs = clock.value
            val native = drawContext.canvas.nativeCanvas
            val paint = drawPaints.bitmapPaint
            layout.items.forEach { item ->
                val duration = item.durationMs.coerceAtLeast(1L)
                val start = item.word.startMs
                val filled = positionMs >= start
                val completed = positionMs >= start + duration
                drawClippedLine(
                    native, paint, lineBitmap, dimAlpha,
                    item.x, item.top, item.width, item.height, 0f,
                )
                when {
                    !filled -> Unit
                    completed -> drawClippedLine(
                        native, paint, lineBitmap, brightAlpha,
                        item.x, item.top, item.width, item.height, 0f,
                    )
                    else -> {
                        val progress = ((positionMs - start).toFloat() / duration).coerceIn(0f, 1f)
                        val fadeWidth = (item.height * 0.5f).coerceAtLeast(1f)
                        val fadeStart = item.x + (item.width + fadeWidth) * progress - fadeWidth
                        val fadeEnd = fadeStart + fadeWidth
                        drawMaskedWord(
                            native = native,
                            drawPaints = drawPaints,
                            lineBitmap = lineBitmap,
                            item = item,
                            top = item.top,
                            dy = 0f,
                            fadeStart = fadeStart,
                            fadeEnd = fadeEnd,
                            fadeWidth = fadeWidth,
                            brightAlpha = brightAlpha,
                        )
                    }
                }
            }
        }
        return
    }
    val containerHBleedPx = with(density) { LyricRowHorizontalBleed.toPx() }
    val containerVBleedPx = with(density) { LyricRowVerticalOverscan.toPx() }
    val wordHBleedPx = with(density) { WordKaraokeInnerHorizontalBleed.toPx() }
    val wordVBleedPx = with(density) { WordKaraokeInnerVerticalBleed.toPx() }
    val boxWidthDp = with(density) { (textBoxWidthPx + containerHBleedPx * 2f).toDp() }
    val boxHeightDp = with(density) { (textBoxHeightPx + containerVBleedPx * 2f).toDp() }
    val pivotX = if (alignEnd) textBoxWidthPx.toFloat() else 0f
    val pivotY = textBoxHeightPx * 0.5f

    Box(
        modifier = Modifier
            .width(boxWidthDp)
            .height(boxHeightDp),
    ) {
        val lineBitmap = layout.lineBitmap
        layout.items.forEachIndexed { index, item ->
            androidx.compose.runtime.key(index, item.word.startMs, item.x, item.top) {
                val drawPaints = remember { KaraokeDrawPaints() }
                val duration = item.durationMs.coerceAtLeast(1L)
                val start = item.word.startMs
                val minX = if (alignEnd) {
                    pivotX + (item.x - pivotX) * LyricActiveFocusMaxScale
                } else {
                    item.x
                }
                val maxX = if (alignEnd) {
                    pivotX + (item.x + item.width - pivotX)
                } else {
                    (item.x + item.width) * LyricActiveFocusMaxScale
                }
                val scaledTopAtMax = pivotY + (item.top - pivotY) * LyricActiveFocusMaxScale
                val scaledBottomAtMax = pivotY + (item.top + item.height - pivotY) * LyricActiveFocusMaxScale
                val minY = minOf(item.top, scaledTopAtMax)
                val maxY = maxOf(item.top + item.height, scaledBottomAtMax)
                val posX = floor(containerHBleedPx + minX - wordHBleedPx).toInt().coerceAtLeast(0)
                val posY = floor(containerVBleedPx + minY - wordVBleedPx).toInt().coerceAtLeast(0)
                val slotW = ceil((containerHBleedPx + maxX + wordHBleedPx) - posX).toInt().coerceAtLeast(1)
                val slotH = ceil((containerVBleedPx + maxY + wordVBleedPx) - posY).toInt().coerceAtLeast(1)
                val slotWidthDp = with(density) { slotW.toDp() }
                val slotHeightDp = with(density) { slotH.toDp() }
                val drawOriginX = posX - containerHBleedPx
                val drawOriginY = posY - containerVBleedPx

                Box(
                    modifier = Modifier
                        .zIndex(1f + index * 0.01f)
                        .offset { IntOffset(posX, posY) }
                        .size(slotWidthDp, slotHeightDp)
                        .zOffset {
                            val baseZ = rowZOffsetDp().dp.toPx()
                            val wordLift = if (reduceMotion) 0f
                            else WordKaraokeLiftZ.toPx() * wordKaraokeLiftFactor(clock.value, start, duration)
                            // Per-word monotonic Z stagger keeps coplanar overlapping word quads from Z-fighting at close range.
                            val wordZStagger = (index * 0.12f).dp.toPx()
                            baseZ + wordLift + wordZStagger
                        },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val effectiveAlpha = (rowAlpha * rowCompositeAlpha()).coerceIn(0f, 1f)
                        if (effectiveAlpha <= 0.001f) return@Canvas
                        val dimAlpha = (255 * effectiveAlpha * 0.26f).roundToInt().coerceIn(0, 255)
                        val brightAlpha = (255 * effectiveAlpha).roundToInt().coerceIn(0, 255)
                        val positionMs = clock.value
                        val filled = positionMs >= start
                        val completed = positionMs >= start + duration
                        val currentScale = rowScale()
                        val native = drawContext.canvas.nativeCanvas
                        val paint = drawPaints.bitmapPaint
                        val saveOffset = native.save()
                        native.translate(-drawOriginX, -drawOriginY)
                        if (currentScale != 1f) {
                            native.scale(currentScale, currentScale, pivotX, pivotY)
                        }
                        drawClippedLine(
                            native, paint, lineBitmap, dimAlpha,
                            item.x, item.top, item.width, item.height, 0f,
                        )
                        when {
                            !filled -> Unit
                            completed -> drawClippedLine(
                                native, paint, lineBitmap, brightAlpha,
                                item.x, item.top, item.width, item.height, 0f,
                            )
                            else -> {
                                val progress = ((positionMs - start).toFloat() / duration).coerceIn(0f, 1f)
                                val fadeWidth = (item.height * 0.5f).coerceAtLeast(1f)
                                val fadeStart = item.x + (item.width + fadeWidth) * progress - fadeWidth
                                val fadeEnd = fadeStart + fadeWidth
                                drawMaskedWord(
                                    native = native,
                                    drawPaints = drawPaints,
                                    lineBitmap = lineBitmap,
                                    item = item,
                                    top = item.top,
                                    dy = 0f,
                                    fadeStart = fadeStart,
                                    fadeEnd = fadeEnd,
                                    fadeWidth = fadeWidth,
                                    brightAlpha = brightAlpha,
                                )
                            }
                        }
                        native.restoreToCount(saveOffset)
                    }
                }
            }
        }
    }
}

/** 把整行位图按词的矩形区间裁切后绘制；dy 为抬升后相对整行坐标的纵向偏移。 */
private fun drawClippedLine(
    native: android.graphics.Canvas,
    paint: android.graphics.Paint,
    lineBitmap: android.graphics.Bitmap,
    alpha: Int,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    dy: Float,
) {
    val save = native.save()
    native.clipRect(left, top, left + width, top + height)
    paint.alpha = alpha
    native.drawBitmap(lineBitmap, 0f, dy, paint)
    native.restoreToCount(save)
}

/**
 * 用整行统一的渐变给单个词上亮色：
 * - API 33+ 使用缓存 RuntimeShader 单 pass 绘制，彻底消除逐帧 saveLayer；
 * - 低版本已扫亮段直接 drawClippedLine，仅对极窄渐变过渡带使用 saveLayer。
 */
private fun drawMaskedWord(
    native: android.graphics.Canvas,
    drawPaints: KaraokeDrawPaints,
    lineBitmap: android.graphics.Bitmap,
    item: KaraokeWordItem,
    top: Float,
    dy: Float,
    fadeStart: Float,
    fadeEnd: Float,
    fadeWidth: Float,
    brightAlpha: Int,
) {
    val left = item.x
    val right = item.x + item.width
    if (fadeEnd <= left || fadeStart >= right) return
    val runtimePaint = drawPaints.sweepPaintFor(lineBitmap, dy, fadeStart, fadeWidth, brightAlpha)
    if (runtimePaint != null) {
        native.drawRect(left, top, right, top + item.height, runtimePaint)
        return
    }
    val solidRight = minOf(fadeStart, right)
    if (solidRight > left) {
        drawClippedLine(
            native = native,
            paint = drawPaints.bitmapPaint,
            lineBitmap = lineBitmap,
            alpha = brightAlpha,
            left = left,
            top = top,
            width = solidRight - left,
            height = item.height,
            dy = dy,
        )
    }
    val stripLeft = maxOf(left, fadeStart)
    val stripRight = minOf(right, fadeEnd)
    if (stripRight <= stripLeft) return
    val layer = native.saveLayer(stripLeft, top, stripRight, top + item.height, null)
    native.clipRect(stripLeft, top, stripRight, top + item.height)
    drawPaints.bitmapPaint.alpha = brightAlpha
    native.drawBitmap(lineBitmap, 0f, dy, drawPaints.bitmapPaint)
    val maskPaint = drawPaints.maskPaintFor(fadeStart, fadeWidth)
    native.drawRect(stripLeft, top, stripRight, top + item.height, maskPaint)
    native.restoreToCount(layer)
}

private data class KaraokeWordItem(
    val word: PlayerLyricWord,
    /** 词在整行排版中的水平区间（含行首/行尾标点压缩后的真实位置）。 */
    val x: Float,
    /** 词所在行的行顶（整行排版坐标）。 */
    val top: Float,
    val width: Float,
    val height: Float,
    val durationMs: Long,
)

private data class KaraokeWordLayout(
    val items: List<KaraokeWordItem>,
    val widthPx: Int,
    val heightPx: Int,
    /** 整行一次排版渲染出的位图；逐词只按区间裁切绘制，保证字形度量与位置同源。 */
    val lineBitmap: android.graphics.Bitmap,
)

/**
 * 整行一次排版决定换行，词的位置和字形都从这份排版结果里取。
 * 聚焦态（整行位图按词裁切）与 非聚焦态（Text）因此共用同一套排版，
 * 行首/行尾标点压缩不会让括号在聚焦态左右偏移。
 */
private fun layoutKaraokeWords(
    words: List<PlayerLyricWord>,
    lineText: String,
    style: TextStyle,
    color: Color,
    maxWidthPx: Int,
    measurer: TextMeasurer,
    alignEnd: Boolean = false,
): KaraokeWordLayout {
    val boldStyle = style.copy(
        fontWeight = FontWeight.Bold,
        color = color,
        textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
    )
    val width = maxWidthPx.coerceAtLeast(1)
    val paragraph = measurer.measure(
        AnnotatedString(lineText),
        style = boldStyle,
        constraints = Constraints(maxWidth = width),
    )
    val bitmapWidth = (paragraph.size.width + 32).coerceAtLeast(1)
    val bitmapHeight = (paragraph.size.height + 32).coerceAtLeast(1)
    val lineBitmap = android.graphics.Bitmap.createBitmap(
        bitmapWidth,
        bitmapHeight,
        android.graphics.Bitmap.Config.ARGB_8888,
    )
    paragraph.multiParagraph.paint(androidx.compose.ui.graphics.Canvas(lineBitmap.asImageBitmap()))
    val items = ArrayList<KaraokeWordItem>(words.size)
    var cursor = 0
    words.forEachIndexed { index, word ->
        var text = word.text
        var start = lineText.indexOf(text, cursor)
        if (start < 0) {
            val trimmed = text.trim()
            if (trimmed.isNotEmpty()) {
                val found = lineText.indexOf(trimmed, cursor)
                if (found >= 0) {
                    start = found
                    text = trimmed
                }
            }
        }
        if (start < 0) return@forEachIndexed
        val end = start + text.length
        cursor = end
        val nextStart = words.getOrNull(index + 1)?.startMs
        val effectiveDuration = word.durationMs.takeIf { it > 0L }
            ?: nextStart?.let { (it - word.startMs).coerceAtLeast(1L) }
            ?: 1L
        val firstLine = paragraph.getLineForOffset(start)
        val lastLine = paragraph.getLineForOffset((end - 1).coerceAtLeast(start))
        for (lineIndex in firstLine..lastLine) {
            val segmentStart = maxOf(start, paragraph.getLineStart(lineIndex))
            val segmentEnd = minOf(end, paragraph.getLineEnd(lineIndex, visibleEnd = false))
            if (segmentEnd <= segmentStart) continue
            if (lineText.substring(segmentStart, segmentEnd).isBlank()) continue
            var minLeft = Float.POSITIVE_INFINITY
            var maxRight = Float.NEGATIVE_INFINITY
            for (charIndex in segmentStart until segmentEnd) {
                val box = paragraph.getBoundingBox(charIndex)
                if (box.right > box.left) {
                    minLeft = minOf(minLeft, box.left)
                    maxRight = maxOf(maxRight, box.right)
                }
            }
            if (!minLeft.isFinite() || maxRight <= minLeft) continue
            val lineTop = paragraph.getLineTop(lineIndex)
            val baseHeight = paragraph.getLineBottom(lineIndex) - lineTop
            val extraBottom = if (lineIndex == paragraph.lineCount - 1) 24f else 0f
            items += KaraokeWordItem(
                word = word,
                x = minLeft,
                top = lineTop,
                width = maxRight - minLeft,
                height = baseHeight + extraBottom,
                durationMs = effectiveDuration,
            )
        }
    }
    return KaraokeWordLayout(
        items = items,
        widthPx = paragraph.size.width.coerceAtLeast(1),
        heightPx = paragraph.size.height.coerceAtLeast(1),
        lineBitmap = lineBitmap,
    )
}

internal fun smoothStep(value: Float): Float {
    val v = value.coerceIn(0f, 1f)
    return v * v * (3f - 2f * v)
}

internal fun easeOutCubic(value: Float): Float {
    val v = value.coerceIn(0f, 1f)
    val inv = 1f - v
    return 1f - inv * inv * inv
}

/** 歌词容器：不模糊，只对内容做顶部/底部竖直渐隐。 */
internal class VerticalMaskPaints {
    private var geometryKey: String = ""
    private val paints = mutableMapOf<String, android.graphics.Paint>()

    fun paint(tag: String, geometryKey: String, build: () -> android.graphics.Paint): android.graphics.Paint {
        if (this.geometryKey != geometryKey) {
            paints.clear()
            this.geometryKey = geometryKey
        }
        return paints.getOrPut(tag, build)
    }
}

internal fun DrawScope.drawLyricsEdgeFade(
    bottomCutoff: Float,
    edgeRange: Float,
    edgeFadeStops: List<Pair<Float, Float>>,
    maskPaints: VerticalMaskPaints,
    content: DrawScope.() -> Unit,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) {
        content()
        return
    }
    val native = drawContext.canvas.nativeCanvas
    val full = Rect(0f, 0f, w, h)
    val cutoff = bottomCutoff.coerceIn(0f, h)
    val range = edgeRange.coerceAtLeast(1f)
    val geometryKey = "${w}x${h}x${cutoff}x${range}"

    fun top(stops: List<Pair<Float, Float>>) =
        stops.map { (d, a) -> (d * range) to a }.sortedBy { it.first }
    fun bottom(stops: List<Pair<Float, Float>>) =
        stops.map { (d, a) -> (cutoff - d * range) to a }.sortedBy { it.first }

    native.saveLayer(0f, 0f, w, h, null)
    content()
    drawVerticalAlphaMask(full, "fade-top", top(edgeFadeStops), geometryKey, maskPaints)
    drawVerticalAlphaMask(full, "fade-bottom", bottom(edgeFadeStops), geometryKey, maskPaints)
    native.restore()
}

/** 用一个竖直 alpha 渐变遮住当前层的指定区域（DstIn）；Paint/Shader 按几何尺寸缓存复用。 */
private fun DrawScope.drawVerticalAlphaMask(
    bounds: Rect,
    tag: String,
    stops: List<Pair<Float, Float>>,
    geometryKey: String,
    maskPaints: VerticalMaskPaints,
) {
    if (stops.size < 2) return
    val firstY = stops.first().first
    val lastY = stops.last().first
    if (lastY - firstY <= 0.5f) return
    val paint = maskPaints.paint(tag, geometryKey) {
        val colors = stops.map { (_, alpha) ->
            ((alpha.coerceIn(0f, 1f) * 255f).roundToInt() shl 24) or 0x00FFFFFF
        }.toIntArray()
        val positions = stops.map { (y, _) -> ((y - firstY) / (lastY - firstY)).coerceIn(0f, 1f) }.toFloatArray()
        android.graphics.Paint().apply {
            isAntiAlias = false
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = android.graphics.LinearGradient(
                0f, firstY, 0f, lastY,
                colors, positions, Shader.TileMode.CLAMP,
            )
        }
    }
    drawContext.canvas.nativeCanvas.drawRect(bounds.left, bounds.top, bounds.right, bounds.bottom, paint)
}

internal const val LyricFollowStiffness = 90f
internal const val LyricSeekStiffness = 90f
internal const val KaraokeDotScale = 0.8f
private const val AccompanimentScale = 0.8f
private const val AccompanimentAlpha = 0.75f
private const val AccompanimentFadeMs = 400
private const val InterludeDotDiameterEm = 0.3f
private const val InterludeDotGapEm = 0.18f
private const val InterludeDotDimAlpha = 0.2f
private const val InterludeDotLitAlpha = 0.9f
private const val InterludeBreathMinScale = 0.4f
private const val InterludeBreathMaxScale = 1.25f
private const val InterludeBreathPeriodMs = 4_000f
private const val InterludeDotStaggerMs = 80f
private const val InterludeDotFadeInMs = 750f
private const val InterludeDotLitRampMs = 240f
private val LyricChaseFactors = floatArrayOf(1f, 0.55f, 0.35f, 0.24f, 0.18f, 0.15f)

internal fun chaseStiffness(base: Float, distance: Int): Float =
    base * LyricChaseFactors[distance.coerceIn(0, LyricChaseFactors.lastIndex)]

/** 临界阻尼弹簧的阶跃响应（AMLL 阻尼：c = 2.2×√k，即 ζ=1.1，略过阻尼、不回弹）。 */
internal fun springStepResponse(stiffness: Float, seconds: Float): Float {
    if (seconds <= 0f) return 0f
    val omega = sqrt(stiffness)
    val zeta = 1.1f
    val decay = exp(-zeta * omega * seconds)
    val damped = omega * sqrt(zeta * zeta - 1f)
    return 1f - decay * (
        cosh(damped * seconds) +
            (zeta * omega / damped) * sinh(damped * seconds)
        )
}

internal const val LyricTrailMaxRows = 6

private val LyricTrailSprings = Array(LyricTrailMaxRows + 1) { distance ->
    spring<Float>(
        stiffness = (240f - distance * 35f).coerceAtLeast(130f),
        dampingRatio = 1f,
    )
}

/**
 * 歌词 3D 纵深阶梯：当前聚焦行（distance == 0）高度直接拉到悬浮按钮悬停高度的两倍（76dp），
 * 其余行随距聚焦行距离增大平滑递减回落。
 */
internal fun lyricZOffsetDpForDistance(distance: Int): Float = when (distance) {
    0 -> 76f
    1 -> 52f
    2 -> 34f
    3 -> 20f
    4 -> 10f
    5 -> 4f
    else -> 0f
}

/**
 * 为聚焦放大（1.07x）和 3D 透视留出横向富余空间，避免聚焦歌词右边被空间容器截断。
 */
internal fun lyricRowTextWidthPx(slotWidthPx: Int): Int {
    return (slotWidthPx.coerceAtLeast(0) * 0.88f).roundToInt().coerceAtLeast(0)
}
private val LyricActiveSpring = spring<Float>(stiffness = 160f, dampingRatio = 1f)

@Composable
internal fun SyncedLyricRow(
    line: PlayerLyricLine,
    fullscreen: Boolean = false,
    translationProgress: () -> Float,
    translationHeightPx: Int,
    words: List<PlayerLyricWord> = emptyList(),
    clock: State<Long>? = null,
    textWidthPx: Int = 0,
    distance: Int,
    rowIndex: Int = 0,
    onClick: () -> Unit,
    fontScale: Float = 1f,
    hiddenAsFallen: Boolean = false,
    edgeAlpha: () -> Float = { 1f },
) {
    val colors = LocalTuneColors.current
    val latestOnClick = rememberUpdatedState(onClick)
    val targetOpacity = when (distance) {
        0 -> 1f
        1 -> 0.25f
        2 -> 0.15f
        else -> 0.10f
    }
    val effectSpring = LyricTrailSprings[distance.coerceIn(0, LyricTrailMaxRows)]
    val activeSpring = LyricActiveSpring
    val primaryBase = if (fullscreen) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall
    val linePrimaryBase = if (line.isCountdown) {
        primaryBase.copy(
            fontSize = primaryBase.fontSize * KaraokeDotScale,
            lineHeight = primaryBase.lineHeight * KaraokeDotScale,
        )
    } else {
        primaryBase
    }
    val primaryStyle = remember(linePrimaryBase, fontScale) { linePrimaryBase.scaledBy(fontScale) }
    val accompanimentStyle = remember(primaryBase, fontScale) {
        primaryBase.copy(
            fontSize = primaryBase.fontSize * AccompanimentScale,
            lineHeight = primaryBase.lineHeight * AccompanimentScale,
        ).scaledBy(fontScale)
    }
    val secondaryBase = MaterialTheme.typography.bodyLarge
    val secondaryStyle = remember(secondaryBase, fontScale) { secondaryBase.scaledBy(fontScale) }
    val density = LocalDensity.current
    val opacity by animateFloatAsState(targetOpacity, effectSpring, label = "synced-lyric-opacity")
    val fallenAlpha by animateFloatAsState(
        targetValue = if (hiddenAsFallen) 0f else 1f,
        animationSpec = tween(200),
        label = "synced-lyric-fallen-alpha",
    )
    val activeProgress by animateFloatAsState(
        targetValue = if (distance == 0) 1f else 0f,
        animationSpec = activeSpring,
        label = "synced-lyric-active",
    )
    val scale = 1f + 0.07f * activeProgress
    val reduceMotion = LocalReduceMotion.current
    val targetZOffsetDp = if (hiddenAsFallen) 0f else lyricZOffsetDpForDistance(distance)
    val animatedZOffsetDp by animateFloatAsState(
        targetValue = targetZOffsetDp,
        animationSpec = if (reduceMotion) snap() else effectSpring,
        label = "synced-lyric-z",
    )
    val zOrder = if (hiddenAsFallen) 0f else (LyricTrailMaxRows + 1 - distance.coerceIn(0, LyricTrailMaxRows + 1)).toFloat()
    val lyricInteractionSource = remember { MutableInteractionSource() }
    val textAlign = if (line.alignEnd) TextAlign.End else TextAlign.Start
    val hasWordKaraoke = !line.isCountdown && distance == 0 && line.words.isNotEmpty() && clock != null && textWidthPx > 0
    val hasExtraRows = line.accompaniments.isNotEmpty() || line.secondary != null

    @Composable
    fun LyricExtraRows() {
        line.accompaniments.forEach { accompaniment ->
            AccompanimentRow(
                accompaniment = accompaniment,
                clock = clock,
                style = accompanimentStyle,
                color = colors.onPrimary,
                rowAlpha = opacity,
                maxWidthPx = textWidthPx,
                alignEnd = line.alignEnd,
            )
        }
        val translation = line.secondary
        if (translation != null) {
            val fullHeightPx = (translationHeightPx + with(density) { 4.dp.roundToPx() }).coerceAtLeast(0)
            Box(
                Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val height = (fullHeightPx * translationProgress()).roundToInt().coerceIn(0, fullHeightPx)
                        val placeable = measurable.measure(
                            Constraints.fixed(constraints.maxWidth, height),
                        )
                        layout(placeable.width, height) { placeable.place(0, 0) }
                    }
                    .then(if (translationProgress() < 0.999f) Modifier.clipToBounds() else Modifier),
            ) {
                Text(
                    text = translation,
                    color = colors.foregroundSubtle,
                    style = secondaryStyle,
                    textAlign = textAlign,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = translationProgress() * opacity },
                )
            }
        }
    }

    if (hasWordKaraoke) {
        val textMeasurer = rememberTextMeasurer()
        val karaokeColor = colors.onPrimary
        val karaokeLayout = remember(line.words, line.primary, primaryStyle, karaokeColor, textWidthPx, textMeasurer, line.alignEnd) {
            KaraokeWordLayoutCache.getOrCreate(
                line.words,
                line.primary,
                primaryStyle,
                karaokeColor,
                textWidthPx,
                textMeasurer,
                line.alignEnd,
            )
        }
        val primaryLineHeightDp = with(density) { karaokeLayout.heightPx.toDp() }
        // 逐字焦点行：不经外层压缩 Box 与 RenderNode 嵌套，词块直接以单层 .zOffset 置入全量留白 Box 中。
        Box(
            modifier = Modifier
                .zIndex(zOrder)
                .then(
                    if (line.alignEnd) Modifier.fillMaxWidth()
                    else Modifier.wrapContentWidth(Alignment.Start),
                )
                .padding(vertical = LyricRowBaseVerticalPadding),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = LyricRowHorizontalBleed, vertical = LyricRowVerticalOverscan)
                    .clickable(
                        enabled = !hiddenAsFallen,
                        interactionSource = lyricInteractionSource,
                        indication = null,
                        role = Role.Button,
                    ) { latestOnClick.value() }
                    .testTag("synced_lyric_${line.timestampSeconds}"),
            )
            WordKaraokeLine(
                words = line.words,
                lineText = line.primary,
                clock = clock,
                style = primaryStyle,
                color = karaokeColor,
                rowAlpha = opacity,
                rowZOffsetDp = { animatedZOffsetDp },
                rowScale = { scale },
                rowCompositeAlpha = { fallenAlpha * edgeAlpha() },
                maxWidthPx = textWidthPx,
                alignEnd = line.alignEnd,
            )
            if (hasExtraRows) {
                Column(
                    modifier = Modifier
                        .align(if (line.alignEnd) Alignment.TopEnd else Alignment.TopStart)
                        .then(
                            if (line.alignEnd) Modifier.fillMaxWidth()
                            else Modifier.wrapContentWidth(Alignment.Start),
                        )
                        .padding(
                            start = LyricRowHorizontalBleed,
                            end = LyricRowHorizontalBleed,
                            top = LyricRowVerticalOverscan + primaryLineHeightDp,
                            bottom = LyricRowVerticalOverscan,
                        )
                        .zOffset { (animatedZOffsetDp - 1.5f).coerceAtLeast(0.5f).dp.toPx() }
                        .graphicsLayer {
                            alpha = fallenAlpha * edgeAlpha()
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(if (line.alignEnd) 1f else 0f, 0f)
                            clip = false
                        },
                ) {
                    LyricExtraRows()
                }
            }
        }
    } else {
        // 普通文本 / 间奏行：直接由外层 SyncedLyricsList 布局折叠留白，取消局部紧致外包 Box，防止空间 RenderNode 裁剪。
        Column(
            modifier = Modifier
                .zIndex(zOrder)
                .then(
                    if (line.alignEnd) Modifier.fillMaxWidth()
                    else Modifier.wrapContentWidth(Alignment.Start),
                )
                .zOffset {
                    val baseZ = if (hiddenAsFallen) {
                        0f
                    } else {
                        animatedZOffsetDp + (rowIndex % 5) * 0.25f + 0.5f
                    }
                    baseZ.dp.toPx()
                }
                .graphicsLayer {
                    alpha = fallenAlpha * edgeAlpha()
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(if (line.alignEnd) 1f else 0f, 0.5f)
                    clip = false
                }
                .padding(
                    horizontal = LyricRowHorizontalBleed,
                    vertical = LyricRowBaseVerticalPadding + LyricRowVerticalOverscan,
                ),
        ) {
            Column(
                modifier = Modifier
                    .then(
                        if (line.alignEnd) Modifier.fillMaxWidth()
                        else Modifier.wrapContentWidth(Alignment.Start),
                    )
                    .clickable(
                        enabled = !hiddenAsFallen,
                        interactionSource = lyricInteractionSource,
                        indication = null,
                        role = Role.Button,
                    ) { latestOnClick.value() }
                    .testTag("synced_lyric_${line.timestampSeconds}"),
            ) {
                if (line.isCountdown) {
                    InterludeDots(
                        words = words,
                        clock = clock,
                        color = colors.onPrimary,
                        rowAlpha = opacity,
                        emPx = with(density) { primaryBase.scaledBy(fontScale).fontSize.toPx() },
                        slotHeightPx = with(density) { primaryStyle.lineHeight.toPx() },
                    )
                } else {
                    val textWidthLimitModifier = if (textWidthPx > 0) {
                        Modifier.widthIn(max = with(density) { textWidthPx.toDp() })
                    } else {
                        Modifier
                    }
                    Text(
                        text = line.primary,
                        color = colors.onPrimary.copy(alpha = opacity),
                        style = primaryStyle,
                        textAlign = textAlign,
                        modifier = textWidthLimitModifier.then(
                            if (line.alignEnd) Modifier.fillMaxWidth() else Modifier,
                        ),
                        fontWeight = FontWeight.Bold,
                    )
                }
                LyricExtraRows()
            }
        }
    }
}

/**
 * 和声行：挂主句下方，只在唱到 [start,end] 时展开占位，唱完收起；
 * 有逐字时间时按自己的时间扫亮，没有就整行淡入淡出。
 */
@Composable
private fun AccompanimentRow(
    accompaniment: PlayerLyricAccompaniment,
    clock: State<Long>?,
    style: TextStyle,
    color: Color,
    rowAlpha: Float,
    maxWidthPx: Int,
    alignEnd: Boolean = false,
) {
    val visible = remember(clock, accompaniment) {
        derivedStateOf {
            val position = clock?.value ?: return@derivedStateOf true
            position in accompaniment.startMs..accompaniment.endMs
        }
    }
    val progress = remember { Animatable(if (visible.value) 1f else 0f) }
    val showContent by remember { derivedStateOf { progress.value > 0.001f || visible.value } }
    LaunchedEffect(visible.value) {
        progress.animateTo(if (visible.value) 1f else 0f, tween(AccompanimentFadeMs))
    }
    Box(
        Modifier
            .fillMaxWidth()
            .then(if (progress.value < 0.999f) Modifier.clipToBounds() else Modifier)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        maxWidth = constraints.maxWidth,
                        minHeight = 0,
                        maxHeight = Constraints.Infinity,
                    ),
                )
                val height = (placeable.height * progress.value).roundToInt().coerceAtLeast(0)
                layout(placeable.width, height) { placeable.place(0, 0) }
            },
    ) {
        if (!showContent) return@Box
        val alpha = (progress.value * AccompanimentAlpha * rowAlpha).coerceIn(0f, 1f)
        if (accompaniment.words.isNotEmpty() && clock != null && maxWidthPx > 0) {
            WordKaraokeLine(
                words = accompaniment.words,
                lineText = accompaniment.text,
                clock = clock,
                style = style,
                color = color,
                rowAlpha = alpha,
                applyPerWordZOffset = false,
                maxWidthPx = maxWidthPx,
                alignEnd = alignEnd,
            )
        } else {
            Text(
                text = accompaniment.text,
                color = color.copy(alpha = alpha),
                style = style,
                fontWeight = FontWeight.Bold,
                textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
