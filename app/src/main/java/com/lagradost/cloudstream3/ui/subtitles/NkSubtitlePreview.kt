package com.lagradost.cloudstream3.ui.subtitles

import android.text.SpannableString
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import coil3.compose.AsyncImage
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.ui.subtitles.SubtitlesFragment.Companion.applyStyle
import com.lagradost.cloudstream3.ui.subtitles.SubtitlesFragment.Companion.setSubtitleViewStyle

/**
 * Nonton Indo: subtitle preview drawn as a scaled-down landscape player screen.
 *
 * The frame uses the device's own landscape aspect ratio, the "video" inside is
 * fitted as 16:9 or 2.39:1 (film), and the subtitle size and elevation are scaled
 * by the same factor, so what you see here matches what you get while playing.
 */
@OptIn(UnstableApi::class)
@Composable
fun NkSubtitlePreview(state: SaveCaptionStyle, text: CharSequence) {
    var film by rememberSaveable { mutableStateOf(false) }

    val config = LocalConfiguration.current
    val longSide = maxOf(config.screenWidthDp, config.screenHeightDp).toFloat()
    val shortSide = minOf(config.screenWidthDp, config.screenHeightDp).toFloat().coerceAtLeast(1f)
    // the player screen of this device, kept in a sane range
    val screenRatio = (longSide / shortSide).coerceIn(16f / 9f, 22f / 9f)
    val videoRatio = if (film) 2.39f else 16f / 9f

    val line = colorResource(R.color.nk_line)
    val accent = colorResource(R.color.nk_accent)
    val density = LocalDensity.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(screenRatio)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
                .border(1.dp, line, RoundedCornerShape(14.dp))
        ) {
            // preview height vs. the real player height (the short screen side)
            val scale = maxHeight.value / shortSide

            // the picture, letter/pillar boxed like the real player does
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .then(
                        if (videoRatio > screenRatio) Modifier.fillMaxWidth()
                        else Modifier.fillMaxHeight()
                    )
                    .aspectRatio(videoRatio)
            ) {
                AsyncImage(
                    contentDescription = stringResource(R.string.preview_background_img_des),
                    model = R.drawable.subtitles_preview_background,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // soft bottom shade and a progress line so it reads as "playing"
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66000000))))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.36f)
                    .height(2.dp)
                    .background(accent)
            )

            val scaled = state.copy(fixedTextSize = (state.fixedTextSize ?: 25f) * scale)
            val lift = with(density) { (state.elevation * scale).dp.toPx() }
            val cue = SpannableString.valueOf(text)

            AndroidView(modifier = Modifier.fillMaxSize(), factory = { context ->
                SubtitleView(context)
            }, update = { view ->
                setSubtitleViewStyle(view, scaled, false)
                view.translationY = -lift
                view.setCues(listOf(Cue.Builder().setText(cue).applyStyle(scaled).build()))
            })
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NkRatioChip("16:9", !film) { film = false }
            NkRatioChip(stringResource(R.string.nk_subs_preview_film), film) { film = true }
            Text(
                text = stringResource(R.string.nk_subs_preview_hint),
                color = colorResource(R.color.nk_text_3),
                fontSize = 12.sp,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .weight(1f)
            )
        }
    }
}

@Composable
private fun NkRatioChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(100.dp)
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(shape)
            .background(colorResource(if (selected) R.color.nk_text else R.color.nk_surface))
            .border(1.dp, colorResource(if (selected) R.color.nk_text else R.color.nk_line), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = colorResource(if (selected) R.color.nk_ink else R.color.nk_text_2)
        )
    }
}
