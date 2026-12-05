package com.lagradost.cloudstream3.ui.home

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.max
import kotlin.math.min

/**
 * Nonton Indo: segmented progress indicator for the home hero banner.
 *
 * Shows up to [MAX_SEGMENTS] thin bars. The active bar fills over [durationMs];
 * when it is full [onFinished] is called so the banner can move to the next item.
 */
class HeroIndicatorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    companion object {
        const val MAX_SEGMENTS = 6
    }

    var durationMs: Long = 6000L
    var onFinished: (() -> Unit)? = null

    private var count = 0
    private var active = 0
    private var progress = 0f
    private var animator: ValueAnimator? = null

    private val density = resources.displayMetrics.density
    private val gap = 6f * density
    private val radius = 1.5f * density
    private val rect = RectF()

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x38FFFFFF }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }

    fun setCount(newCount: Int) {
        if (newCount == count) return
        count = max(newCount, 0)
        active = active.coerceIn(0, max(count - 1, 0))
        invalidate()
    }

    /** Select [position] and start filling it (when [animate] is true). */
    fun setActive(position: Int, animate: Boolean = true) {
        active = position.coerceIn(0, max(count - 1, 0))
        animator?.cancel()
        progress = 0f
        if (animate && count > 1) {
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = durationMs
                interpolator = LinearInterpolator()
                addUpdateListener {
                    progress = it.animatedValue as Float
                    invalidate()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(animation: android.animation.Animator) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (!cancelled) onFinished?.invoke()
                    }
                })
                start()
            }
        }
        invalidate()
    }

    fun pause() {
        animator?.pause()
    }

    fun resume() {
        animator?.resume()
    }

    fun stop() {
        animator?.cancel()
        animator = null
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (count <= 1) return
        val segments = min(count, MAX_SEGMENTS)
        // Keep the active item inside a sliding window when there are many items
        val windowStart = (active - segments / 2).coerceIn(0, count - segments)
        val activeIndex = active - windowStart

        val h = height.toFloat()
        val w = (width - paddingLeft - paddingRight - gap * (segments - 1)) / segments
        var x = paddingLeft.toFloat()
        for (i in 0 until segments) {
            rect.set(x, 0f, x + w, h)
            canvas.drawRoundRect(rect, radius, radius, trackPaint)
            val fill = when {
                i < activeIndex -> 1f
                i == activeIndex -> progress
                else -> 0f
            }
            if (fill > 0f) {
                rect.set(x, 0f, x + w * fill, h)
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
            }
            x += w + gap
        }
    }
}
