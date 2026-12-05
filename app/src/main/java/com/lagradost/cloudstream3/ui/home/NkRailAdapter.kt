package com.lagradost.cloudstream3.ui.home

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.lagradost.cloudstream3.AnimeSearchResponse
import com.lagradost.cloudstream3.MovieSearchResponse
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvSeriesSearchResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.databinding.NkRailRankedBinding
import com.lagradost.cloudstream3.databinding.NkRailSpotlightBinding
import com.lagradost.cloudstream3.databinding.NkRailWideBinding
import com.lagradost.cloudstream3.isMovieType
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_LOAD
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_SHOW_METADATA
import com.lagradost.cloudstream3.ui.search.SearchClickCallback
import com.lagradost.cloudstream3.utils.ImageLoader.loadImage

/**
 * Nonton Indo: the extra home rail styles, so the page is not posters all the way down.
 *  - [SPOTLIGHT]: small poster + info panel with a "Tonton" pill
 *  - [RANKED]: numbered rows, three per column (for popular / top lists)
 *  - [WIDE]: landscape artwork with the title on top
 */
class NkRailAdapter(
    val style: Int,
    var clickCallback: (SearchClickCallback) -> Unit,
) : RecyclerView.Adapter<NkRailAdapter.Holder>() {
    companion object {
        const val SPOTLIGHT = 1
        const val RANKED = 2
        const val WIDE = 3

        /** A chart reads best short; "Semua" opens the full list */
        const val RANKED_MAX = 12

        /** "Anime · 2023 · 28 eps" */
        fun metaText(context: Context, card: SearchResponse): String {
            val parts = mutableListOf<String>()
            card.type?.let { type ->
                parts += when {
                    type == TvType.Anime || type == TvType.OVA -> "Anime"
                    type.isMovieType() -> context.getString(R.string.nk_movie)
                    type == TvType.TvSeries -> "Series"
                    type == TvType.AsianDrama -> "Drama"
                    else -> type.name
                }
            }
            when (card) {
                is AnimeSearchResponse -> card.year
                is MovieSearchResponse -> card.year
                is TvSeriesSearchResponse -> card.year
                else -> null
            }?.let { parts += it.toString() }
            val episodes = when (card) {
                is AnimeSearchResponse -> card.episodes.values.maxOrNull()
                is TvSeriesSearchResponse -> card.episodes
                else -> null
            }
            episodes?.takeIf { it > 0 }?.let { parts += "$it eps" }
            return parts.joinToString(" · ")
        }
    }

    class Holder(val binding: ViewBinding) : RecyclerView.ViewHolder(binding.root)

    private var items: List<SearchResponse> = emptyList()

    @SuppressLint("NotifyDataSetChanged")
    fun submit(list: List<SearchResponse>) {
        val next = if (style == RANKED) list.take(RANKED_MAX) else list.toList()
        if (next == items) return
        items = next
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val inflater = LayoutInflater.from(parent.context)
        return Holder(
            when (style) {
                SPOTLIGHT -> NkRailSpotlightBinding.inflate(inflater, parent, false)
                RANKED -> NkRailRankedBinding.inflate(inflater, parent, false).also {
                    val width = parent.width.takeIf { w -> w > 0 }
                        ?: parent.resources.displayMetrics.widthPixels
                    it.root.layoutParams.width = (width * 0.84f).toInt()
                }

                else -> NkRailWideBinding.inflate(inflater, parent, false)
            }
        )
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val card = items[position]
        val ctx = holder.itemView.context
        val meta = metaText(ctx, card)
        when (val b = holder.binding) {
            is NkRailSpotlightBinding -> {
                b.nkSpotPoster.loadImage(card.posterUrl, card.posterHeaders)
                b.nkSpotTitle.text = card.name
                b.nkSpotMeta.text = meta
                b.nkSpotMeta.isVisible = meta.isNotEmpty()
            }

            is NkRailRankedBinding -> {
                b.nkRankPoster.loadImage(card.posterUrl, card.posterHeaders)
                b.nkRankNum.text = (position + 1).toString()
                b.nkRankNum.setTextColor(
                    ContextCompat.getColor(
                        ctx,
                        if (position < 3) R.color.nk_accent else R.color.nk_text_2
                    )
                )
                b.nkRankTitle.text = card.name
                b.nkRankMeta.text = meta
                b.nkRankMeta.isVisible = meta.isNotEmpty()
            }

            is NkRailWideBinding -> {
                b.nkWideImage.loadImage(card.posterUrl, card.posterHeaders)
                b.nkWideTitle.text = card.name
                b.nkWideMeta.text = meta
                b.nkWideMeta.isVisible = meta.isNotEmpty()
            }
        }
        holder.itemView.setOnClickListener { v ->
            clickCallback(SearchClickCallback(SEARCH_ACTION_LOAD, v, position, card))
        }
        holder.itemView.setOnLongClickListener { v ->
            clickCallback(SearchClickCallback(SEARCH_ACTION_SHOW_METADATA, v, position, card))
            true
        }
    }
}
