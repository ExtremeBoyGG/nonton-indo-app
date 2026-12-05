package com.lagradost.cloudstream3.ui.history

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKeys
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKeys
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.isMovieType
import com.lagradost.cloudstream3.ui.player.ExtractorUri
import com.lagradost.cloudstream3.ui.player.NEXT_WATCH_EPISODE_PERCENTAGE
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import com.lagradost.cloudstream3.utils.DOWNLOAD_HEADER_CACHE
import com.lagradost.cloudstream3.utils.DOWNLOAD_HEADER_CACHE_BACKUP
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.DataStoreHelper.PosDur
import com.lagradost.cloudstream3.utils.downloader.DownloadObjects
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Nonton Indo: a watch history that is never pruned.
 *
 * "Continue watching" (RESULT_RESUME_WATCHING) forgets a title once its last episode is done,
 * so finished shows used to vanish. Every time the player saves a position we also write one
 * row per title here, together with a copy of its name/url/poster, so the row survives even
 * after the download header cache is cleaned up.
 */
object NkWatchHistory {
    private const val FOLDER = "nk_watch_history"

    // different prefix than FOLDER on purpose, getKeys() matches by prefix
    private const val IMPORTED_FLAG = "nk_history_imported"

    /** Plays shorter than this are not worth a history row */
    private const val MIN_WATCHED_MS = 30_000L

    private val folder get() = "${DataStoreHelper.currentAccount}/$FOLDER"

    @Serializable
    data class Entry(
        @JsonProperty("parentId") @SerialName("parentId") val parentId: Int,
        @JsonProperty("episodeId") @SerialName("episodeId") val episodeId: Int? = null,
        @JsonProperty("episode") @SerialName("episode") val episode: Int? = null,
        @JsonProperty("season") @SerialName("season") val season: Int? = null,
        @JsonProperty("updateTime") @SerialName("updateTime") val updateTime: Long = 0L,
        @JsonProperty("isFromDownload") @SerialName("isFromDownload") val isFromDownload: Boolean = false,
        @JsonProperty("name") @SerialName("name") val name: String? = null,
        @JsonProperty("url") @SerialName("url") val url: String? = null,
        @JsonProperty("apiName") @SerialName("apiName") val apiName: String? = null,
        @JsonProperty("poster") @SerialName("poster") val poster: String? = null,
        @JsonProperty("type") @SerialName("type") val type: TvType? = null,
    )

    /** One history row, resolved against the resume / position stores */
    data class Item(
        val entry: Entry,
        val name: String,
        val url: String,
        val apiName: String,
        /** The episode the row points at (the queued next one when the last one was finished) */
        val episodeId: Int?,
        val episode: Int?,
        val season: Int?,
        val pos: PosDur?,
        val inResume: Boolean,
        val upNext: Boolean,
        val finished: Boolean,
        val fromDownload: Boolean,
    ) {
        val isMovie: Boolean get() = entry.type?.isMovieType() == true
        val progressPercent: Int
            get() = when {
                finished -> 100
                upNext -> 0
                else -> pos?.takeIf { it.duration > 0 }
                    ?.let { (it.position * 100 / it.duration).toInt().coerceIn(0, 100) } ?: 0
            }
        val minutesLeft: Int?
            get() = pos?.takeIf { it.duration > 0 && !finished && !upNext }
                ?.let { ((it.duration - it.position) / 60_000L).toInt().coerceAtLeast(1) }
    }

    private fun header(parentId: Int): DownloadObjects.DownloadHeaderCached? =
        getKey<DownloadObjects.DownloadHeaderCached>(DOWNLOAD_HEADER_CACHE, parentId.toString())
            ?: getKey<DownloadObjects.DownloadHeaderCached>(
                DOWNLOAD_HEADER_CACHE_BACKUP,
                parentId.toString()
            )

    fun get(parentId: Int): Entry? = getKey<Entry>(folder, parentId.toString())

    fun put(entry: Entry) = setKey(folder, entry.parentId.toString(), entry)

    fun remove(parentId: Int) = removeKey(folder, parentId.toString())

    fun clear() {
        removeKeys(folder)
    }

    fun getAll(): List<Entry> =
        getKeys("$folder/")?.mapNotNull { getKey<Entry>(it) }
            ?.sortedByDescending { it.updateTime } ?: emptyList()

