package com.exodidio.tune.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.exodidio.tune.ui.theme.LocalTuneColors
import com.exodidio.tune.ui.theme.TuneRadii

@Composable
fun DiscCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    artworkPath: String? = null,
    artworkUrl: String? = null,
    fallbackSymbol: String = MaterialSymbols.MusicNote,
    artworkShape: Shape = RoundedCornerShape(TuneRadii.LargeArtwork),
    titleStyle: androidx.compose.ui.text.TextStyle? = null,
    subtitleStyle: androidx.compose.ui.text.TextStyle? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") zoomKey: String? = null,
    /** 卡片对应的网易云歌单 ID：按下时预热详情页封面，转场期间不再现场解码。 */
    prewarmPlaylistId: String? = null,
) {
    val colors = LocalTuneColors.current
    val bitmap = rememberArtworkThumbnail(artworkPath, targetPx = 600)
    val bitmapAlpha = rememberArtworkFadeAlpha(artworkPath, bitmap != null)
    var remoteArtworkReady by remember(artworkUrl) { mutableStateOf(false) }
    val artworkReady = bitmap != null || remoteArtworkReady || (artworkPath.isNullOrBlank() && artworkUrl.isNullOrBlank())
    val interactive = onClick != null || onLongClick != null
    val interactionSource = remember { MutableInteractionSource() }
    val liftState = rememberSpatialLiftState(
        spec = SpatialLiftDefaults.Cover,
        enabled = interactive && artworkReady,
        interactionSource = interactionSource,
    )
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(interactionSource, prewarmPlaylistId, artworkUrl) {
        val targetId = prewarmPlaylistId
        if (targetId == null && artworkUrl.isNullOrBlank()) return@LaunchedEffect
        interactionSource.interactions.collect { interaction ->
            if (interaction is androidx.compose.foundation.interaction.PressInteraction.Press) {
                if (targetId != null) {
                    prewarmPlaylistDetails(context, targetId)
                } else {
                    // 没有本地歌单记录的卡片（专辑/艺人等）：按远程封面预热 Hero 尺寸。
                    prewarmRemoteArtwork(context, artworkUrl)
                }
            }
        }
    }
    val pressModifier = if (interactive) Modifier.pressScale(interactionSource, pressedScale = 0.965f) else Modifier
    val clickModifier = remember(onClick, onLongClick, interactionSource) {
        if (interactive) {
            Modifier.combinedClickable(
                onClick = {
                    onClick?.invoke()
                },
                onLongClick = onLongClick,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
            )
        } else {
            Modifier
        }
    }

    Column(
        modifier = modifier
            .spatialLiftZIndex(liftState)
            .spatialLiftTarget(state = liftState, enabled = interactive)
            .secondaryClickTrigger(enabled = onLongClick != null, onTrigger = onLongClick)
            .then(pressModifier)
            .then(clickModifier),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .spatialLiftShadow(state = liftState, shape = artworkShape)
                .spatialLiftLayer(state = liftState, shape = artworkShape)
                .clip(artworkShape)
                .background(colors.glassElevated)
                .border(0.5.dp, colors.borderGlass, artworkShape),
            contentAlignment = Alignment.Center,
        ) {
            when {
                bitmap != null -> Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = bitmapAlpha,
                    modifier = Modifier.matchParentSize(),
                )
                !artworkUrl.isNullOrBlank() -> TuneRemoteImage(
                    url = artworkUrl,
                    sizePx = 600,
                    onSuccess = { remoteArtworkReady = true },
                    modifier = Modifier.matchParentSize(),
                    fallback = {
                        MaterialSymbol(
                            symbol = fallbackSymbol,
                            contentDescription = null,
                            size = 36.dp,
                            tint = colors.textMuted,
                        )
                    },
                )
                else -> MaterialSymbol(
                    symbol = fallbackSymbol,
                    contentDescription = null,
                    size = 36.dp,
                    tint = colors.textMuted,
                )
            }
        }

        Text(
            text = title,
            style = titleStyle ?: MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textMain,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
        )

        Text(
            text = subtitle,
            style = subtitleStyle ?: MaterialTheme.typography.bodyMedium,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp),
        )
    }
}
