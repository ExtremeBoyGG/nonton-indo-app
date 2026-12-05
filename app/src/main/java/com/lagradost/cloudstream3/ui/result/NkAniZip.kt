package com.lagradost.cloudstream3.ui.result

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.mvvm.logError

/**
 * Nonton Indo: episode thumbnails, titles and synopses from ani.zip.
 *
 * Kitsu has no episode images for many new seasons. ani.zip maps MAL / AniList ids
 * to TheTVDB episode data, which usually does, so it fills what Kitsu left empty.
 */
object NkAniZip {
    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Response(
        @JsonProperty("episodes") val episodes: Map<String, Episode>? = null,
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Episode(
        @JsonProperty("title") val title: Map<String, String?>? = null,
        @JsonProperty("overview") val overview: String? = null,
        @JsonProperty("summary") val summary: String? = null,
        @JsonProperty("image") val image: String? = null,
    ) {
        val name: String?
            get() = title?.let { it["en"] ?: it["x-jat"] }?.takeIf { it.isNotBlank() }
        val description: String?
            get() = (overview ?: summary)?.takeIf { it.isNotBlank() }
    }

    private val cache = java.util.concurrent.ConcurrentHashMap<String, Map<Int, Episode>>()

    /** Episodes by number, or null when ani.zip knows nothing about this show. */
    suspend fun getEpisodes(malId: String?, aniListId: String?): Map<Int, Episode>? {
        val query = when {
            aniListId != null -> "anilist_id=$aniListId"
            malId != null -> "mal_id=$malId"
            else -> return null
        }
        cache[query]?.let { return it }
        return try {
            val episodes = app.get("https://api.ani.zip/mappings?$query", timeout = 15L)
                .parsedSafe<Response>()?.episodes
                ?.mapNotNull { (key, value) -> key.toIntOrNull()?.let { it to value } }
                ?.toMap()
                ?.takeIf { it.isNotEmpty() }
                ?: return null
            cache[query] = episodes
            episodes
        } catch (t: Throwable) {
            logError(t)
            null
        }
    }
}
