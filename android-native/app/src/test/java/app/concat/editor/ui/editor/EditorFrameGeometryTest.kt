package app.concat.editor.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EditorFrameGeometryTest {
    @Test
    fun choosesShapeFromWindowDimensionsAndKeepsTheSixHundredDpEdgesStable() {
        assertEquals(EditorShape.Stacked, EditorFrameGeometry.shape(411, 891))
        assertEquals(EditorShape.Stacked, EditorFrameGeometry.shape(599, 400))
        assertEquals(EditorShape.Beside, EditorFrameGeometry.shape(600, 599))
        assertEquals(EditorShape.Stacked, EditorFrameGeometry.shape(600, 600))
        assertEquals(EditorShape.Desk, EditorFrameGeometry.shape(900, 600))
    }

    @Test
    fun portraitPutsPreviewOverTransportAndTimelineWithPanelOverTimeline() {
        val layout = EditorFrameGeometry.layout(input(EditorShape.Stacked, panelOpen = true))

        assertBounds(layout, EditorSlot.Preview, EditorSlotBounds(0, 48, 1000, 420))
        assertBounds(layout, EditorSlot.Transport, EditorSlotBounds(0, 468, 1000, 44))
        assertBounds(layout, EditorSlot.Timeline, EditorSlotBounds(0, 512, 1000, 416))
        assertEquals(layout[EditorSlot.Timeline], layout[EditorSlot.Panel])
        assertBounds(layout, EditorSlot.Tools, EditorSlotBounds(0, 928, 1000, 72))
    }

    @Test
    fun phoneLandscapePlacesTimelineBesidePreviewAndKeepsPanelInTimelineArea() {
        val layout = EditorFrameGeometry.layout(input(EditorShape.Beside, panelOpen = true))

        assertBounds(layout, EditorSlot.Preview, EditorSlotBounds(0, 48, 450, 908))
        assertBounds(layout, EditorSlot.Transport, EditorSlotBounds(0, 956, 450, 44))
        assertBounds(layout, EditorSlot.Timeline, EditorSlotBounds(450, 48, 550, 880))
        assertEquals(layout[EditorSlot.Timeline], layout[EditorSlot.Panel])
        assertBounds(layout, EditorSlot.Tools, EditorSlotBounds(450, 928, 550, 72))
    }

    @Test
    fun tabletLandscapeMovesAnOpenPanelBesideThePreview() {
        val layout = EditorFrameGeometry.layout(input(EditorShape.Desk, panelOpen = true))

        assertBounds(layout, EditorSlot.Preview, EditorSlotBounds(0, 48, 600, 460))
        assertBounds(layout, EditorSlot.Transport, EditorSlotBounds(0, 508, 600, 44))
        assertBounds(layout, EditorSlot.Timeline, EditorSlotBounds(0, 552, 1000, 376))
        assertBounds(layout, EditorSlot.Panel, EditorSlotBounds(600, 48, 400, 504))
        assertBounds(layout, EditorSlot.Tools, EditorSlotBounds(0, 928, 1000, 72))
    }

    @Test
    fun fullscreenHidesEditingControlsAndKeyboardHidesToolbarWithoutChangingShape() {
        val fullscreen = EditorFrameGeometry.layout(input(EditorShape.Beside, fullscreen = true))
        assertBounds(fullscreen, EditorSlot.Preview, EditorSlotBounds(0, 0, 1000, 956))
        assertBounds(fullscreen, EditorSlot.Transport, EditorSlotBounds(0, 956, 1000, 44))
        assertZero(fullscreen, EditorSlot.Timeline)
        assertZero(fullscreen, EditorSlot.Panel)
        assertZero(fullscreen, EditorSlot.Tools)

        val typing = EditorFrameGeometry.layout(input(EditorShape.Stacked, typing = true))
        assertZero(typing, EditorSlot.Tools)
        assertEquals(EditorShape.Stacked, EditorFrameGeometry.shape(411, 891))
        assertBounds(typing, EditorSlot.Preview, EditorSlotBounds(0, 48, 1000, 420))
    }

    @Test
    fun everySlotHasBoundsInEveryLayout() {
        val slots = EditorSlot.values().toSet()
        EditorShape.values().forEach { shape ->
            assertEquals(slots, EditorFrameGeometry.layout(input(shape)).keys)
            assertEquals(slots, EditorFrameGeometry.layout(input(shape, fullscreen = true)).keys)
        }
    }

    private fun input(
        shape: EditorShape,
        fullscreen: Boolean = false,
        typing: Boolean = false,
        panelOpen: Boolean = false,
    ) = EditorFrameInput(
        width = 1000,
        height = 1000,
        shape = shape,
        fullscreen = fullscreen,
        typing = typing,
        panelOpen = panelOpen,
        topBar = 48,
        transport = 44,
        toolbar = 72,
        previewShare = 0.42f,
        besideShare = 0.45f,
        deskPreviewShare = 0.46f,
        sidePanel = 400,
    )

    private fun assertBounds(
        layout: Map<EditorSlot, EditorSlotBounds>,
        slot: EditorSlot,
        expected: EditorSlotBounds,
    ) {
        assertEquals(expected, layout[slot])
    }

    private fun assertZero(layout: Map<EditorSlot, EditorSlotBounds>, slot: EditorSlot) {
        val bounds = layout.getValue(slot)
        assertFalse("$slot should have no visible bounds: $bounds", bounds.width > 0 && bounds.height > 0)
    }
}
