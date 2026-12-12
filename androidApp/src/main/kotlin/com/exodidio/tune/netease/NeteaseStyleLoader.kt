package com.exodidio.tune.netease

import android.util.Log
import com.exodidio.tune.sync.LibraryTrack
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object NeteaseStyleLoader {
    private const val BROWSE_TTL_MS = 5 * 60_000L
    private const val MAX_CACHED_DETAILS = 24

    private val _styleBrowse = MutableStateFlow(NeteaseStyleBrowseState())
    val styleBrowse: StateFlow<NeteaseStyleBrowseState> = _styleBrowse.asStateFlow()
    private var browseJob: Job? = null
    @Volatile private var browseLoadedAt = 0L

    private val _styleDetailsById = MutableStateFlow<Map<Long, NeteaseStyleDetailState>>(emptyMap())
    val styleDetailsById: StateFlow<Map<Long, NeteaseStyleDetailState>> = _styleDetailsById.asStateFlow()

    private val detailJobs = ConcurrentHashMap<String, Job>()
    @Volatile private var tagIndexById: Map<Long, NeteaseStyleTag> = emptyMap()

    fun resetOnLogout() {
        browseJob?.cancel()
        detailJobs.values.forEach { it.cancel() }
        detailJobs.clear()
        browseLoadedAt = 0L
        _styleBrowse.update { state ->
            state.copy(
                loaded = false,
                preferences = emptyList(),
                preferenceTags = emptyList(),
                selectedCategoryIndex = 0,
                quickPlayingTagId = null,
            )
        }
    }

    fun selectStyleBrowseCategory(index: Int) {
        _styleBrowse.update { state ->
            val maxIdx = state.categories.size
            state.copy(selectedCategoryIndex = index.coerceIn(0, maxIdx))
        }
    }

    fun loadStyleBrowse(force: Boolean = false) {
        val app = NeteaseRepository.appContext ?: return
        if (browseJob?.isActive == true) return
        val cur = _styleBrowse.value
        if (!force && cur.loaded && cur.categories.isNotEmpty() &&
            System.currentTimeMillis() - browseLoadedAt < BROWSE_TTL_MS
        ) {
            return
        }
        browseJob = NeteaseRepository.ioScope.launch {
            _styleBrowse.update { it.copy(loading = true, error = null) }
            val cookie = NeteaseRepository.cookie(app)
            val listDeferred = async { NeteaseStyleClient.fetchStyleList(cookie) }
            val prefDeferred = if (!cookie.isNullOrBlank()) {
                async { NeteaseStyleClient.fetchStylePreference(cookie) }
            } else {
                null
            }
            val listResult = listDeferred.await()
            val prefResult = prefDeferred?.await()
            if (!cookie.isNullOrBlank()) {
                NeteaseRepository.handleSessionResultError(prefResult?.exceptionOrNull())
            }
            val categories = listResult.getOrNull().orEmpty().ifEmpty { cur.categories }
            val indexMap = buildTagIndex(categories)
            if (indexMap.isNotEmpty()) {
                tagIndexById = indexMap
            }
            val prefPayload = prefResult?.getOrNull()
            val rawPrefs = prefPayload?.preferences.orEmpty()
            val prefTags = prefPayload?.tags.orEmpty()
            val prefMap = LinkedHashMap<Long, NeteaseStylePreferenceItem>()
            rawPrefs.forEach { item ->
                val meta = indexMap[item.tagId]
                prefMap[item.tagId] = item.copy(
                    enName = item.enName.ifBlank { meta?.enName.orEmpty() },
                    picUrl = item.picUrl.ifBlank { meta?.picUrl.orEmpty() },
                )
            }
            // 若接口把 ratio 放在 tags 节点上，补充合并进来。
            collectPreferenceNodesFromTags(prefTags, indexMap, prefMap)
            val mergedPrefs = prefMap.values
                .sortedWith(compareByDescending<NeteaseStylePreferenceItem> { it.ratio }.thenBy { it.tagId })
            val enrichedPrefTags = prefTags.map { tag -> enrichStyleTag(tag, indexMap) }
            browseLoadedAt = if (categories.isNotEmpty()) System.currentTimeMillis() else 0L
            _styleBrowse.update { state ->
                state.copy(
                    loading = false,
                    loaded = categories.isNotEmpty() || state.loaded,
                    categories = categories,
                    preferences = mergedPrefs,
                    preferenceTags = enrichedPrefTags,
                    error = if (categories.isEmpty()) {
                        listResult.exceptionOrNull()?.message ?: "加载曲风列表失败"
                    } else {
                        null
                    },
                )
            }
            Log.d(
                "NeteaseStyle",
                "browse loaded categories=${categories.size} prefs=${mergedPrefs.size} prefTags=${enrichedPrefTags.size}",
            )
        }
    }

    fun stageStyleDetail(
        tagId: Long,
        tagName: String = "",
        enName: String = "",
        coverUrl: String = "",
    ) {
        if (tagId <= 0L) return
        val known = tagIndexById[tagId]
        updateDetail(tagId) { current ->
            current.copy(
                tagId = tagId,
                tagName = tagName.ifBlank { current.tagName }.ifBlank { known?.tagName.orEmpty() },
                enName = enName.ifBlank { current.enName }.ifBlank { known?.enName.orEmpty() },
                coverUrl = coverUrl.ifBlank { current.coverUrl }.ifBlank { known?.picUrl.orEmpty() },
                showText = current.showText.ifBlank { known?.showText.orEmpty() },
                children = current.children.ifEmpty { known?.children.orEmpty() },
            )
        }
    }

    fun loadStyleDetail(tagId: Long, force: Boolean = false) {
        if (tagId <= 0L) return
        val app = NeteaseRepository.appContext ?: return
        stageStyleDetail(tagId)
        val existing = _styleDetailsById.value[tagId]
        if (!force && existing != null &&
            (existing.description.isNotBlank() || existing.songs.isNotEmpty())
        ) {
            return
        }
        val headKey = "head:$tagId"
        if (force) detailJobs[headKey]?.cancel()
        if (detailJobs[headKey]?.isActive != true) {
            detailJobs[headKey] = NeteaseRepository.ioScope.launch {
                val cookie = NeteaseRepository.cookie(app)
                updateDetail(tagId) { it.copy(loadingHead = true) }
                NeteaseStyleClient.fetchStyleHead(tagId, cookie).fold(
                    onSuccess = { head ->
                        val known = tagIndexById[tagId]
                        updateDetail(tagId) { current ->
                            current.copy(
                                tagId = tagId,
                                tagName = head.tagName.ifBlank { current.tagName }.ifBlank { known?.tagName.orEmpty() },
                                enName = head.enName.ifBlank { current.enName }.ifBlank { known?.enName.orEmpty() },
                                coverUrl = head.picUrl.ifBlank { current.coverUrl }.ifBlank { known?.picUrl.orEmpty() },
                                description = head.description.ifBlank { current.description },
                                showText = head.showText.ifBlank { current.showText }.ifBlank { known?.showText.orEmpty() },
                                children = head.children.ifEmpty { current.children }.ifEmpty { known?.children.orEmpty() },
                                loadingHead = false,
                            )
                        }
                    },
                    onFailure = { err ->
                        if (err is CancellationException) throw err
                        updateDetail(tagId) { it.copy(loadingHead = false) }
                    },
                )
            }
        }
        val activeTab = _styleDetailsById.value[tagId]?.activeTab ?: NeteaseStyleDetailTab.Songs
        ensureDetailTabLoaded(tagId, activeTab, force = force)
    }

    fun selectStyleDetailTab(tagId: Long, tab: NeteaseStyleDetailTab) {
        if (tagId <= 0L) return
        updateDetail(tagId) { it.copy(activeTab = tab) }
        ensureDetailTabLoaded(tagId, tab, force = false)
    }

    fun switchStyleSongsSort(tagId: Long, sort: Int) {
        if (tagId <= 0L) return
        val normalized = if (sort == 1) 1 else 0
        val current = _styleDetailsById.value[tagId]
        if (current != null && current.songSort == normalized && current.songs.isNotEmpty()) return
        updateDetail(tagId) { it.copy(songSort = normalized) }
        loadStyleSongs(tagId, force = true)
    }

    private fun ensureDetailTabLoaded(tagId: Long, tab: NeteaseStyleDetailTab, force: Boolean) {
        val state = _styleDetailsById.value[tagId]
        when (tab) {
            NeteaseStyleDetailTab.Songs ->
                if (force || state == null || (state.songs.isEmpty() && !state.songsLoading)) {
                    loadStyleSongs(tagId, force = force)
                }
            NeteaseStyleDetailTab.Playlists ->
                if (force || state == null || (state.playlists.isEmpty() && !state.playlistsLoading)) {
                    loadStylePlaylists(tagId, force = force)
                }
            NeteaseStyleDetailTab.Albums ->
                if (force || state == null || (state.albums.isEmpty() && !state.albumsLoading)) {
                    loadStyleAlbums(tagId, force = force)
                }
            NeteaseStyleDetailTab.Artists ->
                if (force || state == null || (state.artists.isEmpty() && !state.artistsLoading)) {
                    loadStyleArtists(tagId, force = force)
                }
        }
    }

    private fun loadStyleSongs(tagId: Long, force: Boolean) {
        val app = NeteaseRepository.appContext ?: return
        val key = "songs:$tagId"
        if (force) detailJobs[key]?.cancel()
        if (detailJobs[key]?.isActive == true) return
        val sort = _styleDetailsById.value[tagId]?.songSort ?: 0
        detailJobs[key] = NeteaseRepository.ioScope.launch {
            updateDetail(tagId) { it.copy(songsLoading = true, songsError = null) }
            val cookie = NeteaseRepository.cookie(app)
            NeteaseStyleClient.fetchStyleSongs(tagId, cursor = "0", size = 30, sort = sort, cookie = cookie).fold(
                onSuccess = { page ->
                    val tracks = NeteaseFeedLoader.materializeEntries(page.entries)
                    updateDetail(tagId) {
                        it.copy(
                            songs = tracks,
                            songsCursor = page.cursor,
                            songsHasMore = page.hasMore,
                            songsLoading = false,
                            songsLoadingMore = false,
                            songsError = null,
                        )
                    }
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    updateDetail(tagId) {
                        it.copy(
                            songsLoading = false,
                            songsLoadingMore = false,
                            songsError = err.message ?: "加载歌曲失败",
                        )
                    }
                },
            )
        }
    }

    fun loadMoreStyleSongs(tagId: Long) {
        val app = NeteaseRepository.appContext ?: return
        val cur = _styleDetailsById.value[tagId] ?: return
        val key = "songs:$tagId"
        if (cur.songsLoading || cur.songsLoadingMore || !cur.songsHasMore || detailJobs[key]?.isActive == true) return
        detailJobs[key] = NeteaseRepository.ioScope.launch {
            updateDetail(tagId) { it.copy(songsLoadingMore = true) }
            val cookie = NeteaseRepository.cookie(app)
            NeteaseStyleClient.fetchStyleSongs(
                tagId = tagId,
                cursor = cur.songsCursor,
                size = 30,
                sort = cur.songSort,
                cookie = cookie,
            ).fold(
                onSuccess = { page ->
                    val appended = NeteaseFeedLoader.materializeEntries(page.entries)
                    updateDetail(tagId) { state ->
                        val existing = state.songs.mapTo(HashSet()) { it.id }
                        val merged = state.songs + appended.filterNot { it.id in existing }
                        state.copy(
                            songs = merged,
                            songsCursor = page.cursor,
                            songsHasMore = page.hasMore && appended.isNotEmpty(),
                            songsLoadingMore = false,
                        )
                    }
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    updateDetail(tagId) { it.copy(songsLoadingMore = false) }
                },
            )
        }
    }

    private fun loadStylePlaylists(tagId: Long, force: Boolean) {
        val app = NeteaseRepository.appContext ?: return
        val key = "playlists:$tagId"
        if (force) detailJobs[key]?.cancel()
        if (detailJobs[key]?.isActive == true) return
        detailJobs[key] = NeteaseRepository.ioScope.launch {
            updateDetail(tagId) { it.copy(playlistsLoading = true, playlistsError = null) }
            val cookie = NeteaseRepository.cookie(app)
            NeteaseStyleClient.fetchStylePlaylists(tagId, cursor = "0", size = 20, cookie = cookie).fold(
                onSuccess = { page ->
                    val items = page.playlists.map { payload ->
                        DiscoverPlaylist(
                            id = payload.id,
                            name = payload.name,
                            subtitle = payload.description,
                            coverUrl = payload.coverUrl,
                            coverPath = NeteaseImageStore.cached(app, payload.coverUrl)?.absolutePath,
                            trackCount = payload.remoteTrackCount,
                        )
                    }
                    updateDetail(tagId) {
                        it.copy(
                            playlists = items,
                            playlistsCursor = page.cursor,
                            playlistsHasMore = page.hasMore,
                            playlistsLoading = false,
                            playlistsLoadingMore = false,
                            playlistsError = null,
                        )
                    }
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    updateDetail(tagId) {
                        it.copy(
                            playlistsLoading = false,
                            playlistsLoadingMore = false,
                            playlistsError = err.message ?: "加载歌单失败",
                        )
                    }
                },
            )
        }
    }

    fun loadMoreStylePlaylists(tagId: Long) {
        val app = NeteaseRepository.appContext ?: return
        val cur = _styleDetailsById.value[tagId] ?: return
        val key = "playlists:$tagId"
        if (cur.playlistsLoading || cur.playlistsLoadingMore || !cur.playlistsHasMore || detailJobs[key]?.isActive == true) return
        detailJobs[key] = NeteaseRepository.ioScope.launch {
            updateDetail(tagId) { it.copy(playlistsLoadingMore = true) }
            val cookie = NeteaseRepository.cookie(app)
            NeteaseStyleClient.fetchStylePlaylists(tagId, cursor = cur.playlistsCursor, size = 20, cookie = cookie).fold(
                onSuccess = { page ->
                    val appended = page.playlists.map { payload ->
                        DiscoverPlaylist(
                            id = payload.id,
                            name = payload.name,
                            subtitle = payload.description,
                            coverUrl = payload.coverUrl,
                            coverPath = NeteaseImageStore.cached(app, payload.coverUrl)?.absolutePath,
                            trackCount = payload.remoteTrackCount,
                        )
                    }
                    updateDetail(tagId) { state ->
                        val existing = state.playlists.mapTo(HashSet()) { it.id }
                        val merged = state.playlists + appended.filterNot { it.id in existing }
                        state.copy(
                            playlists = merged,
                            playlistsCursor = page.cursor,
                            playlistsHasMore = page.hasMore && appended.isNotEmpty(),
                            playlistsLoadingMore = false,
                        )
                    }
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    updateDetail(tagId) { it.copy(playlistsLoadingMore = false) }
                },
            )
        }
    }

    private fun loadStyleAlbums(tagId: Long, force: Boolean) {
        val app = NeteaseRepository.appContext ?: return
        val key = "albums:$tagId"
        if (force) detailJobs[key]?.cancel()
        if (detailJobs[key]?.isActive == true) return
        detailJobs[key] = NeteaseRepository.ioScope.launch {
            updateDetail(tagId) { it.copy(albumsLoading = true, albumsError = null) }
            val cookie = NeteaseRepository.cookie(app)
            NeteaseStyleClient.fetchStyleAlbums(tagId, cursor = "0", size = 20, cookie = cookie).fold(
                onSuccess = { page ->
                    val items = page.albums.map { album ->
                        NeteaseArtistAlbumItem(
                            id = album.id,
                            name = album.name,
                            artistName = album.artistName,
                            coverUrl = album.coverUrl,
                            trackCount = album.trackCount,
                            publishTimeMs = album.publishTimeMs,
                        )
                    }
                    updateDetail(tagId) {
                        it.copy(
                            albums = items,
                            albumsCursor = page.cursor,
                            albumsHasMore = page.hasMore,
                            albumsLoading = false,
                            albumsLoadingMore = false,
                            albumsError = null,
                        )
                    }
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    updateDetail(tagId) {
                        it.copy(
                            albumsLoading = false,
                            albumsLoadingMore = false,
                            albumsError = err.message ?: "加载专辑失败",
                        )
                    }
                },
            )
        }
    }

    fun loadMoreStyleAlbums(tagId: Long) {
        val app = NeteaseRepository.appContext ?: return
        val cur = _styleDetailsById.value[tagId] ?: return
        val key = "albums:$tagId"
        if (cur.albumsLoading || cur.albumsLoadingMore || !cur.albumsHasMore || detailJobs[key]?.isActive == true) return
        detailJobs[key] = NeteaseRepository.ioScope.launch {
            updateDetail(tagId) { it.copy(albumsLoadingMore = true) }
            val cookie = NeteaseRepository.cookie(app)
            NeteaseStyleClient.fetchStyleAlbums(tagId, cursor = cur.albumsCursor, size = 20, cookie = cookie).fold(
                onSuccess = { page ->
                    val appended = page.albums.map { album ->
                        NeteaseArtistAlbumItem(
                            id = album.id,
                            name = album.name,
                            artistName = album.artistName,
                            coverUrl = album.coverUrl,
                            trackCount = album.trackCount,
                            publishTimeMs = album.publishTimeMs,
                        )
                    }
                    updateDetail(tagId) { state ->
                        val existing = state.albums.mapTo(HashSet()) { it.id }
                        val merged = state.albums + appended.filterNot { it.id in existing }
                        state.copy(
                            albums = merged,
                            albumsCursor = page.cursor,
                            albumsHasMore = page.hasMore && appended.isNotEmpty(),
                            albumsLoadingMore = false,
                        )
                    }
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    updateDetail(tagId) { it.copy(albumsLoadingMore = false) }
                },
            )
        }
    }

    private fun loadStyleArtists(tagId: Long, force: Boolean) {
        val app = NeteaseRepository.appContext ?: return
        val key = "artists:$tagId"
        if (force) detailJobs[key]?.cancel()
        if (detailJobs[key]?.isActive == true) return
        detailJobs[key] = NeteaseRepository.ioScope.launch {
            updateDetail(tagId) { it.copy(artistsLoading = true, artistsError = null) }
            val cookie = NeteaseRepository.cookie(app)
            NeteaseStyleClient.fetchStyleArtists(tagId, cursor = "0", size = 30, cookie = cookie).fold(
                onSuccess = { page ->
                    val items = page.artists.map { artist ->
                        NeteaseTopArtistItem(
                            id = artist.id,
                            name = artist.name,
                            coverUrl = artist.coverUrl,
                            musicSize = artist.musicSize,
                            albumSize = artist.albumSize,
                        )
                    }
                    updateDetail(tagId) {
                        it.copy(
                            artists = items,
                            artistsCursor = page.cursor,
                            artistsHasMore = page.hasMore,
                            artistsLoading = false,
                            artistsLoadingMore = false,
                            artistsError = null,
                        )
                    }
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    updateDetail(tagId) {
                        it.copy(
                            artistsLoading = false,
                            artistsLoadingMore = false,
                            artistsError = err.message ?: "加载歌手失败",
                        )
                    }
                },
            )
        }
    }

    fun loadMoreStyleArtists(tagId: Long) {
        val app = NeteaseRepository.appContext ?: return
        val cur = _styleDetailsById.value[tagId] ?: return
        val key = "artists:$tagId"
        if (cur.artistsLoading || cur.artistsLoadingMore || !cur.artistsHasMore || detailJobs[key]?.isActive == true) return
        detailJobs[key] = NeteaseRepository.ioScope.launch {
            updateDetail(tagId) { it.copy(artistsLoadingMore = true) }
            val cookie = NeteaseRepository.cookie(app)
            NeteaseStyleClient.fetchStyleArtists(tagId, cursor = cur.artistsCursor, size = 30, cookie = cookie).fold(
                onSuccess = { page ->
                    val appended = page.artists.map { artist ->
                        NeteaseTopArtistItem(
                            id = artist.id,
                            name = artist.name,
                            coverUrl = artist.coverUrl,
                            musicSize = artist.musicSize,
                            albumSize = artist.albumSize,
                        )
                    }
                    updateDetail(tagId) { state ->
                        val existing = state.artists.mapTo(HashSet()) { it.id }
                        val merged = state.artists + appended.filterNot { it.id in existing }
                        state.copy(
                            artists = merged,
                            artistsCursor = page.cursor,
                            artistsHasMore = page.hasMore && appended.isNotEmpty(),
                            artistsLoadingMore = false,
                        )
                    }
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    updateDetail(tagId) { it.copy(artistsLoadingMore = false) }
                },
            )
        }
    }

    /** 曲风快捷播放：优先复用已加载列表，否则拉取首批歌曲并物化为可播曲目 ID。 */
    suspend fun fetchStyleQuickPlayTrackIds(tagId: Long): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cached = _styleDetailsById.value[tagId]?.songs.orEmpty()
                if (cached.isNotEmpty()) {
                    return@runCatching cached.map { it.id }.distinct()
                }
                val app = NeteaseRepository.appContext ?: error("网易云未初始化")
                _styleBrowse.update { it.copy(quickPlayingTagId = tagId) }
                try {
                    val cookie = NeteaseRepository.cookie(app)
                    val page = NeteaseStyleClient.fetchStyleSongs(
                        tagId = tagId,
                        cursor = "0",
                        size = 30,
                        sort = 0,
                        cookie = cookie,
                    ).getOrThrow()
                    val tracks: List<LibraryTrack> = NeteaseFeedLoader.materializeEntries(page.entries)
                    if (tracks.isEmpty()) error("该曲风暂无可播歌曲")
                    updateDetail(tagId) { current ->
                        if (current.songs.isNotEmpty()) current
                        else current.copy(
                            songs = tracks,
                            songsCursor = page.cursor,
                            songsHasMore = page.hasMore,
                        )
                    }
                    tracks.map { it.id }.distinct()
                } finally {
                    _styleBrowse.update { state ->
                        if (state.quickPlayingTagId == tagId) state.copy(quickPlayingTagId = null) else state
                    }
                }
            }.onFailure { if (it is CancellationException) throw it }
        }

    private fun updateDetail(tagId: Long, transform: (NeteaseStyleDetailState) -> NeteaseStyleDetailState) {
        _styleDetailsById.update { currentMap ->
            val next = LinkedHashMap<Long, NeteaseStyleDetailState>(currentMap.size + 1)
            currentMap.forEach { (id, value) ->
                if (id != tagId) next[id] = value
            }
            val base = currentMap[tagId] ?: NeteaseStyleDetailState(tagId = tagId)
            next[tagId] = transform(base)
            while (next.size > MAX_CACHED_DETAILS) {
                val oldestKey = next.keys.firstOrNull() ?: break
                if (oldestKey != tagId) next.remove(oldestKey) else break
            }
            next
        }
    }

    private fun buildTagIndex(tags: List<NeteaseStyleTag>): Map<Long, NeteaseStyleTag> {
        val result = LinkedHashMap<Long, NeteaseStyleTag>()
        fun visit(tag: NeteaseStyleTag) {
            result[tag.tagId] = tag
            tag.children.forEach(::visit)
        }
        tags.forEach(::visit)
        return result
    }

    private fun collectPreferenceNodesFromTags(
        tags: List<NeteaseStyleTag>,
        indexMap: Map<Long, NeteaseStyleTag>,
        target: MutableMap<Long, NeteaseStylePreferenceItem>,
    ) {
        fun visit(tag: NeteaseStyleTag) {
            if (tag.ratio > 0 && tag.tagId !in target) {
                val meta = indexMap[tag.tagId]
                target[tag.tagId] = NeteaseStylePreferenceItem(
                    tagId = tag.tagId,
                    tagName = tag.tagName,
                    enName = tag.enName.ifBlank { meta?.enName.orEmpty() },
                    ratio = tag.ratio,
                    picUrl = tag.picUrl.ifBlank { meta?.picUrl.orEmpty() },
                )
            }
            tag.children.forEach(::visit)
        }
        tags.forEach(::visit)
    }

    private fun enrichStyleTag(tag: NeteaseStyleTag, indexMap: Map<Long, NeteaseStyleTag>): NeteaseStyleTag {
        val meta = indexMap[tag.tagId]
        return tag.copy(
            enName = tag.enName.ifBlank { meta?.enName.orEmpty() },
            picUrl = tag.picUrl.ifBlank { meta?.picUrl.orEmpty() },
            children = tag.children.map { child -> enrichStyleTag(child, indexMap) },
        )
    }
}
