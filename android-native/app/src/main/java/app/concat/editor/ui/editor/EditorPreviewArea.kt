// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import app.concat.editor.api.ProjectView
import app.concat.editor.api.ClipTransform
import app.concat.editor.api.TextSaveRequest
import app.concat.editor.ui.theme.ConcatColors
import app.concat.editor.ui.theme.ConcatType
import app.concat.editor.ui.theme.Radii
import app.concat.editor.ui.theme.Spacing
import kotlinx.coroutines.delay

internal data class EditorPreviewContext(
    val view: ProjectView?,
    val model: EditorViewModel,
    val ui: EditorUi,
    val mainTrackId: String?,
    val inlineEdit: String?,
    val onInlineEdit: (String?) -> Unit,
    val onSelect: (String?) -> Unit,
)

@Composable
internal fun EditorPreviewArea(context: EditorPreviewContext) {
    val view = context.view
    val model = context.model
    val ui = context.ui
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (view != null) {
            val aspect = if (view.height > 0) view.width.toFloat() / view.height else 9f / 16f
            val roomW = maxWidth - 24.dp
            val roomH = maxHeight
            val (w, h) = if (roomW / roomH > aspect) Pair(roomH * aspect, roomH) else Pair(roomW, roomW / aspect)
            Box(Modifier.size(w, h).background(Color.Black)) {
                PreviewSurface(model, Modifier.fillMaxSize())
                if (ui.previewSlower) SlowerPreviewNote(Modifier.align(Alignment.BottomCenter))
                PreviewOverlay(
                    content = PreviewOverlayContent(
                        view,
                        ui.position,
                        if (context.inlineEdit != null) null else ui.selected,
                        context.mainTrackId,
                        ui.bounds,
                    ),
                    actions = PreviewOverlayActions(
                        onSelect = context.onSelect,
                        onCommit = { id, p -> model.setTransform(id, ClipTransform(p.scale, p.offsetX, p.offsetY, p.rotation)) },
                        onEditText = {
                            model.pause()
                            context.onInlineEdit(it)
                        },
                    ),
                )
                context.inlineEdit?.let { id ->
                    view.clip(id)?.let { clip ->
                        InlineTextEditor(clip, w, h, onDone = { content ->
                            val style = clip.text
                            model.saveText(
                                TextSaveRequest(clip.id, content, style?.optDouble("fontSize", 0.07) ?: 0.07, style?.optString("color", "#ffffff") ?: "#ffffff"),
                            )
                            context.onInlineEdit(null)
                        })
                    }
                }
            }
        }
        ui.message?.let { message ->
            LaunchedEffect(message) {
                delay(3500)
                model.dismissMessage()
            }
            Box(
                Modifier.align(Alignment.BottomCenter).padding(horizontal = Spacing.xl, vertical = Spacing.sm)
                    .background(ConcatColors.raised, RoundedCornerShape(Radii.lg))
                    .clickable { model.dismissMessage() }
                    .padding(horizontal = Spacing.lg, vertical = 10.dp),
            ) {
                Text(message, style = ConcatType.label, color = ConcatColors.fg, textAlign = TextAlign.Center)
            }
        }
    }
}
