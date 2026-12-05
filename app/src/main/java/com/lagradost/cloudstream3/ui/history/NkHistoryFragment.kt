package com.lagradost.cloudstream3.ui.history

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.databinding.FragmentNkHistoryBinding
import com.lagradost.cloudstream3.databinding.NkHistoryHeaderBinding
import com.lagradost.cloudstream3.databinding.NkHistoryRowBinding
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.ui.BaseFragment
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_LOAD
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_PLAY_FILE
import com.lagradost.cloudstream3.ui.search.SearchClickCallback
import com.lagradost.cloudstream3.ui.search.SearchHelper
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLandscape
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.ImageLoader.loadImage
import com.lagradost.cloudstream3.utils.UIHelper.fixSystemBarsPadding
import com.lagradost.cloudstream3.utils.UIHelper.hideKeyboard
import com.lagradost.cloudstream3.utils.UIHelper.showInputMethod
import com.lagradost.cloudstream3.utils.UIHelper.toPx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

/**
 * Nonton Indo: watch history tab. Rows are grouped per day, can be filtered
 * (all / in progress / finished / movies), searched, swiped away or cleared.
 */
class NkHistoryFragment : BaseFragment<FragmentNkHistoryBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentNkHistoryBinding::inflate)
) {
    private enum class Filter(@StringRes val label: Int) {
        ALL(R.string.nk_filter_all),
        UNFINISHED(R.string.nk_filter_unfinished),
        FINISHED(R.string.nk_filter_finished),
        MOVIES(R.string.nk_filter_movies),
    }

    private var allItems: List<NkWatchHistory.Item> = emptyList()
    private var filter = Filter.ALL
    private var query = ""

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(
            view,
            padBottom = isLandscape(),
            padLeft = isLayout(TV or EMULATOR)
        )
    }

    override fun onBindingCreated(binding: FragmentNkHistoryBinding) {
        val adapter = NkHistoryAdapter(
            onClick = { view, item -> open(view, item, details = false) },
            onLongClick = { view, item -> open(view, item, details = true) },
        )
        binding.historyList.layoutManager = LinearLayoutManager(binding.root.context)
        binding.historyList.adapter = adapter
        attachSwipeToDelete(binding.historyList, adapter)

        val inflater = LayoutInflater.from(binding.root.context)
        Filter.entries.forEach { f ->
            val chip = inflater.inflate(
                R.layout.nk_library_tab_chip,
                binding.historyFilters,
                false
            ) as TextView
            chip.setText(f.label)
            chip.tag = f
            chip.isFocusable = true
            (chip.layoutParams as? ViewGroup.MarginLayoutParams)?.marginEnd = 8.toPx
            chip.setOnClickListener {
                filter = f
                updateChips()
                render()
            }
            binding.historyFilters.addView(chip)
        }
        updateChips()

        binding.historySearchToggle.setOnClickListener {
            toggleSearch(!binding.historySearchHolder.isVisible)
        }
        binding.historySearchClose.setOnClickListener { toggleSearch(false) }
        binding.historySearchInput.doOnTextChanged { text, _, _, _ ->
            query = text?.toString()?.trim().orEmpty()
            render()
        }
        binding.historyClear.setOnClickListener { confirmClear(it.context) }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        if (view == null) return
        viewLifecycleOwner.lifecycleScope.launch {
            val items = try {
                withContext(Dispatchers.IO) { NkWatchHistory.loadItems() }
            } catch (t: Throwable) {
                logError(t)
                emptyList()
            }
            allItems = items
            render()
        }
    }

    private fun updateChips() {
        val chips = binding?.historyFilters ?: return
        for (i in 0 until chips.childCount) {
            val chip = chips.getChildAt(i)
            chip.isSelected = chip.tag == filter
        }
    }

    private fun toggleSearch(show: Boolean) {
        val binding = binding ?: return
        binding.historySearchHolder.isVisible = show
        if (show) {
            binding.historySearchInput.requestFocus()
            showInputMethod(binding.historySearchInput)
        } else {
            binding.historySearchInput.setText("")
            hideKeyboard()
        }
    }

    private fun render() {
        val binding = binding ?: return
        val shown = allItems.filter { item ->
            when (filter) {
                Filter.ALL -> true
                Filter.UNFINISHED -> !item.finished
                Filter.FINISHED -> item.finished
                Filter.MOVIES -> item.isMovie
            } && (query.isEmpty() || item.name.contains(query, ignoreCase = true))
        }

        val rows = mutableListOf<NkHistoryRow>()
        var lastBucket = 0
        val startOfToday = startOfToday()
        for (item in shown) {
            val bucket = bucketOf(item.entry.updateTime, startOfToday)
            if (bucket != lastBucket) {
                rows += NkHistoryRow.Header(bucket)
                lastBucket = bucket
            }
            rows += NkHistoryRow.Entry(
                item,
                showClock = bucket == R.string.nk_history_today || bucket == R.string.nk_history_yesterday
            )
        }

        (binding.historyList.adapter as? NkHistoryAdapter)?.submitList(rows)
        binding.historyEmpty.isVisible = rows.isEmpty()
        binding.historyEmptyText.setText(
            if (allItems.isEmpty()) R.string.nk_history_empty else R.string.nk_history_empty_filtered
        )
        binding.historyClear.isVisible = allItems.isNotEmpty()
    }

    private fun open(view: View, item: NkWatchHistory.Item, details: Boolean) {
        val card = DataStoreHelper.ResumeWatchingResult(
            name = item.name,
            url = item.url,
            apiName = item.apiName,
            type = item.entry.type,
            posterUrl = item.entry.poster,
            watchPos = item.pos,
            id = item.episodeId,
            parentId = item.entry.parentId,
            episode = item.episode,
            season = item.season,
            isFromDownload = item.fromDownload,
        )
        // finished titles open their page, everything else continues where it stopped
        val play = !details && !item.finished && item.episodeId != null
        SearchHelper.handleSearchClickCallback(
            SearchClickCallback(
                if (play) SEARCH_ACTION_PLAY_FILE else SEARCH_ACTION_LOAD,
                view,
                -1,
                card
            )
        )
    }

    private fun removeWithUndo(item: NkWatchHistory.Item) {
        NkWatchHistory.remove(item.entry.parentId)
        allItems = allItems.filter { it.entry.parentId != item.entry.parentId }
        render()
        val root = binding?.root ?: return
        val ctx = root.context
        Snackbar.make(root, R.string.nk_history_removed, Snackbar.LENGTH_LONG)
            .setBackgroundTint(ContextCompat.getColor(ctx, R.color.nk_surface_2))
            .setTextColor(ContextCompat.getColor(ctx, R.color.nk_text))
            .setActionTextColor(ContextCompat.getColor(ctx, R.color.nk_accent))
            .setAction(R.string.nk_undo) {
                NkWatchHistory.put(item.entry)
                reload()
            }
            .show()
    }

    private fun confirmClear(context: Context) {
        AlertDialog.Builder(context, R.style.AlertDialogCustom)
            .setTitle(R.string.nk_history_clear_title)
            .setMessage(R.string.nk_history_clear_msg)
            .setPositiveButton(R.string.delete) { _, _ ->
                NkWatchHistory.clear()
                allItems = emptyList()
                render()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun attachSwipeToDelete(list: RecyclerView, adapter: NkHistoryAdapter) {
        val ctx = list.context
        val paint = Paint().apply {
            color = ContextCompat.getColor(ctx, R.color.nk_accent)
            alpha = 60
        }
        val icon = ContextCompat.getDrawable(ctx, R.drawable.ic_baseline_delete_outline_24)
            ?.mutate()?.apply { setTint(ContextCompat.getColor(ctx, R.color.nk_text)) }
        val iconSize = 22.toPx
        val iconMargin = 24.toPx

        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            0,
            ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ) = false

            override fun getSwipeDirs(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ): Int = if (viewHolder is NkHistoryAdapter.RowHolder) {
                super.getSwipeDirs(recyclerView, viewHolder)
            } else 0

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val row = adapter.currentList.getOrNull(viewHolder.bindingAdapterPosition)
                        as? NkHistoryRow.Entry ?: return
                removeWithUndo(row.item)
            }

            override fun onChildDraw(
                c: Canvas,
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                dX: Float,
                dY: Float,
                actionState: Int,
                isCurrentlyActive: Boolean
            ) {
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX != 0f) {
                    val v = viewHolder.itemView
                    if (dX > 0) {
                        c.drawRect(v.left.toFloat(), v.top.toFloat(), v.left + dX, v.bottom.toFloat(), paint)
                    } else {
                        c.drawRect(v.right + dX, v.top.toFloat(), v.right.toFloat(), v.bottom.toFloat(), paint)
                    }
                    if (icon != null && kotlin.math.abs(dX) > iconMargin * 2) {
                        val top = v.top + (v.height - iconSize) / 2
                        val left = if (dX > 0) v.left + iconMargin else v.right - iconMargin - iconSize
                        icon.setBounds(left, top, left + iconSize, top + iconSize)
                        icon.draw(c)
                    }
                }
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
            }
        }).attachToRecyclerView(list)
    }

    companion object {
        private const val DAY_MS = 86_400_000L

        fun startOfToday(): Long = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        @StringRes
        fun bucketOf(time: Long, startOfToday: Long): Int = when {
            time >= startOfToday -> R.string.nk_history_today
            time >= startOfToday - DAY_MS -> R.string.nk_history_yesterday
            time >= startOfToday - 6 * DAY_MS -> R.string.nk_history_this_week
            else -> R.string.nk_history_older
        }

        /** "S2 · E3 · sisa 12 mnt", "E28 · Selesai", "Film · Berikutnya" */
        fun metaText(context: Context, item: NkWatchHistory.Item): String {
            val parts = mutableListOf<String>()
            if (item.isMovie) {
                parts += context.getString(R.string.nk_movie)
            } else {
                item.season?.takeIf { it > 0 }?.let { parts += "S$it" }
                item.episode?.let { parts += "E$it" }
            }
            when {
                item.finished -> parts += context.getString(R.string.nk_finished)
                item.upNext -> parts += context.getString(R.string.nk_up_next)
                else -> item.minutesLeft?.let { parts += context.getString(R.string.nk_min_left, it) }
            }
            return parts.joinToString(" · ")
        }

        /** "Baru saja", "12 mnt lalu", "3 jam lalu", "Kemarin", "4 hari lalu" */
        fun relativeTime(context: Context, time: Long): String {
            val diff = (System.currentTimeMillis() - time).coerceAtLeast(0)
            val minutes = diff / 60_000L
            val today = startOfToday()
            return when {
                minutes < 1 -> context.getString(R.string.nk_ago_just_now)
                minutes < 60 -> context.getString(R.string.nk_ago_minutes, minutes.toInt())
                time >= today -> context.getString(R.string.nk_ago_hours, (minutes / 60).toInt())
                time >= today - DAY_MS -> context.getString(R.string.nk_history_yesterday)
                else -> context.getString(R.string.nk_ago_days, ((today - time) / DAY_MS + 1).toInt())
            }
        }

        fun clockText(context: Context, time: Long, sameDay: Boolean): String {
            return try {
                if (sameDay) {
                    android.text.format.DateFormat.getTimeFormat(context).format(Date(time))
                } else {
                    val locale = context.resources.configuration.locales[0]
                    SimpleDateFormat("EEE, d MMM", locale).format(Date(time))
                }
            } catch (t: Throwable) {
                logError(t)
                ""
            }
        }
    }
}

