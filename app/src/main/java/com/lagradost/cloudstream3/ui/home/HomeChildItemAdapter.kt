package com.lagradost.cloudstream3.ui.home

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.preference.PreferenceManager
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.viewbinding.ViewBinding
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.databinding.HomeRemoveGridBinding
import com.lagradost.cloudstream3.databinding.HomeRemoveGridExpandedBinding
import com.lagradost.cloudstream3.databinding.HomeResultGridBinding
import com.lagradost.cloudstream3.databinding.HomeResultGridExpandedBinding
import com.lagradost.cloudstream3.ui.BaseAdapter
import com.lagradost.cloudstream3.ui.BaseDiffCallback
import com.lagradost.cloudstream3.ui.WatchType
import com.lagradost.cloudstream3.ui.ViewHolderState
import com.lagradost.cloudstream3.ui.newSharedPool
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_LOAD
import com.lagradost.cloudstream3.ui.search.SearchClickCallback
import com.lagradost.cloudstream3.ui.search.SearchResultBuilder
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.utils.UIHelper.isBottomLayout
import com.lagradost.cloudstream3.utils.UIHelper.toPx
import com.lagradost.cloudstream3.databinding.NkContinueCardBinding
import com.lagradost.cloudstream3.isMovieType
import com.lagradost.cloudstream3.ui.history.NkHistoryFragment
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_PLAY_FILE
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_SHOW_METADATA
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.DataStoreHelper.fixVisual
import com.lagradost.cloudstream3.utils.ImageLoader.loadImage

/** Nonton Indo: custom content view type for the landscape continue-watching card */
private const val NK_CONTINUE_TYPE = 7

class HomeScrollViewHolderState(view: ViewBinding) : ViewHolderState<Boolean>(view) {
    // very shitty that we cant store the state when the view clears,
    // but this is because the focus clears before the view is removed
    // so we have to manually store it
    var wasFocused: Boolean = false
    override fun save(): Boolean = wasFocused
    override fun restore(state: Boolean) {
        if (state) {
            wasFocused = false
            // only refocus if tv
            if (isLayout(TV)) {
                itemView.requestFocus()
            }
        }
    }
}

