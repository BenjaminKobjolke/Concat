// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import androidx.lifecycle.viewModelScope
import app.concat.editor.R
import app.concat.editor.export.ExportChoice
import app.concat.editor.export.ExportStartRequest
import app.concat.editor.ui.projects.ProjectArtifacts
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

fun EditorViewModel.export(choice: ExportChoice) {
    val view = ui.value.view ?: return
    pause()
    viewModelScope.launch {
        // The document on disk first: what renders is what was saved.
        try {
            api.save(path)
        } catch (error: Exception) {
            android.util.Log.w(EditorViewModel.TAG, "save before export failed", error)
        }
        exports.start(ExportStartRequest(path, view.name.ifBlank { "Concat" }, view.width, view.height, choice))
            .onFailure { say(it.message ?: t(R.string.phoneEditor_exportNotStarted)) }
    }
}

fun EditorViewModel.save() {
    if (closed) return
    app.scope.launch {
        try {
            api.save(path)
        } catch (error: Exception) {
            android.util.Log.w(EditorViewModel.TAG, "save failed", error)
        }
    }
}

/** Back: save, close the project, let the preview go, then [done]. */
fun EditorViewModel.close(done: () -> Unit) {
    if (closed) return done()
    closed = true
    closeAutosave()
    val shown = preview
    preview = null
    viewModelScope.launch {
        withContext(NonCancellable + Dispatchers.IO) {
            try {
                shown?.pause()
                shown?.release()
                writeCard()
                api.close(path, save = true)
            } catch (error: Exception) {
                android.util.Log.w(EditorViewModel.TAG, "close failed", error)
            }
        }
        done()
    }
}

private suspend fun EditorViewModel.writeCard() {
    val view = ui.value.view ?: return
    val folder = File(path)
    try {
        File(folder, ProjectArtifacts.CARD).writeText(
            JSONObject().put("duration", view.duration).put("clips", view.clips.size)
                .put("savedAt", System.currentTimeMillis()).toString(),
        )
    } catch (error: Exception) {
        android.util.Log.w(EditorViewModel.TAG, "no card for $path", error)
    }
    if (view.clips.isEmpty()) {
        File(folder, ProjectArtifacts.THUMBNAIL).delete()
        return
    }
    val tall = view.height >= view.width
    val width = if (tall) 270 else 480
    val height = (width * view.height.toDouble() / view.width.coerceAtLeast(1)).toInt()
    try {
        api.projectCover(path, File(folder, ProjectArtifacts.THUMBNAIL).absolutePath, width, height)
    } catch (error: Exception) {
        android.util.Log.w(EditorViewModel.TAG, "no thumbnail for $path: ${error.message}")
    }
}

