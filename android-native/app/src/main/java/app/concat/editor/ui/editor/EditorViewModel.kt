// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import android.app.Application
import androidx.annotation.StringRes
import app.concat.editor.R
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.view.Surface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.concat.editor.api.ClipBounds
import app.concat.editor.api.Commands
import app.concat.editor.api.JobTracker
import app.concat.editor.api.ProjectView
import app.concat.editor.api.ShapeCard
import app.concat.editor.concat
import app.concat.editor.copyPickedFile
import app.concat.editor.engine.PreviewBridge
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class EditorUi(
    val view: ProjectView? = null,
    val selected: String? = null,
    val position: Double = 0.0,
    val playing: Boolean = false,
    /** The preview draws the slower way: the phone's graphics failed under it. */
    val previewSlower: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
    /** The clip a reverse is being written for, and how far it is (0..1). */
    val reversing: Pair<String, Float>? = null,
    /** The selected clip whose contents timeline drags slip. */
    val slipping: String? = null,
    /** Each title's and shape's block as the engine painted it, for the transform box. */
    val bounds: Map<String, ClipBounds> = emptyMap(),
    /** The Stickers page's cards, once the engine has said them. */
    val stickers: List<ShapeCard> = emptyList(),
    /** The cover the project names, painted; none while it names none (the timeline shows its first frame). */
    val cover: Bitmap? = null,
)

/**
 * One open project: its state as the API last replied, the playhead, the
 * selection and the preview. Every edit is `edit.apply` (or undo/redo),
 * then `preview.refresh()`, and the reply is the new state, so the screen
 * never guesses. Engine calls run on the IO dispatcher, one edit at a time.
 */
class EditorViewModel(application: Application, val path: String) : AndroidViewModel(application) {
    internal val app = application.concat
    internal val api = app.api
    private val _ui = MutableStateFlow(EditorUi())
    val ui: StateFlow<EditorUi> = _ui
    val exports get() = app.exports
    val models get() = app.models

    @Volatile internal var preview: PreviewBridge? = null
    /** The surface waiting for the preview, when it came first. */
    internal var pending: Triple<Surface, Int, Int>? = null
    private val edits = Mutex()
    internal val seeks = Channel<Double>(Channel.CONFLATED)
    @Volatile internal var scrubbedAt = 0L
    internal var closed = false
    private val autosave = EditorAutosave(
        schedule = { delayMs, action ->
            val job = viewModelScope.launch {
                delay(delayMs)
                action()
            }
            SaveCancellation { job.cancel() }
        },
        save = ::saveNow,
    )

    init { EditorViewModelStartup(this).start() }

    // -- the preview's surface, from the SurfaceHolder callbacks (main thread) --

    fun surfaceChanged(surface: Surface, width: Int, height: Int) {
        pending = Triple(surface, width, height)
        preview?.attachSurface(surface, width, height, MODE)
    }

    fun surfaceDestroyed() {
        pending = null
        // Must return only once nothing draws on it.
        preview?.detachSurface()
    }

    // -- transport --

fun select(clipId: String?) = _ui.update {
    it.copy(selected = clipId, slipping = it.slipping?.takeIf { slipping -> slipping == clipId })
}

    // -- edits --

    internal fun change(label: String, body: suspend () -> ProjectView?) {
        viewModelScope.launch {
            edits.withLock {
                _ui.update { it.copy(busy = true) }
                try {
                    val view = body()
                    if (view != null) {
                        withContext(Dispatchers.IO) { preview?.refresh() }
                        _ui.update { it.withEditReply(view) }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w(TAG, "$label failed", error)
                    say(error.message ?: t(R.string.phoneEditor_didNotWork, label))
                } finally {
                    _ui.update { it.copy(busy = false) }
                    saveSoon()
                }
            }
        }
    }

    internal suspend fun applyCommand(command: JSONObject) = api.apply(path, command)

    /**
     * An edit another screen's model makes (captions placed, a file read
     * aloud): run in turn with every other edit, its reply shown and the
     * preview refreshed, as [change] does.
     */
    fun edit(label: String, body: suspend () -> ProjectView?) = change(label, body)

// -- effects, filters, transitions --

    internal val liveChains = Channel<Triple<String, String, List<JSONObject>>>(Channel.CONFLATED)

    init {
        viewModelScope.launch {
            for ((clipId, field, chain) in liveChains) {
                edits.withLock {
                    try {
                        val view = applyCommand(Commands.setChain(clipId, field, chain))
                        saveSoon()
                        withContext(Dispatchers.IO) { preview?.refresh() }
                        _ui.update { it.copy(view = view) }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Log.w(TAG, "live parameter failed", error)
                    }
                }
            }
        }
    }

    fun stopped() {
        autosave.stopped()
    }

    fun started() { autosave.started() }

    private fun saveSoon() = autosave.edited()

    internal fun closeAutosave() = autosave.close()

    private fun saveNow() {
        if (closed) return
        app.scope.launch(Dispatchers.IO) {
            try { api.save(path) } catch (error: Exception) {
                Log.w(TAG, "save failed", error)
            }
        }
    }

fun undo() = change(t(R.string.studio_undo)) { api.undo(path) }
    fun redo() = change(t(R.string.studio_redo)) { api.redo(path) }

internal val reverses = JobTracker("reverse", this::onReverse)

    init {
        viewModelScope.launch { api.rawEvents.collect { reverses.offer(it) } }
    }

// -- cover --

internal fun copyIn(uri: Uri): File = copyPickedFile(getApplication<Application>(), app.mediaDir, uri)

    override fun onCleared() {
        val shown = preview
        preview = null
        if (shown != null) app.scope.launch(Dispatchers.IO) { shown.release() }
    }

    fun dismissMessage() = updateUi { it.copy(message = null) }
    internal fun t(@StringRes id: Int, vararg args: Any): String = getApplication<Application>().getString(id, *args)
    internal fun say(message: String) = _ui.update { it.copy(message = message) }
    internal fun updateUi(transform: (EditorUi) -> EditorUi) = _ui.update(transform)
    internal fun selectedClip() = _ui.value.view?.clip(_ui.value.selected)

    companion object {
        internal const val TAG = "concat-editor"
        /** Vulkan, falling back to OpenGL ES inside the engine. */
        internal const val MODE = "vulkan"
        /** The projects screen's card for a project: its frame and its facts, in its folder. */
        const val THUMBNAIL = ".concat-thumb.png"
        const val CARD = ".concat-card.json"
        /** The timeline's cover square, painted at this many pixels a side. */
        internal const val COVER_SIDE = 160
    }
}


