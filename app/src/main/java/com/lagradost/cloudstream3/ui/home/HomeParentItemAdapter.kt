package com.lagradost.cloudstream3.ui.home

import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.databinding.HomepageParentBinding
import com.lagradost.cloudstream3.databinding.NkGridCardBinding
import com.lagradost.cloudstream3.databinding.NkHomeGridLoadingBinding
import com.lagradost.cloudstream3.databinding.NkHomeGridRowBinding
import com.lagradost.cloudstream3.databinding.NkHomeEndBinding
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.ui.BaseAdapter
import com.lagradost.cloudstream3.ui.BaseDiffCallback
import com.lagradost.cloudstream3.ui.ViewHolderState
import com.lagradost.cloudstream3.ui.newSharedPool
import com.lagradost.cloudstream3.ui.result.FOCUS_SELF
import com.lagradost.cloudstream3.ui.result.setLinearListLayout
import com.lagradost.cloudstream3.ui.search.SearchClickCallback
import com.lagradost.cloudstream3.ui.search.SearchResultBuilder
import com.lagradost.cloudstream3.ui.setRecycledViewPool
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.PHONE
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.utils.AppContextUtils.isRecyclerScrollable
import android.content.Context
import android.content.res.ColorStateList
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.view.updateLayoutParams
import coil3.request.allowHardware
import coil3.toBitmap
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getActivity
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.databinding.NkFeedFeaturedBinding
import com.lagradost.cloudstream3.databinding.NkFeedHeaderBinding
import com.lagradost.cloudstream3.databinding.NkFeedListBinding
import com.lagradost.cloudstream3.databinding.NkFeedMarkerBinding
import com.lagradost.cloudstream3.databinding.NkFeedWideBinding
import com.lagradost.cloudstream3.databinding.NkFeedWideCardBinding
import com.lagradost.cloudstream3.databinding.NkRailPageRowBinding
import com.lagradost.cloudstream3.ui.result.START_ACTION_RESUME_LATEST
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_LOAD
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_SHOW_METADATA
import com.lagradost.cloudstream3.utils.AppContextUtils.loadSearchResult
import com.lagradost.cloudstream3.utils.ImageLoader.loadImage
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.Coroutines.runOnMainThread

class LoadClickCallback(
    val action: Int = 0,
    val view: View,
    val position: Int,
    val response: LoadResponse
)

