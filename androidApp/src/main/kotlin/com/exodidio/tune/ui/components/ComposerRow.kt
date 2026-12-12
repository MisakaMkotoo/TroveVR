package com.exodidio.tune.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

@Composable
fun ComposerRow(
    name: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = LocalTuneColors.current
    val reduceMotion = LocalReduceMotion.current
    val interactive = onClick != null || onLongClick != null
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressTint by animateColorAsState(
        targetValue = if (pressed && interactive && !reduceMotion) colors.textMain.copy(alpha = 0.05f) else Color.Transparent,
        animationSpec = if (reduceMotion) snap() else tween(140, easing = FastOutSlowInEasing),
        label = "composer-row-press-tint",
    )
    val liftState = rememberSpatialLiftState(
        spec = SpatialLiftDefaults.ListRow,
        enabled = interactive,
        interactionSource = interactionSource,
    )
    val clickModifier = remember(onClick, onLongClick, interactionSource) {
        if (interactive) Modifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick,
            interactionSource = interactionSource,
            indication = null,
        ) else Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .spatialLiftZIndex(liftState)
            .padding(start = 12.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .spatialLiftTarget(liftState, enabled = interactive)
                .spatialLiftShadow(liftState, SpatialLiftDefaults.ListRowShape)
                .spatialLiftLayer(liftState, SpatialLiftDefaults.ListRowShape, drawLiftedSurface = true)
                .clip(SpatialLiftDefaults.ListRowShape)
                .background(pressTint)
                .secondaryClickTrigger(enabled = onLongClick != null, onTrigger = onLongClick)
                .then(clickModifier)
                .padding(end = 0.dp, start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            IconButton(
                onClick = { onClick?.invoke() },
                modifier = Modifier.size(48.dp),
            ) {
                MaterialSymbol(
                    symbol = MaterialSymbols.ChevronRight,
                    contentDescription = stringResource(R.string.composer_row_open),
                    size = 20.dp,
                    tint = colors.textMuted,
                )
            }
        }
    }
}
