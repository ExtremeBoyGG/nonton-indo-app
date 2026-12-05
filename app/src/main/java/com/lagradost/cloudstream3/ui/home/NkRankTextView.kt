package com.lagradost.cloudstream3.ui.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView

/**
 * Nonton Indo: big outlined rank number shown next to posters in "popular" rails.
 */
class NkRankTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatTextView(context, attrs) {

    private val strokePx = 2f * resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokePx
        paint.strokeJoin = Paint.Join.ROUND
        super.onDraw(canvas)
    }

    companion object {
        private val rankedNames = Regex(
            "(popular|populer|terpopuler|top ?\\d*|trending|most viewed|paling banyak)",
            RegexOption.IGNORE_CASE
        )

        /** Only lists that the source itself calls popular/top get rank numbers. */
        fun isRankedList(name: String?): Boolean =
            name != null && rankedNames.containsMatchIn(name)

        const val MAX_RANK = 10
    }
}
