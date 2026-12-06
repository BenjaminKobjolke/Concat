// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import androidx.compose.runtime.MutableState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import app.concat.editor.api.Clip
import app.concat.editor.api.ProjectView

internal fun slipRange(view: ProjectView, clip: Clip): Pair<Double, Double> {
    val low = -clip.sourceStart
    val mediaLength = view.media.firstOrNull { it.id == clip.mediaId }?.duration
    val high = mediaLength?.let { it - (clip.sourceStart + clip.duration * clip.speed) }
        ?: Double.MAX_VALUE
    return low to high.coerceAtLeast(0.0)
}

internal data class SlipDragRequest(
    val clip: Clip,
    val row: Int,
    val downId: PointerId,
    val downPosition: Offset,
    val scale: Float,
    val view: ProjectView,
    val preview: MutableState<DragPreview?>,
    val haptics: HapticFeedback,
)

/** The engine owns final clamping; this range drives the preview and limit haptics. */
internal suspend fun AwaitPointerEventScope.slipDrag(request: SlipDragRequest): Double {
    val (low, high) = slipRange(request.view, request.clip)
    var delta = 0.0
    var atLimit = false
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == request.downId } ?: break
        if (!change.pressed) break
        change.consume()
        val wanted = ((change.position.x - request.downPosition.x) / request.scale).toDouble()
        val limited = wanted.coerceIn(low, high)
        val hitLimit = wanted != limited
        if (hitLimit && !atLimit) request.haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        atLimit = hitLimit
        delta = limited
        request.preview.value = DragPreview(
            clipId = request.clip.id,
            start = request.clip.start,
            duration = request.clip.duration,
            row = request.row,
            snappedAt = null,
            sourceShift = delta,
        )
    }
    request.preview.value = null
    return delta
}