class ResumeItemAdapter(
    nextFocusUp: Int? = null,
    nextFocusDown: Int? = null,
    clickCallback: (SearchClickCallback) -> Unit,
    private val removeCallback: (View) -> Unit,
) : HomeChildItemAdapter(
    id = "resumeAdapter".hashCode(),
    nextFocusUp = nextFocusUp,
    nextFocusDown = nextFocusDown,
    clickCallback = clickCallback
) {
    // As there is no popup on TV we instead use the footer to clear
    override val footers = if (isLayout(TV or EMULATOR)) 1 else 0

    // Nonton Indo: on phones "continue watching" is a row of landscape cards with
    // the episode, a progress bar, minutes left and when it was last watched
    private val nkCards = !isLayout(TV or EMULATOR)

    override fun customContentViewType(item: SearchResponse): Int =
        if (nkCards) NK_CONTINUE_TYPE else 0

    override fun onCreateCustomContent(
        parent: ViewGroup,
        viewType: Int
    ): ViewHolderState<Boolean> = if (viewType == NK_CONTINUE_TYPE) {
        HomeScrollViewHolderState(
            NkContinueCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    } else onCreateContent(parent)

    override fun onBindContent(
        holder: ViewHolderState<Boolean>,
        item: SearchResponse,
        position: Int
    ) {
        val card = holder.view as? NkContinueCardBinding
            ?: return super.onBindContent(holder, item, position)
        val ctx = card.root.context
        val resume = item as? DataStoreHelper.ResumeWatchingResult
        val isMovie = item.type?.isMovieType() == true

        card.imageView.loadImage(item.posterUrl, item.posterHeaders)
        card.nkContinueTitle.text = item.name

        val episodeText = if (isMovie) "" else listOfNotNull(
            resume?.season?.takeIf { it > 0 }?.let { "S$it" },
            resume?.episode?.let { "E$it" }
        ).joinToString(" · ")
        card.nkContinueBadge.text = episodeText
        card.nkContinueBadge.isVisible = episodeText.isNotEmpty()

        // How far the episode was watched: red ring around the play button + bar at the bottom.
        // Any started episode shows at least a sliver, so a few minutes in is not "0%".
        val pos = resume?.watchPos?.fixVisual()?.takeIf { it.duration > 0 && it.position > 0 }
        val percent = pos?.let { (it.position * 100 / it.duration).toInt().coerceIn(2, 100) } ?: 0
        card.nkContinueProgress.isVisible = percent > 0
        card.nkContinueProgress.progress = percent
        card.nkContinueRing.setProgressCompat(percent, false)

        val left = when {
            pos != null -> ctx.getString(
                R.string.nk_min_left,
                ((pos.duration - pos.position) / 60_000L).toInt().coerceAtLeast(1)
            )

            !isMovie -> ctx.getString(R.string.nk_up_next)
            else -> null
        }
        card.nkContinueLeft.text = left
        card.nkContinueLeft.isVisible = left != null

        val ago = DataStoreHelper.getLastWatched(resume?.parentId)?.updateTime
            ?.let { NkHistoryFragment.relativeTime(ctx, it) }
        val source = item.apiName.takeIf { it.isNotBlank() }
        card.nkContinueMeta.text = listOfNotNull(source, ago).joinToString(" · ")

        card.root.apply {
            tag = position
            nextFocusUp?.let { nextFocusUpId = it }
            nextFocusDown?.let { nextFocusDownId = it }
            setOnClickListener { v ->
                clickCallback(SearchClickCallback(SEARCH_ACTION_PLAY_FILE, v, position, item))
            }
            setOnLongClickListener { v ->
                clickCallback(SearchClickCallback(SEARCH_ACTION_SHOW_METADATA, v, position, item))
                true
            }
        }
    }

    override fun onCreateFooter(parent: ViewGroup): ViewHolderState<Boolean> {
        val expanded = parent.context.isBottomLayout()
        val inflater = LayoutInflater.from(parent.context)
        val binding = if (expanded) HomeRemoveGridExpandedBinding.inflate(
            inflater,
            parent,
            false
        ) else HomeRemoveGridBinding.inflate(inflater, parent, false)
        return HomeScrollViewHolderState(binding)
    }

    override fun onClearView(holder: ViewHolderState<Boolean>) {
        // Clear the image, idk if this saves ram or not, but I guess?
        clearImage(holder.view.root.findViewById(R.id.imageView))
    }

    override fun onBindFooter(holder: ViewHolderState<Boolean>) {
        this.applyBinding(holder, false)
        when (val binding = holder.view) {
            is HomeRemoveGridBinding -> {
                updateLayoutParms(binding.backgroundCard, setWidth, setHeight)
            }

            is HomeRemoveGridExpandedBinding -> {
                updateLayoutParms(binding.backgroundCard, setWidth, setHeight)
            }
        }
        holder.itemView.apply {
            if (isLayout(TV)) {
                isFocusableInTouchMode = true
                isFocusable = true
            }
            nextFocusUp?.let {
                nextFocusUpId = it
            }
            nextFocusDown?.let {
                nextFocusDownId = it
            }

            setOnClickListener { v ->
                removeCallback.invoke(v ?: return@setOnClickListener)
            }
        }
    }
}

/** Remember to set `updatePosterSize` to cache the poster size,
 * otherwise the width and height is unset */
open class HomeChildItemAdapter(
    id: Int,
    var nextFocusUp: Int? = null,
    var nextFocusDown: Int? = null,
    var clickCallback: (SearchClickCallback) -> Unit,
) :
    BaseAdapter<SearchResponse, Boolean>(
        id, diffCallback = BaseDiffCallback(
            itemSame = { a, b ->
                a.url == b.url && a.name == b.name
            },
            contentSame = { a, b ->
                a == b
            })
    ) {
    var hasNext: Boolean = false

    /** Nonton Indo: show big rank numbers (only for lists the source calls popular/top) */
    var ranked: Boolean = false

    /** Nonton Indo: tag bookmarked posters with their status ("Ditonton", "Rencana", ...) - Daftarku on phones */
    var showWatchStatus: Boolean = false

    var isHorizontal: Boolean = false
        set(value) {
            field = value
            updateCachedPosterSize()
        }

    private fun updateCachedPosterSize() {
        setWidth = if (!isHorizontal) {
            minPosterSize
        } else {
            maxPosterSize
        }
        setHeight = if (!isHorizontal) {
            maxPosterSize
        } else {
            minPosterSize
        }
    }

    init {
        updateCachedPosterSize()
    }

    protected var setWidth = 0
    protected var setHeight = 0

    override fun onCreateContent(parent: ViewGroup): ViewHolderState<Boolean> {
        val expanded = parent.context.isBottomLayout()
        val inflater = LayoutInflater.from(parent.context)
        val binding = if (expanded) HomeResultGridExpandedBinding.inflate(
            inflater,
            parent,
            false
        ) else HomeResultGridBinding.inflate(inflater, parent, false)
        return HomeScrollViewHolderState(binding)
    }

    companion object {
        // The vast majority of the lag comes from creating the view
        // This simply shares the views between all HomeChildItemAdapter
        val sharedPool =
            newSharedPool { setMaxRecycledViews(CONTENT, 20) }

        var minPosterSize: Int = 0
        var maxPosterSize: Int = 0

        fun updatePosterSize(context: Context, value: Int? = null) {
            val scale = value ?: PreferenceManager.getDefaultSharedPreferences(context)
                ?.getInt(context.getString(R.string.poster_size_key), 0) ?: 0
            // Scale by +10% per step
            val mul = 1.0f + scale * 0.1f
            minPosterSize = (114.toPx.toFloat() * mul).toInt()
            maxPosterSize = (180.toPx.toFloat() * mul).toInt()
        }

        fun updateLayoutParms(layout: FrameLayout, width: Int, height: Int) {
            val params = layout.layoutParams
            if (params.height == height && params.width == width) return

            params.width = width
            params.height = height

            layout.layoutParams = params
        }
    }

    protected fun applyBinding(holder: ViewHolderState<Boolean>, isFirstItem: Boolean) {
        when (val binding = holder.view) {
            is HomeResultGridBinding -> {
                updateLayoutParms(binding.backgroundCard, setWidth, setHeight)
            }

            is HomeResultGridExpandedBinding -> {
                updateLayoutParms(binding.backgroundCard, setWidth, setHeight)

                if (isFirstItem) { // to fix tv
                    binding.backgroundCard.nextFocusLeftId = R.id.nav_rail_view
                }
            }
        }
    }

    override fun onBindContent(
        holder: ViewHolderState<Boolean>,
        item: SearchResponse,
        position: Int
    ) {
        applyBinding(holder, position == 0)

        SearchResultBuilder.bind(
            clickCallback = { click ->
                // ok, so here we hijack the callback to fix the focus
                when (click.action) {
                    SEARCH_ACTION_LOAD -> (holder as? HomeScrollViewHolderState)?.wasFocused = true
                }
                clickCallback(click)
            },
            item,
            position,
            holder.itemView,
            nextFocusUp,
            nextFocusDown
        )

        holder.itemView.tag = position

        (holder.view as? HomeResultGridExpandedBinding)?.nkRankText?.apply {
            val show = ranked && !isHorizontal && position < NkRankTextView.MAX_RANK
            isVisible = show
            if (show) text = (position + 1).toString()
        }

        (holder.view as? HomeResultGridExpandedBinding)?.nkStatusTag?.apply {
            val status = if (showWatchStatus) {
                (item as? DataStoreHelper.BookmarkedData)?.id?.let {
                    DataStoreHelper.getResultWatchState(it)
                }
            } else null
            val label = when (status) {
                WatchType.WATCHING -> R.string.nk_status_watching
                WatchType.PLANTOWATCH -> R.string.nk_status_plan
                WatchType.ONHOLD -> R.string.nk_status_hold
                WatchType.DROPPED -> R.string.nk_status_dropped
                WatchType.COMPLETED -> R.string.nk_status_completed
                else -> null
            }
            isVisible = label != null
            if (label != null) {
                setText(label)
                // "Ditonton" stands out in the accent color, the others stay dark
                backgroundTintList = if (status == WatchType.WATCHING) {
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.nk_accent))
                } else null
            }
        }
    }
}
