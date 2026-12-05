package com.lagradost.cloudstream3.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isGone
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.databinding.HomeScrollViewBinding
import com.lagradost.cloudstream3.databinding.HomeScrollViewTvBinding
import com.lagradost.cloudstream3.ui.BaseDiffCallback
import com.lagradost.cloudstream3.ui.NoStateAdapter
import com.lagradost.cloudstream3.ui.ViewHolderState
import com.lagradost.cloudstream3.ui.result.ResultFragment.bindLogo
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.utils.AppContextUtils.html
import com.lagradost.cloudstream3.utils.ImageLoader.loadImage
import coil3.request.allowHardware
import coil3.toBitmap

class HomeScrollAdapter(
    val callback: ((View, Int, LoadResponse) -> Unit),
    /** Nonton Indo: called with the ambient color extracted from an item's artwork */
    val colorCallback: ((LoadResponse, Int) -> Unit)? = null,
) : NoStateAdapter<LoadResponse>(diffCallback = BaseDiffCallback(itemSame = { a, b ->
    a.uniqueUrl == b.uniqueUrl && a.name == b.name
})) {
    var hasMoreItems: Boolean = false

    override fun onCreateContent(parent: ViewGroup): ViewHolderState<Any> {
        val inflater = LayoutInflater.from(parent.context)
        val binding = if (isLayout(TV or EMULATOR)) {
            HomeScrollViewTvBinding.inflate(inflater, parent, false)
        } else {
            HomeScrollViewBinding.inflate(inflater, parent, false)
        }

        return ViewHolderState(binding)
    }

    override fun onClearView(holder: ViewHolderState<Any>) {
        when (val binding = holder.view) {
            is HomeScrollViewBinding -> {
                clearImage(binding.homeScrollPreview)
            }

            is HomeScrollViewTvBinding -> {
                clearImage(binding.homeScrollPreview)
            }
        }
    }

    override fun onBindContent(
        holder: ViewHolderState<Any>,
        item: LoadResponse,
        position: Int,
    ) {
        val binding = holder.view
        // Nonton Indo: a recycled page can keep the parallax padding from its old position
        // (HomeScrollTransformer), which showed the hero shifted half off screen.
        holder.itemView.setPadding(0, 0, 0, 0)

        val posterUrl = item.backgroundPosterUrl ?: item.posterUrl

        when (binding) {
            is HomeScrollViewBinding -> {
                val ambientKey = posterUrl
                binding.homeScrollPreview.loadImage(posterUrl, item.posterHeaders) {
                    // Nonton Indo: software bitmap so Palette can read the pixels
                    allowHardware(false)
                    listener(onSuccess = { _, result ->
                        if (ambientKey != null) {
                            val bitmap = result.image.toBitmap()
                            NkAmbient.extract(ambientKey, bitmap) { color ->
                                colorCallback?.invoke(item, color)
                            }
                        }
                    })
                }
                binding.homeScrollPreviewKicker.apply {
                    val context = context
                    val parts = listOfNotNull(
                        NkAmbient.typeLabelRes(item.type)?.let { context.getString(it) },
                        item.year?.toString()
                    )
                    text = parts.joinToString(" · ")
                    isGone = parts.isEmpty()
                }
                binding.homeScrollPreviewTags.apply {
                    text = item.tags?.take(3)?.joinToString(" · ") ?: ""
                    isGone = item.tags.isNullOrEmpty()
                    maxLines = 1
                }
                binding.homeScrollPreviewTitle.text = item.name.html()

                bindLogo(
                    url = item.logoUrl,
                    headers = item.posterHeaders,
                    titleView = binding.homeScrollPreviewTitle,
                    logoView = binding.homePreviewLogo
                )
            }

            is HomeScrollViewTvBinding -> {
                binding.homeScrollPreview.isFocusable = false
                binding.homeScrollPreview.setOnClickListener { view ->
                    callback.invoke(view ?: return@setOnClickListener, position, item)
                }
                binding.homeScrollPreview.loadImage(posterUrl, item.posterHeaders)
            }
        }
    }
}
