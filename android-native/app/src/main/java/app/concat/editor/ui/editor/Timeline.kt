// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import app.concat.editor.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.unit.dp
import app.concat.editor.api.ProjectView
import app.concat.editor.media.MediaCache
import app.concat.editor.ui.theme.ConcatColors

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
    val sourceShift: Double = 0.0,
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
internal fun Timeline(context: TimelineContext) {
    val (view, projectPath, media, position, selected, onScrub, onSelect, onMove, onTrim,
        onAddMedia, onTransition, onMuteTrack, onCover, modifier, cover, slipping, onSlip) = context
    val drawState = rememberTimelineDrawState(selected)
    val words = MainWords(
        cover = stringResource(R.string.phoneCover_title),
        muted = stringResource(R.string.phoneTimeline_muted),
        sound = stringResource(R.string.voice_sound),
        addMedia = stringResource(R.string.phoneTimeline_addMedia),
    )
    val drawing = TimelineDrawingContext(view, projectPath, media, position, selected, cover, words, drawState)
    val interaction = rememberTimelineInteractionState(context, drawState)
    Canvas(
        modifier
            .fillMaxSize()
            .timelineInteraction(interaction)
    ) { drawTimelineContents(drawing) }
}

@Composable
private fun rememberTimelineInteractionState(context: TimelineContext, drawState: TimelineDrawState): TimelineInteractionState {
    val currentView = androidx.compose.runtime.rememberUpdatedState(context.view)
    val currentPosition = androidx.compose.runtime.rememberUpdatedState(context.position)
    val currentSelected = androidx.compose.runtime.rememberUpdatedState(context.selected)
    val currentSlipping = androidx.compose.runtime.rememberUpdatedState(context.slipping)
    val scrub = androidx.compose.runtime.rememberUpdatedState(context.onScrub)
    val choose = androidx.compose.runtime.rememberUpdatedState(context.onSelect)
    val move = androidx.compose.runtime.rememberUpdatedState(context.onMove)
    val trim = androidx.compose.runtime.rememberUpdatedState(context.onTrim)
    val addMedia = androidx.compose.runtime.rememberUpdatedState(context.onAddMedia)
    val transition = androidx.compose.runtime.rememberUpdatedState(context.onTransition)
    val muteTrack = androidx.compose.runtime.rememberUpdatedState(context.onMuteTrack)
    val openCover = androidx.compose.runtime.rememberUpdatedState(context.onCover)
    val slip = androidx.compose.runtime.rememberUpdatedState(context.onSlip)
    return TimelineInteractionState(
        pxPerSecond = drawState.pxPerSecond,
        drag = drawState.drag,
        fling = drawState.fling,
        scrollY = drawState.scroll,
        scope = drawState.scope,
        haptics = drawState.haptics,
        knob = drawState.knob,
        currentView = currentView,
        currentPosition = currentPosition,
        currentSelected = currentSelected,
        currentSlipping = currentSlipping,
        scrub = scrub,
        choose = choose,
        move = move,
        trim = trim,
        addMedia = addMedia,
        transition = transition,
        muteTrack = muteTrack,
        openCover = openCover,
        slip = slip,
    )
}

private data class TimelineDrawingContext(
    val view: ProjectView,
    val projectPath: String,
    val media: MediaCache,
    val position: Double,
    val selected: String?,
    val cover: ImageBitmap?,
    val words: MainWords,
    val state: TimelineDrawState,
)

private fun DrawScope.drawTimelineContents(context: TimelineDrawingContext) {
    val state = context.state
    val scale = if (state.pxPerSecond.floatValue <= 0f) 64.dp.toPx() else state.pxPerSecond.floatValue
    val centre = size.width / 2f
    val layout = layoutLanes(context.view, size.height, state.scroll.value, this)
    val x: (Double) -> Float = { seconds -> centre + ((seconds - context.position) * scale).toFloat() }
    context.media.version
    drawRect(ConcatColors.page)
    clipRect(top = RULER.toPx()) {
        drawLaneBackgrounds(layout)
        drawLaneClips(context, layout, x)
        layout.main?.let { drawMainExtras(state.measurer, context.words, state.glyphs, context.media, context.view, it, context.selected, context.cover, x) }
        drawTimelineSelection(context, layout, state, x)
        drawTimelineMovement(context, layout, state, x)
    }
    drawRuler(state.measurer, context.position, scale, centre)
    drawTimelinePlayhead(state.knob.value, centre)
}

private fun DrawScope.drawLaneBackgrounds(layout: LaneLayout) {
    for (row in layout.rows) {
        drawRoundRect(
            if (row.main) ConcatColors.well else ConcatColors.launchPanel.copy(alpha = 0.6f),
            Offset(0f, row.top),
            Size(size.width, row.height),
            CornerRadius(0f),
        )
    }
}

private fun DrawScope.drawLaneClips(context: TimelineDrawingContext, layout: LaneLayout, x: (Double) -> Float) {
    val state = context.state
    for (row in layout.rows) {
        for (clip in context.view.clips) {
            if (clip.trackId != row.trackId) continue
            val beingMoved = state.drag.value?.clipId == clip.id
            drawClip(
                state.measurer, state.glyphs, context.media, context.projectPath, context.view, clip,
                x(clip.start), x(clip.end), row, alpha = if (beingMoved) 0.3f else 1f,
            )
        }
    }
}

private fun DrawScope.drawTimelineSelection(
    context: TimelineDrawingContext,
    layout: LaneLayout,
    state: TimelineDrawState,
    x: (Double) -> Float,
) {
    val chosen = context.view.clip(context.selected)
    if (chosen == null || state.drag.value?.clipId == chosen.id) return
    layout.rows.getOrNull(layout.rowOfTrack(chosen.trackId))?.let { row ->
        drawSelection(state.measurer, chosen, x(chosen.start), x(chosen.end), row, state.selection.value)
    }
}

private fun DrawScope.drawTimelineMovement(
    context: TimelineDrawingContext,
    layout: LaneLayout,
    state: TimelineDrawState,
    x: (Double) -> Float,
) {
    val moving = state.drag.value ?: return
    drawMovingClip(MovingClipDrawing(layout, moving, context.view, state.measurer, state.glyphs, context.media, context.projectPath, x))
    moving.snappedAt?.let { at ->
        drawLine(ConcatColors.accent, Offset(x(at), RULER.toPx()), Offset(x(at), size.height), strokeWidth = 1.dp.toPx())
    }
}

private fun DrawScope.drawTimelinePlayhead(knob: Float, centre: Float) {
    val head = ConcatColors.accent
    val knobY = RULER.toPx() - 7.dp.toPx()
    drawLine(head, Offset(centre, knobY), Offset(centre, size.height), strokeWidth = 2.dp.toPx())
    val radius = (5 + 2.5f * knob).dp.toPx()
    drawCircle(head, radius, Offset(centre, knobY))
    drawCircle(ConcatColors.page, radius * 0.35f, Offset(centre, knobY))
}

/** Time along the top: a labelled tick every so often and dots between. */
internal class MainWords(val cover: String, val muted: String, val sound: String, val addMedia: String)
