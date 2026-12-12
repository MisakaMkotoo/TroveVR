package com.exodidio.tune.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.exodidio.tune.R
import com.exodidio.tune.ui.theme.LocalTuneColors

/** Track row for detail pages: ordinal, metadata, then an independent overflow action. */
@Composable
fun AlbumTrackRow(
    number: Int,
    title: String,
    artist: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = LocalTuneColors.current
    val reduceMotion = LocalReduceMotion.current
    val interactive = onClick != null || onLongClick != null
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressTint by animateColorAsState(
        targetValue = if (pressed && interactive && !reduceMotion) colors.textMain.copy(alpha = 0.05f) else Color.Transparent,
        animationSpec = if (reduceMotion) snap() else tween(140, easing = FastOutSlowInEasing),
        label = "album-track-row-press-tint",
    )
    val liftState = rememberSpatialLiftState(
        spec = SpatialLiftDefaults.TrackRow,
        enabled = interactive,
        interactionSource = interactionSource,
    )
    Row(
        modifier
            .fillMaxWidth()
            .spatialLiftZIndex(liftState)
            .spatialLiftTarget(liftState, enabled = interactive)
            .spatialLiftShadow(liftState, SpatialLiftDefaults.TrackRowShape)
            .spatialLiftLayer(liftState, SpatialLiftDefaults.TrackRowShape, drawLiftedSurface = true)
            .clip(SpatialLiftDefaults.TrackRowShape)
            .background(pressTint)
            .secondaryClickTrigger(enabled = onLongClick != null, onTrigger = onLongClick)
            .then(
                if (!interactive) Modifier else Modifier.combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = { onClick?.invoke() },
                    onLongClick = onLongClick,
                ),
            )
            .padding(start = 22.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            number.toString(),
            Modifier.width(36.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted
        )
        Column(Modifier
            .weight(1f)
            .padding(end = 8.dp), verticalArrangement = Arrangement.Center) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                artist,
                Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailingContent?.invoke(this) ?: run {
            val moreInteractionSource = remember { MutableInteractionSource() }
            val moreLiftState = rememberSpatialLiftState(
                spec = SpatialLiftDefaults.RowAction,
                enabled = onMoreClick != null,
                interactionSource = moreInteractionSource,
            )
            IconButton(
                onClick = { onMoreClick?.invoke() },
                interactionSource = moreInteractionSource,
                modifier = Modifier
                    .padding(0.dp)
                    .spatialLiftZIndex(moreLiftState)
                    .spatialLiftTarget(moreLiftState, enabled = onMoreClick != null)
                    .spatialLiftShadow(moreLiftState, CircleShape)
                    .spatialLiftLayer(moreLiftState, CircleShape, drawLiftedSurface = true),
            ) {
                MaterialSymbol(
                    MaterialSymbols.MoreVert,
                    stringResource(R.string.album_track_row_more_options),
                    size = 20.dp,
                    tint = colors.textMuted
                )
            }
        }
    }
}
