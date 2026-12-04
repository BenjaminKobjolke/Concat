// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import android.app.Application
import android.graphics.BitmapFactory
import android.util.Log
import androidx.lifecycle.viewModelScope
import app.concat.editor.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Starts the project, preview and state feeds once for an open editor. */
internal class EditorViewModelStartup(private val editor: EditorViewModel) {
    fun start() {
        openProject()
        observeBounds()
        observeCover()
        loadStickers()
        drainSeeks()
        followPlayhead()
    }

    private fun openProject() = editor.viewModelScope.launch {
        try {
            val view = editor.api.open(editor.path)
            editor.updateUi { it.copy(view = view) }
            val made = withContext(Dispatchers.IO) { editor.api.engine.preview(editor.path).also { it.refresh() } }
            editor.preview = made
            editor.pending?.let { (surface, width, height) -> made.attachSurface(surface, width, height, EditorViewModel.MODE) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e(EditorViewModel.TAG, "could not open ${editor.path}", error)
            editor.say(error.message ?: editor.t(R.string.phoneEditor_wouldNotOpen))
        }
    }

    private fun observeBounds() = editor.viewModelScope.launch {
        editor.ui.map { it.view }.distinctUntilChanged().collectLatest { view ->
            if (view == null) return@collectLatest
            try {
                val bounds = editor.api.bounds(editor.path)
                editor.updateUi { it.copy(bounds = bounds) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(EditorViewModel.TAG, "clips.bounds failed", error)
            }
        }
    }

    private fun observeCover() = editor.viewModelScope.launch {
        editor.ui.map { it.view?.cover?.toString() }.distinctUntilChanged().collectLatest { named ->
            if (named == null) {
                editor.updateUi { it.copy(cover = null) }
                return@collectLatest
            }
            try {
                val file = File(editor.getApplication<Application>().cacheDir, "cover-${editor.path.hashCode()}.png")
                editor.api.projectCover(editor.path, file.absolutePath, EditorViewModel.COVER_SIDE, EditorViewModel.COVER_SIDE)
                val painted = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.absolutePath) }
                editor.updateUi { it.copy(cover = painted) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(EditorViewModel.TAG, "project.cover failed", error)
            }
        }
    }

    private fun loadStickers() = editor.viewModelScope.launch {
        try {
            val cards = editor.api.shapes()
            editor.updateUi { it.copy(stickers = cards) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(EditorViewModel.TAG, "shapes.list failed", error)
        }
    }

    private fun drainSeeks() = editor.viewModelScope.launch(Dispatchers.IO) {
        for (seconds in editor.seeks) editor.preview?.seek(seconds)
    }

    private fun followPlayhead() = editor.viewModelScope.launch {
        while (true) {
            val shown = editor.preview
            if (shown != null && android.os.SystemClock.uptimeMillis() - editor.scrubbedAt > 300) {
                val (at, playing, slower) = withContext(Dispatchers.IO) {
                    Triple(shown.position(), shown.isPlaying(), shown.slower())
                }
                editor.updateUi { it.copy(position = at, playing = playing, previewSlower = slower) }
            }
            delay(if (editor.ui.value.playing) 33 else 250)
        }
    }
}
