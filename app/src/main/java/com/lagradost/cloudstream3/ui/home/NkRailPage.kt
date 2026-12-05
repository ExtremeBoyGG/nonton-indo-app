package com.lagradost.cloudstream3.ui.home

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.doOnTextChanged
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.lagradost.cloudstream3.AnimeSearchResponse
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvSeriesSearchResponse
import com.lagradost.cloudstream3.databinding.HomeEpisodesExpandedBinding
import com.lagradost.cloudstream3.databinding.NkRailPageCardBinding
import com.lagradost.cloudstream3.databinding.NkRailPageLoadingBinding
import com.lagradost.cloudstream3.databinding.NkRailPageRowBinding
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.ui.history.NkHistoryFragment
import com.lagradost.cloudstream3.ui.history.NkWatchHistory
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_LOAD
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_SHOW_METADATA
import com.lagradost.cloudstream3.ui.search.SearchClickCallback
import com.lagradost.cloudstream3.ui.search.SearchResultBuilder
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.Coroutines.runOnMainThread
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.ImageLoader.loadImage
import com.lagradost.cloudstream3.utils.UIHelper.getSpanCount

/**
 * Nonton Indo: the full-screen "Semua" page of a home rail (phone).
 *  - header with back, rail name and "source · N judul", grid/list toggle
 *  - "Cari di rak ini" and the sort chips Urutan sumber / A–Z / Belum ditonton
 *  - 3-column poster grid with episode badge, watch progress and a Daftarku mark,
 *    or a list that is numbered for ranked (popular / top) rails
 *  - the next page loads at the end of the list, with a shimmer footer meanwhile
 */
object NkRailPage {
    private enum class Sort(@StringRes val label: Int) {
        SOURCE(R.string.nk_sort_source),
        AZ(R.string.nk_sort_az),
        UNWATCHED(R.string.nk_sort_unwatched),
    }

    /** What the local stores know about one title */
    data class TitleState(
        val progress: Int,
        val label: String?,
        val saved: Boolean,
        val watched: Boolean,
    )

    private val HOST = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://[^/]+")

    /** Url without scheme and host, so a domain change of the source still matches */
    fun keyOf(url: String): String = url.replace(HOST, "").trim('/')

    /** Blocking: watch history and bookmarks, keyed by [keyOf] */
    fun loadStates(context: Context): Map<String, TitleState> {
        val map = HashMap<String, TitleState>()
        try {
            NkWatchHistory.loadItems().forEach { item ->
                map[keyOf(item.url)] = TitleState(
                    progress = item.progressPercent,
                    label = NkHistoryFragment.metaText(context, item).ifBlank { null },
                    saved = false,
                    watched = true,
                )
            }
            DataStoreHelper.getAllBookmarkedData().forEach { bookmark ->
                val key = keyOf(bookmark.url)
                map[key] = map[key]?.copy(saved = true)
                    ?: TitleState(progress = 0, label = null, saved = true, watched = false)
            }
        } catch (t: Throwable) {
            logError(t)
        }
        return map
    }

