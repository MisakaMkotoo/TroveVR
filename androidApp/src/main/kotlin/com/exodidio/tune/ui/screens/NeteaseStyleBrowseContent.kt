package com.exodidio.tune.ui.screens

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.exodidio.tune.R
import com.exodidio.tune.netease.NeteaseRepository
import com.exodidio.tune.netease.NeteaseStylePreferenceItem
import com.exodidio.tune.netease.NeteaseStyleTag
import com.exodidio.tune.player.AndroidPlaybackRuntime
import com.exodidio.tune.player.PlaybackRequest
import com.exodidio.tune.ui.components.CollapsingPageTitleContainer
import com.exodidio.tune.ui.components.LocalReduceMotion
import com.exodidio.tune.ui.components.MaterialSymbol
import com.exodidio.tune.ui.components.MaterialSymbols
import com.exodidio.tune.ui.components.PageTopBarOverride
import com.exodidio.tune.ui.components.ProvidePageTopBar
import com.exodidio.tune.ui.components.ReportPageHeaderScroll
import com.exodidio.tune.ui.components.TuneHeaderActionItem
import com.exodidio.tune.ui.components.TuneRemoteImage
import com.exodidio.tune.ui.components.TuneTopBarActionsSpec
import com.exodidio.tune.ui.components.pressScale
import com.exodidio.tune.ui.theme.LocalTuneColors
import kotlinx.coroutines.launch

/**
 * 曲风分类二级页：左栏分类轨道（「我的」+ 网易云一级曲风）+ 右栏内容区（偏好 Bento 占比图 + 曲风行与快捷播放）。
 */
