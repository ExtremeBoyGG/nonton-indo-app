package com.lagradost.cloudstream3.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.lagradost.cloudstream3.R

/**
 * Nonton Indo: a simple bottom action sheet (handle, optional title, icon rows).
 * Used for secondary actions so the screens themselves can stay minimal.
 */
object NkActionSheet {
    data class Item(
        @DrawableRes val icon: Int,
        val label: String,
        val onClick: () -> Unit,
    )

    fun show(context: Context, title: String?, items: List<Item>, immersive: Boolean = false) {
        if (items.isEmpty()) return
        val dialog = BottomSheetDialog(context)
        dialog.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val text = ContextCompat.getColor(context, R.color.nk_text)
        val jakarta = runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull()
        val radius = dp(22).toFloat()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(16))
            background = GradientDrawable().apply {
                setColor(ContextCompat.getColor(context, R.color.nk_surface))
                cornerRadii = floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)
            }
        }

        root.addView(View(context).apply {
            background = GradientDrawable().apply {
                setColor(ContextCompat.getColor(context, R.color.nk_line))
                cornerRadius = dp(2).toFloat()
            }
        }, LinearLayout.LayoutParams(dp(36), dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(6)
        })

        if (!title.isNullOrBlank()) {
            root.addView(TextView(context).apply {
                this.text = title
                setTextColor(text)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                typeface = jakarta
                paint.isFakeBoldText = true
                maxLines = 2
                setPadding(dp(20), dp(10), dp(20), dp(8))
            })
        }

        val outValue = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)

        for (item in items) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(20), 0, dp(20), 0)
                setBackgroundResource(outValue.resourceId)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    dialog.dismiss()
                    item.onClick()
                }
            }
            row.addView(ImageView(context).apply {
                setImageResource(item.icon)
                imageTintList = ColorStateList.valueOf(text)
            }, LinearLayout.LayoutParams(dp(22), dp(22)))
            row.addView(TextView(context).apply {
                this.text = item.label
                setTextColor(text)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = jakarta
                includeFontPadding = false
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(16)
            })
            root.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)))
        }

        dialog.setContentView(root)
        dialog.setOnShowListener {
            // let our rounded background show instead of the default sheet surface
            (root.parent as? View)?.setBackgroundColor(Color.TRANSPARENT)
        }
        if (immersive) {
            // keep the player fullscreen: show without focus so the system bars stay hidden
            val window = dialog.window
            val host = (context as? android.app.Activity)?.window
                ?: (context as? android.content.ContextWrapper)?.baseContext?.let { it as? android.app.Activity }?.window
            window?.setFlags(
                android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            )
            @Suppress("DEPRECATION")
            host?.decorView?.systemUiVisibility?.let { window?.decorView?.systemUiVisibility = it }
            dialog.show()
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            return
        }
        dialog.show()
    }
}
