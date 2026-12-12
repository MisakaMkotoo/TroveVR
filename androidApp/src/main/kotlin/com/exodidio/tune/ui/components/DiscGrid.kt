package com.exodidio.tune.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class DiscGridItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkPath: String? = null,
    val fallbackSymbol: String = MaterialSymbols.MusicNote,
)

/** Computes column count from actual container width so wide VR/tablet windows don't stretch 2-column cards. */
internal fun adaptiveGridColumns(
    availableWidth: Dp,
    horizontalPadding: Dp = 20.dp,
    horizontalGap: Dp = 14.dp,
    minItemWidth: Dp = 176.dp,
    minColumns: Int = 2,
    maxColumns: Int = 6,
): Int {
    val usable = (availableWidth.value - horizontalPadding.value * 2f).coerceAtLeast(0f)
    val step = (minItemWidth.value + horizontalGap.value).coerceAtLeast(1f)
    return ((usable + horizontalGap.value) / step)
        .toInt()
        .coerceIn(minColumns, maxColumns)
}

@Composable
internal fun <T> AdaptiveGridRow(
    rowItems: List<T>,
    columns: Int,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 20.dp,
    verticalPadding: Dp = 8.dp,
    horizontalGap: Dp = 14.dp,
    content: @Composable (T) -> Unit,
) {
    val resolvedColumns = columns.coerceAtLeast(1)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        horizontalArrangement = Arrangement.spacedBy(horizontalGap),
    ) {
        rowItems.forEach { item ->
            Box(Modifier.weight(1f)) { content(item) }
        }
        repeat((resolvedColumns - rowItems.size).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

fun LazyListScope.discGridItems(
    items: List<DiscGridItem>,
    columns: Int = 2,
    verticalItemPadding: Dp = 4.dp,
    horizontalGap: Dp = 12.dp,
    horizontalContentPadding: Dp = 0.dp,
    onClick: ((String) -> Unit)? = null,
    onLongClick: ((String) -> Unit)? = null,
    zoomKeyPrefix: String? = null,
    itemWrapper: @Composable (DiscGridItem, Modifier, @Composable () -> Unit) -> Unit = { _, modifier, content ->
        Box(modifier) { content() }
    },
) {
    val resolvedColumns = columns.coerceAtLeast(1)
    val rows = items.chunked(resolvedColumns)
    items(rows.size, key = { index -> rows[index].first().id }) { index ->
        val rowItems = rows[index]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalContentPadding, vertical = verticalItemPadding),
            horizontalArrangement = Arrangement.spacedBy(horizontalGap),
        ) {
            for (item in rowItems) {
                itemWrapper(item, Modifier.weight(1f)) {
                    DiscCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        artworkPath = item.artworkPath,
                        fallbackSymbol = item.fallbackSymbol,
                        onClick = onClick?.let { { it(item.id) } },
                        onLongClick = onLongClick?.let { { it(item.id) } },
                        modifier = Modifier.fillMaxWidth(),
                        zoomKey = zoomKeyPrefix?.let { "$it-cover:${item.id}" },
                    )
                }
            }
            repeat((resolvedColumns - rowItems.size).coerceAtLeast(0)) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