    private fun hideKeyboard(view: View) {
        val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    /**
     * Turns the rail popup into the full-screen page.
     * Returns what to run on a configuration change (column count).
     */
    @SuppressLint("NotifyDataSetChanged")
    fun setup(
        activity: Activity,
        dialog: BottomSheetDialog,
        binding: HomeEpisodesExpandedBinding,
        expand: HomeViewModel.ExpandableHomepageList,
        sourceName: String?,
        expandCallback: (suspend (String) -> HomeViewModel.ExpandableHomepageList?)?,
        clickCallback: (SearchClickCallback) -> Unit,
    ): Runnable {
        val context: Context = activity
        val density = context.resources.displayMetrics.density
        val name = expand.list.name
        val wide = expand.list.isHorizontalImages
        val ranked = NkRankTextView.isRankedList(name)

        // Full screen; no drag-to-close, the list scrolls instead (back closes it)
        dialog.behavior.apply {
            skipCollapsed = true
            isDraggable = false
            state = BottomSheetBehavior.STATE_EXPANDED
        }
        dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.updateLayoutParams<ViewGroup.LayoutParams> {
                height = ViewGroup.LayoutParams.MATCH_PARENT
            }
        dialog.window?.let { window ->
            @Suppress("DEPRECATION")
            window.navigationBarColor = ContextCompat.getColor(context, R.color.nk_ink)
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.homeExpandedHeader) { v, insets ->
            v.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top)
            insets
        }

        binding.homeExpandedSub.isVisible = true
        binding.homeExpandedViewToggle.isVisible = true
        binding.homeExpandedSearchHolder.isVisible = true
        binding.homeExpandedSortScroll.isVisible = true

        // The page itself takes the first focus, so the keyboard stays closed until
        // "Cari di rak ini" is tapped (and clearFocus() does not jump back into it)
        binding.homeExpandedRoot.isFocusable = true
        binding.homeExpandedRoot.isFocusableInTouchMode = true

        var all: List<SearchResponse> = expand.list.list
        var hasNext = expand.hasNext
        var loading = false
        // pages fetched in a row without the user scrolling (a filter can hide most titles)
        var autoLoads = 0
        var query = ""
        var sort = Sort.SOURCE
        var states: Map<String, TitleState> = emptyMap()

        val recycler = binding.homeExpandedRecycler
        val adapter = NkRailPageAdapter(wide, clickCallback)
        adapter.listMode = ranked
        val columns = { context.getSpanCount(wide) }
        val layoutManager = GridLayoutManager(context, if (adapter.listMode) 1 else columns())
        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int =
                if (adapter.isLoadingRow(position)) layoutManager.spanCount else 1
        }
        recycler.layoutManager = layoutManager
        recycler.itemAnimator = null
        recycler.adapter = adapter

        fun updateSub() {
            val count = if (hasNext) "${all.size}+" else all.size.toString()
            binding.homeExpandedSub.text = listOfNotNull(
                sourceName?.takeIf { it.isNotBlank() && it != name },
                context.getString(R.string.nk_n_titles, count)
            ).joinToString(" · ")
        }

        var maybeLoadMore: () -> Unit = {}

        fun render() {
            val q = query.trim().lowercase()
            var list = all
            if (q.isNotEmpty()) list = list.filter { it.name.lowercase().contains(q) }
            list = when (sort) {
                Sort.SOURCE -> list
                Sort.AZ -> list.sortedBy { it.name.lowercase() }
                Sort.UNWATCHED -> list.filter { states[keyOf(it.url)]?.watched != true }
            }
            val showRank = ranked && sort == Sort.SOURCE && q.isEmpty()
            val rows: List<NkRailPageAdapter.Row> = list.mapIndexed { i, card ->
                NkRailPageAdapter.Row.Card(card, if (showRank) i + 1 else 0, states[keyOf(card.url)])
            } + if (loading) listOf(NkRailPageAdapter.Row.Loading) else emptyList()
            adapter.submitList(rows) { recycler.post { maybeLoadMore() } }
            binding.homeExpandedEmpty.isVisible = list.isEmpty() && !loading
            updateSub()
        }

        maybeLoadMore = load@{
            if (!hasNext || loading || expandCallback == null) return@load
            if (!binding.root.isAttachedToWindow) return@load
            val last = layoutManager.findLastVisibleItemPosition()
            if (last != RecyclerView.NO_POSITION && last < adapter.itemCount - 7) return@load
            if (autoLoads >= 4) return@load
            autoLoads++
            loading = true
            render()
            val before = all.size
            recycler.ioSafe {
                val next = try {
                    expandCallback(name)
                } catch (t: Throwable) {
                    logError(t)
                    null
                }
                runOnMainThread {
                    loading = false
                    if (next != null) {
                        all = next.list.list
                        // a page that adds nothing would load forever
                        hasNext = next.hasNext && all.size > before
                    }
                    render()
                }
            }
        }

        recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy != 0) autoLoads = 0
                maybeLoadMore()
            }
        })

        // Grid / list
        fun applyMode() {
            val list = adapter.listMode
            layoutManager.spanCount = if (list) 1 else columns()
            val pad = if (list) 0 else (11 * density).toInt()
            recycler.updatePadding(left = pad, right = pad)
            binding.homeExpandedViewToggle.setImageResource(
                if (list) R.drawable.baseline_grid_view_24 else R.drawable.baseline_list_alt_24
            )
            binding.homeExpandedViewToggle.contentDescription =
                context.getString(if (list) R.string.nk_view_grid else R.string.nk_view_list)
            adapter.notifyDataSetChanged()
        }
        binding.homeExpandedViewToggle.setOnClickListener {
            adapter.listMode = !adapter.listMode
            applyMode()
        }
        applyMode()

        // "Cari di rak ini"
        binding.homeExpandedSearch.doOnTextChanged { text, _, _, _ ->
            query = text?.toString() ?: ""
            binding.homeExpandedSearchClear.isVisible = query.isNotEmpty()
            autoLoads = 0
            render()
            recycler.scrollToPosition(0)
        }
        binding.homeExpandedSearch.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard(v)
                v.clearFocus()
                true
            } else false
        }
        binding.homeExpandedSearchClear.setOnClickListener {
            binding.homeExpandedSearch.setText("")
        }

        // Sort chips
        val inflater = LayoutInflater.from(context)
        val chips = Sort.values().map { s ->
            (inflater.inflate(
                R.layout.nk_library_tab_chip,
                binding.homeExpandedSort,
                false
            ) as TextView).apply {
                setText(s.label)
                tag = s
                isSelected = s == sort
                (layoutParams as? ViewGroup.MarginLayoutParams)?.marginEnd = (8 * density).toInt()
                binding.homeExpandedSort.addView(this)
            }
        }
        chips.forEach { chip ->
            chip.setOnClickListener {
                val s = chip.tag as? Sort ?: return@setOnClickListener
                if (s == sort) return@setOnClickListener
                sort = s
                chips.forEach { it.isSelected = it.tag == s }
                autoLoads = 0
                render()
                recycler.scrollToPosition(0)
            }
        }

        // Watch state and bookmarks; read again when the page gets focus back
        // (e.g. after a title was opened and bookmarked or watched)
        fun reloadStates() {
            recycler.ioSafe {
                val loaded = loadStates(context)
                runOnMainThread {
                    states = loaded
                    render()
                }
            }
        }
        binding.root.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) reloadStates()
        }
        render()
        reloadStates()

        return Runnable {
            if (!adapter.listMode) layoutManager.spanCount = columns()
            adapter.notifyDataSetChanged()
        }
    }
}

