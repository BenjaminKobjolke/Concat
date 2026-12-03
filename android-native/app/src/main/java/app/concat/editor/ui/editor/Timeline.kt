// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import androidx.compose.animation.core.Animatable
import app.concat.editor.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.concat.editor.api.ClipKind
import app.concat.editor.api.ProjectView
import app.concat.editor.media.MediaCache
import app.concat.editor.ui.icons.ConcatIcons
import app.concat.editor.ui.theme.ConcatColors
import app.concat.editor.ui.theme.Motion
import kotlinx.coroutines.Job

/** Where a dragged clip lands: a lane that exists, or a new one above or below them all. */
sealed interface LaneTarget {
    data class Existing(val trackId: String) : LaneTarget
    data object NewTop : LaneTarget
    data object NewBottom : LaneTarget
}

/** What a finger is doing to a clip right now, drawn over the edit until it lifts. */
internal data class DragPreview(
    val clipId: String,
    val start: Double,
    val duration: Double,
    /** Display row: -1 above the lanes (a new top lane), `rows` below them. */
    val row: Int,
    val snappedAt: Double?,
)

internal const val MIN_LENGTH = 1.0 / 60

/**
 * The timeline: the playhead fixed at the centre and the edit sliding under
 * it. A drag scrubs and flings, a pinch zooms, a tap selects the clip under
 * the finger (or nothing). A long press on a clip picks it up to move it,
 * onto another lane or past the top or bottom one for a new lane; the
 * selected clip's handles trim its ends. Moves and trims snap to the
 * playhead and to the other clips' edges, with a tick of haptics.
 *
 * The main track is tiled with filmstrips (`media.filmstrip`), sound with
 * its waveform (`media.peaks`); a cover square and the track's sound switch
 * sit before it, a "+" after it, and a transition button on every cut.
 */