@Composable
internal fun NeteaseStyleBrowseContent(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    onOpenStyleDetail: (tagId: Long, tagName: String, enName: String, coverUrl: String) -> Unit = { _, _, _, _ -> },
    onOpenAccount: () -> Unit = {},
    onPlayTracks: (List<String>, Int) -> Unit = { ids, startIndex ->
        if (ids.isNotEmpty()) {
            AndroidPlaybackRuntime.controller().play(PlaybackRequest(ids, startIndex.coerceIn(0, ids.lastIndex)))
        }
    },
) {
    val colors = LocalTuneColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by NeteaseRepository.styleBrowse.collectAsStateWithLifecycle()
    val loggedIn by NeteaseRepository.loggedIn.collectAsStateWithLifecycle()
    val loginGeneration by NeteaseRepository.loginGeneration.collectAsStateWithLifecycle()

    val leftListState = rememberLazyListState()
    val rightListState = rememberLazyListState()

    var titleCollapsedPx by remember { mutableFloatStateOf(0f) }
    var isTitleCollapsed by remember { mutableStateOf(false) }

    LaunchedEffect(loginGeneration) {
        NeteaseRepository.loadStyleBrowse(force = loginGeneration > 0)
    }
    LaunchedEffect(state.selectedCategoryIndex) {
        rightListState.scrollToItem(0)
    }

    ReportPageHeaderScroll(
        isScrolled = {
            titleCollapsedPx > 0.5f ||
                rightListState.firstVisibleItemIndex > 0 ||
                rightListState.firstVisibleItemScrollOffset > 0
        },
        isTitleCollapsed = { isTitleCollapsed },
    )

    val refreshLabel = stringResource(R.string.netease_refresh)
    ProvidePageTopBar(
        enabled = true,
        signature = listOf(state.loading, refreshLabel),
    ) {
        PageTopBarOverride(
            actionsSpec = TuneTopBarActionsSpec(
                primaryAction = TuneHeaderActionItem(
                    id = "style-browse-refresh",
                    symbol = MaterialSymbols.Refresh,
                    label = refreshLabel,
                    onClick = { NeteaseRepository.loadStyleBrowse(force = true) },
                ),
            ),
        )
    }

    val quickPlayFailedTemplate = stringResource(R.string.netease_operation_failed, "{err}")
    fun triggerQuickPlay(tag: NeteaseStyleTag) {
        if (state.quickPlayingTagId == tag.tagId) return
        scope.launch {
            NeteaseRepository.fetchStyleQuickPlayTrackIds(tag.tagId).fold(
                onSuccess = { ids ->
                    if (ids.isNotEmpty()) {
                        onPlayTracks(ids, 0)
                    }
                },
                onFailure = { err ->
                    Toast.makeText(
                        context,
                        quickPlayFailedTemplate.replace("{err}", err.message.orEmpty()),
                        Toast.LENGTH_SHORT,
                    ).show()
                },
            )
        }
    }

    val bottomPadding = contentPadding.calculateBottomPadding()
    CollapsingPageTitleContainer(
        title = stringResource(R.string.discover_style_browse_title),
        topPadding = contentPadding.calculateTopPadding(),
        isChildAtTop = {
            rightListState.firstVisibleItemIndex == 0 && rightListState.firstVisibleItemScrollOffset == 0
        },
        modifier = modifier.fillMaxSize(),
        onCollapseMetricsChanged = { collapsedPx, _, collapsed ->
            titleCollapsedPx = collapsedPx
            isTitleCollapsed = collapsed
        },
    ) { containerModifier ->
        Row(modifier = containerModifier.fillMaxSize()) {
            // 左侧固定宽度曲风分类轨（「我的」+ 一级曲风）
            LazyColumn(
                state = leftListState,
                modifier = Modifier
                    .width(94.dp)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(top = 6.dp, bottom = bottomPadding + 16.dp),
            ) {
                item(key = "rail_mine") {
                    StyleLeftRailItem(
                        label = stringResource(R.string.style_browse_my_tab),
                        selected = state.selectedCategoryIndex == 0,
                        onClick = { NeteaseRepository.selectStyleBrowseCategory(0) },
                    )
                }
                itemsIndexed(
                    items = state.categories,
                    key = { _, tag -> "rail_${tag.tagId}" },
                ) { idx, tag ->
                    val targetIndex = idx + 1
                    StyleLeftRailItem(
                        label = tag.tagName,
                        selected = state.selectedCategoryIndex == targetIndex,
                        onClick = { NeteaseRepository.selectStyleBrowseCategory(targetIndex) },
                    )
                }
            }

            VerticalDivider(
                thickness = 0.5.dp,
                color = colors.borderGlass,
            )

            // 右侧主内容区
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                when {
                    state.loading && state.categories.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        }
                    }
                    state.error != null && state.categories.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = state.error.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted,
                                    textAlign = TextAlign.Center,
                                )
                                val btnShape = RoundedCornerShape(999.dp)
                                Box(
                                    modifier = Modifier
                                        .clip(btnShape)
                                        .background(colors.glassElevated)
                                        .border(0.5.dp, colors.borderGlass, btnShape)
                                        .clickable { NeteaseRepository.loadStyleBrowse(force = true) }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = refreshLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.primary,
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = rightListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 14.dp,
                                top = 6.dp,
                                bottom = bottomPadding + 20.dp,
                            ),
                        ) {
                            if (state.selectedCategoryIndex == 0) {
                                // 「我的」：偏好 Bento 占比卡 + 说明行 + 关联曲风/推荐曲风列表
                                item(key = "my_preference_bento") {
                                    when {
                                        state.preferences.isNotEmpty() -> {
                                            StylePreferenceBentoGrid(
                                                preferences = state.preferences.take(5),
                                                onClick = { pref ->
                                                    onOpenStyleDetail(
                                                        pref.tagId,
                                                        pref.tagName,
                                                        pref.enName,
                                                        pref.picUrl,
                                                    )
                                                },
                                            )
                                        }
                                        !loggedIn -> {
                                            StylePreferenceEmptyCard(
                                                message = stringResource(R.string.style_browse_login_hint),
                                                actionLabel = stringResource(R.string.style_browse_login_action),
                                                onAction = onOpenAccount,
                                            )
                                        }
                                        else -> {
                                            StylePreferenceEmptyCard(
                                                message = stringResource(R.string.style_browse_no_preference),
                                            )
                                        }
                                    }
                                }

                                if (loggedIn || state.preferences.isNotEmpty()) {
                                    item(key = "my_preference_caption") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 10.dp, bottom = 10.dp, start = 2.dp, end = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            MaterialSymbol(
                                                symbol = MaterialSymbols.Info,
                                                contentDescription = null,
                                                size = 14.dp,
                                                tint = colors.textMuted,
                                            )
                                            Text(
                                                text = stringResource(R.string.style_browse_my_preference_hint),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textMuted,
                                            )
                                        }
                                    }
                                }

                                val displayGroups = state.preferenceTags
                                if (displayGroups.isNotEmpty()) {
                                    displayGroups.forEach { groupTag ->
                                        if (groupTag.children.isNotEmpty()) {
                                            item(key = "pref_group_header_${groupTag.tagId}") {
                                                StyleSectionHeader(
                                                    tag = groupTag,
                                                    onClick = {
                                                        onOpenStyleDetail(
                                                            groupTag.tagId,
                                                            groupTag.tagName,
                                                            groupTag.enName,
                                                            groupTag.picUrl,
                                                        )
                                                    },
                                                )
                                            }
                                            itemsIndexed(
                                                items = groupTag.children,
                                                key = { _, child -> "pref_child_${groupTag.tagId}_${child.tagId}" },
                                            ) { idx, child ->
                                                StyleBrowseRow(
                                                    tag = child,
                                                    quickPlaying = state.quickPlayingTagId == child.tagId,
                                                    onRowClick = {
                                                        onOpenStyleDetail(
                                                            child.tagId,
                                                            child.tagName,
                                                            child.enName,
                                                            child.picUrl,
                                                        )
                                                    },
                                                    onPlayClick = { triggerQuickPlay(child) },
                                                )
                                                if (idx < groupTag.children.lastIndex) {
                                                    HorizontalDivider(color = colors.borderGlass.copy(alpha = 0.6f))
                                                }
                                            }
                                        } else {
                                            item(key = "pref_row_${groupTag.tagId}") {
                                                StyleBrowseRow(
                                                    tag = groupTag,
                                                    quickPlaying = state.quickPlayingTagId == groupTag.tagId,
                                                    onRowClick = {
                                                        onOpenStyleDetail(
                                                            groupTag.tagId,
                                                            groupTag.tagName,
                                                            groupTag.enName,
                                                            groupTag.picUrl,
                                                        )
                                                    },
                                                    onPlayClick = { triggerQuickPlay(groupTag) },
                                                )
                                                HorizontalDivider(color = colors.borderGlass.copy(alpha = 0.6f))
                                            }
                                        }
                                    }
                                } else if (state.categories.isNotEmpty()) {
                                    item(key = "explore_styles_header") {
                                        Text(
                                            text = stringResource(R.string.style_browse_recommended_styles),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.textMain,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp, start = 2.dp),
                                        )
                                    }
                                    itemsIndexed(
                                        items = state.categories,
                                        key = { _, cat -> "fallback_cat_${cat.tagId}" },
                                    ) { idx, cat ->
                                        StyleBrowseRow(
                                            tag = cat,
                                            quickPlaying = state.quickPlayingTagId == cat.tagId,
                                            onRowClick = {
                                                onOpenStyleDetail(cat.tagId, cat.tagName, cat.enName, cat.picUrl)
                                            },
                                            onPlayClick = { triggerQuickPlay(cat) },
                                        )
                                        if (idx < state.categories.lastIndex) {
                                            HorizontalDivider(color = colors.borderGlass.copy(alpha = 0.6f))
                                        }
                                    }
                                }
                            } else {
                                // 具体一级曲风分栏
                                val category = state.categories.getOrNull(state.selectedCategoryIndex - 1)
                                if (category != null) {
                                    item(key = "cat_hero_${category.tagId}") {
                                        StyleCategoryHeaderCard(
                                            tag = category,
                                            onOpenDetail = {
                                                onOpenStyleDetail(
                                                    category.tagId,
                                                    category.tagName,
                                                    category.enName,
                                                    category.picUrl,
                                                )
                                            },
                                        )
                                    }
                                    if (category.children.isEmpty()) {
                                        item(key = "cat_self_${category.tagId}") {
                                            StyleBrowseRow(
                                                tag = category,
                                                quickPlaying = state.quickPlayingTagId == category.tagId,
                                                onRowClick = {
                                                    onOpenStyleDetail(
                                                        category.tagId,
                                                        category.tagName,
                                                        category.enName,
                                                        category.picUrl,
                                                    )
                                                },
                                                onPlayClick = { triggerQuickPlay(category) },
                                            )
                                        }
                                    } else {
                                        category.children.forEachIndexed { childIndex, child ->
                                            if (child.children.isNotEmpty()) {
                                                item(key = "cat_sub_header_${child.tagId}") {
                                                    StyleSectionHeader(
                                                        tag = child,
                                                        onClick = {
                                                            onOpenStyleDetail(
                                                                child.tagId,
                                                                child.tagName,
                                                                child.enName,
                                                                child.picUrl,
                                                            )
                                                        },
                                                    )
                                                }
                                                itemsIndexed(
                                                    items = child.children,
                                                    key = { _, leaf -> "cat_leaf_${child.tagId}_${leaf.tagId}" },
                                                ) { leafIdx, leaf ->
                                                    StyleBrowseRow(
                                                        tag = leaf,
                                                        quickPlaying = state.quickPlayingTagId == leaf.tagId,
                                                        onRowClick = {
                                                            onOpenStyleDetail(
                                                                leaf.tagId,
                                                                leaf.tagName,
                                                                leaf.enName,
                                                                leaf.picUrl,
                                                            )
                                                        },
                                                        onPlayClick = { triggerQuickPlay(leaf) },
                                                    )
                                                    if (leafIdx < child.children.lastIndex) {
                                                        HorizontalDivider(color = colors.borderGlass.copy(alpha = 0.6f))
                                                    }
                                                }
                                            } else {
                                                item(key = "cat_child_${child.tagId}") {
                                                    StyleBrowseRow(
                                                        tag = child,
                                                        quickPlaying = state.quickPlayingTagId == child.tagId,
                                                        onRowClick = {
                                                            onOpenStyleDetail(
                                                                child.tagId,
                                                                child.tagName,
                                                                child.enName,
                                                                child.picUrl,
                                                            )
                                                        },
                                                        onPlayClick = { triggerQuickPlay(child) },
                                                    )
                                                    if (childIndex < category.children.lastIndex) {
                                                        HorizontalDivider(color = colors.borderGlass.copy(alpha = 0.6f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleLeftRailItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTuneColors.current
    val reduceMotion = LocalReduceMotion.current
    val colorSpec = if (reduceMotion) snap<Color>() else tween(160, easing = FastOutSlowInEasing)
    val bgColor by animateColorAsState(
        targetValue = if (selected) colors.glassElevated else Color.Transparent,
        animationSpec = colorSpec,
        label = "style-rail-bg",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) colors.textMain else colors.textMuted,
        animationSpec = colorSpec,
        label = "style-rail-text",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (selected) colors.primary else Color.Transparent),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 7.dp),
        )
    }
}

/**
 * 仿网易云「我的曲风偏好」Bento 占比拼接卡片：
 * 5 项按占比降序排布：左 52% 全高主卡，右列上 64% Top2，右列下 36% 再分左 Top3 与右竖叠 Top4/Top5。
 */
@Composable
private fun StylePreferenceBentoGrid(
    preferences: List<NeteaseStylePreferenceItem>,
    onClick: (NeteaseStylePreferenceItem) -> Unit,
) {
    val gap = 4.dp
    val gridShape = RoundedCornerShape(14.dp)
    val headerLabel = stringResource(R.string.style_browse_my_preference_title)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(196.dp)
            .clip(gridShape),
    ) {
        when (preferences.size) {
            1 -> {
                StylePreferenceTile(
                    item = preferences[0],
                    headerLabel = headerLabel,
                    titleFontSizeSp = 20f,
                    ratioFontSizeSp = 14f,
                    modifier = Modifier.fillMaxSize(),
                    onClick = { onClick(preferences[0]) },
                )
            }
            2 -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    StylePreferenceTile(
                        item = preferences[0],
                        headerLabel = headerLabel,
                        titleFontSizeSp = 18f,
                        ratioFontSizeSp = 13f,
                        modifier = Modifier.weight(0.55f).fillMaxHeight(),
                        onClick = { onClick(preferences[0]) },
                    )
                    StylePreferenceTile(
                        item = preferences[1],
                        headerLabel = null,
                        titleFontSizeSp = 16f,
                        ratioFontSizeSp = 12f,
                        modifier = Modifier.weight(0.45f).fillMaxHeight(),
                        onClick = { onClick(preferences[1]) },
                    )
                }
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    // 左侧最大主卡（约 52% 宽）
                    StylePreferenceTile(
                        item = preferences[0],
                        headerLabel = headerLabel,
                        titleFontSizeSp = 18f,
                        ratioFontSizeSp = 13f,
                        modifier = Modifier.weight(0.52f).fillMaxHeight(),
                        onClick = { onClick(preferences[0]) },
                    )
                    // 右侧 48% 区域
                    Column(
                        modifier = Modifier.weight(0.48f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        StylePreferenceTile(
                            item = preferences[1],
                            headerLabel = null,
                            titleFontSizeSp = 16f,
                            ratioFontSizeSp = 12f,
                            modifier = Modifier.fillMaxWidth().weight(0.62f),
                            onClick = { onClick(preferences[1]) },
                        )
                        if (preferences.size == 3) {
                            StylePreferenceTile(
                                item = preferences[2],
                                headerLabel = null,
                                titleFontSizeSp = 13f,
                                ratioFontSizeSp = 11f,
                                modifier = Modifier.fillMaxWidth().weight(0.38f),
                                onClick = { onClick(preferences[2]) },
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().weight(0.38f),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                StylePreferenceTile(
                                    item = preferences[2],
                                    headerLabel = null,
                                    titleFontSizeSp = 12.5f,
                                    ratioFontSizeSp = 10.5f,
                                    modifier = Modifier.weight(0.45f).fillMaxHeight(),
                                    onClick = { onClick(preferences[2]) },
                                )
                                Column(
                                    modifier = Modifier.weight(0.55f).fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(gap),
                                ) {
                                    StylePreferenceTile(
                                        item = preferences[3],
                                        headerLabel = null,
                                        titleFontSizeSp = 11f,
                                        ratioFontSizeSp = 10f,
                                        compactInline = true,
                                        modifier = Modifier.fillMaxWidth().weight(1f),
                                        onClick = { onClick(preferences[3]) },
                                    )
                                    if (preferences.size >= 5) {
                                        StylePreferenceTile(
                                            item = preferences[4],
                                            headerLabel = null,
                                            titleFontSizeSp = 11f,
                                            ratioFontSizeSp = 10f,
                                            compactInline = true,
                                            modifier = Modifier.fillMaxWidth().weight(1f),
                                            onClick = { onClick(preferences[4]) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StylePreferenceTile(
    item: NeteaseStylePreferenceItem,
    headerLabel: String?,
    titleFontSizeSp: Float,
    ratioFontSizeSp: Float,
    modifier: Modifier = Modifier,
    compactInline: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val fallbackBrush = remember(item.tagId) {
        val palette = listOf(
            Color(0xFF42547A) to Color(0xFF232C42),
            Color(0xFF7B4457) to Color(0xFF3E222D),
            Color(0xFF3F6863) to Color(0xFF1F3835),
            Color(0xFF66537E) to Color(0xFF322742),
            Color(0xFF76573D) to Color(0xFF3B2A1E),
        )
        val idx = ((item.tagId % palette.size).toInt() + palette.size) % palette.size
        val (top, bottom) = palette[idx]
        Brush.linearGradient(listOf(top, bottom))
    }
    Box(
        modifier = modifier
            .pressScale(interactionSource, pressedScale = 0.97f)
            .clip(RoundedCornerShape(6.dp))
            .background(fallbackBrush)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        if (item.picUrl.isNotBlank()) {
            TuneRemoteImage(
                url = item.picUrl,
                sizePx = 400,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.36f),
                        0.5f to Color.Black.copy(alpha = 0.44f),
                        1f to Color.Black.copy(alpha = 0.56f),
                    ),
                ),
        )
        if (!headerLabel.isNullOrBlank()) {
            Text(
                text = headerLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 9.dp, end = 8.dp),
            )
        }
        if (compactInline) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.tagName,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = titleFontSizeSp.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.ratio > 0) {
                    Text(
                        text = "${item.ratio}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = ratioFontSizeSp.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 1,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = item.tagName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = titleFontSizeSp.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                if (item.ratio > 0) {
                    Text(
                        text = "${item.ratio}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = ratioFontSizeSp.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun StylePreferenceEmptyCard(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalTuneColors.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.glassElevated)
            .border(0.5.dp, colors.borderGlass, shape)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
            modifier = Modifier.weight(1f),
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            val btnShape = RoundedCornerShape(999.dp)
            Box(
                modifier = Modifier
                    .clip(btnShape)
                    .background(colors.primary.copy(alpha = 0.14f))
                    .border(0.5.dp, colors.primary.copy(alpha = 0.4f), btnShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun StyleCategoryHeaderCard(
    tag: NeteaseStyleTag,
    onOpenDetail: () -> Unit,
) {
    val colors = LocalTuneColors.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(shape)
            .background(colors.glassElevated)
            .border(0.5.dp, colors.borderGlass, shape)
            .clickable(onClick = onOpenDetail)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TuneRemoteImage(
            url = tag.picUrl,
            sizePx = 200,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.glass),
            fallback = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MaterialSymbol(
                        symbol = MaterialSymbols.MusicNote,
                        contentDescription = null,
                        size = 20.dp,
                        tint = colors.textMuted,
                    )
                }
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = tag.tagName,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.textMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (tag.enName.isNotBlank()) {
                Text(
                    text = tag.enName,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.style_browse_enter_detail),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = colors.primary,
            )
            MaterialSymbol(
                symbol = MaterialSymbols.ChevronRight,
                contentDescription = null,
                size = 16.dp,
                tint = colors.primary,
            )
        }
    }
}

@Composable
private fun StyleSectionHeader(
    tag: NeteaseStyleTag,
    onClick: () -> Unit,
) {
    val colors = LocalTuneColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(top = 12.dp, bottom = 4.dp, start = 2.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tag.tagName,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.textMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (tag.enName.isNotBlank()) {
                Text(
                    text = tag.enName,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        MaterialSymbol(
            symbol = MaterialSymbols.ChevronRight,
            contentDescription = null,
            size = 16.dp,
            tint = colors.textMuted,
        )
    }
}

@Composable
private fun StyleBrowseRow(
    tag: NeteaseStyleTag,
    quickPlaying: Boolean,
    onRowClick: () -> Unit,
    onPlayClick: () -> Unit,
) {
    val colors = LocalTuneColors.current
    val reduceMotion = LocalReduceMotion.current
    val rowInteraction = remember { MutableInteractionSource() }
    val rowPressed by rowInteraction.collectIsPressedAsState()
    val pressTint by animateColorAsState(
        targetValue = if (rowPressed && !reduceMotion) colors.textMain.copy(alpha = 0.04f) else Color.Transparent,
        animationSpec = if (reduceMotion) snap() else tween(120, easing = FastOutSlowInEasing),
        label = "style-row-press",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(pressTint)
            .clickable(
                interactionSource = rowInteraction,
                indication = null,
                onClick = onRowClick,
            )
            .padding(horizontal = 4.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
        ) {
            Text(
                text = tag.tagName,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.textMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (tag.enName.isNotBlank()) {
                Text(
                    text = tag.enName,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        val playInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(32.dp)
                .pressScale(playInteraction, pressedScale = 0.90f)
                .clip(CircleShape)
                .background(colors.glassElevated)
                .border(0.5.dp, colors.borderGlass, CircleShape)
                .clickable(
                    interactionSource = playInteraction,
                    indication = null,
                    enabled = !quickPlaying,
                    onClick = onPlayClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (quickPlaying) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.8.dp)
            } else {
                MaterialSymbol(
                    symbol = MaterialSymbols.PlayArrow,
                    contentDescription = tag.tagName,
                    size = 18.dp,
                    tint = colors.primary,
                )
            }
        }
    }
}
