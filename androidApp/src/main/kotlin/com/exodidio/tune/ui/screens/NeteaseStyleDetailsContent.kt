package com.exodidio.tune.ui.screens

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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.exodidio.tune.R
import com.exodidio.tune.netease.DiscoverPlaylist
import com.exodidio.tune.netease.MineAlbum
import com.exodidio.tune.netease.NeteaseRepository
import com.exodidio.tune.netease.NeteaseStyleDetailState
import com.exodidio.tune.netease.NeteaseStyleDetailTab
import com.exodidio.tune.netease.NeteaseTopArtistItem
import com.exodidio.tune.player.AndroidPlaybackRuntime
import com.exodidio.tune.player.PlaybackQueueSnapshot
import com.exodidio.tune.player.PlaybackRequest
import com.exodidio.tune.sync.AndroidSyncRuntime
import com.exodidio.tune.sync.FavoritesPlaylistId
import com.exodidio.tune.ui.components.AdaptiveGridRow
import com.exodidio.tune.ui.components.ArtworkHeroBackdrop
import com.exodidio.tune.ui.components.DetailHero
import com.exodidio.tune.ui.components.DetailHeroArtworkShape
import com.exodidio.tune.ui.components.DiscCard
import com.exodidio.tune.ui.components.LocalReduceMotion
import com.exodidio.tune.ui.components.MaterialSymbol
import com.exodidio.tune.ui.components.MaterialSymbols
import com.exodidio.tune.ui.components.PageTopBarOverride
import com.exodidio.tune.ui.components.ProvidePageTopBar
import com.exodidio.tune.ui.components.ReportLazyListHeaderScroll
import com.exodidio.tune.ui.components.TrackContextBottomSheetRequest
import com.exodidio.tune.ui.components.adaptiveGridColumns
import com.exodidio.tune.ui.components.TrackContextMenu
import com.exodidio.tune.ui.components.TrackContextMenuActions
import com.exodidio.tune.ui.components.TrackRow
import com.exodidio.tune.ui.components.TuneHeaderActionItem
import com.exodidio.tune.ui.components.TuneRemoteImage
import com.exodidio.tune.ui.components.TuneSegmentedTabBar
import com.exodidio.tune.ui.components.TuneTopBarActionsSpec
import com.exodidio.tune.ui.components.pressScale
import com.exodidio.tune.ui.theme.LocalTuneColors
import com.exodidio.tune.ui.theme.TuneRadii
import dev.chrisbanes.haze.HazeState