class NkRailPageAdapter(
    private val wide: Boolean,
    private val clickCallback: (SearchClickCallback) -> Unit,
) : ListAdapter<NkRailPageAdapter.Row, NkRailPageAdapter.Holder>(Diff) {
    companion object {
        private const val GRID = 1
        private const val LIST = 2
        private const val LOADING = 3

        fun episodesOf(card: SearchResponse): Int? = when (card) {
            is AnimeSearchResponse -> card.episodes.values.maxOrNull()
            is TvSeriesSearchResponse -> card.episodes
            else -> null
        }?.takeIf { it > 0 }

        /** Poster card: episode badge, watch progress, Daftarku mark (also used by search) */
        fun bindCard(
            b: NkRailPageCardBinding,
            card: SearchResponse,
            state: NkRailPage.TitleState?,
            position: Int,
            wide: Boolean,
            clickCallback: (SearchClickCallback) -> Unit,
        ) {
            b.nkPageCardFrame.ratio = if (wide) 0.5625f else 1.5f
            SearchResultBuilder.bind(clickCallback, card, position, b.root)
            // titles are always shown here
            b.imageText.isVisible = true
            if (!b.episodeText.isVisible) {
                episodesOf(card)?.let { eps ->
                    b.episodeText.text = b.root.context.getString(R.string.nk_eps_count, eps)
                    b.episodeText.isVisible = true
                }
            }
            val progress = state?.progress ?: 0
            b.nkPageCardProgress.isVisible = state?.watched == true && progress > 0
            b.nkPageCardProgress.progress = progress
            b.nkPageCardSaved.isVisible = state?.saved == true
            b.nkPageCardMeta.text = state?.label
            b.nkPageCardMeta.isVisible = state?.label != null
        }

        /** List row: rank (0 = none), poster, title, "Anime · 2024 · 12 eps", watch state */
        fun bindRow(
            b: NkRailPageRowBinding,
            card: SearchResponse,
            rank: Int,
            state: NkRailPage.TitleState?,
            position: Int,
            wide: Boolean,
            clickCallback: (SearchClickCallback) -> Unit,
        ) {
            val ctx = b.root.context
            val density = ctx.resources.displayMetrics.density

            b.nkPageRowRank.isVisible = rank > 0
            if (rank > 0) {
                b.nkPageRowRank.text = rank.toString()
                b.nkPageRowRank.setTextColor(
                    ContextCompat.getColor(
                        ctx,
                        if (rank <= 3) R.color.nk_accent else R.color.nk_text_2
                    )
                )
            }
            b.nkPageRowCard.updateLayoutParams<ViewGroup.LayoutParams> {
                width = ((if (wide) 112 else 64) * density).toInt()
                height = ((if (wide) 63 else 92) * density).toInt()
            }
            b.nkPageRowPoster.loadImage(card.posterUrl, card.posterHeaders)
            b.nkPageRowTitle.text = card.name
            val meta = NkRailAdapter.metaText(ctx, card)
            b.nkPageRowMeta.text = meta
            b.nkPageRowMeta.isVisible = meta.isNotBlank()

            val progress = state?.progress ?: 0
            b.nkPageRowProgress.isVisible = state?.watched == true && progress > 0
            b.nkPageRowProgress.progress = progress
            b.nkPageRowState.text = state?.label
            b.nkPageRowState.isVisible = state?.label != null
            b.nkPageRowSaved.isVisible = state?.saved == true

            b.nkPageRow.setOnClickListener {
                clickCallback(SearchClickCallback(SEARCH_ACTION_LOAD, it, position, card))
            }
            b.nkPageRow.setOnLongClickListener {
                clickCallback(SearchClickCallback(SEARCH_ACTION_SHOW_METADATA, it, position, card))
                true
            }
        }
    }

    sealed class Row {
        data class Card(
            val card: SearchResponse,
            /** 1-based rank, 0 = not numbered */
            val rank: Int,
            val state: NkRailPage.TitleState?,
        ) : Row()

        object Loading : Row()
    }

    private object Diff : DiffUtil.ItemCallback<Row>() {
        override fun areItemsTheSame(oldItem: Row, newItem: Row): Boolean =
            if (oldItem is Row.Card && newItem is Row.Card) {
                oldItem.card.url == newItem.card.url
            } else oldItem === newItem

        @SuppressLint("DiffUtilEquals")
        override fun areContentsTheSame(oldItem: Row, newItem: Row): Boolean = oldItem == newItem
    }

    class Holder(val binding: ViewBinding) : RecyclerView.ViewHolder(binding.root)

    var listMode = false

    fun isLoadingRow(position: Int): Boolean =
        position in 0 until itemCount && getItem(position) is Row.Loading

    override fun getItemViewType(position: Int): Int = when {
        getItem(position) is Row.Loading -> LOADING
        listMode -> LIST
        else -> GRID
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val inflater = LayoutInflater.from(parent.context)
        return Holder(
            when (viewType) {
                LOADING -> NkRailPageLoadingBinding.inflate(inflater, parent, false)
                LIST -> NkRailPageRowBinding.inflate(inflater, parent, false)
                else -> NkRailPageCardBinding.inflate(inflater, parent, false)
            }
        )
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        when (val b = holder.binding) {
            is NkRailPageLoadingBinding -> {
                b.nkPageLoadingGrid.isVisible = !listMode
                b.nkPageLoadingList.isVisible = listMode
            }

            is NkRailPageCardBinding -> if (row is Row.Card) bindCard(b, row, position)
            is NkRailPageRowBinding -> if (row is Row.Card) bindRow(b, row, position)
        }
    }

    private fun bindCard(b: NkRailPageCardBinding, row: Row.Card, position: Int) =
        bindCard(b, row.card, row.state, position, wide, clickCallback)

    private fun bindRow(b: NkRailPageRowBinding, row: Row.Card, position: Int) =
        bindRow(b, row.card, row.rank, row.state, position, wide, clickCallback)
}