sealed class NkHistoryRow {
    data class Header(@StringRes val label: Int) : NkHistoryRow()
    data class Entry(val item: NkWatchHistory.Item, val showClock: Boolean) : NkHistoryRow()
}

class NkHistoryAdapter(
    private val onClick: (View, NkWatchHistory.Item) -> Unit,
    private val onLongClick: (View, NkWatchHistory.Item) -> Unit,
) : ListAdapter<NkHistoryRow, RecyclerView.ViewHolder>(Diff) {

    class HeaderHolder(val binding: NkHistoryHeaderBinding) : RecyclerView.ViewHolder(binding.root)
    class RowHolder(val binding: NkHistoryRowBinding) : RecyclerView.ViewHolder(binding.root)

    private object Diff : DiffUtil.ItemCallback<NkHistoryRow>() {
        override fun areItemsTheSame(oldItem: NkHistoryRow, newItem: NkHistoryRow): Boolean =
            when {
                oldItem is NkHistoryRow.Header && newItem is NkHistoryRow.Header -> oldItem.label == newItem.label
                oldItem is NkHistoryRow.Entry && newItem is NkHistoryRow.Entry ->
                    oldItem.item.entry.parentId == newItem.item.entry.parentId
                else -> false
            }

        override fun areContentsTheSame(oldItem: NkHistoryRow, newItem: NkHistoryRow): Boolean =
            oldItem == newItem
    }

    override fun getItemViewType(position: Int): Int =
        if (getItem(position) is NkHistoryRow.Header) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == 0) {
            HeaderHolder(NkHistoryHeaderBinding.inflate(inflater, parent, false))
        } else {
            RowHolder(NkHistoryRowBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is NkHistoryRow.Header -> (holder as? HeaderHolder)?.binding?.historyHeaderText?.setText(row.label)
            is NkHistoryRow.Entry -> (holder as? RowHolder)?.binding?.apply {
                val ctx = root.context
                val item = row.item
                historyTitle.text = item.name
                historyMeta.text = NkHistoryFragment.metaText(ctx, item)
                historySub.text = listOf(
                    NkHistoryFragment.clockText(ctx, item.entry.updateTime, row.showClock),
                    item.apiName
                ).filter { it.isNotBlank() }.joinToString(" · ")
                historyThumb.loadImage(item.entry.poster)
                val progress = item.progressPercent
                historyProgress.isVisible = progress > 0
                historyProgress.progress = progress
                historyPlay.isVisible = !item.finished
                root.setOnClickListener { onClick(it, item) }
                root.setOnLongClickListener {
                    onLongClick(it, item)
                    true
                }
            }
        }
    }
}