/** 曲风详情三级页：百科头卡 + 子曲风快切 + 歌曲/歌单/专辑/歌手四 Tab 分页。 */
@Composable
internal fun NeteaseStyleDetailsContent(
    tagId: Long,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    hazeState: HazeState? = null,
    reduceTransparency: Boolean = false,
    playbackQueue: PlaybackQueueSnapshot = PlaybackQueueSnapshot(),
    onOpenStyleDetail: (tagId: Long, tagName: String, enName: String, coverUrl: String) -> Unit = { _, _, _, _ -> },
    onOpenPlaylist: (DiscoverPlaylist) -> Unit = {},
    onOpenAlbum: (albumId: Long, name: String, coverUrl: String) -> Unit = { _, _, _ -> },
    onOpenArtist: (artistId: Long, name: String) -> Unit = { _, _ -> },
    onTrackPlayNext: (String) -> Unit = {},
    onTrackAddToQueue: (String) -> Unit = {},
    onTrackFavoriteToggle: (String, Boolean) -> Unit = { _, _ -> },
    onTrackContextBottomSheet: (TrackContextBottomSheetRequest) -> Unit = {},
    onHeroColorChanged: (Color) -> Unit = {},
) {
    val colors = LocalTuneColors.current
    val detailsById by NeteaseRepository.styleDetailsById.collectAsStateWithLifecycle()
    val detail = detailsById[tagId] ?: NeteaseStyleDetailState(tagId = tagId)

    val libraryTracks by AndroidSyncRuntime.syncStore.tracks.collectAsStateWithLifecycle(initialValue = emptyList())
    val playbackOnlyTracks by AndroidSyncRuntime.syncStore.playbackOnlyTracksFlow
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val localPlaylists by AndroidSyncRuntime.syncStore.playlists.collectAsStateWithLifecycle(initialValue = emptyList())
    val playableById = remember(libraryTracks, playbackOnlyTracks) {
        (playbackOnlyTracks + libraryTracks).associateBy { it.id }
    }

    var contextTrackId by remember { mutableStateOf<String?>(null) }
    var contextPlaylistId by remember { mutableStateOf<String?>(null) }
    var contextAlbumId by remember { mutableStateOf<String?>(null) }
    var expandDescription by remember(tagId) { mutableStateOf(false) }

    LaunchedEffect(tagId) {
        if (tagId > 0L) {
            NeteaseRepository.loadStyleDetail(tagId)
        }
    }

    val listState = rememberLazyListState()
    ReportLazyListHeaderScroll(listState = listState, hasTitle = false)

    val heroCoverPath = rememberNeteaseImagePath(detail.coverUrl, sizePx = 800)
    val heroOverscroll = rememberOverscrollEffect()

    val nearEnd by remember(listState, detail.activeTab, detail.songs.size, detail.playlists.size, detail.albums.size, detail.artists.size) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 5
        }
    }
    LaunchedEffect(
        nearEnd,
        tagId,
        detail.activeTab,
        detail.songsHasMore,
        detail.songsLoading,
        detail.songsLoadingMore,
        detail.playlistsHasMore,
        detail.playlistsLoading,
        detail.playlistsLoadingMore,
        detail.albumsHasMore,
        detail.albumsLoading,
        detail.albumsLoadingMore,
        detail.artistsHasMore,
        detail.artistsLoading,
        detail.artistsLoadingMore,
    ) {
        if (!nearEnd || tagId <= 0L) return@LaunchedEffect
        when (detail.activeTab) {
            NeteaseStyleDetailTab.Songs ->
                if (detail.songsHasMore && !detail.songsLoading && !detail.songsLoadingMore) {
                    NeteaseRepository.loadMoreStyleSongs(tagId)
                }
            NeteaseStyleDetailTab.Playlists ->
                if (detail.playlistsHasMore && !detail.playlistsLoading && !detail.playlistsLoadingMore) {
                    NeteaseRepository.loadMoreStylePlaylists(tagId)
                }
            NeteaseStyleDetailTab.Albums ->
                if (detail.albumsHasMore && !detail.albumsLoading && !detail.albumsLoadingMore) {
                    NeteaseRepository.loadMoreStyleAlbums(tagId)
                }
            NeteaseStyleDetailTab.Artists ->
                if (detail.artistsHasMore && !detail.artistsLoading && !detail.artistsLoadingMore) {
                    NeteaseRepository.loadMoreStyleArtists(tagId)
                }
        }
    }

    val refreshLabel = stringResource(R.string.netease_refresh)
    ProvidePageTopBar(
        enabled = true,
        signature = listOf(tagId, detail.tagName, refreshLabel),
    ) {
        PageTopBarOverride(
            actionsSpec = TuneTopBarActionsSpec(
                primaryAction = TuneHeaderActionItem(
                    id = "style-detail-refresh",
                    symbol = MaterialSymbols.Refresh,
                    label = refreshLabel,
                    onClick = {
                        if (tagId > 0L) NeteaseRepository.loadStyleDetail(tagId, force = true)
                    },
                ),
            ),
        )
    }

    fun playAll(startIndex: Int = 0, shuffle: Boolean = false) {
        val ids = detail.songs.map { it.id }.distinct()
        if (ids.isEmpty()) return
        val request = PlaybackRequest(ids, startIndex.coerceIn(0, ids.lastIndex))
        if (shuffle) AndroidPlaybackRuntime.controller().shuffle(request)
        else AndroidPlaybackRuntime.controller().play(request)
    }

    val appleTitleStyle = MaterialTheme.typography.bodyLarge.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 21.sp,
    )
    val appleArtistStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 19.sp)
    val appleRowPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 0.dp, bottom = 4.dp)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val gridColumns = adaptiveGridColumns(
            availableWidth = maxWidth,
            horizontalPadding = 20.dp,
            horizontalGap = 14.dp,
            minItemWidth = 176.dp,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
            overscrollEffect = heroOverscroll,
        ) {
        item(key = "style_hero") {
            ArtworkHeroBackdrop(
                artworkPath = heroCoverPath,
                artworkUrl = detail.coverUrl.takeIf { it.isNotBlank() },
                modifier = Modifier.fillMaxWidth(),
                onDominantColorChanged = onHeroColorChanged,
                reduceTransparency = reduceTransparency,
                overscrollEffect = heroOverscroll,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(contentPadding.calculateTopPadding()))
                    DetailHero(
                        title = detail.tagName.ifBlank { stringResource(R.string.discover_style_detail_title) },
                        subtitle = detail.enName.takeIf { it.isNotBlank() },
                        metadata = detail.showText.takeIf { it.isNotBlank() },
                        playLabel = stringResource(R.string.player_play),
                        shuffleLabel = stringResource(R.string.player_shuffle),
                        moreLabel = refreshLabel,
                        artworkPath = heroCoverPath,
                        artworkUrl = detail.coverUrl.takeIf { it.isNotBlank() },
                        artworkShape = DetailHeroArtworkShape.Square,
                        artworkSize = 156.dp,
                        fallbackSymbol = MaterialSymbols.MusicNote,
                        reduceTransparency = reduceTransparency,
                        showMoreAction = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, bottom = 14.dp),
                        onPlayClick = { playAll(0, shuffle = false) },
                        onShuffleClick = { playAll(0, shuffle = true) },
                        identity = tagId,
                    )
                }
            }
        }

        if (detail.description.isNotBlank()) {
            item(key = "style_description") {
                val descShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(descShape)
                        .background(colors.glassElevated)
                        .border(0.5.dp, colors.borderGlass, descShape)
                        .clickable { expandDescription = !expandDescription }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = detail.description,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = colors.textMuted,
                        maxLines = if (expandDescription) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (detail.children.isNotEmpty()) {
            item(key = "style_substyles") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.style_detail_substyles),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(detail.children, key = { it.tagId }) { child ->
                            StyleSubChip(
                                label = child.tagName,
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
                    }
                }
            }
        }

        item(key = "style_tabs") {
            val tabs = listOf(
                NeteaseStyleDetailTab.Songs to R.string.style_detail_tab_songs,
                NeteaseStyleDetailTab.Playlists to R.string.style_detail_tab_playlists,
                NeteaseStyleDetailTab.Albums to R.string.style_detail_tab_albums,
                NeteaseStyleDetailTab.Artists to R.string.style_detail_tab_artists,
            )
            val labels = tabs.map { stringResource(it.second) }
            val selectedIndex = tabs.indexOfFirst { it.first == detail.activeTab }.coerceAtLeast(0)
            TuneSegmentedTabBar(
                tabs = labels,
                selectedIndex = selectedIndex,
                onSelect = { index ->
                    tabs.getOrNull(index)?.let { (tab, _) ->
                        NeteaseRepository.selectStyleDetailTab(tagId, tab)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                tabTestTagPrefix = "netease-style-tab",
            )
        }

        when (detail.activeTab) {
            NeteaseStyleDetailTab.Songs -> {
                item(key = "style_song_sort") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StyleSortChip(
                            label = stringResource(R.string.style_detail_sort_hot),
                            selected = detail.songSort == 0,
                            onClick = { NeteaseRepository.switchStyleSongsSort(tagId, 0) },
                        )
                        StyleSortChip(
                            label = stringResource(R.string.style_detail_sort_latest),
                            selected = detail.songSort == 1,
                            onClick = { NeteaseRepository.switchStyleSongsSort(tagId, 1) },
                        )
                    }
                }
                when {
                    detail.songsLoading && detail.songs.isEmpty() -> item(key = "songs_loading") {
                        StyleDetailLoading()
                    }
                    detail.songs.isEmpty() -> item(key = "songs_empty") {
                        StyleDetailEmpty(detail.songsError ?: stringResource(R.string.style_detail_empty))
                    }
                    else -> {
                        itemsIndexed(detail.songs, key = { _, song -> "style_song_${song.id}" }) { index, baseTrack ->
                            val track = playableById[baseTrack.id] ?: baseTrack
                            val subtitle = remember(track.artists, track.album) {
                                val albumName = track.album.takeIf { it.isNotBlank() && it != "未知专辑" }
                                listOfNotNull(
                                    track.artists.takeIf { it.isNotBlank() },
                                    albumName,
                                ).joinToString(" · ").ifBlank { detail.tagName }
                            }
                            TrackContextMenu(
                                track = track,
                                expanded = contextTrackId == track.id,
                                onDismiss = { if (contextTrackId == track.id) contextTrackId = null },
                                actions = TrackContextMenuActions(
                                    removeFromQueue = false,
                                    removeFromPlaylist = false,
                                    neteaseLike = true,
                                    allowNeteasePlaylists = true,
                                    hide = false,
                                ),
                                playbackQueue = playbackQueue,
                                onPlayNext = { onTrackPlayNext(it.id) },
                                onAddToQueue = { onTrackAddToQueue(it.id) },
                                onFavoriteChange = { item, favorite -> onTrackFavoriteToggle(item.id, favorite) },
                                onBottomSheetRequested = onTrackContextBottomSheet,
                                onGoToAlbum = { item ->
                                    val aid = NeteaseRepository.neteaseAlbumIdForTrack(item)
                                    if (aid != null && aid > 0L) {
                                        onOpenAlbum(aid, item.album, NeteaseRepository.coverUrlForTrack(item).orEmpty())
                                    }
                                },
                                onGoToArtist = { artist ->
                                    val aid = artist.id.toLongOrNull()
                                    if (aid != null && aid > 0L) onOpenArtist(aid, artist.name)
                                },
                                playlists = localPlaylists.filter { it.id != FavoritesPlaylistId },
                                anchor = {
                                    TrackRow(
                                        title = track.title,
                                        artist = subtitle,
                                        artworkPath = track.artworkPath,
                                        artworkUrl = NeteaseRepository.coverUrlForTrack(track),
                                        contentPadding = appleRowPadding,
                                        artworkCornerRadius = 4.dp,
                                        titleStyle = appleTitleStyle,
                                        artistStyle = appleArtistStyle,
                                        moreButtonWidth = 38.dp,
                                        onClick = { playAll(index, shuffle = false) },
                                        onMoreClick = { contextTrackId = track.id },
                                        onLongClick = { contextTrackId = track.id },
                                    )
                                },
                            )
                            if (index < detail.songs.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                                    color = colors.borderGlass,
                                )
                            }
                        }
                        item(key = "style_songs_footer") {
                            PagingFooter(loading = detail.songsLoadingMore, hasMore = detail.songsHasMore)
                        }
                    }
                }
            }

            NeteaseStyleDetailTab.Playlists -> {
                when {
                    detail.playlistsLoading && detail.playlists.isEmpty() -> item(key = "pl_loading") {
                        StyleDetailLoading()
                    }
                    detail.playlists.isEmpty() -> item(key = "pl_empty") {
                        StyleDetailEmpty(detail.playlistsError ?: stringResource(R.string.style_detail_empty))
                    }
                    else -> {
                        val rows = detail.playlists.chunked(gridColumns)
                        items(rows, key = { row -> "pl_row_${row.joinToString("_") { it.id }}" }) { row ->
                            AdaptiveGridRow(rowItems = row, columns = gridColumns) { playlist ->
                                val subtitle = playlist.subtitle.ifBlank {
                                    if (playlist.trackCount > 0) stringResource(R.string.netease_track_count, playlist.trackCount)
                                    else stringResource(R.string.netease_playlists_title)
                                }
                                NeteasePlaylistCardContextMenu(
                                    playlist = playlist,
                                    expanded = contextPlaylistId == playlist.id,
                                    onDismiss = { if (contextPlaylistId == playlist.id) contextPlaylistId = null },
                                    hazeState = hazeState,
                                ) {
                                    DiscCard(
                                        title = playlist.name,
                                        subtitle = subtitle,
                                        artworkPath = playlist.coverPath,
                                        artworkUrl = playlist.coverUrl,
                                        fallbackSymbol = MaterialSymbols.QueueMusic,
                                        artworkShape = RoundedCornerShape(percent = TuneRadii.ArtworkCornerPercent),
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { onOpenPlaylist(playlist) },
                                        onLongClick = { contextPlaylistId = playlist.id },
                                        zoomKey = "playlist-cover:${playlist.id}",
                                    )
                                }
                            }
                        }
                        item(key = "style_playlists_footer") {
                            PagingFooter(loading = detail.playlistsLoadingMore, hasMore = detail.playlistsHasMore)
                        }
                    }
                }
            }

            NeteaseStyleDetailTab.Albums -> {
                when {
                    detail.albumsLoading && detail.albums.isEmpty() -> item(key = "al_loading") {
                        StyleDetailLoading()
                    }
                    detail.albums.isEmpty() -> item(key = "al_empty") {
                        StyleDetailEmpty(detail.albumsError ?: stringResource(R.string.style_detail_empty))
                    }
                    else -> {
                        val rows = detail.albums.chunked(gridColumns)
                        items(rows, key = { row -> "al_row_${row.joinToString("_") { it.id }}" }) { row ->
                            AdaptiveGridRow(rowItems = row, columns = gridColumns) { album ->
                                val mineAlbum = MineAlbum(
                                    id = album.id,
                                    name = album.name,
                                    artistName = album.artistName,
                                    coverUrl = album.coverUrl,
                                    trackCount = album.trackCount,
                                    subTimeMs = 0L,
                                )
                                val subtitle = album.artistName.ifBlank {
                                    if (album.trackCount > 0) stringResource(R.string.netease_track_count, album.trackCount)
                                    else stringResource(R.string.album_details_title)
                                }
                                MineAlbumCardContextMenu(
                                    album = mineAlbum,
                                    expanded = contextAlbumId == album.id,
                                    onDismiss = { if (contextAlbumId == album.id) contextAlbumId = null },
                                    onOpen = {
                                        album.id.toLongOrNull()?.let { id ->
                                            onOpenAlbum(id, album.name, album.coverUrl)
                                        }
                                    },
                                    hazeState = hazeState,
                                ) {
                                    DiscCard(
                                        title = album.name,
                                        subtitle = subtitle,
                                        artworkUrl = album.coverUrl,
                                        fallbackSymbol = MaterialSymbols.Album,
                                        artworkShape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            album.id.toLongOrNull()?.let { id ->
                                                onOpenAlbum(id, album.name, album.coverUrl)
                                            }
                                        },
                                        onLongClick = { contextAlbumId = album.id },
                                        zoomKey = "playlist-cover:album:${album.id}",
                                    )
                                }
                            }
                        }
                        item(key = "style_albums_footer") {
                            PagingFooter(loading = detail.albumsLoadingMore, hasMore = detail.albumsHasMore)
                        }
                    }
                }
            }

            NeteaseStyleDetailTab.Artists -> {
                when {
                    detail.artistsLoading && detail.artists.isEmpty() -> item(key = "ar_loading") {
                        StyleDetailLoading()
                    }
                    detail.artists.isEmpty() -> item(key = "ar_empty") {
                        StyleDetailEmpty(detail.artistsError ?: stringResource(R.string.style_detail_empty))
                    }
                    else -> {
                        itemsIndexed(detail.artists, key = { _, artist -> "style_artist_${artist.id}" }) { index, artist ->
                            StyleArtistRow(
                                artist = artist,
                                onClick = {
                                    artist.id.toLongOrNull()?.let { id ->
                                        onOpenArtist(id, artist.name)
                                    }
                                },
                            )
                            if (index < detail.artists.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                                    color = colors.borderGlass,
                                )
                            }
                        }
                        item(key = "style_artists_footer") {
                            PagingFooter(loading = detail.artistsLoadingMore, hasMore = detail.artistsHasMore)
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun StyleSubChip(
    label: String,
    onClick: () -> Unit,
) {
    val colors = LocalTuneColors.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .pressScale(interaction, pressedScale = 0.95f)
            .clip(shape)
            .background(colors.glassElevated)
            .border(0.5.dp, colors.borderGlass, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textMain,
            maxLines = 1,
        )
    }
}

@Composable
private fun StyleSortChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTuneColors.current
    val reduceMotion = LocalReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val spec = if (reduceMotion) snap<Color>() else tween(160, easing = FastOutSlowInEasing)
    val bgColor by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.16f) else colors.glassElevated,
        animationSpec = spec,
        label = "style-sort-bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.45f) else colors.borderGlass,
        animationSpec = spec,
        label = "style-sort-border",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.textMuted,
        animationSpec = spec,
        label = "style-sort-text",
    )
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .pressScale(interaction, pressedScale = 0.95f)
            .clip(shape)
            .background(bgColor)
            .border(0.5.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun StyleArtistRow(
    artist: NeteaseTopArtistItem,
    onClick: () -> Unit,
) {
    val colors = LocalTuneColors.current
    val reduceMotion = LocalReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressTint by animateColorAsState(
        targetValue = if (pressed && !reduceMotion) colors.textMain.copy(alpha = 0.05f) else Color.Transparent,
        animationSpec = if (reduceMotion) snap() else tween(140, easing = FastOutSlowInEasing),
        label = "style-artist-press",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(pressTint)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TuneRemoteImage(
            url = artist.coverUrl,
            sizePx = 300,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(colors.glassElevated)
                .border(0.5.dp, colors.borderGlass, CircleShape),
            fallback = {
                MaterialSymbol(
                    symbol = MaterialSymbols.Person,
                    contentDescription = null,
                    size = 24.dp,
                    tint = colors.textMuted,
                )
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp),
        ) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                color = colors.textMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (artist.musicSize > 0 || artist.albumSize > 0) {
                Text(
                    text = stringResource(R.string.netease_artist_counts, artist.musicSize, artist.albumSize),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
            }
        }
    }
}

@Composable
private fun StyleDetailLoading() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
    }
}

@Composable
private fun StyleDetailEmpty(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = LocalTuneColors.current.textMuted,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
    )
}
