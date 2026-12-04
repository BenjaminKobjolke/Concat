// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import app.concat.editor.R
import android.net.Uri
import app.concat.editor.api.Commands
import app.concat.editor.api.ProjectView
import app.concat.editor.api.TextSaveRequest
import app.concat.editor.api.TextStyleRequest
import app.concat.editor.api.ShapeCard
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private fun ProjectView.importedMediaId(filePath: String): String? =
    createdId ?: media.firstOrNull { it.path == filePath || File(it.path).name == File(filePath).name }?.id

/** Adds a sound file to the media bin and places it on the timeline at [at]. */
fun EditorViewModel.placeSound(file: String, at: Double, label: String) {
        edit(label) {
            val after = api.import(path, file)
            val id = after.importedMediaId(file) ?: return@edit after
            val view = applyCommand(Commands.addClipsInSequence(listOf(id), at))
            view.createdId?.let { created -> updateUi { it.copy(selected = created) } }
            view
        }
    }

/** Creates a title at the playhead or restyles the title named by [TextSaveRequest.clipId]. */
fun EditorViewModel.saveText(request: TextSaveRequest) {
        val (clipId, content, fontSize, color, fontWeight) = request
        if (content.isBlank()) return
        val existing = ui.value.view?.clip(clipId)
        val lane = existing?.let { clip -> ui.value.view?.tracks?.firstOrNull { it.id == clip.trackId } }
        val captions = lane?.captions
        edit(t(R.string.common_text)) {
            if (existing != null && lane != null && captions != null) {
                // A caption: its words are its own, its look is the lane's,
                // and the lane's look restyles every caption on it - one edit.
                val words = Commands.updateClip(existing.id, JSONObject().put("text", Commands.textStyle(TextStyleRequest(content, fontSize, color, existing.text, fontWeight))))
                val style = Commands.textStyle(TextStyleRequest("", fontSize, color, captions.optJSONObject("style"), fontWeight))
                val look = JSONObject(captions.toString()).put("style", style)
                applyCommand(Commands.batch(listOf(words, Commands.setCaptionLook(lane.id, look))))
            } else if (existing != null) {
                applyCommand(Commands.updateClip(existing.id, JSONObject().put("text", Commands.textStyle(TextStyleRequest(content, fontSize, color, existing.text, fontWeight)))))
            } else {
                val view = applyCommand(Commands.addTextClip(ui.value.position, Commands.textStyle(TextStyleRequest(content, fontSize, color, fontWeight = fontWeight))))
                view.createdId?.let { id -> updateUi { it.copy(selected = id) } }
                view
            }
        }
    }

/** Uses the frame under the playhead as the project cover. */
fun EditorViewModel.setCoverFrame() {
        val at = ui.value.position
        edit(t(R.string.phoneCover_title)) { applyCommand(Commands.setCover(time = at)) }
    }

/** Copies a picture from the phone and uses it as the project cover. */
fun EditorViewModel.setCoverPicture(uri: Uri?) {
        if (uri == null) return
        edit(t(R.string.phoneCover_title)) {
            val file = withContext(Dispatchers.IO) { copyIn(uri) }
            applyCommand(Commands.setCover(picture = file.absolutePath))
        }
    }

/** Removes the custom cover so the project uses an early frame again. */
fun EditorViewModel.resetCover() {
        if (ui.value.view?.cover == null) return
        edit(t(R.string.phoneCover_title)) { applyCommand(Commands.setCover()) }
    }

/** Adds a sticker over the picture at the playhead and selects it. */
fun EditorViewModel.addSticker(card: ShapeCard, name: String) {
        edit(t(R.string.phoneEditor_sticker)) {
            val view = applyCommand(Commands.addShapeClip(ui.value.position, card.style, name))
            view.createdId?.let { id -> updateUi { it.copy(selected = id) } }
            view
        }
    }

/**
 * Copies picked files into app storage and places them in pick order as one run:
 * pictures after the last picture, sound at the playhead.
 */
fun EditorViewModel.import(uris: List<Uri>, audio: Boolean) {
        if (uris.isEmpty()) return
        edit(t(R.string.mediaPane_import)) {
            var view: ProjectView? = null
            val ids = mutableListOf<String>()
            for (uri in uris) {
                val file = withContext(Dispatchers.IO) { copyIn(uri) }
                val after = api.import(path, file.absolutePath)
                view = after
                val id = after.importedMediaId(file.absolutePath)
                if (id != null) ids += id
            }
            if (ids.isEmpty()) return@edit view
            val start = if (audio) ui.value.position else view?.pictureEnd ?: 0.0
            applyCommand(Commands.addClipsInSequence(ids, start))
        }
    }

/** Places each picked picture on a new lane above the main track at the playhead. */
fun EditorViewModel.importOverlay(uris: List<Uri>) {
        if (uris.isEmpty()) return
        edit(t(R.string.phoneEditor_overlay)) {
            var view: ProjectView? = null
            for (uri in uris) {
                val file = withContext(Dispatchers.IO) { copyIn(uri) }
                val after = api.import(path, file.absolutePath)
                val id = after.importedMediaId(file.absolutePath) ?: continue
                val lane = applyCommand(Commands.addTrack(bottom = false))
                val trackId = lane.createdId ?: lane.tracks.last().id
                view = applyCommand(Commands.addClip(id, trackId, ui.value.position, ripple = false))
                view.createdId?.let { created -> updateUi { it.copy(selected = created) } }
            }
            view
        }
    }

/** Imports a SubRip file as captions where it times them, low on the frame at the middle size, in one undo step (#918). */
fun EditorViewModel.importSubtitles(uri: Uri) {
        edit(t(R.string.captions_captions)) {
            val file = withContext(Dispatchers.IO) { copyIn(uri) }
            try {
                api.captionsImport(path, file.absolutePath, "bottom", "medium")
            } finally {
                file.delete()
            }
        }
    }


