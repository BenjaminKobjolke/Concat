package app.concat.editor.ui.editor

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import app.concat.editor.ui.theme.Dimens

internal data class EditorFrameState(
    val shape: EditorShape,
    val fullscreen: Boolean,
    val typing: Boolean,
    val panelOpen: Boolean,
)

internal data class EditorFrameParts(
    val top: @Composable () -> Unit,
    val preview: @Composable () -> Unit,
    val transport: @Composable () -> Unit,
    val timeline: @Composable () -> Unit,
    val panel: @Composable () -> Unit,
    val tools: @Composable () -> Unit,
) {
    fun contentOf(slot: EditorSlot): @Composable () -> Unit = when (slot) {
        EditorSlot.Top -> top
        EditorSlot.Preview -> preview
        EditorSlot.Transport -> transport
        EditorSlot.Timeline -> timeline
        EditorSlot.Panel -> panel
        EditorSlot.Tools -> tools
    }
}

/** Keeps each stateful editor part in one stable slot while its bounds change with the window. */
@Composable
internal fun EditorFrame(
    state: EditorFrameState,
    parts: EditorFrameParts,
) {
    val density = LocalDensity.current
    val slots = EditorSlot.values()
    Layout(
        contents = slots.map(parts::contentOf),
        modifier = Modifier.fillMaxSize(),
    ) { measurables, room ->
        val input = EditorFrameInput(
            width = room.maxWidth,
            height = room.maxHeight,
            shape = state.shape,
            fullscreen = state.fullscreen,
            typing = state.typing,
            panelOpen = state.panelOpen,
            topBar = with(density) { Dimens.topBar.roundToPx() },
            transport = with(density) { Dimens.transport.roundToPx() },
            toolbar = with(density) { Dimens.toolbar.roundToPx() },
            previewShare = Dimens.PREVIEW_SHARE,
            besideShare = Dimens.BESIDE_SHARE,
            deskPreviewShare = Dimens.DESK_PREVIEW_SHARE,
            sidePanel = with(density) { Dimens.sidePanel.roundToPx() },
        )
        val bounds = EditorFrameGeometry.layout(input)
        val placed = slots.zip(measurables) { slot, content ->
            val area = bounds.getValue(slot)
            val visible = area.width > 0 && area.height > 0
            val children = if (visible) content.map { it.measure(Constraints.fixed(area.width, area.height)) } else emptyList()
            area to children
        }
        layout(room.maxWidth, room.maxHeight) {
            placed.forEach { (area, children) -> children.forEach { it.placeRelative(area.left, area.top) } }
        }
    }
}