    /**
     * Called by DataStoreHelper.setViewPosAndResume with the episode that is playing.
     */
    fun record(meta: Any?, position: Long) {
        if (position < MIN_WATCHED_MS) return
        try {
            val parentId: Int
            val episodeId: Int?
            val episode: Int?
            val season: Int?
            val fromDownload: Boolean
            val fallbackName: String?
            val fallbackApi: String?
            val fallbackType: TvType?
            when (meta) {
                is ResultEpisode -> {
                    parentId = meta.parentId
                    episodeId = meta.id
                    episode = meta.episode
                    season = meta.season
                    fromDownload = false
                    fallbackName = meta.headerName
                    fallbackApi = meta.apiName
                    fallbackType = meta.tvType
                }

                is ExtractorUri -> {
                    parentId = meta.parentId ?: return
                    episodeId = meta.id
                    episode = meta.episode
                    season = meta.season
                    fromDownload = true
                    fallbackName = meta.headerName
                    fallbackApi = null
                    fallbackType = meta.tvType
                }

                else -> return
            }
            val header = header(parentId)
            val old = get(parentId)
            put(
                Entry(
                    parentId = parentId,
                    episodeId = episodeId,
                    episode = episode,
                    season = season,
                    updateTime = System.currentTimeMillis(),
                    isFromDownload = fromDownload,
                    name = header?.name ?: old?.name ?: fallbackName,
                    url = header?.url ?: old?.url,
                    apiName = header?.apiName ?: old?.apiName ?: fallbackApi,
                    poster = header?.poster ?: old?.poster,
                    type = header?.type ?: old?.type ?: fallbackType,
                )
            )
        } catch (t: Throwable) {
            // history is a nice-to-have, never break the player over it
            com.lagradost.cloudstream3.mvvm.logError(t)
        }
    }

    /** First run per profile: everything that is in "continue watching" becomes history */
    fun importOnce() {
        val flag = "${DataStoreHelper.currentAccount}/$IMPORTED_FLAG"
        if (getKey<Boolean>(flag) == true) return
        DataStoreHelper.getAllResumeStateIds()?.forEach { id ->
            if (get(id) != null) return@forEach
            val resume = DataStoreHelper.getLastWatched(id) ?: return@forEach
            val header = header(id) ?: return@forEach
            put(
                Entry(
                    parentId = id,
                    episodeId = resume.episodeId,
                    episode = resume.episode,
                    season = resume.season,
                    updateTime = resume.updateTime,
                    isFromDownload = resume.isFromDownload,
                    name = header.name,
                    url = header.url,
                    apiName = header.apiName,
                    poster = header.poster,
                    type = header.type,
                )
            )
        }
        setKey(flag, true)
    }

    /** Blocking, call from a background thread */
    fun loadItems(): List<Item> {
        importOnce()
        return getAll().mapNotNull { e ->
            val header = if (e.name == null || e.url == null || e.apiName == null) {
                header(e.parentId)
            } else null
            val name = e.name ?: header?.name ?: return@mapNotNull null
            val url = e.url ?: header?.url ?: return@mapNotNull null
            val apiName = e.apiName ?: header?.apiName ?: return@mapNotNull null

            val resume = DataStoreHelper.getLastWatched(e.parentId)
            val lastPos = DataStoreHelper.getViewPos(e.episodeId)
            val lastPercent = lastPos?.takeIf { it.duration > 0 }
                ?.let { it.position * 100 / it.duration } ?: 0L

            val showId = resume?.episodeId ?: e.episodeId
            val pos = if (showId == e.episodeId) lastPos else DataStoreHelper.getViewPos(showId)
            val upNext = resume != null && resume.episodeId != null &&
                    resume.episodeId != e.episodeId && (pos == null || pos.position < MIN_WATCHED_MS)
            // gone from "continue watching" after the end was reached = done
            val finished = resume == null && lastPercent >= NEXT_WATCH_EPISODE_PERCENTAGE

            Item(
                entry = e,
                name = name,
                url = url,
                apiName = apiName,
                episodeId = showId,
                episode = if (resume != null) resume.episode else e.episode,
                season = if (resume != null) resume.season else e.season,
                pos = pos,
                inResume = resume != null,
                upNext = upNext,
                finished = finished,
                fromDownload = resume?.isFromDownload ?: e.isFromDownload,
            )
        }
    }
}
