package com.lagradost.cloudstream3.ui.home

import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.utils.AppContextUtils.filterProviderByPreferredMedia

/**
 * Nonton Indo: a horizontal row of every installed source on the home page,
 * so switching source is a single tap instead of a dropdown dialog.
 */
object NkSourceChips {
    fun populate(
        scroll: HorizontalScrollView,
        strip: LinearLayout,
        currentName: String?,
        onPick: (String) -> Unit,
        onMore: (View) -> Unit,
    ) {
        val context = strip.context
        val apis = context.filterProviderByPreferredMedia()
            .map { it.name }
            .distinct()
            .sortedWith(compareBy<String>({ it != currentName }, { it.lowercase() }))

        strip.removeAllViews()
        scroll.isVisible = apis.isNotEmpty()
        if (apis.isEmpty()) return

        val density = context.resources.displayMetrics.density
        val font = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)

        fun chip(text: String, selected: Boolean): TextView = TextView(context).apply {
            this.text = text
            textSize = 12f
            typeface = Typeface.create(font, if (selected) Typeface.BOLD else Typeface.NORMAL)
            gravity = Gravity.CENTER
            minHeight = (34 * density).toInt()
            setPadding((14 * density).toInt(), 0, (14 * density).toInt(), 0)
            setTextColor(
                ContextCompat.getColor(context, if (selected) R.color.nk_ink else R.color.nk_text_2)
            )
            background = ContextCompat.getDrawable(
                context,
                if (selected) R.drawable.nk_bg_chip_selected else R.drawable.nk_bg_chip
            )
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = (8 * density).toInt() }
        }

        apis.forEach { name ->
            val selected = name == currentName
            strip.addView(chip(name, selected).apply {
                contentDescription = name
                setOnClickListener { if (!selected) onPick(name) }
            })
        }
        // Pinning, random and "none" stay in the original picker
        strip.addView(chip("•••", false).apply {
            contentDescription = context.getString(R.string.home_change_provider_img_des)
            setOnClickListener { onMore(it) }
        })
        scroll.post { scroll.scrollTo(0, 0) }
    }
}
