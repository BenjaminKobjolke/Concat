package app.concat.editor.ui.editor

import app.concat.editor.ui.theme.Dimens

internal enum class EditorShape { Stacked, Beside, Desk }

/** Declared in drawing order: the panel covers the timeline when they share an area. */
internal enum class EditorSlot { Top, Preview, Transport, Timeline, Panel, Tools }

internal data class EditorSlotBounds(val left: Int, val top: Int, val width: Int, val height: Int)

internal data class EditorFrameInput(
    val width: Int,
    val height: Int,
    val shape: EditorShape,
    val fullscreen: Boolean,
    val typing: Boolean,
    val panelOpen: Boolean,
    val topBar: Int,
    val transport: Int,
    val toolbar: Int,
    val previewShare: Float,
    val besideShare: Float,
    val deskPreviewShare: Float,
    val sidePanel: Int,
)

internal object EditorFrameGeometry {
    fun shape(widthDp: Int, heightDp: Int): EditorShape = when {
        widthDp <= heightDp || widthDp < Dimens.WIDE_FROM -> EditorShape.Stacked
        heightDp < Dimens.TALL_FROM -> EditorShape.Beside
        else -> EditorShape.Desk
    }

    fun layout(input: EditorFrameInput): Map<EditorSlot, EditorSlotBounds> = when {
        input.fullscreen -> fullscreenAreas(input)
        input.shape == EditorShape.Beside -> besideAreas(input)
        else -> stackedAreas(input)
    }

    private fun fullscreenAreas(input: EditorFrameInput): Map<EditorSlot, EditorSlotBounds> {
        val bar = topBar(input)
        val under = (input.height - input.transport).coerceAtLeast(bar)
        val empty = EditorSlotBounds(0, 0, 0, 0)
        return mapOf(
            EditorSlot.Top to EditorSlotBounds(0, 0, input.width, bar),
            EditorSlot.Preview to EditorSlotBounds(0, bar, input.width, under - bar),
            EditorSlot.Transport to EditorSlotBounds(0, under, input.width, input.height - under),
            EditorSlot.Timeline to empty,
            EditorSlot.Panel to empty,
            EditorSlot.Tools to empty,
        )
    }

    private fun besideAreas(input: EditorFrameInput): Map<EditorSlot, EditorSlotBounds> {
        val bar = topBar(input)
        val split = (input.width * input.besideShare).toInt()
        val under = (input.height - input.transport).coerceAtLeast(bar)
        val foot = (input.height - toolbar(input)).coerceAtLeast(bar)
        val work = EditorSlotBounds(split, bar, input.width - split, foot - bar)
        return mapOf(
            EditorSlot.Top to EditorSlotBounds(0, 0, input.width, bar),
            EditorSlot.Preview to EditorSlotBounds(0, bar, split, under - bar),
            EditorSlot.Transport to EditorSlotBounds(0, under, split, input.height - under),
            EditorSlot.Timeline to work,
            EditorSlot.Panel to work,
            EditorSlot.Tools to EditorSlotBounds(split, foot, input.width - split, input.height - foot),
        )
    }

    private fun stackedAreas(input: EditorFrameInput): Map<EditorSlot, EditorSlotBounds> {
        val width = input.width
        val height = input.height
        val bar = input.topBar
        val desk = input.shape == EditorShape.Desk
        val share = if (desk) input.deskPreviewShare else input.previewShare
        val under = bar + (height * share).toInt()
        val controls = input.transport
        val foot = (height - toolbar(input)).coerceAtLeast(under + controls)
        val work = EditorSlotBounds(0, under + controls, width, foot - under - controls)
        val side = if (desk && input.panelOpen) width - input.sidePanel else width
        val panel = if (desk) {
            val bottom = if (input.typing) foot else under + controls
            EditorSlotBounds(width - input.sidePanel, bar, input.sidePanel, bottom - bar)
        } else {
            work
        }
        return mapOf(
            EditorSlot.Top to EditorSlotBounds(0, 0, width, bar),
            EditorSlot.Preview to EditorSlotBounds(0, bar, side, under - bar),
            EditorSlot.Transport to EditorSlotBounds(0, under, side, controls),
            EditorSlot.Timeline to work,
            EditorSlot.Panel to panel,
            EditorSlot.Tools to EditorSlotBounds(0, foot, width, height - foot),
        )
    }

    private fun topBar(input: EditorFrameInput): Int =
        if (input.shape == EditorShape.Beside && (input.fullscreen || input.typing)) 0 else input.topBar

    private fun toolbar(input: EditorFrameInput): Int =
        if (input.fullscreen || input.typing) 0 else input.toolbar
}