open class ParentItemAdapter(
    id: Int,
    private val clickCallback: (SearchClickCallback) -> Unit,
    private val moreInfoClickCallback: (HomeViewModel.ExpandableHomepageList) -> Unit,
    private val expandCallback: ((String) -> Unit)? = null,
    /** Nonton Indo: "Ganti sumber" on the end-of-feed card */
    private val endCallback: ((View) -> Unit)? = null,
) : BaseAdapter<HomeViewModel.ExpandableHomepageList, Bundle>(
    id,
    diffCallback = BaseDiffCallback(
        itemSame = { a, b -> a.list.name == b.list.name },
        contentSame = { a, b ->
            a.list.list == b.list.list
        })
) {
    companion object {
        val sharedPool =
            newSharedPool { setMaxRecycledViews(CONTENT, 4) }

        // Nonton Indo: view types for the endless grid at the bottom of home
        private const val NK_GRID_ROW = 2
        private const val NK_GRID_LOADING = 3
        private const val NK_END = 4

        // Nonton Indo: the other modules of the endless feed (see NkEndlessFeed)
        private const val NK_FEED_HEADER = 5
        private const val NK_FEED_FEATURED = 6
        private const val NK_FEED_LIST = 7
        private const val NK_FEED_WIDE = 8
        private const val NK_FEED_MARKER = 9

        // NK_RAIL + NkRailAdapter.SPOTLIGHT / RANKED / WIDE
        private const val NK_RAIL = 10
    }

    /** Nonton Indo: the phone home mixes rail styles; search keeps the plain poster rails */
    open val nkVariedRails: Boolean = false

    /** Nonton Indo: the grid / list switch in the feed header (true = list) */
    var feedModeCallback: ((Boolean) -> Unit)? = null

    /**
     * Watch progress and Daftarku state per title for the feed. Read off the main thread
     * (it parses every bookmark and history entry); the old map stays on screen meanwhile.
     */
    private var nkStates: Map<String, NkRailPage.TitleState> = emptyMap()
    private var nkStatesWanted = 0
    private var nkStatesHave = -1
    private var nkStatesReading = -1

    private fun nkStateOf(context: Context, card: SearchResponse): NkRailPage.TitleState? {
        if (nkStatesHave != nkStatesWanted && nkStatesReading != nkStatesWanted) {
            val wanted = nkStatesWanted
            nkStatesReading = wanted
            val appContext = context.applicationContext
            ioSafe {
                val loaded = NkRailPage.loadStates(appContext)
                runOnMainThread {
                    nkStates = loaded
                    nkStatesHave = wanted
                    notifyFeedStateRows()
                }
            }
        }
        return nkStates[NkRailPage.keyOf(card.url)]
    }

    /** Nonton Indo: Daftarku or the history changed - read them again and redraw the feed */
    fun refreshFeedStates() {
        nkStatesWanted++
        notifyFeedStateRows()
    }

    private fun notifyFeedStateRows() {
        immutableCurrentList.forEachIndexed { index, entry ->
            when (NkEndlessFeed.kindOf(entry.list.name)) {
                NkEndlessFeed.LIST, NkEndlessFeed.FEATURED -> notifyItemChanged(index + headers)
            }
        }
    }
    private var nkRailStyles: Map<String, Int> = emptyMap()

    /** Poster, spotlight, poster, wide, ... and numbered rows for popular/top lists */
    private fun computeRailStyles(lists: Collection<HomeViewModel.ExpandableHomepageList>): Map<String, Int> {
        if (!nkVariedRails) return emptyMap()
        val styles = HashMap<String, Int>()
        var index = 0
        for (entry in lists) {
            val name = entry.list.name
            if (NkEndlessFeed.isRow(name) || entry.list.list.isEmpty()) continue
            val style = when {
                NkRankTextView.isRankedList(name) -> NkRailAdapter.RANKED
                entry.list.isHorizontalImages -> NkRailAdapter.WIDE
                index % 4 == 1 -> NkRailAdapter.SPOTLIGHT
                index % 4 == 3 -> NkRailAdapter.WIDE
                else -> 0
            }
            index++
            if (style != 0) styles[name] = style
        }
        return styles
    }

    override fun customContentViewType(item: HomeViewModel.ExpandableHomepageList): Int {
        val name = item.list.name
        return when {
            NkEndlessFeed.isEndRow(name) || NkEndlessFeed.isEmptyRow(name) -> NK_END
            NkEndlessFeed.isLoadingRow(name) -> NK_GRID_LOADING
            NkEndlessFeed.isRow(name) -> when (NkEndlessFeed.kindOf(name)) {
                NkEndlessFeed.HEADER -> NK_FEED_HEADER
                NkEndlessFeed.FEATURED -> NK_FEED_FEATURED
                NkEndlessFeed.LIST -> NK_FEED_LIST
                NkEndlessFeed.WIDE -> NK_FEED_WIDE
                NkEndlessFeed.MARKER -> NK_FEED_MARKER
                else -> NK_GRID_ROW
            }
            else -> nkRailStyles[name]?.let { NK_RAIL + it } ?: 0
        }
    }

    override fun onCreateCustomContent(parent: ViewGroup, viewType: Int): ViewHolderState<Bundle> {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            NK_GRID_ROW -> ParentItemHolder(NkHomeGridRowBinding.inflate(inflater, parent, false))
            NK_GRID_LOADING -> ParentItemHolder(NkHomeGridLoadingBinding.inflate(inflater, parent, false))
            NK_END -> ParentItemHolder(NkHomeEndBinding.inflate(inflater, parent, false))
            NK_FEED_HEADER -> ParentItemHolder(NkFeedHeaderBinding.inflate(inflater, parent, false))
            NK_FEED_FEATURED -> ParentItemHolder(NkFeedFeaturedBinding.inflate(inflater, parent, false))
            NK_FEED_LIST -> ParentItemHolder(NkFeedListBinding.inflate(inflater, parent, false))
            NK_FEED_WIDE -> ParentItemHolder(NkFeedWideBinding.inflate(inflater, parent, false))
            NK_FEED_MARKER -> ParentItemHolder(NkFeedMarkerBinding.inflate(inflater, parent, false))
            else -> onCreateContent(parent)
        }
    }

    private fun bindGridRow(
        binding: NkHomeGridRowBinding,
        item: HomeViewModel.ExpandableHomepageList,
        position: Int,
    ) {
        // The feed header is a row of its own now
        val start = NkEndlessFeed.numberOf(item.list.name)
        binding.nkGridHeader.isVisible = false

        val container = binding.nkGridCells
        val columns = NkEndlessFeed.columnsFor(container.context)
        if (container.childCount != columns) {
            container.removeAllViews()
            val gap = (8 * container.resources.displayMetrics.density).toInt()
            repeat(columns) { index ->
                val cell = NkGridCardBinding.inflate(
                    LayoutInflater.from(container.context), container, false
                ).root
                cell.layoutParams = android.widget.LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { if (index < columns - 1) marginEnd = gap }
                container.addView(cell)
            }
        }
        for (index in 0 until container.childCount) {
            val cell = container.getChildAt(index)
            val card = item.list.list.getOrNull(index)
            // Keep empty cells in place so the last row stays aligned to the grid
            cell.visibility = if (card == null) View.INVISIBLE else View.VISIBLE
            if (card != null) {
                SearchResultBuilder.bind(clickCallback, card, start + index, cell)
            }
        }
    }

    /** "Jelajahi Kuramanime", the section it comes from, and the grid / list switch */
    private fun bindFeedHeader(b: NkFeedHeaderBinding, item: HomeViewModel.ExpandableHomepageList) {
        val ctx = b.root.context
        val section = NkEndlessFeed.sectionOf(item.list.name)
        val list = NkEndlessFeed.numberOf(item.list.name) == 1
        val source = NkEndlessFeed.sourceName
        b.nkFeedTitle.text =
            if (source.isNullOrBlank()) section else ctx.getString(R.string.nk_explore, source)
        b.nkFeedSub.text = ctx.getString(R.string.nk_feed_sub, section)

        fun ImageView.select(on: Boolean) {
            imageTintList = ColorStateList.valueOf(
                ContextCompat.getColor(ctx, if (on) R.color.nk_text else R.color.nk_text_3)
            )
        }
        b.nkFeedGridBtn.select(!list)
        b.nkFeedListBtn.select(list)
        val canSwitch = feedModeCallback != null
        b.nkFeedGridBtn.isVisible = canSwitch
        b.nkFeedListBtn.isVisible = canSwitch
        b.nkFeedGridBtn.setOnClickListener { if (list) feedModeCallback?.invoke(false) }
        b.nkFeedListBtn.setOnClickListener { if (!list) feedModeCallback?.invoke(true) }
    }

    /** The big "pilihan di halaman ini" card, tinted with a dark tone of its poster */
    private fun bindFeatured(b: NkFeedFeaturedBinding, item: HomeViewModel.ExpandableHomepageList) {
        val card = item.list.list.firstOrNull() ?: return
        val ctx = b.root.context
        val position = NkEndlessFeed.numberOf(item.list.name)

        val key = card.posterUrl
        b.nkFeatCard.tag = key
        b.nkFeatCard.setCardBackgroundColor(
            NkAmbient.cached(key) ?: ContextCompat.getColor(ctx, R.color.nk_ambient_default)
        )
        b.nkFeatPoster.loadImage(card.posterUrl, card.posterHeaders) {
            // software bitmap so Palette can read the pixels
            allowHardware(false)
            listener(onSuccess = { _, result ->
                if (key != null) NkAmbient.extract(key, result.image.toBitmap()) { color ->
                    // the card may show another title by now
                    if (b.nkFeatCard.tag == key) b.nkFeatCard.setCardBackgroundColor(color)
                }
            })
        }

        b.nkFeatTitle.text = card.name
        val meta = NkRailAdapter.metaText(ctx, card)
        b.nkFeatMeta.text = meta
        b.nkFeatMeta.isVisible = meta.isNotBlank()

        val episode = SearchResultBuilder.latestEpisode(card)
        b.nkFeatEp.isVisible = episode != null
        if (episode != null) b.nkFeatEp.text = ctx.getString(R.string.nk_eps_badge, episode)

        val quality = SearchResultBuilder.qualityRes(card.quality)
        b.nkFeatQuality.isVisible = quality != null
        if (quality != null) b.nkFeatQuality.setText(quality)
        val score = card.score?.toStringNull(0.1, 10, 1)
        b.nkFeatScore.isVisible = !score.isNullOrBlank()
        b.nkFeatScore.text = "\u2605 $score"
        b.nkFeatBadges.isVisible = b.nkFeatQuality.isVisible || b.nkFeatScore.isVisible

        val saved = nkStateOf(ctx, card)?.saved == true
        b.nkFeatSave.setImageResource(
            if (saved) R.drawable.ic_baseline_bookmark_24 else R.drawable.ic_baseline_bookmark_border_24
        )
        b.nkFeatSave.contentDescription =
            ctx.getString(if (saved) R.string.nk_in_my_list else R.string.action_add_to_bookmarks)

        b.nkFeatCard.setOnClickListener {
            clickCallback(SearchClickCallback(SEARCH_ACTION_LOAD, it, position, card))
        }
        b.nkFeatCard.setOnLongClickListener {
            clickCallback(SearchClickCallback(SEARCH_ACTION_SHOW_METADATA, it, position, card))
            true
        }
        // Opens the title and starts the latest episode, like the hero's play button
        b.nkFeatPlay.setOnClickListener {
            it.context.getActivity().loadSearchResult(card, START_ACTION_RESUME_LATEST)
        }
        // The quick sheet picks the Daftarku status
        b.nkFeatSave.setOnClickListener {
            clickCallback(SearchClickCallback(SEARCH_ACTION_SHOW_METADATA, it, position, card))
        }
    }

    /** Compact rows, like the "Semua" page, with a "+" (or the Daftarku bookmark) on the right */
    private fun bindFeedList(b: NkFeedListBinding, item: HomeViewModel.ExpandableHomepageList) {
        val container = b.nkFeedRows
        val ctx = container.context
        val density = ctx.resources.displayMetrics.density
        val cards = item.list.list
        val start = NkEndlessFeed.numberOf(item.list.name)
        while (container.childCount < cards.size) {
            val row = NkRailPageRowBinding.inflate(LayoutInflater.from(ctx), container, false)
            row.root.tag = row
            container.addView(row.root)
        }
        for (index in 0 until container.childCount) {
            val view = container.getChildAt(index)
            val row = view.tag as? NkRailPageRowBinding ?: continue
            val card = cards.getOrNull(index)
            view.isVisible = card != null
            if (card == null) continue
            val state = nkStateOf(ctx, card)
            NkRailPageAdapter.bindRow(row, card, 0, state, start + index, false, clickCallback)

            val saved = state?.saved == true
            row.nkPageRowSaved.apply {
                isVisible = true
                setImageResource(
                    if (saved) R.drawable.ic_baseline_bookmark_24 else R.drawable.ic_baseline_add_24
                )
                imageTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(ctx, if (saved) R.color.nk_accent else R.color.nk_text_2)
                )
                background = ContextCompat.getDrawable(ctx, R.drawable.nk_bg_pill_dark)
                val size = (34 * density).toInt()
                val pad = (8 * density).toInt()
                updateLayoutParams<ViewGroup.LayoutParams> {
                    width = size
                    height = size
                }
                setPadding(pad, pad, pad, pad)
                contentDescription = ctx.getString(
                    if (saved) R.string.nk_in_my_list else R.string.action_add_to_bookmarks
                )
                setOnClickListener {
                    clickCallback(SearchClickCallback(SEARCH_ACTION_SHOW_METADATA, it, start + index, card))
                }
            }
        }
    }

    /** Two wide cards: the poster cropped to landscape with the title on a dark band */
    private fun bindWide(b: NkFeedWideBinding, item: HomeViewModel.ExpandableHomepageList) {
        val container = b.nkFeedWideCells
        val ctx = container.context
        val cards = item.list.list
        val start = NkEndlessFeed.numberOf(item.list.name)
        val count = NkEndlessFeed.wideCountFor(NkEndlessFeed.columnsFor(ctx))
        if (container.childCount != count) {
            container.removeAllViews()
            val gap = (8 * ctx.resources.displayMetrics.density).toInt()
            repeat(count) { index ->
                val cell = NkFeedWideCardBinding.inflate(LayoutInflater.from(ctx), container, false)
                cell.nkWideFrame.ratio = 0.62f
                cell.root.tag = cell
                cell.root.layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { if (index < count - 1) marginEnd = gap }
                container.addView(cell.root)
            }
        }
        for (index in 0 until container.childCount) {
            val cell = container.getChildAt(index).tag as? NkFeedWideCardBinding ?: continue
            val card = cards.getOrNull(index)
            // Keep an empty slot in place so a lone card stays half width
            cell.root.visibility = if (card == null) View.INVISIBLE else View.VISIBLE
            if (card == null) continue
            cell.nkWideImage.loadImage(card.posterUrl, card.posterHeaders)
            cell.nkWideTitle.text = card.name
            val meta = NkRailAdapter.metaText(ctx, card)
            cell.nkWideMeta.text = meta
            cell.nkWideMeta.isVisible = meta.isNotBlank()
            val episode = SearchResultBuilder.latestEpisode(card)
            cell.nkWideEp.isVisible = episode != null
            if (episode != null) cell.nkWideEp.text = ctx.getString(R.string.nk_eps_badge, episode)
            cell.root.setOnClickListener {
                clickCallback(SearchClickCallback(SEARCH_ACTION_LOAD, it, start + index, card))
            }
            cell.root.setOnLongClickListener {
                clickCallback(SearchClickCallback(SEARCH_ACTION_SHOW_METADATA, it, start + index, card))
                true
            }
        }
    }

    /** "Halaman 3 · 24 judul" where the next loaded page starts */
    private fun bindMarker(b: NkFeedMarkerBinding, item: HomeViewModel.ExpandableHomepageList) {
        b.nkFeedMarkerText.text = b.root.context.getString(
            R.string.nk_page_marker,
            NkEndlessFeed.numberOf(item.list.name),
            item.list.list.size,
        )
    }

    data class ParentItemHolder(val binding: ViewBinding) : ViewHolderState<Bundle>(binding) {
        override fun save(): Bundle = Bundle().apply {
            val recyclerView = (binding as? HomepageParentBinding)?.homeChildRecyclerview
            putParcelable(
                "value",
                recyclerView?.layoutManager?.onSaveInstanceState()
            )
            (recyclerView?.adapter as? BaseAdapter<*, *>)?.save(recyclerView)
        }

        override fun restore(state: Bundle) {
            (binding as? HomepageParentBinding)?.homeChildRecyclerview?.layoutManager?.onRestoreInstanceState(
                state.getSafeParcelable<Parcelable>("value")
            )
        }
    }

    override fun submitList(
        list: Collection<HomeViewModel.ExpandableHomepageList>?,
        commitCallback: Runnable?
    ) {
        // Empty rails go last; the feed's own rows (header, loading, end) keep their place
        val sorted = list?.sortedBy { it.list.list.isEmpty() && !NkEndlessFeed.isRow(it.list.name) }
        nkRailStyles = sorted?.let { computeRailStyles(it) } ?: emptyMap()
        super.submitList(sorted, commitCallback)
    }

    override fun onUpdateContent(
        holder: ViewHolderState<Bundle>,
        item: HomeViewModel.ExpandableHomepageList,
        position: Int
    ) {
        val binding = holder.view
        if (binding !is HomepageParentBinding) return onBindContent(holder, item, position)
        (binding.homeChildRecyclerview.adapter as? NkRailAdapter)?.let {
            it.submit(item.list.list)
            return
        }
        (binding.homeChildRecyclerview.adapter as? HomeChildItemAdapter)?.submitList(item.list.list)
    }

    override fun onBindContent(
        holder: ViewHolderState<Bundle>,
        item: HomeViewModel.ExpandableHomepageList,
        position: Int
    ) {
        val startFocus = R.id.nav_rail_view
        val endFocus = FOCUS_SELF
        val binding = holder.view
        when (binding) {
            is NkHomeGridRowBinding -> return bindGridRow(binding, item, position)
            is NkFeedHeaderBinding -> return bindFeedHeader(binding, item)
            is NkFeedFeaturedBinding -> return bindFeatured(binding, item)
            is NkFeedListBinding -> return bindFeedList(binding, item)
            is NkFeedWideBinding -> return bindWide(binding, item)
            is NkFeedMarkerBinding -> return bindMarker(binding, item)
            // Reaching the bottom of the grid asks for the next page
            is NkHomeGridLoadingBinding -> return run {
                expandCallback?.invoke(NkEndlessFeed.sectionOf(item.list.name))
            }

            is NkHomeEndBinding -> return run {
                val empty = NkEndlessFeed.isEmptyRow(item.list.name)
                binding.nkEndTitle.setText(if (empty) R.string.nk_empty_home_title else R.string.nk_end_title)
                binding.nkEndSub.setText(if (empty) R.string.nk_empty_home_sub else R.string.nk_end_sub)
                binding.nkEndChangeSource.isVisible = endCallback != null
                binding.nkEndChangeSource.setOnClickListener { v -> endCallback?.invoke(v) }
            }
        }
        if (binding !is HomepageParentBinding) return
        val info = item.list
        nkRailStyles[info.name]?.let { style ->
            return bindStyledRail(binding, item, style)
        }
        binding.apply {
            val currentAdapter = homeChildRecyclerview.adapter as? HomeChildItemAdapter
            if (currentAdapter == null) {
                homeChildRecyclerview.setRecycledViewPool(HomeChildItemAdapter.sharedPool)
                homeChildRecyclerview.adapter = HomeChildItemAdapter(
                    id = id + position + 100,
                    clickCallback = clickCallback,
                    nextFocusUp = homeChildRecyclerview.nextFocusUpId,
                    nextFocusDown = homeChildRecyclerview.nextFocusDownId,
                ).apply {
                    isHorizontal = info.isHorizontalImages
                    hasNext = item.hasNext
                    ranked = NkRankTextView.isRankedList(info.name)
                    submitList(item.list.list)
                }
            } else {
                currentAdapter.apply {
                    isHorizontal = info.isHorizontalImages
                    hasNext = item.hasNext
                    ranked = NkRankTextView.isRankedList(info.name)
                    this.clickCallback = this@ParentItemAdapter.clickCallback
                    nextFocusUp = homeChildRecyclerview.nextFocusUpId
                    nextFocusDown = homeChildRecyclerview.nextFocusDownId
                    submitIncomparableList(item.list.list)
                }
            }

            homeChildRecyclerview.setLinearListLayout(
                isHorizontal = true,
                nextLeft = startFocus,
                nextRight = endFocus,
            )
            homeChildMoreInfo.text = info.name

            homeChildRecyclerview.addOnScrollListener(object :
                RecyclerView.OnScrollListener() {
                var expandCount = 0
                val name = item.list.name

                override fun onScrollStateChanged(
                    recyclerView: RecyclerView,
                    newState: Int
                ) {
                    super.onScrollStateChanged(recyclerView, newState)

                    val adapter = recyclerView.adapter
                    if (adapter !is HomeChildItemAdapter) return

                    val count = adapter.itemCount
                    val hasNext = adapter.hasNext
                    /*println(
                        "scolling ${recyclerView.isRecyclerScrollable()} ${
                            recyclerView.canScrollHorizontally(
                                1
                            )
                        }"
                    )*/
                    //!recyclerView.canScrollHorizontally(1)
                    if (!recyclerView.isRecyclerScrollable() && hasNext && expandCount != count) {
                        expandCount = count
                        expandCallback?.invoke(name)
                    }
                }
            })

            //(recyclerView.adapter as HomeChildItemAdapter).notifyDataSetChanged()
            if (isLayout(PHONE or EMULATOR)) {
                homeChildMoreInfo.setOnClickListener {
                    moreInfoClickCallback.invoke(item)
                }
            }
        }
    }

    private fun bindStyledRail(
        binding: HomepageParentBinding,
        item: HomeViewModel.ExpandableHomepageList,
        style: Int,
    ) {
        val info = item.list
        binding.homeChildMoreInfo.text = info.name
        binding.homeChildMoreInfo.setOnClickListener { moreInfoClickCallback.invoke(item) }
        val recycler = binding.homeChildRecyclerview
        val context = recycler.context
        val wantGrid = style == NkRailAdapter.RANKED
        val layoutManager = recycler.layoutManager
        if (wantGrid && layoutManager !is GridLayoutManager) {
            recycler.layoutManager =
                GridLayoutManager(context, 3, RecyclerView.HORIZONTAL, false)
        } else if (!wantGrid && (layoutManager == null || layoutManager is GridLayoutManager)) {
            recycler.layoutManager = LinearLayoutManager(context, RecyclerView.HORIZONTAL, false)
        }
        val adapter = (recycler.adapter as? NkRailAdapter)?.takeIf { it.style == style }
            ?: NkRailAdapter(style, clickCallback).also { recycler.adapter = it }
        adapter.clickCallback = clickCallback
        adapter.submit(info.list)
    }

    override fun onCreateContent(parent: ViewGroup): ParentItemHolder {
        val layoutResId = when {
            isLayout(TV) -> R.layout.homepage_parent_tv
            isLayout(EMULATOR) -> R.layout.homepage_parent_emulator
            else -> R.layout.homepage_parent
        }

        val inflater = LayoutInflater.from(parent.context)
        val binding = try {
            HomepageParentBinding.bind(inflater.inflate(layoutResId, parent, false))
        } catch (t: Throwable) {
            logError(t)
            // just in case someone forgot we don't want to crash
            HomepageParentBinding.inflate(inflater)
        }

        return ParentItemHolder(binding)
    }
}

@Suppress("DEPRECATION")
inline fun <reified T> Bundle.getSafeParcelable(key: String): T? =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) getParcelable(key)
    else getParcelable(key, T::class.java)