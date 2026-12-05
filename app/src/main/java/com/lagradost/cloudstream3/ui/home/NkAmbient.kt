package com.lagradost.cloudstream3.ui.home

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.TvType

/**
 * Nonton Indo: "ambient" background color taken from the artwork that is on screen,
 * like premium streaming apps do. Colors are kept dark so white text stays readable.
 */
object NkAmbient {
    private val cache = LinkedHashMap<String, Int>()

    fun cached(key: String?): Int? = key?.let { synchronized(cache) { cache[it] } }

    /** Extracts a dark, slightly saturated tone from [bitmap] and caches it under [key]. */
    fun extract(key: String, bitmap: Bitmap, onColor: (Int) -> Unit) {
        cached(key)?.let { return onColor(it) }
        Palette.from(bitmap).maximumColorCount(16).generate { palette ->
            val swatch = palette?.darkVibrantSwatch
                ?: palette?.darkMutedSwatch
                ?: palette?.dominantSwatch
                ?: return@generate
            val color = tame(swatch.rgb)
            synchronized(cache) {
                if (cache.size > 200) cache.remove(cache.keys.first())
                cache[key] = color
            }
            onColor(color)
        }
    }

    /** Clamp brightness and saturation so the color works as a background. */
    fun tame(color: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        hsl[1] = hsl[1].coerceIn(0.25f, 0.55f)
        hsl[2] = hsl[2].coerceIn(0.12f, 0.20f)
        return ColorUtils.HSLToColor(hsl)
    }

    /** Animates the ambient color on a view whose background is a [GradientDrawable]. */
    class Painter(
        private val targets: List<Pair<View, (Int) -> IntArray>>,
        initial: Int,
    ) {
        private var current = initial
        private var animator: ValueAnimator? = null

        init {
            apply(initial)
        }

        fun animateTo(color: Int) {
            if (color == current) return
            animator?.cancel()
            val from = current
            animator = ValueAnimator.ofArgb(from, color).apply {
                duration = 450
                addUpdateListener { apply(it.animatedValue as Int) }
                start()
            }
            current = color
        }

        private fun apply(color: Int) {
            for ((view, colorsFor) in targets) {
                val bg = view.background as? GradientDrawable
                if (bg != null) {
                    bg.colors = colorsFor(color)
                } else {
                    view.background = GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        colorsFor(color)
                    )
                }
            }
        }
    }

    fun withAlpha(color: Int, alpha: Int) =
        Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    /** Short type label used above the banner title, null when it adds nothing. */
    fun typeLabelRes(type: TvType?): Int? = when (type) {
        TvType.Movie, TvType.AnimeMovie, TvType.Torrent -> R.string.nk_type_movie
        TvType.TvSeries -> R.string.nk_type_series
        TvType.Anime, TvType.OVA -> R.string.nk_type_anime
        TvType.AsianDrama -> R.string.nk_type_drama
        TvType.Cartoon -> R.string.nk_type_cartoon
        TvType.Documentary -> R.string.nk_type_documentary
        TvType.Live -> R.string.nk_type_live
        else -> null
    }
}