@Composable
fun Timeline(
    view: ProjectView,
    projectPath: String,
    media: MediaCache,
    position: Double,
    selected: String?,
    onScrub: (Double) -> Unit,
    onSelect: (String?) -> Unit,
    onMove: (clipId: String, start: Double, target: LaneTarget) -> Unit,
    onTrim: (clipId: String, edge: String, delta: Double) -> Unit,
    onAddMedia: () -> Unit,
    onTransition: (nextClipId: String) -> Unit,
    onMuteTrack: (trackId: String, muted: Boolean) -> Unit,
    onCover: () -> Unit,
    modifier: Modifier = Modifier,
    cover: ImageBitmap? = null,
) {
    val pxPerSecond = remember { mutableFloatStateOf(0f) }
    val drag = remember { mutableStateOf<DragPreview?>(null) }
    val fling = remember { mutableStateOf<Job?>(null) }
    /** Vertical scroll when the lanes overflow; null follows the main track. */
    val scrollY = remember { mutableStateOf<Float?>(null) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    val words = MainWords(
        cover = stringResource(R.string.phoneCover_title),
        muted = stringResource(R.string.phoneTimeline_muted),
        sound = stringResource(R.string.voice_sound),
        addMedia = stringResource(R.string.phoneTimeline_addMedia),
    )
    val currentView by rememberUpdatedState(view)
    val currentPosition by rememberUpdatedState(position)
    val currentSelected by rememberUpdatedState(selected)
    val scrub by rememberUpdatedState(onScrub)
    val choose by rememberUpdatedState(onSelect)
    val move by rememberUpdatedState(onMove)
    val trim by rememberUpdatedState(onTrim)
    val addMedia by rememberUpdatedState(onAddMedia)
    val transition by rememberUpdatedState(onTransition)
    val muteTrack by rememberUpdatedState(onMuteTrack)
    val openCover by rememberUpdatedState(onCover)

    // The selection fades in; the playhead's knob springs while a finger is down.
    val selection = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected != null) {
            selection.snapTo(0f)
            selection.animateTo(1f, Motion.tweenShort())
        }
    }
    val knob = remember { Animatable(0f) }

    val glyphs = TimelineGlyphs(
        text = rememberVectorPainter(ConcatIcons.TextMark),
        music = rememberVectorPainter(ConcatIcons.Music),
        image = rememberVectorPainter(ConcatIcons.Image),
        film = rememberVectorPainter(ConcatIcons.Film),
        transition = rememberVectorPainter(ConcatIcons.Transition),
        sparkle = rememberVectorPainter(ConcatIcons.Sparkle),
        plus = rememberVectorPainter(ConcatIcons.Plus),
        volume = rememberVectorPainter(ConcatIcons.Volume),
        volumeOff = rememberVectorPainter(ConcatIcons.VolumeOff),
        filter = rememberVectorPainter(ConcatIcons.Filter),
        shapes = rememberVectorPainter(ConcatIcons.Shapes),
    )

    Canvas(
        modifier
            .fillMaxSize()
            .timelineInteraction(
                TimelineInteractionState(
                    pxPerSecond = pxPerSecond,
                    drag = drag,
                    fling = fling,
                    scrollY = scrollY,
                    scope = scope,
                    haptics = haptics,
                    knob = knob,
                    currentView = currentView,
                    currentPosition = currentPosition,
                    currentSelected = currentSelected,
                    scrub = scrub,
                    choose = choose,
                    move = move,
                    trim = trim,
                    addMedia = addMedia,
                    transition = transition,
                    muteTrack = muteTrack,
                    openCover = openCover,
                ),
            )
    ) {
        val scale = if (pxPerSecond.floatValue <= 0f) 64.dp.toPx() else pxPerSecond.floatValue
        val centre = size.width / 2f
        val layout = layoutLanes(view, size.height, scrollY.value, this)
        fun x(seconds: Double) = centre + ((seconds - position) * scale).toFloat()
        // Read so a strip or an outline landing draws the timeline again.
        media.version

        drawRect(ConcatColors.page)
        val main = layout.main
        val moving = drag.value

        clipRect(top = RULER.toPx()) {
            // Lanes, then their clips.
            for (row in layout.rows) {
                drawRoundRect(
                    if (row.main) ConcatColors.well else ConcatColors.launchPanel.copy(alpha = 0.6f),
                    Offset(0f, row.top),
                    Size(size.width, row.height),
                    CornerRadius(0f),
                )
            }
            for (row in layout.rows) {
                for (clip in view.clips) {
                    if (clip.trackId != row.trackId) continue
                    val beingMoved = moving?.clipId == clip.id
                    drawClip(
                        measurer, glyphs, media, projectPath, view, clip, x(clip.start), x(clip.end), row,
                        alpha = if (beingMoved) 0.3f else 1f,
                    )
                }
            }
            if (main != null) drawMainExtras(measurer, words, glyphs, media, view, main, selected, cover, ::x)

            // The selection: a thick lime frame and chunky white handles.
            val chosen = view.clip(selected)
            if (chosen != null && moving?.clipId != chosen.id) {
                layout.rows.getOrNull(layout.rowOfTrack(chosen.trackId))?.let { row ->
                    drawSelection(measurer, chosen, x(chosen.start), x(chosen.end), row, selection.value)
                }
            }

            if (moving != null) {
                drawMovingClip(MovingClipDrawing(layout, moving, view, measurer, glyphs, media, projectPath, ::x))
                moving.snappedAt?.let { at ->
                    drawLine(ConcatColors.accent, Offset(x(at), RULER.toPx()), Offset(x(at), size.height), strokeWidth = 1.dp.toPx())
                }
            }
        }

        drawRuler(measurer, position, scale, centre)

        // The playhead: a 2dp lime line with a knob that springs under a finger.
        val head = ConcatColors.accent
        val knobY = RULER.toPx() - 7.dp.toPx()
        drawLine(head, Offset(centre, knobY), Offset(centre, size.height), strokeWidth = 2.dp.toPx())
        val radius = (5 + 2.5f * knob.value).dp.toPx()
        drawCircle(head, radius, Offset(centre, knobY))
        drawCircle(ConcatColors.page, radius * 0.35f, Offset(centre, knobY))
    }
}

/** Time along the top: a labelled tick every so often and dots between. */
internal class MainWords(val cover: String, val muted: String, val sound: String, val addMedia: String)
