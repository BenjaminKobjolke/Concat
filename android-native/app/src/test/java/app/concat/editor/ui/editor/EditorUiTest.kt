// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import app.concat.editor.api.Clip
import app.concat.editor.api.ClipKind
import app.concat.editor.api.ProjectView
import org.junit.Assert.assertEquals
import org.junit.Test

class EditorUiTest {
    @Test(timeout = 30_000)
    fun editReplyKeepsExistingSelectionAndClampsPlayhead() {
        val view = projectView(listOf(clip("selected", 0.0, 4.0)))

        val updated = EditorUi(selected = "selected", position = 8.0).withEditReply(view)

        assertEquals(view, updated.view)
        assertEquals("selected", updated.selected)
        assertEquals(4.0, updated.position, 0.0)
    }

    @Test(timeout = 30_000)
    fun editReplyClearsSelectionWhenReplyRemovedTheClip() {
        val updated = EditorUi(selected = "removed", position = 1.0).withEditReply(projectView(emptyList()))

        assertEquals(null, updated.selected)
        assertEquals(0.0, updated.position, 0.0)
    }

    private fun projectView(clips: List<Clip>) = ProjectView(
        name = "Editor UI test",
        width = 1920,
        height = 1080,
        rateNum = 30,
        rateDen = 1,
        canUndo = false,
        canRedo = false,
        media = emptyList(),
        tracks = emptyList(),
        clips = clips,
        createdId = null,
    )

    private fun clip(id: String, start: Double, duration: Double) = Clip(
        id = id,
        trackId = "track",
        mediaId = "media",
        name = id,
        kind = ClipKind.Video,
        start = start,
        duration = duration,
        sourceStart = 0.0,
        volume = 1.0,
        speed = 1.0,
        text = null,
    )
}
