package com.lagradost.cloudstream3.ui.home

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.SearchResponse
import java.util.TreeMap

/**
 * Nonton Indo: turns one home section into an endless feed at the bottom of the home page,
 * so people can keep scrolling down instead of swiping rails sideways.
 *
 * The feed is not a plain poster wall. Its titles are cut into a repeating rhythm of
 * modules - 3 posters, a big "pick" card, compact rows, 3 posters, 2 wide cards - the rails
 * after the first few are spread between the cycles, and a small marker shows where each
 * loaded page starts. List mode turns every module into compact rows.
 *
 * Each module is a synthetic [HomeViewModel.ExpandableHomepageList] named
 * "<prefix><section>#<kind><number>", so the existing parent adapter, diffing and click
 * handling keep working, and a module keeps its name when the next page is added.
 */
object NkEndlessFeed {
    /** Posters per row: 3 on phones, up to 7 on wide tablets. */
    fun columnsFor(context: Context): Int {
        val widthDp = context.resources.configuration.screenWidthDp
        return when {
            widthDp >= 1200 -> 7
            widthDp >= 960 -> 6
            widthDp >= 720 -> 5
            widthDp >= 560 -> 4
            else -> 3
        }
    }

    private const val ROW_PREFIX = "\u0001nk_row:"
    private const val LOADING = "loading"

    // Module kinds, the letter after '#'
    const val HEADER = 'H'
    const val GRID = 'G'
    const val FEATURED = 'F'
    const val LIST = 'L'
    const val WIDE = 'W'
    const val MARKER = 'P'

    /** Wide cards side by side: 2 on phones, 3 on tablets */
    fun wideCountFor(columns: Int) = if (columns >= 5) 3 else 2

    /** Rails that stay above the feed; the others are spread through it */
    private const val TOP_RAILS = 3

    private const val LIST_MODE_KEY = "nk_feed_list"

    fun isRow(name: String) = name.startsWith(ROW_PREFIX)
    fun sectionOf(name: String) = name.removePrefix(ROW_PREFIX).substringBeforeLast('#')
    private fun tagOf(name: String) = name.substringAfterLast('#')
    fun isLoadingRow(name: String) = isRow(name) && tagOf(name).startsWith(LOADING)

    /** [GRID], [FEATURED], ... for a feed module, null for anything else */
    fun kindOf(name: String): Char? =
        if (isRow(name) && !isLoadingRow(name) && !isEndRow(name) && !isEmptyRow(name)) {
            tagOf(name).firstOrNull()
        } else null

    /** First title index of a module, page number of a marker, 1 = list mode for the header */
    fun numberOf(name: String): Int = tagOf(name).drop(1).toIntOrNull() ?: 0

    private const val END_NAME = "${ROW_PREFIX}#end"

    /** "Sudah sampai bawah" card after the last rail / the last page of the feed */
    fun isEndRow(name: String) = name == END_NAME
    fun endRow() = HomeViewModel.ExpandableHomepageList(HomePageList(END_NAME, emptyList()), 0, false)

    private const val EMPTY_NAME = "${ROW_PREFIX}#empty"

    /** The same card when the source gave nothing at all ("Belum ada tontonan di sini") */
    fun isEmptyRow(name: String) = name == EMPTY_NAME
    fun emptyRow() = HomeViewModel.ExpandableHomepageList(HomePageList(EMPTY_NAME, emptyList()), 0, false)

    /** Shown in the feed header as "Jelajahi <source>" */
    var sourceName: String? = null
        private set

    fun isListMode(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean(LIST_MODE_KEY, false)

    fun setListMode(context: Context, list: Boolean) =
        PreferenceManager.getDefaultSharedPreferences(context).edit { putBoolean(LIST_MODE_KEY, list) }

    /** How long the list was after each loaded page, per section, for the page markers */
    private val pageEnds = HashMap<String, TreeMap<Int, Int>>()

    /** The section that becomes the endless feed: the first portrait list that can load more. */
    fun pick(values: List<HomeViewModel.ExpandableHomepageList>): HomeViewModel.ExpandableHomepageList? =
        values.firstOrNull {
            it.hasNext && it.list.list.isNotEmpty() && !it.list.isHorizontalImages &&
                !NkRankTextView.isRankedList(it.list.name)
        }

    fun flatten(
        values: List<HomeViewModel.ExpandableHomepageList>,
        endless: HomeViewModel.ExpandableHomepageList,
        columns: Int,
        listMode: Boolean,
        source: String?,
    ): List<HomeViewModel.ExpandableHomepageList> {
        sourceName = source
        val section = endless.list.name
        val items = endless.list.list.toList()
        fun module(tag: String, list: List<SearchResponse>) = HomeViewModel.ExpandableHomepageList(
            HomePageList("$ROW_PREFIX$section#$tag", list),
            endless.currentPage,
            endless.hasNext,
        )

        // Where each page starts: (first index, page number), from the second page on
        val pageStarts = ArrayList<Pair<Int, Int>>()
        synchronized(pageEnds) {
            val ends = pageEnds.getOrPut(section) { TreeMap() }
            // A reload starts again from the first page
            if (ends.isNotEmpty() && ends.lastKey() > endless.currentPage) ends.clear()
            ends[endless.currentPage] = items.size
            var previous: Int? = null
            for ((page, end) in ends) {
                previous?.let { start -> if (end > start) pageStarts += start to page }
                previous = end
            }
        }

        val rails = values.filter { it.list.name != section }
        val spread = ArrayDeque(rails.drop(TOP_RAILS))
        val out = ArrayList(rails.take(TOP_RAILS))
        // Carries the first title so it never counts as an empty list
        out += module("$HEADER${if (listMode) 1 else 0}", items.take(1))

        val pattern = if (listMode) {
            listOf(LIST to 4, LIST to 4, LIST to 4)
        } else {
            listOf(GRID to columns, FEATURED to 1, LIST to 3, GRID to columns, WIDE to wideCountFor(columns))
        }
        var index = 0
        var step = 0
        var marker = 0
        while (index < items.size) {
            while (marker < pageStarts.size && pageStarts[marker].first <= index) {
                val (start, page) = pageStarts[marker++]
                val end = (pageStarts.getOrNull(marker)?.first ?: items.size).coerceAtMost(items.size)
                if (end > start) out += module("$MARKER$page", items.subList(start, end))
            }
            val (kind, size) = pattern[step % pattern.size]
            val end = minOf(index + size, items.size)
            out += module("$kind$index", items.subList(index, end))
            index = end
            step++
            // One of the remaining rails after every full cycle
            if (step % pattern.size == 0) spread.removeFirstOrNull()?.let { out += it }
        }

        if (endless.hasNext) {
            out += HomeViewModel.ExpandableHomepageList(
                // The page number makes it a new item after every load, so it binds (and asks) again
                HomePageList("$ROW_PREFIX$section#$LOADING${endless.currentPage}", emptyList()),
                endless.currentPage,
                true,
            )
        } else {
            // Rails the feed never reached, then "Sudah sampai bawah"
            out += spread
            out += endRow()
        }
        return out
    }
}

/** A frame whose height is 1.5x its width, for 2:3 posters in the grid. */
class NkPosterFrame @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {
    /** Height / width. 1.5 for posters, 0.5625 for 16:9 thumbnails. */
    var ratio: Float = 1.5f
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        super.onMeasure(
            widthMeasureSpec,
            MeasureSpec.makeMeasureSpec((width * ratio).toInt(), MeasureSpec.EXACTLY)
        )
    }
}
