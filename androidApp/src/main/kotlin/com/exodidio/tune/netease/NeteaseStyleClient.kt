package com.exodidio.tune.netease

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal object NeteaseStyleClient {
    private suspend fun requestStyleJson(
        path: String,
        payload: JsonObject,
        cookie: String?,
    ): JsonObject {
        val primary = runCatching {
            NeteaseWireTransport.requestJson(path, payload, cookie)
        }
        val firstRoot = primary.getOrNull()
        val firstCode = firstRoot?.stringOrNull("code")?.toIntOrNull()
        if (firstRoot != null && firstCode == 200) {
            return firstRoot
        }
        if (NeteaseWireConfig.mode == NeteaseWireMode.EapiAndroid) {
            val fallback = runCatching {
                NeteaseWireTransport.requestJson(path, payload, cookie, forceWeapi = true)
            }
            val fallbackRoot = fallback.getOrNull()
            if (fallbackRoot != null && fallbackRoot.stringOrNull("code")?.toIntOrNull() == 200) {
                return fallbackRoot
            }
            fallback.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            if (fallbackRoot != null) return fallbackRoot
        }
        primary.exceptionOrNull()?.let { throw it }
        return firstRoot ?: error("曲风接口返回为空")
    }

    /** 完整三级曲风树（无需登录）。 */
    suspend fun fetchStyleList(cookie: String?): Result<List<NeteaseStyleTag>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = requestStyleJson("/api/tag/list/get", buildJsonObject {}, cookie)
                NeteaseClient.ensureSessionOk(root)
                val tags = parseStyleListPayload(root)
                Log.d("NeteaseStyle", "style/list rootCount=${tags.size}")
                tags
            }.onFailure { if (it is CancellationException) throw it }
        }

    /** 我的曲风偏好（需登录，包含百分比 ratio 与偏好曲风子树）。 */
    suspend fun fetchStylePreference(cookie: String?): Result<NeteaseStylePreferencePayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (cookie.isNullOrBlank()) return@runCatching NeteaseStylePreferencePayload()
                val root = requestStyleJson("/api/tag/my/preference/get", buildJsonObject {}, cookie)
                NeteaseClient.ensureSessionOk(root)
                val payload = parseStylePreferencePayload(root)
                Log.d("NeteaseStyle", "style/preference prefs=${payload.preferences.size} tags=${payload.tags.size}")
                payload
            }.onFailure { if (it is CancellationException) throw it }
        }

    /** 曲风详情头部。 */
    suspend fun fetchStyleHead(tagId: Long, cookie: String?): Result<NeteaseStyleHeadPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = requestStyleJson(
                    "/api/style-tag/home/head",
                    buildJsonObject { put("tagId", tagId) },
                    cookie,
                )
                NeteaseClient.ensureSessionOk(root)
                val data = root["data"]?.jsonObjectOrNull() ?: JsonObject(emptyMap())
                val styleObj = data["styleInfo"]?.jsonObjectOrNull()
                    ?: data["tag"]?.jsonObjectOrNull()
                    ?: data
                val desc = styleObj.string("desc")
                    .ifBlank { styleObj.string("styleDesc") }
                    .ifBlank { data.string("desc") }
                    .ifBlank { data.string("professionalReviews") }
                    .ifBlank {
                        data["professionalReviews"]?.jsonArrayOrNull().orEmpty()
                            .mapNotNull { it.jsonObjectOrNull()?.string("text")?.takeIf(String::isNotBlank) }
                            .joinToString("\n")
                    }
                val children = (data["childrenTags"]?.jsonArrayOrNull()
                    ?: styleObj["childrenTags"]?.jsonArrayOrNull())
                    .orEmpty()
                    .mapNotNull(::parseStyleTag)
                NeteaseStyleHeadPayload(
                    tagId = tagId,
                    tagName = styleObj.string("tagName").ifBlank { styleObj.string("name") },
                    enName = styleObj.string("enName"),
                    picUrl = tuneNeteaseCoverUrl(
                        styleObj.string("picUrl").ifBlank { styleObj.string("cover") },
                        600,
                    ),
                    description = desc,
                    showText = styleObj.string("showText").ifBlank { data.string("showText") },
                    children = children,
                )
            }.onFailure { if (it is CancellationException) throw it }
        }

    /** 曲风-歌曲（cursor 分页，sort: 0=热度 1=时间）。 */
    suspend fun fetchStyleSongs(
        tagId: Long,
        cursor: String = "0",
        size: Int = 30,
        sort: Int = 0,
        cookie: String?,
    ): Result<NeteaseStyleSongsPage> = withContext(Dispatchers.IO) {
        runCatching {
            val root = requestStyleJson(
                "/api/style-tag/home/song",
                buildJsonObject {
                    put("tagId", tagId)
                    putCursor(cursor)
                    put("size", size)
                    put("sort", sort)
                },
                cookie,
            )
            NeteaseClient.ensureSessionOk(root)
            val data = root["data"]?.jsonObjectOrNull() ?: JsonObject(emptyMap())
            val entries = data["songs"]?.jsonArrayOrNull().orEmpty().mapNotNull { element ->
                element.jsonObjectOrNull()?.let { parseNeteaseTrack(it, "") }
            }.distinctBy { it.songId }
            val page = parseStylePage(data["page"]?.jsonObjectOrNull(), entries.size, size)
            NeteaseStyleSongsPage(
                entries = entries,
                cursor = page.cursor,
                hasMore = page.more && entries.isNotEmpty(),
                total = page.total,
            )
        }.onFailure { if (it is CancellationException) throw it }
    }

    /** 曲风-歌单（cursor 分页）。 */
    suspend fun fetchStylePlaylists(
        tagId: Long,
        cursor: String = "0",
        size: Int = 20,
        cookie: String?,
    ): Result<NeteaseStylePlaylistsPage> = withContext(Dispatchers.IO) {
        runCatching {
            val root = requestStyleJson(
                "/api/style-tag/home/playlist",
                buildJsonObject {
                    put("tagId", tagId)
                    putCursor(cursor)
                    put("size", size)
                    put("sort", 0)
                },
                cookie,
            )
            NeteaseClient.ensureSessionOk(root)
            val data = root["data"]?.jsonObjectOrNull() ?: JsonObject(emptyMap())
            val rawList = data["playlist"]?.jsonArrayOrNull()
                ?: data["playlists"]?.jsonArrayOrNull()
                ?: JsonArray(emptyList())
            val playlists = rawList.mapNotNull { element ->
                val obj = element.jsonObjectOrNull() ?: return@mapNotNull null
                val id = obj.string("id").ifBlank { return@mapNotNull null }
                val name = obj.string("name").ifBlank { return@mapNotNull null }
                val creator = obj.string("userName")
                    .ifBlank { obj["creator"]?.jsonObjectOrNull()?.string("nickname").orEmpty() }
                val cover = obj.string("cover")
                    .ifBlank { obj.string("coverImgUrl") }
                    .ifBlank { obj.string("picUrl") }
                NeteasePlaylistPayload(
                    id = id,
                    name = name,
                    coverUrl = tuneNeteaseCoverUrl(cover, 600),
                    entries = emptyList(),
                    description = obj.string("description").ifBlank { creator },
                    remoteTrackCount = obj.stringOrNull("songCount")?.toIntOrNull()
                        ?: obj.stringOrNull("trackCount")?.toIntOrNull()
                        ?: 0,
                )
            }
            val page = parseStylePage(data["page"]?.jsonObjectOrNull(), playlists.size, size)
            NeteaseStylePlaylistsPage(
                playlists = playlists,
                cursor = page.cursor,
                hasMore = page.more && playlists.isNotEmpty(),
                total = page.total,
            )
        }.onFailure { if (it is CancellationException) throw it }
    }

    /** 曲风-专辑（cursor 分页）。 */
    suspend fun fetchStyleAlbums(
        tagId: Long,
        cursor: String = "0",
        size: Int = 20,
        sort: Int = 0,
        cookie: String?,
    ): Result<NeteaseStyleAlbumsPage> = withContext(Dispatchers.IO) {
        runCatching {
            val root = requestStyleJson(
                "/api/style-tag/home/album",
                buildJsonObject {
                    put("tagId", tagId)
                    putCursor(cursor)
                    put("size", size)
                    put("sort", sort)
                },
                cookie,
            )
            NeteaseClient.ensureSessionOk(root)
            val data = root["data"]?.jsonObjectOrNull() ?: JsonObject(emptyMap())
            val albums = data["albums"]?.jsonArrayOrNull().orEmpty().mapNotNull { element ->
                val obj = element.jsonObjectOrNull() ?: return@mapNotNull null
                val id = obj.string("id").ifBlank { return@mapNotNull null }
                val name = obj.string("name").ifBlank { return@mapNotNull null }
                val artistName = (obj["artists"] as? JsonArray).orEmpty()
                    .mapNotNull { it.jsonObjectOrNull()?.string("name")?.takeIf(String::isNotBlank) }
                    .joinToString(" / ")
                    .ifBlank { obj["artist"]?.jsonObjectOrNull()?.string("name").orEmpty() }
                    .ifBlank { obj.string("artistName") }
                NeteaseArtistAlbumPayload(
                    id = id,
                    name = name,
                    artistName = artistName,
                    coverUrl = tuneNeteaseCoverUrl(
                        obj.string("picUrl").ifBlank { obj.string("blurPicUrl") },
                        600,
                    ),
                    trackCount = obj.stringOrNull("size")?.toIntOrNull() ?: 0,
                    publishTimeMs = obj.stringOrNull("publishTime")?.toLongOrNull() ?: 0L,
                )
            }
            val page = parseStylePage(data["page"]?.jsonObjectOrNull(), albums.size, size)
            NeteaseStyleAlbumsPage(
                albums = albums,
                cursor = page.cursor,
                hasMore = page.more && albums.isNotEmpty(),
                total = page.total,
            )
        }.onFailure { if (it is CancellationException) throw it }
    }

    /** 曲风-歌手（cursor 分页）。 */
    suspend fun fetchStyleArtists(
        tagId: Long,
        cursor: String = "0",
        size: Int = 30,
        cookie: String?,
    ): Result<NeteaseStyleArtistsPage> = withContext(Dispatchers.IO) {
        runCatching {
            val root = requestStyleJson(
                "/api/style-tag/home/artist",
                buildJsonObject {
                    put("tagId", tagId)
                    putCursor(cursor)
                    put("size", size)
                    put("sort", 0)
                },
                cookie,
            )
            NeteaseClient.ensureSessionOk(root)
            val data = root["data"]?.jsonObjectOrNull() ?: JsonObject(emptyMap())
            val artists = data["artists"]?.jsonArrayOrNull().orEmpty().mapNotNull { element ->
                val obj = element.jsonObjectOrNull() ?: return@mapNotNull null
                val id = obj.string("id").ifBlank { return@mapNotNull null }
                val name = obj.string("name").ifBlank { return@mapNotNull null }
                NeteaseTopArtistPayload(
                    id = id,
                    name = name,
                    coverUrl = tuneNeteaseCoverUrl(
                        obj.string("picUrl").ifBlank { obj.string("img1v1Url") },
                        300,
                    ),
                    musicSize = obj.stringOrNull("musicSize")?.toIntOrNull() ?: 0,
                    albumSize = obj.stringOrNull("albumSize")?.toIntOrNull() ?: 0,
                )
            }
            val page = parseStylePage(data["page"]?.jsonObjectOrNull(), artists.size, size)
            NeteaseStyleArtistsPage(
                artists = artists,
                cursor = page.cursor,
                hasMore = page.more && artists.isNotEmpty(),
                total = page.total,
            )
        }.onFailure { if (it is CancellationException) throw it }
    }

    internal fun parseStyleListPayload(root: JsonObject): List<NeteaseStyleTag> =
        root["data"]?.jsonArrayOrNull().orEmpty().mapNotNull(::parseStyleTag)

    internal fun parseStylePreferencePayload(root: JsonObject): NeteaseStylePreferencePayload {
        val data = root["data"]?.jsonObjectOrNull() ?: return NeteaseStylePreferencePayload()
        val preferences = data["tagPreferenceVos"]?.jsonArrayOrNull().orEmpty().mapNotNull { element ->
            val obj = element.jsonObjectOrNull() ?: return@mapNotNull null
            val tagId = obj.stringOrNull("tagId")?.toLongOrNull() ?: return@mapNotNull null
            val tagName = obj.string("tagName").ifBlank { obj.string("name") }
            if (tagName.isBlank()) return@mapNotNull null
            val ratio = parseStyleRatio(obj.stringOrNull("ratio") ?: obj.stringOrNull("percent"))
            NeteaseStylePreferenceItem(
                tagId = tagId,
                tagName = tagName,
                enName = obj.string("enName"),
                ratio = ratio,
                picUrl = tuneNeteaseCoverUrl(obj.string("picUrl"), 600),
            )
        }
        val tags = data["tags"]?.jsonArrayOrNull().orEmpty().mapNotNull(::parseStyleTag)
        return NeteaseStylePreferencePayload(preferences = preferences, tags = tags)
    }

    internal fun parseStyleRatio(raw: String?): Int {
        val cleaned = raw?.trim()?.removeSuffix("%")?.trim().orEmpty()
        val ratioRaw = cleaned.toDoubleOrNull() ?: return 0
        if (ratioRaw <= 0.0) return 0
        // 小数形式（如 0.55）按百分比放大；整数 1 保持为 1% 而非误乘成 100%。
        return if (ratioRaw < 1.0) {
            (ratioRaw * 100.0).toInt().coerceAtLeast(1)
        } else {
            ratioRaw.toInt().coerceAtMost(100)
        }
    }

    private fun parseStyleTag(element: kotlinx.serialization.json.JsonElement): NeteaseStyleTag? {
        val obj = element.jsonObjectOrNull() ?: return null
        val tagId = obj.stringOrNull("tagId")?.toLongOrNull() ?: return null
        val tagName = obj.string("tagName").ifBlank { obj.string("name") }
        if (tagName.isBlank()) return null
        val ratio = parseStyleRatio(obj.stringOrNull("ratio") ?: obj.stringOrNull("percent"))
        val children = obj["childrenTags"]?.jsonArrayOrNull().orEmpty().mapNotNull(::parseStyleTag)
        return NeteaseStyleTag(
            tagId = tagId,
            tagName = tagName,
            enName = obj.string("enName"),
            level = obj.stringOrNull("level")?.toIntOrNull() ?: 1,
            picUrl = tuneNeteaseCoverUrl(obj.string("picUrl"), 600),
            showText = obj.string("showText"),
            colorDeep = obj.string("colorDeep"),
            colorShallow = obj.string("colorShallow"),
            ratio = ratio,
            children = children,
        )
    }

    private data class StylePageMeta(
        val cursor: String,
        val more: Boolean,
        val total: Int,
    )

    private fun parseStylePage(pageObj: JsonObject?, count: Int, requestedSize: Int): StylePageMeta {
        val cursor = pageObj?.string("cursor").orEmpty().ifBlank { "0" }
        val more = pageObj?.stringOrNull("more")?.toBooleanStrictOrNull()
            ?: (requestedSize > 0 && count >= requestedSize)
        val total = pageObj?.stringOrNull("total")?.toIntOrNull() ?: count
        return StylePageMeta(cursor = cursor, more = more, total = total)
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.putCursor(cursor: String) {
        val numeric = cursor.toLongOrNull()
        if (numeric != null) put("cursor", numeric) else put("cursor", JsonPrimitive(cursor))
    }
}
