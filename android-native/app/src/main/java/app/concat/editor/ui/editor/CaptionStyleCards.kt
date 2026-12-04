// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.concat.editor.R
import app.concat.editor.api.CaptionStyleCard
import app.concat.editor.ui.theme.ConcatColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material3.Text

private val CAPTION_STYLE_NAMES: Map<String, Int> = mapOf(
    "captionStyle.classic" to R.string.captionStyle_classic, "captionStyle.highlight" to R.string.captionStyle_highlight,
    "captionStyle.box" to R.string.captionStyle_box, "captionStyle.pop" to R.string.captionStyle_pop,
    "captionStyle.subtle" to R.string.captionStyle_subtle, "captionStyle.karaoke" to R.string.captionStyle_karaoke,
    "captionStyle.flash" to R.string.captionStyle_flash,
)

/** The engine's style previews, animated while the card is selected. */
@Composable
internal fun CaptionStyleCards(styles: List<CaptionStyleCard>, picked: String, onPick: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (style in styles) {
            val chosen = style.id == picked
            Column(
                Modifier.width(128.dp).clip(RoundedCornerShape(10.dp)).clickable { onPick(style.id) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val frame = Modifier.width(128.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp))
                    .border(if (chosen) 2.dp else 1.dp, if (chosen) ConcatColors.accent else ConcatColors.line, RoundedCornerShape(10.dp))
                CaptionCardPicture(style, playing = chosen, modifier = frame)
                Text(
                    style.nameKey?.let(CAPTION_STYLE_NAMES::get)?.let { stringResource(it) } ?: style.name,
                    color = if (chosen) ConcatColors.fg else ConcatColors.fgMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CaptionCardPicture(style: CaptionStyleCard, playing: Boolean, modifier: Modifier) {
    val still = remember(style.preview) { style.preview?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() } }
    val frames = remember(style.frames) {
        style.frames.map { frame ->
            Triple(
                BitmapFactory.decodeFile(frame.base)?.asImageBitmap(),
                frame.word?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() },
                frame.focus,
            )
        }
    }
    var step by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(playing, frames) {
        step = 0
        if (!playing || frames.isEmpty()) return@LaunchedEffect
        while (true) {
            progress.snapTo(0f)
            launch {
                progress.animateTo(1f, tween((maxOf(style.motionSeconds, 0.22) * 1000).toInt(), easing = LinearEasing))
            }
            delay(520)
            step = (step + 1) % frames.size
        }
    }
    val now = frames.getOrNull(step)?.takeIf { playing }
    val base = now?.first ?: still
    Box(modifier.background(ConcatColors.launchRaised)) {
        if (base != null) {
            Image(base, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
        val word = now?.second
        val focus = now?.third
        if (word != null && focus != null && focus.size == 4) {
            val motion = captionWordMotion(style.motion, progress.value)
            Image(
                word,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = motion.scale
                    scaleY = motion.scale
                    transformOrigin = TransformOrigin(focus[0] + focus[2] / 2, focus[1] + focus[3] / 2)
                    translationY = motion.drop * focus[3] * size.height
                    alpha = motion.alpha
                },
            )
        }
    }
}

private data class CaptionWordMotion(val scale: Float, val drop: Float, val alpha: Float)

private fun captionWordMotion(motion: String?, p: Float): CaptionWordMotion {
    fun easeOut(x: Float) = 1 - (1 - x) * (1 - x)
    fun easeIn(x: Float) = x * x
    fun ease(x: Float) = x * x * (3 - 2 * x)
    val scale = if (motion != "pop") 1f
        else if (p < 0.6f) 0.7f + 0.38f * easeOut(p / 0.6f)
        else 1.08f - 0.08f * ease((p - 0.6f) / 0.4f)
    val drop = when (motion) {
        "bounce" -> when {
            p < 0.5f -> -0.45f * (1 - easeIn(p / 0.5f))
            p < 0.75f -> -0.135f * easeOut((p - 0.5f) / 0.25f)
            else -> -0.135f * (1 - easeIn((p - 0.75f) / 0.25f))
        }
        "rise" -> 0.35f * (1 - easeOut(p))
        else -> 0f
    }
    val alpha = if (motion == "rise" || motion == "fade") easeOut(p) else 1f
    return CaptionWordMotion(scale, drop, alpha)
}
