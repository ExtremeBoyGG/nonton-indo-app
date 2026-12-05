package com.lagradost.cloudstream3.ui.search

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.databinding.NkRailPageCardBinding
import com.lagradost.cloudstream3.databinding.NkRailPageRowBinding
import com.lagradost.cloudstream3.databinding.NkSearchGroupHeaderBinding
import com.lagradost.cloudstream3.ui.home.HomeViewModel
import com.lagradost.cloudstream3.ui.home.NkRailPage
import com.lagradost.cloudstream3.ui.home.NkRailPageAdapter

/**
 * Nonton Indo: search results grouped per source (phone).
 * Each source gets a header ("Otakudesu · 12 hasil", "Lihat semua ›") and its first results,
 * as list rows or as a poster grid. "Lihat semua" opens the full "Semua" page of that source.
 */
class NkSearchResultsAdapter(
    private val clickCallback: (SearchClickCallback) -> Unit,
    private val expandCallback: (HomeViewModel.ExpandableHomepageList) -> Unit,
) : ListAdapter<NkSearchResultsAdapter.Row, NkSearchResultsAdapter.Holder>(Diff) {
    companion object {
        private const val HEADER = 1
        private const val GRID = 2
        private const val LIST = 3

        /** Results shown per source before "Lihat semua" */
        private const val LIST_PER_SOURCE = 4
    }

    sealed class Row {
        data class Header(val group: HomeViewModel.ExpandableHomepageList, val more: Boolean) : Row()
        data class Card(
            val source: String,
            val card: SearchResponse,
            val state: NkRailPage.TitleState?,
        ) : Row()
    }

    private object Diff : DiffUtil.ItemCallback<Row>() {
        override fun areItemsTheSame(oldItem: Row, newItem: Row): Boolean = when {
            oldItem is Row.Header && newItem is Row.Header ->
                oldItem.group.list.name == newItem.group.list.name

            oldItem is Row.Card && newItem is Row.Card ->
                oldItem.source == newItem.source && oldItem.card.url == newItem.card.url

            else -> false
        }

        @SuppressLint("DiffUtilEquals")
        override fun areContentsTheSame(oldItem: Row, newItem: Row): Boolean = oldItem == newItem
    }

    class Holder(val binding: ViewBinding) : RecyclerView.ViewHolder(binding.root)

    var listMode = true
        private set

    /** Grid columns; two rows of posters are shown per source */
    var columns = 3
        private set

    private var groups: List<HomeViewModel.ExpandableHomepageList> = emptyList()
    private var states: Map<String, NkRailPage.TitleState> = emptyMap()

    val totalResults: Int get() = groups.sumOf { it.list.list.size }
    val sourceCount: Int get() = groups.count { it.list.list.isNotEmpty() }

    fun submitGroups(newGroups: List<HomeViewModel.ExpandableHomepageList>) {
        groups = newGroups
        rebuild()
    }

    fun setStates(newStates: Map<String, NkRailPage.TitleState>) {
        states = newStates
        rebuild()
    }

    @SuppressLint("NotifyDataSetChanged")
    fun setMode(list: Boolean, columns: Int) {
        val changed = list != listMode || columns != this.columns
        listMode = list
        this.columns = columns
        if (changed) {
            rebuild()
            notifyDataSetChanged()
        }
    }

    private fun rebuild() {
        val perSource = if (listMode) LIST_PER_SOURCE else columns * 2
        val rows = ArrayList<Row>()
        for (group in groups) {
            val list = group.list.list
            if (list.isEmpty()) continue
            rows += Row.Header(group, more = list.size > perSource || group.hasNext)
            list.take(perSource).forEach { card ->
                rows += Row.Card(group.list.name, card, states[NkRailPage.keyOf(card.url)])
            }
        }
        submitList(rows)
    }

    fun isFullSpan(position: Int): Boolean =
        listMode || (position in 0 until itemCount && getItem(position) is Row.Header)

    override fun getItemViewType(position: Int): Int = when {
        getItem(position) is Row.Header -> HEADER
        listMode -> LIST
        else -> GRID
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val inflater = LayoutInflater.from(parent.context)
        return Holder(
            when (viewType) {
                HEADER -> NkSearchGroupHeaderBinding.inflate(inflater, parent, false)
                LIST -> NkRailPageRowBinding.inflate(inflater, parent, false)
                else -> NkRailPageCardBinding.inflate(inflater, parent, false)
            }
        )
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        when (val row = getItem(position)) {
            is Row.Header -> (holder.binding as? NkSearchGroupHeaderBinding)?.let { b ->
                val ctx = b.root.context
                val density = ctx.resources.displayMetrics.density
                val group = row.group
                val n = group.list.list.size
                b.nkSearchGroupName.text = group.list.name
                b.nkSearchGroupCount.text = ctx.getString(
                    R.string.nk_n_results,
                    if (group.hasNext) "$n+" else n.toString()
                )
                // the grid already has 11dp side padding on the list
                b.root.updatePadding(
                    left = ((if (listMode) 16 else 5) * density).toInt(),
                    right = ((if (listMode) 8 else 0) * density).toInt(),
                )
                b.nkSearchGroupMore.isVisible = row.more
                b.nkSearchGroupMore.setOnClickListener { expandCallback(group) }
                b.root.setOnClickListener { if (row.more) expandCallback(group) }
            }

            is Row.Card -> when (val b = holder.binding) {
                is NkRailPageCardBinding ->
                    NkRailPageAdapter.bindCard(b, row.card, row.state, position, false, clickCallback)

                is NkRailPageRowBinding ->
                    NkRailPageAdapter.bindRow(b, row.card, 0, row.state, position, false, clickCallback)
            }
        }
    }
}
