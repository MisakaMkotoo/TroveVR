package com.exodidio.tune.netease

import com.exodidio.tune.sync.LibraryTrack

/** 曲风标签节点（支持最多三级树形嵌套）。 */
data class NeteaseStyleTag(
    val tagId: Long,
    val tagName: String,
    val enName: String = "",
    val level: Int = 1,
    val picUrl: String = "",
    val showText: String = "",
    val colorDeep: String = "",
    val colorShallow: String = "",
    val ratio: Int = 0,
    val children: List<NeteaseStyleTag> = emptyList(),
)

/** 我的曲风偏好条目（含服务端计算出的占比百分比）。 */
data class NeteaseStylePreferenceItem(
    val tagId: Long,
    val tagName: String,
    val enName: String = "",
    val ratio: Int = 0,
    val picUrl: String = "",
)

/** /api/tag/my/preference/get 返回汇总。 */
internal data class NeteaseStylePreferencePayload(
    val preferences: List<NeteaseStylePreferenceItem> = emptyList(),
    val tags: List<NeteaseStyleTag> = emptyList(),
)

/** 曲风分类浏览页状态。 */
data class NeteaseStyleBrowseState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val categories: List<NeteaseStyleTag> = emptyList(),
    val preferences: List<NeteaseStylePreferenceItem> = emptyList(),
    val preferenceTags: List<NeteaseStyleTag> = emptyList(),
    val selectedCategoryIndex: Int = 0,
    val quickPlayingTagId: Long? = null,
    val error: String? = null,
)

enum class NeteaseStyleDetailTab {
    Songs,
    Playlists,
    Albums,
    Artists,
}

internal data class NeteaseStyleHeadPayload(
    val tagId: Long,
    val tagName: String = "",
    val enName: String = "",
    val picUrl: String = "",
    val description: String = "",
    val showText: String = "",
    val children: List<NeteaseStyleTag> = emptyList(),
)

internal data class NeteaseStyleSongsPage(
    val entries: List<NeteaseEntryPayload> = emptyList(),
    val cursor: String = "0",
    val hasMore: Boolean = false,
    val total: Int = 0,
)

internal data class NeteaseStylePlaylistsPage(
    val playlists: List<NeteasePlaylistPayload> = emptyList(),
    val cursor: String = "0",
    val hasMore: Boolean = false,
    val total: Int = 0,
)

internal data class NeteaseStyleAlbumsPage(
    val albums: List<NeteaseArtistAlbumPayload> = emptyList(),
    val cursor: String = "0",
    val hasMore: Boolean = false,
    val total: Int = 0,
)

internal data class NeteaseStyleArtistsPage(
    val artists: List<NeteaseTopArtistPayload> = emptyList(),
    val cursor: String = "0",
    val hasMore: Boolean = false,
    val total: Int = 0,
)

/** 曲风详情页状态（按 tagId 隔离）。 */
data class NeteaseStyleDetailState(
    val tagId: Long = 0L,
    val tagName: String = "",
    val enName: String = "",
    val coverUrl: String = "",
    val description: String = "",
    val showText: String = "",
    val children: List<NeteaseStyleTag> = emptyList(),
    val activeTab: NeteaseStyleDetailTab = NeteaseStyleDetailTab.Songs,
    val songSort: Int = 0, // 0=按热度 1=按时间
    val loadingHead: Boolean = false,
    val songs: List<LibraryTrack> = emptyList(),
    val songsCursor: String = "0",
    val songsHasMore: Boolean = false,
    val songsLoading: Boolean = false,
    val songsLoadingMore: Boolean = false,
    val songsError: String? = null,
    val playlists: List<DiscoverPlaylist> = emptyList(),
    val playlistsCursor: String = "0",
    val playlistsHasMore: Boolean = false,
    val playlistsLoading: Boolean = false,
    val playlistsLoadingMore: Boolean = false,
    val playlistsError: String? = null,
    val albums: List<NeteaseArtistAlbumItem> = emptyList(),
    val albumsCursor: String = "0",
    val albumsHasMore: Boolean = false,
    val albumsLoading: Boolean = false,
    val albumsLoadingMore: Boolean = false,
    val albumsError: String? = null,
    val artists: List<NeteaseTopArtistItem> = emptyList(),
    val artistsCursor: String = "0",
    val artistsHasMore: Boolean = false,
    val artistsLoading: Boolean = false,
    val artistsLoadingMore: Boolean = false,
    val artistsError: String? = null,
)
