package com.exodidio.tune.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.exodidio.tune.ui.theme.LocalSpatialGlassActive
import com.exodidio.tune.ui.theme.LocalTuneColors
import com.exodidio.tune.ui.theme.TuneRadii

/** A card surface for composable content that needs the app's standard corner radius and colour. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalTuneColors.current
    val spatialGlass = LocalSpatialGlassActive.current
    val cardShape = RoundedCornerShape(TuneRadii.Card)
    val cardBackground = if (spatialGlass) colors.card.copy(alpha = 0.56f) else colors.card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBackground)
            .then(
                if (spatialGlass) {
                    Modifier.border(0.5.dp, colors.borderGlass, cardShape)
                } else {
                    Modifier
                },
            )
            .then(modifier)
            .padding(contentPadding),
        content = content,
    )
}

/** A tappable card for a concise primary action and its supporting text. */
@Composable
fun Card(
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTuneColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val liftState = rememberSpatialLiftState(
        spec = SpatialLiftDefaults.ListRow,
        enabled = true,
        interactionSource = interactionSource,
    )
    Card(
        modifier = modifier
            .spatialLiftZIndex(liftState)
            .spatialLiftTarget(liftState, enabled = true)
            .spatialLiftShadow(liftState, RoundedCornerShape(TuneRadii.Card))
            .spatialLiftLayer(liftState, RoundedCornerShape(TuneRadii.Card))
            .clickable(
                onClick = onClick,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
            ),
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textMain,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
            )
        }
    }
}
